# Gestión de competición · Proyecto inicial

## Arrancar en IntelliJ

1. Extrae el ZIP. Abre la carpeta que contiene `pom.xml` como proyecto Maven y selecciona JDK 25.
2. Enciende Docker Desktop. Ejecuta `config.MongoLocal.main` con esa misma carpeta en **Working directory**. La clase llama a Docker Compose, que inicia MongoDB Community 8.0.34 en `127.0.0.1:27018` y guarda los datos en un volumen. Reutiliza el MongoDB de la práctica si ya está disponible en ese puerto.
3. Ejecuta `es.mjsplayground.acda.mongodb.liga.LigaApplication.main`. Comprueba en la consola que Spring ha arrancado. Abre Postman para trabajar con la API local en `http://127.0.0.1:8080`. Esa dirección también abre la demostración web preparada.

Si falla el servidor de MongoDB, comprueba que Docker está activo, que el arranque de Compose ha terminado y que el puerto de conexión es el correcto. Si el puerto 8080 está ocupado, para la otra aplicación o define `PORT` en la configuración Run de IntelliJ y cambia `baseUrl` en Postman. `MONGODB_URI` permite indicar otro MongoDB local. Mantén `acda_liga` para el guiado y `acda_liga_final` para la competición, en bases separadas. Ambos servidores de esta práctica escuchan en loopback y usan datos ficticios.

## Empezar con Postman

