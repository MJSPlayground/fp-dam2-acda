# Configuración y acceso seguro

!!! important "Antes de entrar en Firebase Console"

    Para esta actividad la cuenta del centro no sirve para darte de alta. Usa un Gmail personal y crea uno para el tema si hace falta. Crea tu proyecto exclusivo de prácticas y genera tu propio fichero de conexión antes de arrancar Java. Utiliza solamente datos ficticios. Si el proyecto restringe la creación de claves, configura ADC local con tu cuenta.

## Crear la base de prácticas

1. Abre [Firebase Console](https://console.firebase.google.com/) y selecciona **Añadir proyecto** o **Crear un proyecto**. Ponle un nombre que puedas identificar y guarda su **ID del proyecto**, visible en la configuración general. Es el valor que utilizará Java, aunque el nombre visible sea distinto.
2. Confirma que el proyecto usa el plan **Spark**. Puedes prescindir de Google Analytics para esta actividad. Sigue el [inicio rápido de Firestore Standard](https://firebase.google.com/docs/firestore/quickstart).
3. En **Bases de datos y almacenamiento → Firestore**, elige **Crear base de datos**, selecciona **Standard** y crea la base predeterminada `(default)` en modo nativo. Elige la [localización](https://firebase.google.com/docs/firestore/locations) con criterio. Este ajuste determina dónde se guardan los datos y no se cambia al editar el nombre del proyecto.
4. Elige **modo de producción** para empezar con las reglas de cliente cerradas. En la pestaña **Reglas** debe quedar denegada la lectura y escritura para los SDK web y móviles. La aplicación Java se autoriza por IAM y el servidor local escucha en `127.0.0.1`.

La [cuota gratuita de Firestore](https://firebase.google.com/docs/firestore/pricing#free-quota) cubre una base por proyecto. Incluye 50 000 lecturas, 20 000 escrituras y 20 000 borrados al día, además de 1 GiB de almacenamiento y 10 GiB de transferencia saliente al mes. El recorrido utiliza pocos documentos y está diseñado para el [plan Spark sin facturación](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans). Si agotas una cuota, revisa **Uso** en la consola y espera a su renovación.

## Tres identidades distintas

| Identidad | Para qué sirve |
| --- | --- |
| Tu Gmail personal en Firebase Console | Crear el proyecto, configurar la base e inspeccionar los documentos. |
| La identidad que usa Java | Ejecutar las operaciones en Firestore con permisos de Google Cloud IAM. Puede ser tu usuario mediante ADC local o una cuenta de servicio. |
| Usuarios de Firebase Authentication | Identificar a las personas que usan una aplicación. Este inicio de sesión queda en [Ampliación](ampliacion.md#firebase-authentication). |

La biblioteca Java de servidor [aplica IAM](https://docs.cloud.google.com/firestore/native/docs/security/iam). Las reglas de cliente actúan en otro punto. Mantén las reglas cerradas y conserva la validación de datos en `ReservaService`: las dos protecciones tienen objetivos distintos.

## Elegir las credenciales de Java

`FirestoreConfig` prepara un cliente para toda la aplicación. Lee el ID del proyecto y busca las credenciales mediante **Application Default Credentials** (ADC). El código preparado construye las opciones de Firebase y obtiene el cliente de documentos:

```java
GoogleCredentials credenciales = GoogleCredentials.getApplicationDefault();
FirebaseOptions opciones = FirebaseOptions.builder()
    .setProjectId(proyecto)
    .setCredentials(credenciales)
    .build();
FirebaseApp app = FirebaseApp.initializeApp(opciones);
Firestore db = FirestoreClient.getFirestore(app);
```

El proyecto Maven también comprueba una lectura al arrancar: si el ID, la identidad o la conexión son incorrectos, IntelliJ muestra el diagnóstico antes de abrir la aplicación. Cada repositorio utiliza el cliente que recibe por constructor. [Admin SDK para Java](https://firebase.google.com/docs/admin/setup).

Genera primero la clave JSON de tu propia cuenta de servicio. Si tu proyecto restringe la creación de claves, sigue la alternativa con ADC local.

### Cuenta de servicio con archivo de clave externo

Si el proyecto permite crear claves, usa una cuenta de servicio dedicada y asígnale **Cloud Datastore User** en el proyecto de prácticas. Los índices los crea la persona que administra el proyecto, con **Cloud Datastore Index Admin** (`roles/datastore.indexAdmin`) o un rol que incluya esos permisos. La aplicación puede consultar un índice sin administrarlo.

En Google Cloud Console, selecciona el proyecto y abre **IAM y administración → Cuentas de servicio**. Selecciona la cuenta, abre **Claves → Añadir clave → Crear clave nueva → JSON**. La identidad que crea la clave necesita `iam.serviceAccountKeys.create`, incluido en **Service Account Key Admin**, asignable sobre la cuenta de servicio. Si la política bloquea la creación, sigue el recorrido de ADC local. [Guía de creación de claves](https://docs.cloud.google.com/iam/docs/keys-create-delete).

### ADC local con tu usuario, sin descargar una clave

Utiliza esta opción si la creación de claves está restringida. Instala la [Google Cloud CLI](https://docs.cloud.google.com/sdk/docs/install) y ejecuta estos comandos desde el equipo donde usas IntelliJ. Sustituye `ID_DEL_PROYECTO` y elige en el navegador la cuenta que tiene acceso a tu proyecto.

```shell
gcloud config set project ID_DEL_PROYECTO
gcloud auth application-default login
gcloud auth application-default set-quota-project ID_DEL_PROYECTO
```

El acceso con ADC local necesita permiso para leer y escribir documentos en el proyecto. El rol predefinido **Cloud Datastore User** (`roles/datastore.user`) basta para el CRUD y las consultas. Para asignar y usar el proyecto de cuota se requiere también `serviceusage.services.use`, incluido en **Service Usage Consumer** (`roles/serviceusage.serviceUsageConsumer`). Si falta alguna autorización, revisa **IAM** del proyecto con quien lo administra y comprueba que la API de Firestore esté habilitada.

El inicio de sesión crea un archivo privado en el perfil local, fuera del proyecto Maven. Deja `GOOGLE_APPLICATION_CREDENTIALS` sin definir en la configuración Run **y en su entorno heredado**, para que ADC encuentre ese archivo. Configura `GOOGLE_CLOUD_PROJECT` de todas formas: este valor identifica la base que Java abrirá, mientras el proyecto de cuota identifica dónde se contabiliza el uso. Consulta las guías de [ADC local](https://docs.cloud.google.com/docs/authentication/set-up-adc-local-dev-environment) y [proyecto de cuota](https://docs.cloud.google.com/docs/quotas/set-quota-project).

!!! warning "El archivo de conexión es privado"

    La descarga incluye el código de configuración, pero no el fichero privado de conexión a Firebase. Los archivos de conexión son personales. Configura tu propio proyecto y tus propias credenciales.

    Guarda el JSON en una carpeta privada fuera del árbol del proyecto. Nunca lo pongas en Git, `src/main/resources`, el frontend, archivos ZIP o JAR, PDF, capturas, logs o una configuración IntelliJ compartida. Si una clave se expone, revócala y revisa su uso.

## Arrancar desde IntelliJ

1. Abre como Maven la carpeta con `pom.xml`. Aplica la [configuración de JDK y Run](../ayuda/proyectos-maven.md).
2. Abre `ReservasApplication`, en `es.mjsplayground.acda.firestore.reservas`. Usa **Run → Edit Configurations** y crea o edita una configuración de tipo **Application** para su método `main`.
3. En **Environment variables** añade `GOOGLE_CLOUD_PROJECT` con el ID exacto del proyecto. Si usas un JSON de cuenta de servicio, añade `GOOGLE_APPLICATION_CREDENTIALS` con su ruta absoluta externa. Guarda esta configuración localmente en IntelliJ.

    Este ejemplo usa una carpeta privada en Windows.

    ```text
    C:\claves-locales\reservas-practicas.json
    ```
4. Ejecuta `ReservasApplication.main` y abre `http://127.0.0.1:8080`. En el proyecto inicial comprueba que **Nueva reserva** muestra SALA-A y SALA-B. Si aún estás completando los métodos del guiado, las operaciones pendientes muestran un aviso de etapa.

## Primera lectura y escritura

Para comprobar el acceso de extremo a extremo desde IntelliJ, utiliza la **solución del guiado** o el proyecto inicial una vez completas las etapas de conversión y alta. Detén la variante anterior antes de arrancar la siguiente.

Crea una reserva de SALA-A, con una fecha de prueba, de 10 a 12, responsable `Recepción de prueba` y ocho asistentes. Pulsa **Guardar**. La tabla debe mostrar la reserva como `ACTIVA`. En Firebase Console abre **Firestore → Datos → reservas**, busca ese documento y compara los campos con el formulario. Reinicia Java, recarga la tabla y comprueba que vuelve a aparecer. Java vuelve a leer Firestore y el documento sigue allí. Cuando termines la prueba, elimina esa reserva desde su fila.

## Diagnosticar el arranque

| Qué ocurre | Qué revisar |
| --- | --- |
| Falta el proyecto | `GOOGLE_CLOUD_PROJECT` en la configuración Run y coincidencia con el ID de la consola. |
| No se encuentran las credenciales | Ruta privada y accesible del JSON, o inicio de sesión ADC desde el mismo usuario del sistema que abre IntelliJ. |
| Firestore deniega el acceso | Identidad efectiva de Java, proyecto, IAM, API habilitada y permisos sobre el proyecto de cuota si usas ADC local. |
| Falta la base o no se ve el documento | Proyecto seleccionado en la consola, base `(default)` y colección `reservas`. |
| La aplicación no abre | Mensaje de arranque, conexión de red y disponibilidad del puerto 8080. |
| Una combinación pide un índice | Crea el índice en el proyecto de prácticas y espera a que esté disponible. Sigue [la guía de consultas](consultas.md#crear-los-indices-del-proyecto). |

La [guía de diagnóstico](../ayuda/diagnostico.md) te ayuda a seguir la causa del fallo sin publicar valores privados. Continúa con [persistencia y reglas de reserva](persistencia.md).
