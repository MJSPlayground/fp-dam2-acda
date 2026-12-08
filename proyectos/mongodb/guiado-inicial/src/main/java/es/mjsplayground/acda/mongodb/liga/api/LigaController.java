package es.mjsplayground.acda.mongodb.liga.api;

import es.mjsplayground.acda.mongodb.liga.model.entity.*;
import es.mjsplayground.acda.mongodb.liga.model.service.EtapaPendienteException;
import es.mjsplayground.acda.mongodb.liga.model.service.LigaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class LigaController {
  protected final LigaService service;

  public LigaController(LigaService service) {
    this.service = service;
  }

  @GetMapping("/sedes")
  public List<Sede> sedes() {
    return service.sedes();
  }

  @GetMapping("/equipos")
  public LigaService.Pagina listar(
      @RequestParam(required = false) String categoria,
      @RequestParam(required = false) String posicion,
      @RequestParam(defaultValue = "0") int pagina,
      @RequestParam(defaultValue = "10") int tamanio) {
    if (categoria == null && posicion == null) {
      return service.listar(null, null, pagina, tamanio);
    }
    // TODO Consultas: delegar en el servicio con filtros y paginación.
    throw new EtapaPendienteException("Etapa pendiente: consultas");
  }

  @GetMapping("/equipos/{id}")
  public Equipo obtener(@PathVariable String id) {
    return service.obtener(id);
  }

  @PostMapping("/equipos")
  public ResponseEntity<Equipo> crear(@Valid @RequestBody EquipoRequest body) {
    // TODO Equipos: crear mediante el servicio y devolver el equipo con 201 y Location.
    throw new EtapaPendienteException("Etapa pendiente: crear equipo");
  }

  @PutMapping("/equipos/{id}")
  public Equipo actualizar(@PathVariable String id, @Valid @RequestBody EquipoRequest body) {
    return service.actualizar(id, body);
  }

  @DeleteMapping("/equipos/{id}")
  public ResponseEntity<Void> eliminar(@PathVariable String id) {
    service.eliminar(id);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/equipos/{id}/jugadores/{jugadorId}")
  public Jugador obtenerJugador(@PathVariable String id, @PathVariable String jugadorId) {
    return service.obtenerJugador(id, jugadorId);
  }

  @PostMapping("/equipos/{id}/jugadores")
  public ResponseEntity<Equipo> agregar(
      @PathVariable String id, @Valid @RequestBody JugadorRequest body) {
    Equipo equipo = service.agregarJugador(id, body);
    String jugadorId = equipo.jugadores().getLast().id();
    URI ubicacion = URI.create("/api/equipos/" + equipo.id() + "/jugadores/" + jugadorId);
    return ResponseEntity.created(ubicacion).body(equipo);
  }

  @PutMapping("/equipos/{id}/jugadores/{jugadorId}")
  public Equipo editar(
      @PathVariable String id,
      @PathVariable String jugadorId,
      @Valid @RequestBody JugadorRequest body) {
    return service.editarJugador(id, jugadorId, body);
  }

  @DeleteMapping("/equipos/{id}/jugadores/{jugadorId}")
  public Equipo borrarJugador(@PathVariable String id, @PathVariable String jugadorId) {
    return service.eliminarJugador(id, jugadorId);
  }

  @PatchMapping("/equipos/{id}/jugadores/{jugadorId}/estadisticas")
  public Equipo estadisticas(
      @PathVariable String id,
      @PathVariable String jugadorId,
      @Valid @RequestBody EstadisticasRequest body) {
    // TODO Estadísticas: delegar en el servicio y devolver el equipo actualizado.
    throw new EtapaPendienteException("Etapa pendiente: estadísticas");
  }
}
