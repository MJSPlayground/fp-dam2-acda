package es.mjsplayground.acda.mongodb.liga.model.service;

import es.mjsplayground.acda.mongodb.liga.api.JornadaRequest;
import es.mjsplayground.acda.mongodb.liga.model.entity.*;
import es.mjsplayground.acda.mongodb.liga.model.repository.EquipoRepository;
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
    // TODO Aplicación: implementar el comportamiento descrito en la práctica.
    throw new EtapaPendienteException("Etapa pendiente: Aplicación");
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
    // TODO Reto avanzado: implementar el comportamiento descrito en la práctica.
    throw new EtapaPendienteException("Etapa pendiente: Reto avanzado");
  }

  public record Racha(List<String> resultados) {}

  public Racha racha(String id) {
    // TODO Reto avanzado: implementar el comportamiento descrito en la práctica.
    throw new EtapaPendienteException("Etapa pendiente: Reto avanzado");
  }
}
