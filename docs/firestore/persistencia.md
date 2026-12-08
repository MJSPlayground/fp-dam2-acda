# Persistencia y reglas de reserva

El [modelo documental](documentos.md) explica qué guardamos. Ahora vamos a transformar esos datos entre Java y Firestore, manteniendo la separación por capas aprendida en [JDBC](../jdbc/repositorios.md).

Los ejemplos son fragmentos didácticos: suponen una variable `Firestore db` inicializada por la configuración. En el proyecto, `FirestoreReservaRepository` recibe el cliente por constructor y ya contiene `esperar`, que trata esperas, interrupciones y fallos técnicos. Primero aprenderemos la conversión sin red; después utilizaremos esa ayuda en el CRUD. La configuración y el frontend están preparados en el proyecto; no hay que escribir conexiones nuevas en cada botón.

## Referencia, lectura y resultado

`db.collection("reservas")` representa la colección. `.document(id)` representa una ruta concreta: obtener esa referencia no consulta la red ni demuestra que exista un documento. La lectura real comienza con `get()`.

El SDK devuelve una operación asíncrona. En una aplicación MVC sencilla, esperar con `.get()` permite obtener su resultado antes de mostrarlo en pantalla. El cliente Java de Firestore es una dependencia de servidor, no una clase JDBC:

```java
DocumentReference referencia = db.collection("reservas").document(id);
ApiFuture<DocumentSnapshot> lectura = referencia.get();
DocumentSnapshot documento = esperar(lectura);
if (!documento.exists()) {
    return Optional.empty();
}
return Optional.of(mapear(documento));
```

