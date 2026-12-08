"""Comprueba la interfaz en Chromium y, opcionalmente, el backend en Cloud Firestore.

La comprobación aislada usa respuestas preparadas solo en Chromium. Para la remota,
inicia el backend con un proyecto de pruebas autorizado; solo borra datos que crea.
"""
from __future__ import annotations

import argparse
import json
import os
import uuid
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

from playwright.sync_api import sync_playwright


VARIANTS = ("guiado-inicial", "guiado-solucion", "final-inicial", "final-solucion")
ROOT = Path(__file__).resolve().parent.parent


def check_cloud(base: str, label: str):
    project = os.environ.get("GOOGLE_CLOUD_PROJECT")
    assert project and project == os.environ.get("ACDA_FIRESTORE_TEST_PROJECT"), (
        "Usa el mismo ID de proyecto autorizado en GOOGLE_CLOUD_PROJECT y ACDA_FIRESTORE_TEST_PROJECT."
    )
    assert urlsplit(base).hostname in ("127.0.0.1", "localhost"), "Usa el backend local de pruebas."
    if label == "guiado-inicial":
        check_cloud_starter(base)
        return
    responsable = "QA-" + uuid.uuid4().hex[:10]
    seed = uuid.uuid4().int
    date = f"{2100 + seed % 6000:04d}-{1 + (seed // 6000) % 12:02d}-{1 + (seed // 72000) % 28:02d}"
    body = {"espacio": "SALA-A", "fecha": date, "inicio": 10, "fin": 12,
            "responsable": responsable, "asistentes": 8,
            "equipo": ["Proyector, HDMI", "Cable\nlargo"],
            "detalles": {"actividad": "Taller", "contacto": "Recepción", "notas": "Prueba real"}}
    captures = ROOT / "qa-captures"
    captures.mkdir(exist_ok=True)
    created = set()
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch()
        page = browser.new_page(viewport={"width": 1366, "height": 900})
        errors = []
        page.on("pageerror", lambda error: errors.append(str(error)))
        api = page.request
        try:
            response = api.post(base + "/api/reservas", data=body)
            assert response.status == 201, response.text()
            reservation = response.json()
            identifier = reservation["id"]
            created.add(identifier)
            assert response.headers["location"].endswith("/api/reservas/" + identifier)
            assert api.get(base + "/api/reservas/" + identifier).json()["responsable"] == responsable
            for _ in range(2):
                assert api.put(base + "/api/reservas/" + identifier, data=body).status == 200
            filters = api.get(base + "/api/reservas", params={"espacio": "SALA-A", "fecha": body["fecha"], "minAsistentes": 5})
            assert filters.ok and any(item["id"] == identifier for item in filters.json()), filters.text()
            for response, status in (
                (api.post(base + "/api/reservas", data=body | {"asistentes": 13}), 400),
                (api.get(base + "/api/reservas/qa-inexistente"), 404),
                (api.get(base + "/api/reservas", params={"minAsistentes": 0}), 400),
                (api.post(base + "/api/reservas", data="{", headers={"Content-Type": "application/json"}), 400),
            ):
                assert response.status == status, (status, response.status, response.text())
                assert {"estado", "mensaje", "ruta", "instante"} <= response.json().keys()

            # El listado se filtra en pantalla antes de abrir el editor.
            page.goto(base, wait_until="networkidle")
            page.locator("#filtroEspacio").select_option("SALA-A")
            page.locator("#filtroFecha").fill(date)
            page.locator("#filtroMinimo").fill("5")
            page.locator("#filtrar").click()
            row = page.locator("#reservas tr").filter(has_text=responsable)
            row.get_by_role("button", name="Editar", exact=True).click()
            assert json.loads(page.locator('[name="equipo"]').input_value()) == body["equipo"]
            assert json.loads(page.locator('[name="detalles"]').input_value()) == body["detalles"]
            page.locator('[name="responsable"]').fill(responsable + " API")
            page.locator('#formulario button[type="submit"]').click()
            page.locator("#editor").wait_for(state="hidden")
            edited = api.get(base + "/api/reservas/" + identifier).json()
            assert edited["equipo"] == body["equipo"], "La edición UI alteró los elementos de la lista"
            assert edited["detalles"] == body["detalles"], "La edición UI perdió campos del mapa"
            assert api.delete(base + "/api/reservas/" + identifier).status == 204
            created.remove(identifier)
            assert api.get(base + "/api/reservas/" + identifier).status == 404

            page.goto(base, wait_until="networkidle")
            page.locator("#nuevo").click()
            dialog = page.locator("#editor")
            assert dialog.is_visible()
            page.locator('[name="fecha"]').fill(body["fecha"])
            page.locator('[name="responsable"]').fill(responsable)
            page.locator('[name="asistentes"]').fill("13")
            page.locator('[name="equipo"]').fill("{")
            page.locator('#formulario button[type="submit"]').click()
            page.locator("#errorFormulario").filter(has_text="lista JSON válida").wait_for()
            assert dialog.is_visible()
            page.locator('[name="equipo"]').fill("[]")
            page.locator('#formulario button[type="submit"]').click()
            page.locator("#errorFormulario").filter(has_text="capacidad").wait_for()
            assert dialog.is_visible(), "El formulario debe conservarse ante un error"
            page.locator('[name="asistentes"]').fill("8")
            page.locator('#formulario button[type="submit"]').click()
            dialog.wait_for(state="hidden")
            row = page.locator("#reservas tr").filter(has_text=responsable)
            row.wait_for()
            records = api.get(base + "/api/reservas", params={"fecha": body["fecha"]}).json()
            created.update(record["id"] for record in records if record["responsable"] == responsable)
            page.locator("#nuevo").click()
            assert page.locator('[name="responsable"]').input_value() == ""
            page.locator('[name="responsable"]').fill("Sin guardar")
            page.keyboard.press("Escape")
            dialog.wait_for(state="hidden")
            row.get_by_role("button", name="Editar", exact=True).click()
            page.locator('[name="responsable"]').fill(responsable + " editado")
            page.locator('#formulario button[type="submit"]').click()
            dialog.wait_for(state="hidden")
            row = page.locator("#reservas tr").filter(has_text=responsable + " editado")
            row.wait_for()
            for width in (1366, 390):
                page.set_viewport_size({"width": width, "height": 900})
                for scheme in ("light", "dark"):
                    page.emulate_media(color_scheme=scheme)
                    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 2")
                    page.screenshot(path=str(captures / f"firestore-app-{label}-{width}-{scheme}.png"), full_page=True)
            row.get_by_role("button", name="Eliminar", exact=True).click()
            confirm = page.locator("#confirmacion")
            confirm.get_by_role("button", name="Cancelar", exact=True).click()
            assert row.count() == 1
            row.get_by_role("button", name="Eliminar", exact=True).click()
            confirm.get_by_role("button", name="Eliminar", exact=True).click()
            row.wait_for(state="detached")
            if label == "final-solucion":
                page.set_viewport_size({"width": 1366, "height": 900})
                first = api.post(base + "/api/reservas", data=body | {"inicio": 8, "fin": 9, "responsable": responsable + " A"})
                assert first.status == 201, first.text()
                created.add(first.json()["id"])
                second = api.post(base + "/api/reservas", data=body | {"inicio": 9, "fin": 10, "responsable": responsable + " B"})
                assert second.status == 201, second.text()
                created.add(second.json()["id"])
                page.locator("#actualizar").click()
                first_row = page.locator("#reservas tr").filter(has_text=responsable + " A")
                first_row.wait_for()
                page.locator("#dispFecha").fill(date)
                page.locator("#dispInicio").fill("8")
                page.locator("#dispFin").fill("9")
                page.locator("#consultar").click()
                page.locator("#mensaje").filter(has_text="ocupado").wait_for()
                first_row.get_by_role("button", name="Cancelar", exact=True).click()
                page.locator("#motivoCancelacion").fill("Cambio de actividad QA")
                page.locator("#formCancelacion button[type=submit]").click()
                page.locator("#cancelacion").wait_for(state="hidden")
                page.locator("#mensaje").filter(has_text="Reserva cancelada").wait_for()
                page.locator("#consultar").click()
                page.locator("#mensaje").filter(has_text="Espacio disponible").wait_for()
                page.locator("#filtroFecha").fill(date)
                page.locator("#filtroEstado").select_option("CANCELADA")
                page.locator("#filtroResponsable").fill(responsable + " A")
                page.locator("#filtrar").click()
                page.locator("#mensaje").filter(has_text="1 reserva").wait_for()
                assert page.locator("#reservas tr").count() == 1
                assert "CANCELADA" in page.locator("#reservas tr").inner_text()
                expected = sorted(api.get(base + "/api/reservas").json(), key=lambda reservation: reservation["id"])
                page.locator("#limite").fill("1")
                page.locator("#primera").click()
                page.locator("#mensaje").filter(has_text="Vista paginada").wait_for()
                assert page.locator("#reservas tr").count() == 1
                assert page.locator("#reservas td:nth-child(4)").inner_text() == expected[0]["responsable"]
                assert page.locator("#siguiente").is_enabled()
                with page.expect_response(lambda response: "/api/reservas/pagina" in response.url):
                    page.locator("#siguiente").click()
                page.locator("#reservas td:nth-child(4)").filter(has_text=expected[1]["responsable"]).wait_for()
                assert page.locator("#reservas tr").count() == 1
                assert page.locator("#reservas td:nth-child(4)").inner_text() == expected[1]["responsable"]
                print("OK UI final: disponibilidad ocupada/libre, cancelación con motivo, filtros combinados y paginación sin repetición")
            assert not errors, errors
            print("OK Firestore real: CRUD, filtros, errores 400/404, PUT idempotente; edición UI conserva listas/mapas, JSON inválido rechazado; alta/error/cancelación/eliminación; móvil/escritorio y claro/oscuro")
        finally:
            for identifier in created:
                response = api.delete(base + "/api/reservas/" + identifier)
                assert response.status in (204, 404), response.text()
            browser.close()


