package es.mjsplayground.acda.firestore.reservas.model.repository;

import com.google.cloud.firestore.*;
import es.mjsplayground.acda.firestore.reservas.model.entity.Reserva;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

@Repository
public class FirestoreReservaRepository {
  private final CollectionReference reservas;

  @Autowired
  public FirestoreReservaRepository(Firestore db) {
    this(db.collection("reservas"));
  }

  public FirestoreReservaRepository(CollectionReference reservas) {
    this.reservas = reservas;
  }

  public Reserva crear(Reserva r) {
    DocumentReference doc = reservas.document();
    esperar(doc.create(datos(r)));
    return conId(r, doc.getId());
  }

  public Optional<Reserva> obtener(String id) {
    DocumentSnapshot doc = esperar(reservas.document(id).get());
    return doc.exists() ? Optional.of(mapear(doc)) : Optional.empty();
  }

  public List<Reserva> listar(String espacio, String fecha, Integer minimo) {
    Query consulta = reservas;
    // Cada filtro crea una Query nueva; la reasignación conserva lo añadido.
    if (espacio != null && !espacio.isBlank()) {
      consulta = consulta.whereEqualTo("espacio", espacio);
    }
    if (fecha != null && !fecha.isBlank()) {
      consulta = consulta.whereEqualTo("fecha", fecha);
    }
    if (minimo != null) {
      // Firestore filtra y ordena por el campo del rango. Las combinaciones usan índices.
      consulta = consulta.whereGreaterThanOrEqualTo("asistentes", minimo).orderBy("asistentes");
    }
    consulta = consulta.orderBy(FieldPath.documentId());

    // get() envía la consulta compuesta. Java espera antes de transformar los documentos.
    List<QueryDocumentSnapshot> documentos = esperar(consulta.get()).getDocuments();
    return mapearDocumentos(documentos);
  }

  private List<Reserva> mapearDocumentos(List<QueryDocumentSnapshot> documentos) {
    List<Reserva> resultado = new ArrayList<>();
    for (QueryDocumentSnapshot documento : documentos) {
      resultado.add(mapear(documento));
    }
    return resultado;
  }

  public Reserva actualizar(String id, Reserva r) {
    esperar(reservas.document(id).update(datos(r)));
    return conId(r, id);
  }

  public void eliminar(String id) {
    esperar(reservas.document(id).delete());
  }

  public Map<String, Object> datos(Reserva r) {
    Map<String, Object> d = new HashMap<>();
    d.put("espacio", r.espacio());
    d.put("fecha", r.fecha());
    d.put("inicio", r.inicio());
    d.put("fin", r.fin());
    d.put("responsable", r.responsable());
    d.put("asistentes", r.asistentes());
    d.put("equipo", r.equipo());
    d.put("detalles", r.detalles());
    d.put("estado", r.estado());
    d.put("motivoCancelacion", r.motivoCancelacion());
    return d;
  }

  @SuppressWarnings("unchecked")
  public Reserva mapear(DocumentSnapshot d) {
    try {
      Object equipo = d.get("equipo"), detalles = d.get("detalles");
      if (!(equipo instanceof List<?> lista)
          || lista.stream().anyMatch(x -> !(x instanceof String))
          || !(detalles instanceof Map<?, ?> mapa)
          || mapa.entrySet().stream()
              .anyMatch(x -> !(x.getKey() instanceof String) || !(x.getValue() instanceof String)))
        throw new IllegalArgumentException("Equipo o detalles con tipos incompatibles");
      for (String campo : List.of("espacio", "fecha", "responsable", "estado", "motivoCancelacion"))
        if (d.getString(campo) == null) throw new IllegalArgumentException("Falta campo " + campo);
      return new Reserva(
          d.getId(),
          d.getString("espacio"),
          d.getString("fecha"),
          entero(d, "inicio"),
          entero(d, "fin"),
          d.getString("responsable"),
          entero(d, "asistentes"),
          List.copyOf((List<String>) equipo),
          Map.copyOf((Map<String, String>) detalles),
          d.getString("estado"),
          d.getString("motivoCancelacion"));
    } catch (RuntimeException e) {
      throw new PersistenciaException("Documento de reserva incompatible: " + d.getId(), e);
    }
  }

  private int entero(DocumentSnapshot documento, String campo) {
    Object valor = documento.get(campo);
    if (!(valor instanceof Long numero)) {
      throw new IllegalArgumentException("El campo " + campo + " debe ser un entero Firestore");
    }
    return Math.toIntExact(numero);
  }

  public Reserva conId(Reserva r, String id) {
    return r.conId(id);
  }

  protected <T> T esperar(com.google.api.core.ApiFuture<T> future) {
    try {
      return future.get(20, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new PersistenciaException("Consulta interrumpida", e);
    } catch (ExecutionException | TimeoutException e) {
      throw new PersistenciaException("No se pudo acceder a Firestore", e);
    }
  }
}