Este fragmento corresponde al cuerpo de `FirestoreReservaRepository.obtener`, que devuelve `Optional<Reserva>`. `lectura` representa la operación iniciada y `documento` su resultado. `esperar` es la ayuda preparada; `mapear` se completa antes del CRUD. El servicio convertirá `Optional.empty()` en un aviso de reserva inexistente cuando el caso de uso lo requiera. La [lectura de documentos](https://firebase.google.com/docs/firestore/query-data/get-data) distingue la ausencia de un documento de una lectura fallida. Una respuesta vacía no significa que la red haya fallado; un fallo de acceso no debe transformarse en una reserva inventada.

[`DocumentSnapshot`](https://cloud.google.com/java/docs/reference/google-cloud-firestore/latest/com.google.cloud.firestore.DocumentSnapshot) contiene los datos leídos y su ID. `getLong` puede convertir un valor numérico: no demuestra que el campo original fuese un entero. Para este contrato utiliza `get`, comprueba que recibes un `Long` y después convierte a `int`. `Math.toIntExact` rechaza un entero demasiado grande; un cast puede truncarlo.

## Convertir campos a una entidad

La conversión debe tener un único lugar reconocible en el repositorio. Un documento con campo `inicio` de texto en vez de número no cumple el contrato de nuestra reserva. No arreglamos ese problema devolviendo cero como si fuese un horario válido.

```java
Object valor = documento.get("inicio");
if (!(valor instanceof Long inicioGuardado)) {
    throw new IllegalArgumentException("inicio debe ser un entero Firestore");
}
int inicio = Math.toIntExact(inicioGuardado);
```

Al escribir, un `int` Java puede entrar en el mapa como `Integer`; el SDK devuelve los valores enteros del documento como `Long`. Un campo decimal conserva otro tipo numérico.

`instanceof Long inicioGuardado` comprueba el tipo y deja ese valor disponible como `Long` dentro del camino válido. Un campo `9.5` no debe convertirse en hora9: aunque el SDK pueda ofrecer una conversión numérica, perdería información. En la solución, el ayudante `entero` aplica esta comprobación a inicio, fin y asistentes.

Después se construye la entidad con sus campos, incluida la identidad externa `documento.getId()`. Para listas y mapas hay que comprobar que los elementos tengan los tipos previstos antes de construir `List<String>` o `Map<String,String>`. Un cast genérico no demuestra que los datos almacenados sean correctos.

Otra opción del SDK es mapear documentos a objetos mediante `toObject`. Requiere un modelo compatible con las reglas de su serialización. No asumas que cualquier constructor, record o propiedad Java funcionará del mismo modo: en este proyecto el mapeo explícito hace visibles nombres, tipos y valores ausentes.

### Volver de Java a los campos

El camino contrario es `datos(Reserva) → Map<String,Object>`. Las claves son los nombres que leerá `mapear`; los valores tienen tipos diferentes, por eso el mapa no es `Map<String,String>`. Empieza guardando `espacio` y `fecha` como textos, `inicio`, `fin` y `asistentes` como números, y continúa con lista y mapa. Incluye estado y motivo controlados por el servidor; el ID sigue siendo externo.

Comprueba ambos sentidos con la fase `conversion` del [guiado](proyecto.md#etapa-1-modelo-y-conversion). No necesitas escribir una reserva para descubrir que una clave está mal escrita o que has perdido una entrada de `detalles`.

## Crear un documento

Para un alta, el servidor elige un ID y construye los campos permitidos. Un mapa asocia nombres de campo a valores Java compatibles. Este ejemplo se centra en la escritura y supone datos ya validados:

```java
DocumentReference nueva = db.collection("reservas").document();
Map<String, Object> campos = new HashMap<>();
campos.put("espacio", "SALA-A");
campos.put("fecha", "2027-02-15");
campos.put("inicio", 10);
campos.put("fin", 12);
campos.put("responsable", "Coordinación");
campos.put("asistentes", 8);
campos.put("equipo", List.of("proyector"));
campos.put("detalles", Map.of("actividad", "Taller"));
campos.put("estado", "ACTIVA");
campos.put("motivoCancelacion", "");
esperar(nueva.create(campos));
String idCreado = nueva.getId();
```

`create` expresa que el documento no debe existir antes. `set` puede crear o reemplazar según sus opciones; `update` modifica campos de uno existente. La [referencia Java de DocumentReference](https://cloud.google.com/java/docs/reference/google-cloud-firestore/latest/com.google.cloud.firestore.DocumentReference) especifica sus contratos. Elige la operación según la intención del caso de uso. Por ejemplo, `update` evita que una edición cree por accidente un documento que ya se había borrado.

El servicio decide el estado inicial. El repositorio traduce a campos del documento la reserva construida por el servicio.

## Actualizar y borrar

Al editar, el servicio recupera la reserva por su ID y valida los campos nuevos. Conserva su identidad, su estado y su motivo. El repositorio persiste el cambio sobre el mismo documento.

En el SDK, actualizar un campo individual puede escribirse así:

```java
DocumentReference referencia = db.collection("reservas").document(id);
esperar(referencia.update("responsable", "Recepción"));
```

Este fragmento cambia solo `responsable`. Un mapa con `set` sin opciones de combinación podría reemplazar otros campos. La diferencia importa si queremos conservar listas, detalles o el estado de la reserva.

Para borrar, pide `delete()` en la referencia y espera a que termine. El servicio comprueba la existencia cuando el caso de uso debe distinguir una reserva ausente: Firestore permite borrar un documento inexistente. La [guía oficial de borrado](https://firebase.google.com/docs/firestore/manage-data/delete-data) también advierte que hay que gestionar las subcolecciones de forma expresa.

## Reglas de negocio en el servicio

Una reserva debe referirse a un espacio conocido, tener una fecha válida y utilizar un intervalo de horas completas dentro del horario permitido. El número de asistentes debe ser positivo y no superar la capacidad del espacio.

`LocalDate.parse` interpreta una fecha ISO y rechaza días imposibles; comprobar solo que el texto tenga diez caracteres no detecta un 30 de febrero. `inicio` debe ser menor que `fin`: ambos extremos iguales no representan una actividad. El contrato del proyecto indica sus límites de horario y el catálogo de capacidades.

El responsable necesita contenido real, no solo espacios. Las colecciones de equipo y detalles deben respetar los tipos y límites definidos en el modelo, para evitar documentos arbitrariamente grandes. La interfaz puede advertir de un campo vacío mientras escribes. El servicio aplica las mismas reglas antes de guardar aunque la entrada llegue por otro camino.

El guiado cubre validación básica y CRUD. La detección de reservas incompatibles pertenece a la práctica final: no se presenta una simple alta válida como prueba de disponibilidad.

## Asincronía, excepciones y logging

Una llamada que devuelve un futuro todavía no ha terminado de guardar. Anunciar «Reserva guardada» antes de esperar al resultado podría ocultar un fallo de la escritura. El repositorio debe esperar o componer la operación de manera que el servidor conozca su resultado antes de responder.

El ayudante `esperar` utiliza una espera acotada. Si se agota, trata `TimeoutException`. Ante una interrupción, restaura la marca del hilo y conserva la causa. Si falla la operación, `ExecutionException` envuelve la causa que interesa diagnosticar:

```java
try {
    return operacion.get(10, TimeUnit.SECONDS);
} catch (TimeoutException error) {
    throw new PersistenciaException("La operación tardó demasiado", error);
} catch (InterruptedException error) {
    Thread.currentThread().interrupt();
    throw new PersistenciaException("Se interrumpió el acceso a reservas", error);
} catch (ExecutionException error) {
    throw new PersistenciaException("No se pudo completar el acceso a reservas", error.getCause());
}
```

El ejemplo supone una excepción propia que recibe mensaje y causa, como en [JDBC](../jdbc/repositorios.md). El registro técnico permite diagnosticar el fallo y la pantalla muestra un mensaje comprensible. Las credenciales y los detalles internos se mantienen fuera de la interfaz.

La espera ocupa un hilo. El plazo del ejemplo es ilustrativo y permite detectar que una operación tarda demasiado. Ante un fallo de escritura con resultado incierto, consulta los datos antes de repetir el guardado.

## Etapas del proyecto

El [guiado](proyecto.md) divide el trabajo en **2a** (`datos`/`mapear`), **2b** (`crear`/`obtener`), **2c** (`actualizar`/`eliminar`) y **2d** (`listar`). Después, **3a–3b** coordina validación y persistencia en `ReservaService`. La conversión se puede comprobar sin conectar a la base. Para verificar el CRUD, consulta los documentos en tu proyecto de prácticas.

Comprueba alta con mapa y lista, lectura de la misma reserva, edición y borrado. Distingue un ID inexistente de un fallo de conexión a Firestore. Intenta asistentes por encima de capacidad, fecha imposible e intervalo invertido: no deben quedar documentos inválidos. Continúa con [consultas, índices y paginación](consultas.md).
