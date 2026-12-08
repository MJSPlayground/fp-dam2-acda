# Reservas de espacios · Proyecto inicial

Completa el modelo, el repositorio y el servicio paso a paso. La primera conexión y la interfaz ya están preparadas.

## Prepara tu proyecto Firebase

Para esta actividad, la cuenta del centro no sirve para darte de alta. Entra en [Firebase Console](https://console.firebase.google.com/) con un Gmail personal. Si lo necesitas, crea uno para esta clase.

1. Crea un proyecto Firebase propio y exclusivo de prácticas. Conserva el plan **Spark**, sin vincular una cuenta de facturación. Usa solo espacios y personas ficticios.
2. En **Bases de datos y almacenamiento → Firestore**, elige **Crear base de datos**, edición **Standard**, base predeterminada y una ubicación. Selecciona **modo de producción** y comprueba en **Reglas** que el acceso directo desde clientes queda denegado. En Standard, la cuota gratuita se asigna a una base por proyecto e incluye 50 000 lecturas, 20 000 escrituras y 20 000 eliminaciones de documentos al día y 1 GiB de almacenamiento. [Crear la base](https://firebase.google.com/docs/firestore/quickstart). [Cuotas](https://firebase.google.com/docs/firestore/quotas).
3. Copia el **ID del proyecto** desde la configuración de Firebase. La cuenta de consola administra el proyecto. El proceso Java se autentica con credenciales de Google y usa permisos IAM. Firebase Authentication sirve para identificar a usuarios de una aplicación y queda fuera de este recorrido. [Permisos de Firestore en IAM](https://cloud.google.com/firestore/docs/security/iam).

## Conecta IntelliJ

> Esta descarga no incluye el fichero privado de conexión a Firebase. El profesor guarda sus credenciales en privado para proteger su cuenta y su proyecto. Configura tus propias credenciales y tu propio proyecto siguiendo estos pasos.

Abre la carpeta extraída como proyecto Maven y selecciona JDK 25. Crea una configuración **Application** local para `es.mjsplayground.acda.firestore.reservas.ReservasApplication`. En **Run → Edit Configurations → Environment variables**, añade `GOOGLE_CLOUD_PROJECT` con tu ID. `conexion.example` muestra los nombres de las variables.

Antes de ejecutar Java, genera tu propio fichero de conexión en tu proyecto Firebase. Si el proyecto restringe la creación de claves, configura ADC local con tu cuenta.

- **Cuenta de servicio con clave externa**, si tu proyecto permite crear claves. Desde la sección **IAM y administración → Cuentas de servicio** de Google Cloud, crea una cuenta de servicio para esta práctica. Dale el rol **Cloud Datastore User** (`roles/datastore.user`) en el proyecto. Genera una clave JSON y guárdala en una carpeta privada **fuera** del árbol del proyecto. En la configuración Run, añade `GOOGLE_APPLICATION_CREDENTIALS` con la ruta absoluta de ese archivo.
- **ADC local sin descargar clave de cuenta de servicio**, cuando la creación de claves esté restringida. Instala Google Cloud CLI, retira `GOOGLE_APPLICATION_CREDENTIALS` de tu configuración Run y ejecuta `gcloud auth application-default login` con la cuenta autorizada en el proyecto. La identidad necesita `roles/datastore.user` para leer y escribir. Si se requiere un proyecto de cuota, usa el mismo proyecto con `gcloud auth application-default set-quota-project ID_PROYECTO`. Para esto la identidad necesita `serviceusage.services.use`, incluido en **Service Usage Consumer** (`roles/serviceusage.serviceUsageConsumer`). La CLI guarda ADC en tu perfil. [Configurar ADC local](https://cloud.google.com/docs/authentication/set-up-adc-local-dev-environment). [Proyecto de cuota](https://cloud.google.com/docs/quotas/set-quota-project).

Guarda las credenciales fuera de Git, del frontend, de `src/main/resources` y de los ZIP, JAR y PDF. Evita mostrarlas o mostrar su ruta en capturas, logs y configuraciones compartidas de IntelliJ. Conserva la configuración Run solo en tu equipo. El PDF, el código y `firestore.indexes.json` son distribuibles.

Ejecuta `ReservasApplication.main` y abre [la aplicación local](http://127.0.0.1:8080). La aplicación escucha solo en `127.0.0.1`. Al iniciar comprueba una lectura en Cloud Firestore. Si falta el proyecto o fallan las credenciales, corrige la configuración Run. Si la lectura es denegada, revisa el rol IAM de la identidad Java, el ID de proyecto y que exista la base predeterminada. Si vence la espera, comprueba la red y reinicia. Mantén las reglas de cliente cerradas: el SDK de servidor se autoriza por IAM.

## Comprueba lo persistido

Abre **Firestore Database → Datos** en tu proyecto. La colección `reservas` se crea con la primera escritura correcta. Compara fecha, horario, responsable, asistentes, equipo y detalles con lo que introdujiste en pantalla. El identificador de documento corresponde al ID de la reserva. Reinicia solo la aplicación de IntelliJ y pulsa **Actualizar** en el navegador para comprobar que la fila continúa en la lista. Usa la interfaz para limpiar únicamente los datos de prueba que hayas creado.

### Consultas e índices

**Filtrar** combina los criterios completos que hayas escrito. El recorrido con **Mínimo de asistentes** ordena primero por asistentes y después por ID; las consultas sin rango ordenan por ID. Cloud Firestore resuelve las igualdades y el rango. Para una combinación con rango, prepara su índice compuesto de colección `reservas` en **Firestore Database → Índices**, con los campos de igualdad seguidos de `asistentes` en ascendente. `firestore.indexes.json` identifica las combinaciones. Cloud Firestore añade el ID de documento al final del índice por defecto. Si una consulta indica un índice pendiente, abre **Índices**, créalo en tu proyecto con tu cuenta administradora y repite cuando esté habilitado. [Índices de Firestore](https://firebase.google.com/docs/firestore/query-data/indexing).

## Comprobaciones de código

En Windows ejecuta `.\mvnw.cmd clean test`. En macOS o Linux usa `./mvnw clean test`. Las pruebas ordinarias usan dobles aislados cuando necesitan representar una operación de persistencia. Para las comprobaciones opcionales contra Cloud Firestore añade `ACDA_FIRESTORE_TEST_PROJECT` y `GOOGLE_CLOUD_PROJECT` con el mismo ID de un proyecto autorizado de prácticas. Las comprobaciones remotas crean sus reservas en una subcolección aislada `qa_acda/<id>/reservas` y limpian solo esa subcolección. Configura ADC o la clave externa también en la ejecución de JUnit. Si ejecutas desde terminal, define esas variables en tu sesión de terminal.

## Recorre las fases

| Fase | Dónde trabajas | Qué compruebas en pantalla y en la consola |
| --- | --- | --- |
| Modelo y conexión | `Reserva.conId` y `FirestoreReservaRepository.datos/mapear` (2a) | Abre la pantalla; una base nueva muestra la lista vacía. Tras completar el alta, compara la lista de equipo y el mapa de detalles con el documento. |
| Alta y lectura | `FirestoreReservaRepository.crear/obtener` (2b) y `ReservaService.crear` (3a) | Pulsa **Nueva reserva**, guarda una fila de prueba y reinicia. Busca el documento desde **Datos** y recarga para ver la misma fila. |
| Edición y eliminación | `FirestoreReservaRepository.actualizar/eliminar` (2c) y `ReservaService.actualizar` (3b) | Edita responsable, revisa que equipo y detalles se conserven, y prueba un horario inválido. Elimina tu fila y confirma que su ID desaparece de la consola. |
| Consultas y reglas | `FirestoreReservaRepository.listar` (2d) y validación del servicio | Crea reservas con distinto espacio, fecha y asistentes. Combina los filtros y compara los resultados. Una capacidad superior a la de la sala debe dejar el documento intacto. |

La interfaz, su adaptador y el arranque están preparados. `FasesAprendizajeTest` permite comprobar `conversion`, `alta-lectura`, `repositorio`, `consultas` o `servicio` con la opción JUnit `-Daprendizaje.fase=FASE`. `conversion` y `servicio` funcionan sin conexión. `todas` ejecuta también las pruebas remotas y necesita el proyecto de pruebas.
