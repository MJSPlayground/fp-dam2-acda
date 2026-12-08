# HTTP, REST y Postman

En este proyecto Postman pide operaciones a Spring Boot. Spring convierte la entrada a Java y el controlador llama al servicio. El servicio aplica las reglas de la liga y delega en el repositorio. MongoDB conserva los documentos; Compass permite verlos por separado.

```text
Postman → LigaController → servicio → repositorio → MongoDB
```

## Probar con Postman

Arranca MongoDB y Java con el proyecto inicial siguiendo las [instrucciones de arranque del guiado](proyecto.md#arranque-desde-intellij). Usa Postman Desktop o instala y selecciona [Desktop Agent](https://learning.postman.com/docs/getting-started/basics/about-postman-agent/) si trabajas desde Postman web. El agente de escritorio accede al servidor de tu ordenador.

1. Pulsa **Import** y elige `postman/liga.postman_collection.json` del proyecto extraído. Abre sus variables y verifica `baseUrl` = `http://localhost:8080`.
2. Abre **00 Primer contacto** y envía estas dos peticiones.

    - `GET /api/sedes` devuelve `200` y una lista con las sedes CENTRO y NORTE.
    - `GET /api/equipos?pagina=-1` devuelve `400` y un objeto JSON de error con `estado`, `mensaje`, `ruta` e `instante`.

3. Observa el estado (**Status**) y el cuerpo (**Body**) de ambas respuestas. Comprueba los resultados en **Test Results**.

Al terminar una fase, selecciona su carpeta y usa **Run folder** para ejecutar sus peticiones en orden. Los scripts guardan los IDs devueltos por las altas para utilizarlos en las peticiones siguientes. Revisa la primera aserción que falle antes de continuar.

Si el servidor no responde, comprueba proceso y puerto. Si se recibe HTML, revisa la ruta y el prefijo `/api`. Un `501` señala trabajo pendiente en el inicial. Ante un `500`, consulta el registro de Java y comprueba la conexión local de MongoDB.

## La petición y su respuesta

Una **petición** indica el método, la ruta y, cuando proceda, parámetros, cabeceras y cuerpo. En `GET /api/equipos?categoria=SENIOR&pagina=0`, `/api/equipos` es la ruta y lo que sigue a `?` son los parámetros de consulta. En `GET /api/equipos/{id}`, sustituyes `{id}` por la identidad de un equipo. `Accept: application/json` indica el formato que esperas; `Content-Type: application/json` describe el cuerpo que envías. Por ejemplo, al crear un equipo envías este objeto:

```json
{"nombre":"Atlético Aula","categoria":"SENIOR","sedeId":"CENTRO"}
```

La **respuesta** contiene un estado, cabeceras y a veces cuerpo. Una creación incluye `201 Created`, `Location` con la ruta del recurso y el equipo guardado con su ID. Puedes usarlo para pedir ese mismo documento. Un borrado con `204` termina sin cuerpo.

## Recursos, métodos e idempotencia

Un recurso representa algo que la API permite consultar o modificar, como un equipo o un jugador de su plantilla. La ruta identifica el recurso y el método expresa qué quieres hacer con él.

| Método | Ejemplo | Efecto |
| --- | --- | --- |
| GET | `/api/equipos?categoria=SENIOR` | Lee una página de equipos |
| POST | `/api/equipos` | Crea un equipo y asigna un ID |
| PUT | `/api/equipos/{id}` | Reemplaza nombre, categoría y sede de un equipo |
| PATCH | `/api/equipos/{id}/jugadores/{jugadorId}/estadisticas` | Suma las cifras de una participación |
| DELETE | `/api/equipos/{id}` | Retira el equipo |

Una operación es **idempotente** si repetirla deja el mismo estado final. Dos `PUT` con la misma representación dejan los mismos datos editables. Un segundo `DELETE` puede responder `404`, aunque el equipo sigue ausente. Repetir el `PATCH` que suma estadísticas incrementa los contadores otra vez. El `PATCH` de disponibilidad de competición establece un valor y puede repetirse sin cambiar el resultado.

## DTO: datos públicos y modelo persistido

Un DTO es un objeto destinado a transportar datos a través de una frontera. El cliente puede proponer nombre, categoría y sede, pero no debe decidir el ID generado ni asignar una versión o plantilla propia. Por eso `EquipoRequest` representa la entrada, mientras el equipo devuelto incluye datos controlados por el servidor.

Spring Data convierte BSON a un objeto Java. El controlador devuelve su representación JSON. La entrada tiene su propio DTO. En las respuestas de este ejercicio se reutiliza el equipo Java, incluida su versión; una API externa podría definir también un DTO de salida para elegir cada campo público.

Las validaciones de entrada comprueban que el JSON pueda interpretarse y que los campos tengan forma válida. El servicio vuelve a comprobar las reglas del caso de uso. Un cuerpo mal formado y un equipo con una sede que no existe son fallos diferentes, aunque ambos impidan crearlo.

## Cómo conecta Spring una ruta con Java

[`@RestController`](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann.html) identifica una clase cuyos métodos devuelven datos para la respuesta. `@RequestMapping` fija un prefijo común; `@GetMapping`, `@PostMapping` y las demás anotaciones seleccionan método y ruta.

Este fragmento ilustrativo devuelve un equipo ya obtenido por el servicio:

```java
@GetMapping("/equipos/{id}")
public ResponseEntity<Equipo> obtener(@PathVariable String id) {
    Equipo equipo = servicio.obtener(id);
    return ResponseEntity.ok(equipo);
}
```

El método pertenece al controlador con prefijo `/api`. `@PathVariable` recoge el segmento que sustituye a `{id}`. `ResponseEntity.ok` expresa estado `200` y cuerpo. Si el servicio lanza una excepción de recurso inexistente, el manejador común la convertirá en `404`; no se devuelve `200` con un objeto vacío. La solución también puede devolver directamente el equipo para que Spring construya esa respuesta `200`.

Para leer un filtro opcional utilizamos `@RequestParam`; para convertir el JSON de entrada, `@RequestBody`. Las [firmas de métodos MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods.html) admiten estas fuentes de datos sin que tengamos que analizar manualmente el mensaje HTTP.

```java
@GetMapping("/equipos")
public LigaService.Pagina listar(@RequestParam(required = false) String categoria) {
    return servicio.listar(categoria, null, 0, 10);
}
```

Este fragmento simplifica la firma real para mostrar un solo filtro. Si la URL no lo incluye, `categoria` será `null`. No es lo mismo que una cadena con contenido inválido. El servicio debe decidir qué filtros acepta y el controlador real recoge todos los previstos por el contrato.

No hay que modificar HTML ni JavaScript. El frontend ya conoce rutas y estructuras; implementar una ruta distinta por comodidad rompería ese acuerdo aunque el nuevo endpoint respondiese.

## Construir la respuesta de una escritura

Una creación no se expresa con `ok` por costumbre. Tras recibir del servicio un equipo `creado`, el controlador puede construir la ubicación y el cuerpo:

```java
URI destino = URI.create("/api/equipos/" + creado.id());
return ResponseEntity.created(destino).body(creado);
```

`created` fija `201` y la cabecera `Location`; `body` incorpora la representación con su ID. `URI` procede de `java.net`. El servicio devuelve el equipo tras confirmar la escritura.

Para el borrado, después de llamar al servicio, `ResponseEntity.noContent().build()` devuelve `204` sin JSON. Una actualización que devuelve directamente `Equipo` produce `200` y cuerpo. No copies el mismo tipo de respuesta a todas las operaciones.

## Estados de éxito y de error

| Estado | Interpretación en nuestra API |
| --- | --- |
| `200 OK` | Consulta o actualización completada con representación |
| `201 Created` | Se creó un equipo |
| `204 No Content` | Operación completada sin cuerpo de respuesta |
| `400 Bad Request` | JSON, tipos, campos o límites de entrada inválidos |
| `404 Not Found` | El ID solicitado no corresponde a un equipo |
| `409 Conflict` | La operación contradice el estado actual, como un nombre duplicado |
| `500 Internal Server Error` | Fallo inesperado del servidor o la persistencia |
| `501 Not Implemented` | Operación pendiente en el proyecto inicial |

El `501` identifica operaciones pendientes de la versión de aprendizaje; la solución completa no debe utilizarlo para ocultar errores. Una página sin coincidencias devuelve `200` con `elementos: []`.

`@RestControllerAdvice` concentra el tratamiento común de excepciones. El manejador traduce un error de dominio a su estado correspondiente; registra el detalle técnico de un fallo inesperado y devuelve un mensaje seguro. No se incluyen claves, rutas privadas ni stack traces en las respuestas públicas. El [tratamiento de excepciones de Spring MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-exceptionhandler.html) permite separar esta tarea de cada controlador.

La clase `ApiErrors` devuelve los campos `estado`, `mensaje`, `ruta` e `instante`. `estado` repite el código HTTP, `ruta` identifica el endpoint y `instante` sitúa el fallo. No compares solo una frase que pueda cambiar de redacción: observa también el estado HTTP y estos campos estructurados.

En el controlador, `@Valid @RequestBody EquipoRequest body` convierte y comprueba los datos del JSON antes de invocar el servicio. Las restricciones del DTO comprueban campos obligatorios y longitudes. El servicio verifica condiciones que dependen de la liga, como que la sede exista. Compáralo con la creación en [el guiado](proyecto.md#etapa-2-crear-y-editar-equipos).