1. Abre Postman Desktop o ejecuta Postman Desktop Agent y selecciónalo en la aplicación web. [Elegir el agente de Postman](https://learning.postman.com/docs/getting-started/basics/about-postman-agent/)
2. Usa **Import** y selecciona `postman/liga.postman_collection.json`. En las variables de la colección, `baseUrl` tiene el valor `http://127.0.0.1:8080`. Conserva la dirección sin `/api` ni barra final. La colección añade `/api` en cada ruta.
3. Abre **00 Primer contacto** y pulsa **Send** en **Consultar el catálogo de sedes**. Comprueba el 200 y un array con `CENTRO` y `NORTE`. Después envía **Probar una página negativa** y comprueba el 400 y el objeto de error.
4. Abre el **Runner** y selecciona una carpeta. Revisa las aserciones de estado y contenido. Las carpetas de escritura crean sus propios equipos con nombres nuevos, guardan los IDs devueltos en las variables de colección y eliminan únicamente esos equipos al final. [Ejecutar peticiones con Collection Runner](https://learning.postman.com/docs/tests-and-scripts/running-collections/intro-to-collection-runs/configure-collection-run/)

Al abrir el ZIP ya puedes ejecutar las carpetas 00–04. El guiado está resuelto. Las operaciones de 05–07 devuelven 501 mientras estén pendientes.

## Confirmar la persistencia en Compass

Conéctate a `mongodb://127.0.0.1:27018` y abre la base `acda_liga_final`. La colección `sedes` contiene los dos documentos del catálogo. La colección `equipos` aparece al guardar el primer equipo. Para observar los cambios, envía manualmente y en orden las peticiones de una carpeta y reserva la eliminación para el final. Busca el equipo por el nombre devuelto, refresca la vista y abre `jugadores` y `estadisticas` dentro del documento. Los cambios siguen guardados al reiniciar Spring. Si interrumpes el Runner antes de la limpieza, conserva los IDs devueltos y elimina solo los equipos que hayas creado.

## Guiado y contrato

| Carpeta | Qué comprobar | Qué observar |
| --- | --- | --- |
| 00 Primer contacto | Catálogo 200, página inválida 400 y listado 200 | `sedes` con `CENTRO` y `NORTE` |
| 01 Equipos | `POST /api/equipos` devuelve 201 y `Location`. `PUT` conserva el ID. Nombre repetido 409. Borrado 204 y lectura posterior 404 | `_id`, nombre, categoría, `sedeId` y plantilla |
| 02 Consultas | `GET /api/equipos?categoria=SENIOR&pagina=0&tamanio=2` devuelve como máximo dos resultados del filtro. Categoría desconocida 400 | Campos de categoría de los documentos devueltos |
| 03 Jugadores | Alta 201 con `Location`, lectura individual 200, dorsal repetido 409. Combina filtros de equipos por categoría y posición | Jugador dentro de `jugadores`, con UUID y estadísticas iniciales |
| 04 Estadísticas | `PATCH /api/equipos/{id}/jugadores/{jugadorId}/estadisticas` suma un partido y los incrementos de `goles` y `asistencias`. Un valor negativo o ausente produce 400 | Los contadores dentro del jugador cambian juntos |

El listado de equipos responde con `elementos`, `totalElementos`, `totalPaginas` y `pagina`. Admite `categoria` (JUNIOR o SENIOR), `posicion` (PORTERO, DEFENSA, MEDIO o DELANTERO), `pagina` (0 a 10 000) y `tamanio` (1 a 20). Ordena por nombre e ID. El nombre de equipo es único. En cada equipo hay como máximo 20 jugadores y dorsales únicos entre 1 y 99. `sedeId` guarda el identificador de un documento de `sedes`.

Para crear o editar un equipo envía `nombre`, `categoria` y `sedeId`. Para crear o editar un jugador envía `nombre`, `dorsal` y `posicion`. Los cambios de jugador devuelven el equipo completo. Las creaciones incluyen `Location`, que puedes consultar con GET. El error JSON tiene `estado`, `mensaje`, `ruta` e `instante`. Un 400 indica datos inválidos, un 404 indica ausencia, un 409 señala un conflicto y un 500 remite al log del servidor.

El controlador recibe la petición y la entrega al servicio. Las reglas de plantilla viven en `LigaService`. El repositorio persiste los documentos. `@Version` impide que una copia antigua sobrescriba cambios de otro guardado. La ayuda preparada `EstadisticasRepository.sumar` incrementa los contadores y la versión en un único documento.

## Competición

| Carpeta | Petición y respuesta esperada |
| --- | --- |
| 05 Base | `GET /api/equipos/{id}/jugadores?minGoles=0&disponibles=false` devuelve un array de jugadores en 200. `PATCH /api/equipos/{id}/jugadores/{jugadorId}/disponibilidad` recibe `{"disponible":false}` y devuelve el equipo en 200. |
| 06 Aplicación | `POST /api/equipos/{id}/jornadas` devuelve el equipo actualizado en 201 y `Location` permite leer esa jornada en 200. El mismo ID devuelve 409. Comprueba que jornada, versión y estadísticas siguen iguales tras el conflicto. |
| 07 Reto avanzado | `GET /api/clasificacion` devuelve un array de filas en 200. `GET /api/equipos/{id}/racha` devuelve `{"resultados":["V","E","D"]}` en 200. Un equipo sin jornadas tiene cero puntos y racha vacía. |

Cada jornada pertenece a un equipo. Su cuerpo contiene `id`, `fecha` ISO, `rival`, `golesFavor`, `golesContra` y `aportaciones`, una lista de objetos con `jugadorId`, `goles` y `asistencias`. Solo participan jugadores disponibles del equipo. Los goles aportados coinciden con el marcador y las asistencias no lo superan. El ID debe ser único dentro del equipo. Retirar a un jugador con historial devuelve 409. En Compass, compara `jornadas`, `jugadores.estadisticas` y `version` antes y después de repetir el ID.

La clasificación incluye todos los equipos. Suma tres puntos por victoria y uno por empate. Desempata por diferencia de goles, goles a favor, nombre e ID. Cada fila contiene `equipoId`, `nombre`, `jugados`, `puntos`, `golesFavor`, `golesContra` y `diferencia`. La racha muestra hasta cinco resultados en orden cronológico, con el ID como segundo criterio cuando coinciden las fechas.

Completa los filtros y la disponibilidad en `LigaService`. Continúa con el registro de jornada, la clasificación y la racha en `CompeticionService`. Los controladores y los contratos de ambos servicios están preparados.

## Pruebas opcionales

Ejecuta `.\mvnw.cmd clean test` en Windows para probar el proyecto desde el directorio extraído. Las comprobaciones que usan MongoDB quedan omitidas hasta que activas su perfil de prueba. Puedes lanzarlas en IntelliJ añadiendo la propiedad como opción de la JVM o desde el terminal PowerShell.

- `.\mvnw.cmd "-Daprendizaje.nivel=base" test`. Usa después `aplicacion`, `reto` o `todos`.

Las pruebas con MongoDB crean una base temporal propia. Conservan los datos de las bases de prácticas. Mantén MongoDB en ejecución durante estas pruebas.
