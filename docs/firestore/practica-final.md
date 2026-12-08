# Ampliación del sistema de reservas

El centro ya puede registrar, consultar, modificar y borrar reservas. Ahora necesita conservar las cancelaciones, saber si queda sitio en la agenda y repartir el uso entre distintas personas. Amplía la misma aplicación sin perder el comportamiento comprobado en el guiado.

## Preparación

[Descargar proyecto inicial](/fp-dam2-acda/descargas/codigo/reservas-final-inicial.zip){ .md-button .md-button--primary download="reservas-final-inicial.zip" }

El inicial incluye la solución del guiado y los nuevos controles de la agenda. Extrae el ZIP, abre la carpeta con `pom.xml` y sigue el [arranque desde IntelliJ](configuracion.md#arrancar-desde-intellij). Detén la variante guiada antes de iniciar la final. Trabaja con datos ficticios. Elige fechas o responsables de prueba que puedas reconocer y elimina únicamente los documentos que hayas creado para comprobar cada escenario. Realiza las operaciones de agenda desde la variante final para que se apliquen sus reglas.

## Base. Conservar cancelaciones y encontrarlas

Recepción necesita cancelar una reserva conservando su identificador, sus datos y el motivo. El formulario admite hasta 120 caracteres. La aplicación retira los espacios exteriores y exige que quede un motivo. La reserva queda `CANCELADA`. Si se intenta cancelar otra vez, se conserva el primer motivo. Si la reserva no existe o el motivo es inválido, la aplicación explica el problema.

Una reserva cancelada puede encontrarse en el listado y eliminarse. Una edición normal de una cancelada debe rechazarse y conservar sus datos. El listado permite combinar los filtros originales con estado y responsable. Los estados permitidos son `ACTIVA` y `CANCELADA`. La búsqueda por responsable es exacta y distingue mayúsculas: `Recepción` y `recepción` son valores diferentes. Un filtro válido sin coincidencias muestra una lista vacía.

**Comprobación en pantalla y en Firestore**

1. Crea una reserva de SALA-A para la fecha elegida con responsable `Recepción`. En su fila, pulsa **Cancelar**. Confirma con `Cambio de actividad`.
2. Filtra por **CANCELADA** y responsable `Recepción`. Debe aparecer la fila cancelada. Escribe `recepción`: esa fila desaparece del listado.
3. En la fila cancelada, vuelve a pulsar **Cancelar** e introduce un segundo motivo. Comprueba en la consola que `motivoCancelacion` conserva `Cambio de actividad`. Intenta editar la reserva y verifica que tras el rechazo mantiene su estado, horario e ID.
4. Reinicia Java, vuelve a aplicar el filtro inicial y confirma la fila. El motivo original debe seguir en el mismo documento.

## Aplicación. Consultar disponibilidad y evitar conflictos

Una sala no puede tener dos reservas activas que ocupen parte del mismo horario en la misma fecha. Las canceladas liberan sus horas. Las salas y los días tienen agendas independientes. Dos actividades consecutivas pueden compartir el extremo del intervalo: 10:00–12:00 y 12:00–13:00 son compatibles.

La opción **Consultar disponibilidad** informa si la sala está libre para la fecha y franja indicadas. Los datos inválidos deben producir un aviso. Al guardar una reserva nueva o editar una existente se vuelve a comprobar la compatibilidad. Una reserva no choca consigo misma cuando se edita; si se mueve encima de otra, la aplicación debe rechazar ese cambio y conservar sus datos anteriores. Ante dos guardados simultáneos para el mismo hueco, como máximo uno puede quedar confirmado.

**Comprobación en pantalla y en Firestore**

1. Crea una reserva de SALA-A de 10 a 12 y consulta la disponibilidad de esa franja. Debe aparecer «El espacio está ocupado en ese horario».
2. Intenta otra de 11 a 13. El formulario debe mostrar el conflicto y la consola debe conservar un solo documento para esas dos propuestas. A continuación crea una de 12 a 13 y comprueba que sí aparece. Prueba también la misma franja en SALA-B y en otro día.
3. Edita la reserva de 12 a 13 para moverla a las 11. Debe rechazarse. Abre otra vez el editor y verifica el horario anterior.
4. Cancela la primera reserva y vuelve a consultar su franja de 10 a 12. Debe aparecer «Espacio disponible». Reinicia Java, consulta otra vez y comprueba en la consola que la reserva cancelada sigue guardada y la adyacente conserva su horario.

Consultar disponibilidad no aparta la sala. Conserva la coordinación de guardado preparada en el inicial: el servicio decide las reglas de agenda y la escritura debe confirmarse junto con esa comprobación. Dos ejecuciones sucesivas desde el navegador no bastan para verificar la concurrencia.

## Reto avanzado. Repartir el cupo y recorrer páginas

Una persona puede tener como máximo **dos reservas activas por día**, sumando todas las salas. Las canceladas no ocupan plaza. Para el cupo, ignora los espacios exteriores y las diferencias de mayúsculas: `Coordinación` y `coordinación` cuentan como la misma persona. El filtro por responsable de Base conserva su significado exacto.

Editar una reserva activa no la cuenta dos veces. Si al editar cambia el responsable o la fecha, debe respetarse el cupo de destino. Una tercera reserva incompatible debe rechazarse sin modificar los datos. Cancelar una reserva libera una plaza.

La recepción también necesita recorrer **todas** las reservas por páginas de 1 a 20 filas, en orden ascendente de ID. La vista paginada es independiente de los filtros del listado. **Siguiente página** debe continuar sin repetir la última fila y deshabilitarse cuando no queden más resultados. Si el documento que marcaba la posición se elimina entre páginas, la continuación debe servir igualmente. La aplicación debe rechazar tamaños fuera del intervalo y cursores con formato inválido.

**Comprobación en pantalla y en Firestore**

1. En un mismo día crea dos reservas compatibles para `Coordinación` en salas distintas. Intenta una tercera para ` coordinación `. Debe rechazarse aunque la sala esté libre. Prueba también cambiar el responsable de una reserva existente al de la persona que ya tiene dos, y comprueba que el rechazo conserva el responsable anterior.
2. Cancela una de las reservas de `Coordinación` y vuelve a intentar la tercera. Ahora debe guardarse. En la consola identifica las dos activas y la cancelada. Reinicia Java y usa los filtros para volver a ver el mismo conjunto.
3. Con al menos tres filas, escribe **2** en **Reservas por página** y pulsa **Primera página**. Comprueba que aparecen dos filas. Pulsa **Siguiente página**, verifica que no se repiten y recorre las demás hasta que el botón quede deshabilitado. Contrasta los IDs en la consola. Con 0 o 21 debe aparecer un aviso. Con los datos sin cambios, tras reiniciar Java **Primera página** vuelve a mostrar las mismas dos filas.

## Revisar el resultado

El backend conserva la validación del guiado, las listas y mapas, y el CRUD anterior. Revisa los TODO de servicio y repositorio de cada nivel. La interfaz y el adaptador están preparados. Mantén en el servicio las reglas de cancelación, disponibilidad y cupo. Los filtros y la paginación deben usar [las consultas de Firestore](consultas.md); comprueba los índices si combinas condiciones con un mínimo de asistentes.

`NivelesAprendizajeTest` ofrece comprobaciones optativas en IntelliJ. Usa la configuración JUnit con credenciales del proyecto de prácticas y `ACDA_FIRESTORE_TEST_PROJECT` igual a `GOOGLE_CLOUD_PROJECT` para autorizar el acceso de la prueba real. Selecciona en **VM options** `-Daprendizaje.nivel=base`, `aplicacion` o `reto`, y `todos` cuando hayas terminado. Las pruebas utilizan documentos aislados. Incluyen comprobaciones que no se pueden hacer de forma fiable pulsando botones, como dos intentos concurrentes y la continuación tras retirar el documento que marcaba el cursor.

## Solución completa

[Descargar solución de los tres niveles](/fp-dam2-acda/descargas/codigo/reservas-final-solucion.zip){ .md-button download="reservas-final-solucion.zip" }

[Ver código, README y pruebas](https://github.com/MJSPlayground/fp-dam2-acda/tree/main/proyectos/firestore/final-solucion)

Compara cómo la solución valida la agenda antes de guardar y recupera una página de tamaño acotado. Repite al menos un rechazo y comprueba el estado persistido antes de eliminar los datos de prueba.
