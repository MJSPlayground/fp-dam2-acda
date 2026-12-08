package es.mjsplayground.acda.firestore.reservas.model.repository;

import com.google.cloud.firestore.*;
import es.mjsplayground.acda.firestore.reservas.model.entity.Reserva;
import es.mjsplayground.acda.firestore.reservas.model.service.ReservaException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

@Repository
public class FirestoreReservaRepository {
  private final CollectionReference reservas;
  private final DocumentReference marcadorAgenda;
  private final Firestore db;

  @Autowired
  public FirestoreReservaRepository(Firestore db) {
    this(db.collection("reservas"), db.collection("coordinacion").document("agenda"));
  }

  public FirestoreReservaRepository(CollectionReference reservas, DocumentReference marcadorAgenda) {
    this.reservas = reservas;
    this.marcadorAgenda = marcadorAgenda;
    this.db = reservas.getFirestore();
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
    return listar(espacio, fecha, minimo, null, null);
  }

  public List<Reserva> listar(
      String espacio, String fecha, Integer minimo, String estado, String responsable) {
    Query consulta = reservas;
    // Cada filtro crea una Query nueva; la reasignación conserva lo añadido.
    if (espacio != null && !espacio.isBlank()) {
      consulta = consulta.whereEqualTo("espacio", espacio);
    }
    if (fecha != null && !fecha.isBlank()) {
      consulta = consulta.whereEqualTo("fecha", fecha);
    }
    if (estado != null) {
      consulta = consulta.whereEqualTo("estado", estado);
    }
    if (responsable != null) {
      consulta = consulta.whereEqualTo("responsable", responsable);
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

  /**
   * El marcador coordina escrituras incluso cuando todavía no existe ninguna reserva del día.
   * Firestore puede reintentar la transacción: la comprobación del servicio no debe tener efectos externos.
   */
  public Reserva coordinar(
      Reserva candidata, String id, BiConsumer<Optional<Reserva>, List<Reserva>> comprobar) {
    DocumentReference destino = id == null ? reservas.document() : reservas.document(id);
    return esperar(db.runTransaction(tx -> guardarConAgenda(tx, destino, id, candidata, comprobar)));
  }

  private Reserva guardarConAgenda(
      Transaction tx,
      DocumentReference destino,
      String id,
      Reserva candidata,
      BiConsumer<Optional<Reserva>, List<Reserva>> comprobar) throws Exception {
    DocumentSnapshot anterior = leerTransaccion(tx.get(marcadorAgenda));
    Query consulta = reservas.whereEqualTo("fecha", candidata.fecha());
    List<QueryDocumentSnapshot> documentos = leerTransaccion(tx.get(consulta)).getDocuments();
    Optional<Reserva> original = id == null ? Optional.empty() : leerReserva(tx, destino);
    comprobar.accept(original, mapearDocumentos(documentos));

    // Todas las lecturas y comprobaciones ocurren antes de programar escrituras.
    long version = anterior.exists() ? anterior.getLong("version") : 0;
    tx.set(marcadorAgenda, Map.of("version", version + 1));
    if (id == null) {
      tx.create(destino, datos(candidata));
    } else {
      tx.update(destino, datos(candidata));
    }
    return conId(candidata, destino.getId());
  }

  /** Aplica un cambio decidido en el servicio sobre la versión leída en la misma transacción. */
  public Reserva cambiarEstado(String id, Function<Optional<Reserva>, Reserva> decidirCambio) {
    DocumentReference destino = reservas.document(id);
    return esperar(db.runTransaction(tx -> {
      Optional<Reserva> anterior = leerReserva(tx, destino);
      Reserva cambio = decidirCambio.apply(anterior);
      if (!anterior.equals(Optional.of(cambio))) {
        tx.update(destino, Map.of("estado", cambio.estado(), "motivoCancelacion", cambio.motivoCancelacion()));
      }
      return cambio;
    }));
  }

  private Optional<Reserva> leerReserva(Transaction tx, DocumentReference referencia) throws Exception {
    DocumentSnapshot documento = leerTransaccion(tx.get(referencia));
    return documento.exists() ? Optional.of(mapear(documento)) : Optional.empty();
  }

  public List<Reserva> pagina(int limite, String cursor) {
    Query consulta = reservas.orderBy(FieldPath.documentId()).limit(limite);
    if (cursor != null && !cursor.isBlank()) {
      // El cursor contiene el último ID visible, el mismo campo que fija el orden.
      consulta = consulta.startAfter(cursor);
    }
    List<QueryDocumentSnapshot> documentos = esperar(consulta.get()).getDocuments();
    return mapearDocumentos(documentos);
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

  private <T> T leerTransaccion(com.google.api.core.ApiFuture<T> future) throws Exception {
    try {
      return future.get(15, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw e;
    } catch (ExecutionException e) {
      if (e.getCause() instanceof RuntimeException causa) throw causa;
      throw e;
    }
  }

  protected <T> T esperar(com.google.api.core.ApiFuture<T> future) {
    try {
      return future.get(45, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new PersistenciaException("Consulta interrumpida", e);
    } catch (ExecutionException e) {
      for (Throwable causa = e.getCause(); causa != null; causa = causa.getCause()) {
        if (causa instanceof ReservaException negocio) {
          throw negocio;
        }
      }
      throw new PersistenciaException("No se pudo acceder a Firestore", e);
    } catch (TimeoutException e) {
      throw new PersistenciaException("Firestore no respondió a tiempo", e);
    }
  }
}