def check_cloud_starter(base):
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch()
        page = browser.new_page()
        page.goto(base)
        page.locator("#mensaje").filter(has_text="No hay reservas").wait_for()
        page.locator("#nuevo").click()
        page.locator('[name="responsable"]').fill("Prueba inicial")
        page.locator('#formulario button[type="submit"]').click()
        page.locator("#errorFormulario").filter(has_text="Etapa pendiente").wait_for()
        assert page.locator("#editor").is_visible()
        browser.close()
    print("OK inicial guiado: lectura vacía y trabajo pendiente visible")


def check_local():
    """Ejecuta cada cliente con respuestas controladas, sin una base de datos."""
    base = "http://reservas-prueba.invalid"
    assets = {"": "index.html", "app.js": "app.js", "estilo.css": "estilo.css", "favicon.png": "favicon.png"}
    sample = {
        "id": "reserva-ui", "espacio": "SALA-A", "fecha": "2044-02-15", "inicio": 10,
        "fin": 12, "responsable": "Taller de aula", "asistentes": 8, "estado": "ACTIVA",
        "equipo": ["Proyector, HDMI"], "detalles": {"actividad": "Práctica"},
    }
    captures = ROOT / "qa-captures"
    captures.mkdir(exist_ok=True)
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch()
        for label in VARIANTS:
            static = ROOT / "proyectos" / "firestore" / label / "src/main/resources/static"
            final = label.startswith("final")
            errors = []

            def handle(route):
                request = route.request
                url = urlsplit(request.url)
                if url.path.startswith("/api/"):
                    if request.method == "POST":
                        status = 501 if label == "guiado-inicial" else 400
                        error = "Etapa pendiente" if status == 501 else "Supera la capacidad de la sala"
                        route.fulfill(status=status, json={"mensaje": error})
                    elif url.path == "/api/disponibilidad":
                        route.fulfill(json={"disponible": False})
                    elif url.path == "/api/reservas/pagina":
                        route.fulfill(json={"elementos": [sample], "siguienteCursor": None})
                    else:
                        filtered = parse_qs(url.query).get("minAsistentes") == ["10"]
                        route.fulfill(json=[] if filtered else [sample])
                else:
                    route.fulfill(path=static / assets[url.path.removeprefix("/")])

            page = browser.new_page()
            page.on("pageerror", lambda error: errors.append(str(error)))
            page.route(f"{base}/**", handle)
            page.goto(base)
            row = page.locator("#reservas tr").filter(has_text=sample["responsable"])
            row.wait_for()
            for width in (1366, 390):
                page.set_viewport_size({"width": width, "height": 900})
                for scheme in ("light", "dark"):
                    page.emulate_media(color_scheme=scheme)
                    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 2"), (label, width)
                    page.screenshot(path=captures / f"firestore-fixture-{label}-{width}-{scheme}.png")
            row.get_by_role("button", name="Editar", exact=True).click()
            assert json.loads(page.locator('[name="equipo"]').input_value()) == sample["equipo"]
            assert json.loads(page.locator('[name="detalles"]').input_value()) == sample["detalles"]
            page.keyboard.press("Escape")
            if final:
                row.get_by_role("button", name="Cancelar", exact=True).click()
                assert page.locator("#cancelacion").is_visible()
                page.keyboard.press("Escape")
                page.locator("#dispFecha").fill(sample["fecha"])
                page.locator("#consultar").click()
                page.locator("#mensaje").filter(has_text="ocupado").wait_for()
                page.locator("#primera").click()
                page.locator("#mensaje").filter(has_text="Vista paginada").wait_for()
                assert page.locator("#siguiente").is_disabled()
            page.locator("#filtroMinimo").fill("10")
            page.locator("#filtrar").click()
            page.locator("#mensaje").filter(has_text="No hay reservas").wait_for()
            page.locator("#nuevo").click()
            page.locator('[name="responsable"]').fill("Prueba")
            page.locator('[name="equipo"]').fill("{")
            page.locator('#formulario button[type="submit"]').click()
            page.locator("#errorFormulario").filter(has_text="lista JSON válida").wait_for()
            page.locator('[name="equipo"]').fill("[]")
            page.locator('#formulario button[type="submit"]').click()
            expected = "Etapa pendiente" if label == "guiado-inicial" else "capacidad"
            page.locator("#errorFormulario").filter(has_text=expected).wait_for()
            assert page.locator("#editor").is_visible()
            assert not errors, (label, errors)
            page.close()
            print(f"OK interfaz aislada de Firestore: {label}, filtros, mensajes, escritorio/móvil y claro/oscuro")
        browser.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--local", action="store_true", help="Comprobar el cliente con respuestas preparadas")
    mode.add_argument("--cloud", action="store_true", help="Comprobar la aplicación conectada al proyecto autorizado")
    parser.add_argument("--base", default="http://127.0.0.1:8080")
    parser.add_argument("--label", choices=VARIANTS, default="guiado-solucion")
    args = parser.parse_args()
    if args.local:
        check_local()
    else:
        check_cloud(args.base.rstrip("/"), args.label)
