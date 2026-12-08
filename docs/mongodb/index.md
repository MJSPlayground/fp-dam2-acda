# Bases de datos NoSQL con MongoDB

MongoDB permite persistir documentos BSON y consultarlos desde Java. Reutilizaremos Spring y aprenderemos REST para concentrarnos en el modelo de equipos, jugadores embebidos, repositorios y actualizaciones seguras.

## Antes de empezar

Reutiliza la [arquitectura Spring](../spring/index.md). Descarga el [proyecto inicial de equipos](proyecto.md), arráncalo y empieza por [HTTP y Postman](rest.md). Ejecuta una lectura y una petición inválida antes de estudiar el modelo BSON. Más adelante, Compass te permitirá comprobar qué se guarda.

## Recorrido

1. [HTTP y Postman](rest.md): mensajes, recursos, controladores y primera prueba.
2. [Documentos y modelado](documentos.md): BSON, identidad, embebidos y referencias.
3. [Docker y Compass](configuracion.md): servidor local, conexión y observación de documentos.
4. [Spring Data MongoDB](persistencia.md): entidades, repositorios, CRUD y servicios.
5. [Consultas y paginación](consultas.md): métodos derivados, `@Query`, orden e índices.
6. [Atomicidad y errores](atomicidad.md): versiones, incrementos y límites de consistencia.

El [proyecto guiado de equipos y jugadores](proyecto.md) evoluciona sobre una aplicación con frontend preparado. Probarás con Postman la creación de equipos, los filtros, el mantenimiento de jugadores y la actualización de estadísticas. La actualización atómica avanzada se entrega como ayuda preparada; el trabajo se centra en Spring Data, servicios y reglas, sin modificar las vistas.

Al finalizar, una sola [práctica de gestión de competición](practica-final.md) incorpora consultas, disponibilidad, jornadas y clasificación con niveles Base, Aplicación y Reto avanzado. Encontrarás también [cinco fichas de repaso en preparación](repaso.md) y [Ampliación](ampliacion.md) sobre pipelines e interpretación de planes.

Consulta [HTTP y REST](rest.md), [preparación Maven](../ayuda/proyectos-maven.md), [contenedores](../ayuda/contenedores.md) y [diagnóstico](../ayuda/diagnostico.md) como referencias.

Vuelve a la [portada de Acceso a Datos](../index.md).
