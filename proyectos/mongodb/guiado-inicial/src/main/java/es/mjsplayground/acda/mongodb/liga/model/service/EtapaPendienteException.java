package es.mjsplayground.acda.mongodb.liga.model.service;

/** Indica que una operación del proyecto inicial aún está pendiente de completar. */
public class EtapaPendienteException extends RuntimeException {
  public EtapaPendienteException(String mensaje) {
    super(mensaje);
  }
}
