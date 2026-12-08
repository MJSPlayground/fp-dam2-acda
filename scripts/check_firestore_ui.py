"""Comprueba las páginas y descargas de Cloud Firestore."""
from check_topic_ui import check_topic
from package_projects import assert_public_material

PAGES = ("documentos", "configuracion", "persistencia", "consultas",
         "proyecto", "practica-final", "repaso", "ampliacion")


def inspect_archive(archive, names, name):
    assert {"conexion.example", "firestore.indexes.json", "src/main/resources/static/index.html"} <= names, name
    assert "firebase.json" not in names
    assert not any(member.startswith("postman/") or member.endswith("/Emulador.java") for member in names)
    readme = archive.read("README.md").decode("utf-8")
    assert "GOOGLE_CLOUD_PROJECT" in readme and "GOOGLE_APPLICATION_CREDENTIALS" in readme
    assert archive.read("conexion.example").splitlines() == [b"GOOGLE_CLOUD_PROJECT=", b"GOOGLE_APPLICATION_CREDENTIALS="]
    assert "credenciales" in readme and "privad" in readme
    for member in names:
        assert_public_material(archive.read(member), member)


if __name__ == "__main__":
    check_topic("firestore", PAGES, "reservas", inspect_archive)
