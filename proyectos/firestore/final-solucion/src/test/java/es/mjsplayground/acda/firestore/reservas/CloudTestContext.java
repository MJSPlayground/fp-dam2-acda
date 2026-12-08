package es.mjsplayground.acda.firestore.reservas;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class CloudTestContext implements AutoCloseable {
  private final Firestore db;
  final CollectionReference reservas;
  final DocumentReference agenda;

  CloudTestContext() throws IOException {
    String proyecto = System.getenv("GOOGLE_CLOUD_PROJECT");
    String autorizado = System.getenv("ACDA_FIRESTORE_TEST_PROJECT");
    if (autorizado == null || autorizado.isBlank() || !autorizado.equals(proyecto)) {
      throw new IllegalStateException(
          "Para la prueba remota configura GOOGLE_CLOUD_PROJECT y ACDA_FIRESTORE_TEST_PROJECT con el mismo ID de pruebas.");
    }
    FirestoreOptions opciones = FirestoreOptions.newBuilder()
        .setProjectId(proyecto)
        .setCredentials(GoogleCredentials.getApplicationDefault())
        .build();
    if (opciones.getEmulatorHost() != null) {
      throw new IllegalStateException("La prueba requiere Cloud Firestore y una configuración Run limpia.");
    }
    db = opciones.getService();
    DocumentReference ejecucion = db.collection("qa_acda").document(UUID.randomUUID().toString());
    reservas = ejecucion.collection("reservas");
    agenda = ejecucion.collection("coordinacion").document("agenda");
  }

  @Override
  public void close() throws Exception {
    try (db) {
      for (var documento : reservas.get().get(30, TimeUnit.SECONDS).getDocuments()) {
        documento.getReference().delete().get(30, TimeUnit.SECONDS);
      }
      agenda.delete().get(30, TimeUnit.SECONDS);
    }
  }
}
