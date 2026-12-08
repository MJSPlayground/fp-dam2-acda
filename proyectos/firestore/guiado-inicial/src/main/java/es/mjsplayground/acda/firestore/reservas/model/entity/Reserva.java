package es.mjsplayground.acda.firestore.reservas.model.entity;

import java.util.*;

public record Reserva(
    String id,
    String espacio,
    String fecha,
    int inicio,
    int fin,
    String responsable,
    int asistentes,
    List<String> equipo,
    Map<String, String> detalles,
    String estado,
    String motivoCancelacion) {
  public Reserva conId(String nuevoId) {
    // TODO 2a: devolver una reserva con el ID recibido y el resto de datos intactos.
    throw new UnsupportedOperationException("Etapa pendiente: identidad documental");
  }
}
