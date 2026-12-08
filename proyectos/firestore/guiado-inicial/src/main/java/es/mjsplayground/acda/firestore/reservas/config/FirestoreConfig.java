package es.mjsplayground.acda.firestore.reservas.config;

import com.google.api.gax.rpc.ApiException;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class FirestoreConfig {
  @Bean(destroyMethod = "delete")
  FirebaseApp firebaseApp(Environment entorno) {
    String proyecto = entorno.getProperty("GOOGLE_CLOUD_PROJECT", "").strip();
    if (proyecto.isEmpty()) {
      throw new IllegalStateException(
          "Falta GOOGLE_CLOUD_PROJECT. Indica el ID de tu proyecto Firebase en la configuración Run.");
    }
    GoogleCredentials credenciales;
    try {
      credenciales = GoogleCredentials.getApplicationDefault();
    } catch (IOException e) {
      // La excepción del SDK puede contener la ruta privada.
      throw new IllegalStateException(
          "No se pudieron cargar las credenciales de Google. Revisa ADC o la ruta privada configurada en Run.");
    }
    FirebaseOptions opciones =
        FirebaseOptions.builder().setProjectId(proyecto).setCredentials(credenciales).build();
    return FirebaseApp.initializeApp(opciones, "reservas-" + UUID.randomUUID());
  }

  @Bean(destroyMethod = "close")
  Firestore firestore(FirebaseApp app) {
    Firestore db = FirestoreClient.getFirestore(app);
    // El SDK puede heredar configuraciones de otros programas del equipo.
    if (db.getOptions().getEmulatorHost() != null) {
      throw new IllegalStateException(
          "La configuración externa del SDK no apunta a Cloud Firestore. Usa un entorno Run limpio.");
    }
    comprobarLectura(db);
    return db;
  }

  private void comprobarLectura(Firestore db) {
    try {
      // Una consulta de solo lectura comprueba el proyecto, la base y el permiso antes de abrir la aplicación.
      db.collection("reservas").limit(1).get().get(15, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Se interrumpió la conexión con Cloud Firestore.");
    } catch (ExecutionException e) {
      String estado = e.getCause() instanceof ApiException api ? " (" + api.getStatusCode().getCode() + ")" : "";
      throw new IllegalStateException(
          "No se pudo leer Cloud Firestore" + estado
              + ". Revisa el ID, la base predeterminada, la red y los permisos IAM de tus credenciales.");
    } catch (TimeoutException e) {
      throw new IllegalStateException(
          "Cloud Firestore no respondió a tiempo. Revisa la red y vuelve a iniciar la aplicación.");
    }
  }
}
