package es.mjsplayground.acda.mongodb.liga.model.service;

import es.mjsplayground.acda.mongodb.liga.api.JornadaRequest;
import es.mjsplayground.acda.mongodb.liga.model.entity.*;
import es.mjsplayground.acda.mongodb.liga.model.repository.EquipoRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class CompeticionService {
  private final EquipoRepository equipos;
  private final LigaService liga;

  public CompeticionService(EquipoRepository equipos, LigaService liga) {
    this.equipos = equipos;
    this.liga = liga;
  }

  public Jornada obtenerJornada(String equipoId, String jornadaId) {
    return liga.obtener(equipoId).jornadas().stream()
        .filter(jornada -> jornada.id().equals(jornadaId))
        .findFirst()
        .orElseThrow(() -> new LigaException(404, "Jornada no encontrada en este equipo"));
  }

  public Equipo registrarJornada(String id, JornadaRequest r) {
    Equipo e = liga.obtener(id);
    if (r == null
        || r.id() == null
        || !r.id().matches("[A-Za-z0-9_-]{1,60}")
        || r.rival() == null
        || r.rival().isBlank()
        || r.rival().strip().length() > 60
        || r.golesFavor() < 0
        || r.golesFavor() > 100
        || r.golesContra() < 0
        || r.golesContra() > 100
        || r.aportaciones() == null
        || r.aportaciones().size() > 20)
      throw new LigaException(400, "Datos de jornada no válidos");
    try {
      if (r.fecha() == null || !LocalDate.parse(r.fecha()).toString().equals(r.fecha())) {
        throw new LigaException(400, "Fecha de jornada ISO no válida");
      }
    } catch (DateTimeParseException ex) {
      throw new LigaException(400, "Fecha de jornada ISO no válida");
    }
    if (e.jornadas().size() >= 30) throw new LigaException(409, "Máximo30 jornadas por equipo");
    if (e.jornadas().stream().anyMatch(j -> j.id().equals(r.id())))
      throw new LigaException(
          409, "La jornada ya está registrada; no se suman estadísticas dos veces");
    Set<String> vistos = new HashSet<>();
    int goles = 0, asistencias = 0;
    for (Aportacion a : r.aportaciones()) {
      if (a == null
          || a.jugadorId() == null
          || !vistos.add(a.jugadorId())
          || a.goles() < 0
          || a.goles() > 100
          || a.asistencias() < 0
          || a.asistencias() > 100)
        throw new LigaException(400, "Aportaciones repetidas o no válidas");
      Jugador j = liga.jugador(e, a.jugadorId());
      if (!j.disponible()) throw new LigaException(409, "Un participante no está disponible");
      if (j.estadisticas().partidos() >= 10000
          || j.estadisticas().goles() > 100000 - a.goles()
          || j.estadisticas().asistencias() > 100000 - a.asistencias())
        throw new LigaException(409, "Límite estadístico alcanzado");
      goles += a.goles();
      asistencias += a.asistencias();
    }
    if (goles != r.golesFavor() || asistencias > r.golesFavor())
      throw new LigaException(
          400,
          "Los goles de participantes deben coincidir con el marcador y las asistencias no"
              + " superarlos");
    List<Jugador> jugadores =
        e.jugadores().stream()
            .map(
                j -> {
                  Aportacion a =
                      r.aportaciones().stream()
                          .filter(x -> x.jugadorId().equals(j.id()))
                          .findFirst()
                          .orElse(null);
                  return a == null
                      ? j
                      : new Jugador(
                          j.id(),
                          j.nombre(),
                          j.dorsal(),
                          j.posicion(),
                          j.disponible(),
                          new Estadisticas(
                              j.estadisticas().partidos() + 1,
                              j.estadisticas().goles() + a.goles(),
                              j.estadisticas().asistencias() + a.asistencias()));
                })
            .toList();
    List<Jornada> jornadas = new ArrayList<>(e.jornadas());
    jornadas.add(
        new Jornada(
            r.id(),
            r.fecha(),
            r.rival().strip(),
            r.golesFavor(),
            r.golesContra(),
            List.copyOf(r.aportaciones())));
    return equipos.save(
        new Equipo(
            e.id(),
            e.nombre(),
            e.categoria(),
            e.sedeId(),
            jugadores,
            List.copyOf(jornadas),
            e.version()));
  }

  public record Clasificacion(
      String equipoId,
      String nombre,
      int jugados,
      int puntos,
      int golesFavor,
      int golesContra,
      int diferencia) {}

  public List<Clasificacion> clasificacion() {
    return equipos.findAll().stream()
        .map(
            e -> {
              int puntos = 0, favor = 0, contra = 0;
              for (Jornada j : e.jornadas()) {
                puntos +=
                    j.golesFavor() > j.golesContra()
                        ? 3
                        : j.golesFavor() == j.golesContra() ? 1 : 0;
                favor += j.golesFavor();
                contra += j.golesContra();
              }
              return new Clasificacion(
                  e.id(), e.nombre(), e.jornadas().size(), puntos, favor, contra, favor - contra);
            })
        .sorted(
            Comparator.comparingInt(Clasificacion::puntos)
                .reversed()
                .thenComparing(Comparator.comparingInt(Clasificacion::diferencia).reversed())
                .thenComparing(Comparator.comparingInt(Clasificacion::golesFavor).reversed())
                .thenComparing(Clasificacion::nombre)
                .thenComparing(Clasificacion::equipoId))
        .toList();
  }

  public record Racha(List<String> resultados) {}

  public Racha racha(String id) {
    List<Jornada> ordenadas =
        liga.obtener(id).jornadas().stream()
            .sorted(Comparator.comparing(Jornada::fecha).thenComparing(Jornada::id))
            .toList();
    return new Racha(
        ordenadas.subList(Math.max(0, ordenadas.size() - 5), ordenadas.size()).stream()
            .map(
                j ->
                    j.golesFavor() > j.golesContra()
                        ? "V"
                        : j.golesFavor() == j.golesContra() ? "E" : "D")
            .toList());
  }
}
