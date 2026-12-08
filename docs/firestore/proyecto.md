# Proyecto guiado: reservas de espacios

El centro necesita una agenda para sus salas. Construirás el modelo y su acceso a Firestore para que la aplicación pueda crear, consultar, filtrar, editar y borrar reservas. Trabajarás en una misma aplicación. Si ya conoces las [capas de Spring](../spring/componentes.md), reconocerás cómo el servicio utiliza el repositorio y centraliza las reglas del caso de uso.

## Arranque desde IntelliJ

[Descargar proyecto inicial](/fp-dam2-acda/descargas/codigo/reservas-guiado-inicial.zip){ .md-button .md-button--primary download="reservas-guiado-inicial.zip" }

Extrae el ZIP, abre la carpeta con `pom.xml` como proyecto Maven y sigue [Configuración y acceso seguro](configuracion.md). Utiliza tu Gmail personal para crear el proyecto exclusivo de prácticas. Configura tus credenciales en Run y ejecuta `ReservasApplication.main`. Abre `http://127.0.0.1:8080`.

La interfaz, el arranque y el adaptador al servicio están preparados. Abre **Nueva reserva** y comprueba que están SALA-A y SALA-B. Cancela el formulario y observa que no aparece una reserva nueva. Las funciones por completar muestran un aviso de etapa; avanza en el orden de esta página.

## Etapa 1. Modelo y conversión

Lee [el modelo documental](documentos.md). Abre `model/entity/Reserva.java` y `model/repository/FirestoreReservaRepository.java`, bajo `es/mjsplayground/acda/firestore/reservas`.

Completa la copia con un nuevo ID en `Reserva.conId`. El SDK genera el identificador y los demás valores deben conservarse. Después aborda los TODO de `datos` y `mapear`. El primero convierte la reserva en campos; el segundo reconstruye una reserva a partir de un documento. Empieza por los textos y los números, añade la lista `equipo` y el mapa `detalles`, y conserva también `estado` y `motivoCancelacion`. El ID sale de `getId()` al leer el documento.

Al leer las horas, comprueba el tipo original. Este fragmento comprueba `inicio` dentro del mapeo:

```java
Object valor = documento.get("inicio");
if (!(valor instanceof Long numero)) {
    throw new IllegalArgumentException("inicio debe ser entero");
}
int inicio = Math.toIntExact(numero);
```

`instanceof` permite detectar un decimal y `Math.toIntExact` rechaza números fuera del rango de `int`. Aplica la idea a `fin` y `asistentes`. Comprueba los elementos de listas y mapas, y conserva la causa si el documento no respeta el contrato.

??? tip "Si desaparece una clave del mapa"

    Revisa la conversión en ambos sentidos. Cuando la reserva contiene `actividad` y `contacto`, deben quedar las dos entradas en `detalles` al recuperar el documento. Una reserva con una lista vacía se conserva como lista vacía.

<input type="checkbox" aria-label="Marcar conversión comprobada"> **Comprueba la conversión.** Ejecuta la fase `conversion` que se explica al final. Abre **Nueva reserva** y prueba el formato de los campos con `["Proyector"]` y `{"actividad":"Taller"}`. Pulsa **Cancelar**. Esta etapa prepara la representación; la primera escritura y su comprobación tras reiniciar llegan en la etapa siguiente.

## Etapa 2. Guardar, recuperar, editar y eliminar

### Alta y lectura por ID

Completa `FirestoreReservaRepository.crear` y `obtener`. Para crear, pide una referencia nueva, escribe los datos, espera el resultado y devuelve una reserva con el ID generado. Para leer, utiliza la referencia que corresponde al ID recibido.

```java
DocumentReference referencia = reservas.document(id);
ApiFuture<DocumentSnapshot> lectura = referencia.get();
DocumentSnapshot documento = esperar(lectura);
// Comprueba exists() y devuelve un Optional con el resultado del mapeo.
```

`esperar` está preparado. Una lectura que termina y no encuentra el documento produce un `Optional.empty()`; si falla Firestore, se conserva la causa del fallo. Revisa [referencias, lecturas y resultados](persistencia.md#referencia-lectura-y-resultado).

En `ReservaService.crear`, valida la solicitud con la ayuda preparada y pide al repositorio que guarde la reserva. El servicio elige el estado `ACTIVA` y el motivo vacío. El repositorio decide cómo escribir esos campos.

<input type="checkbox" aria-label="Marcar alta comprobada"> **Guarda en pantalla.** Con **Nueva reserva**, crea una cita para SALA-A el 15 de febrero de 2027, de 10 a 12, con ocho asistentes y responsable `Recepción de prueba`. Incluye `["Proyector"]` y `{"actividad":"Taller","contacto":"Recepción"}`. Pulsa **Guardar**. La tabla debe mostrar sala, fecha, horario, responsable, asistentes y estado activo. Busca ese documento en **Firestore → Datos → reservas**. Detén Java, vuelve a ejecutar `ReservasApplication.main` y pulsa **Actualizar** en el navegador; confirma la misma fila. Conserva el documento para el paso siguiente.

### Edición y borrado

Completa `FirestoreReservaRepository.actualizar` y `eliminar`. La edición escribe los campos editables sobre la misma referencia; el borrado utiliza `delete()`. Espera el resultado de cada operación antes de devolver el control.

Completa `ReservaService.actualizar`. Recupera la reserva existente con `obtener`, construye la propuesta validada y conserva el estado y el motivo anteriores. El servicio ya emplea el repositorio para borrar; comprueba cómo distingue un ID ausente.

<input type="checkbox" aria-label="Marcar edición y borrado comprobados"> **Edita y recupera.** En la fila anterior pulsa **Editar**. Comprueba que se recuperan también la lista y las dos entradas del mapa. Cambia el responsable a `Coordinación de prueba`, guarda y verifica en la consola que cambia el mismo documento. Reinicia Java y comprueba la edición. Pulsa **Eliminar**, confirma y verifica que el documento ha desaparecido en la consola y sigue ausente tras reiniciar.

??? tip "Si la tabla y la consola muestran resultados distintos"

    Comprueba el ID de `GOOGLE_CLOUD_PROJECT`, la base `(default)`, los filtros activos y si estás observando el mismo documento. Si el guardado falla, revisa el mensaje en pantalla y la causa en IntelliJ antes de volver a pulsar.

## Etapa 3. Consultas

Completa `FirestoreReservaRepository.listar` con [igualdad, rango y ordenación](consultas.md). Parte de la colección. Encadena primero la sala, luego la fecha y por último el mínimo de asistentes. Construir la consulta y ejecutarla son pasos separados.

```java
Query consulta = reservas;
if (espacio != null && !espacio.isBlank()) {
    consulta = consulta.whereEqualTo("espacio", espacio);
}
// Añade los otros filtros y el orden antes de lanzar consulta.get().
```

El mínimo se compara con el campo numérico `asistentes`. Cuando hay rango, ordena por asistentes y después por ID de documento; el ID hace estable el orden en caso de empate. Reutiliza `mapear` para cada documento devuelto. Si al combinar filtros Firestore pide un índice, [créalo en tu base de prácticas](consultas.md#crear-los-indices-del-proyecto).

<input type="checkbox" aria-label="Marcar consultas comprobadas"> **Comprueba los filtros.** Crea tres reservas. Elige SALA-A y SALA-B para la misma fecha con 8 y 15 asistentes, respectivamente, y otra de SALA-A para el día siguiente con 4. Prueba **Espacio**, **Fecha** y **Mínimo de asistentes** por separado. Combina SALA-A, la primera fecha y un mínimo de 5: queda la de ocho asistentes. Con mínimo de 9, la vista queda vacía. Reinicia Java, aplica otra vez los filtros y comprueba el mismo resultado. En la consola siguen las tres reservas; solo cambia lo que se muestra.

## Etapa 4. Reglas y revisión del guardado

Recorre con el depurador la ayuda de validación de `ReservaService`. El servicio verifica:

- Sala conocida. SALA-A admite hasta 12 personas y SALA-B hasta 30.
- Fecha válida en formato `AAAA-MM-DD` e inicio y fin en horas enteras entre 08:00 y 20:00, con inicio anterior a fin.
- Responsable de 1 a 60 caracteres, sin contar espacios exteriores.
- Asistentes positivos dentro de la capacidad.
- Equipo con hasta diez textos de 1 a 40 caracteres y detalles con hasta diez entradas. Las claves de detalles tienen de 1 a 30 caracteres y los valores de 1 a 100. Las listas y mapas pueden estar vacíos.

El alta y la edición llaman a la validación antes de escribir. Puedes colocar un punto de interrupción en `validar` e intentar guardar desde la interfaz. Comprueba, por ejemplo, cómo `responsable.strip()` quita espacios exteriores. El navegador ayuda con algunos campos; el servicio sigue siendo la capa que aplica estas reglas.

<input type="checkbox" aria-label="Marcar validaciones comprobadas"> **Comprueba un rechazo.** Intenta guardar 13 asistentes en SALA-A y luego un intervalo de 12 a 10. Debe quedar abierto el formulario con un aviso. Intenta editar una de las reservas para dejar un horario invertido; al volver a abrirla, debe conservar el horario anterior. Comprueba en la consola que no se añadieron reservas inválidas ni se cambió la que ya existía. Reinicia Java y verifica la misma situación.

El guiado cubre estas comprobaciones básicas. La cancelación, la ocupación y el cupo compartido se incorporan en la [práctica final](practica-final.md).

## Comprobaciones optativas por fase

Abre `FasesAprendizajeTest` en `src/test/java` y crea su configuración JUnit en IntelliJ. En **VM options**, escribe `-Daprendizaje.fase=conversion` y cambia el valor al avanzar. `conversion` y `servicio` se ejecutan sin conexión: las ayudas de prueba aíslan las capas. Para `alta-lectura`, `repositorio` y `consultas`, usa las credenciales de tu proyecto de prácticas en la configuración de JUnit. Establece `ACDA_FIRESTORE_TEST_PROJECT` con el mismo ID que `GOOGLE_CLOUD_PROJECT` para autorizar expresamente la comprobación real. Usa los índices de las consultas que estés comprobando.

| Fase | Qué comprueba |
| --- | --- |
| `conversion` | ID, campos, mapas, listas y tipos de documento incompatibles. |
| `alta-lectura` | Alta, recuperación y ausencia de un ID. |
| `repositorio` | Alta, lectura, edición y borrado. |
| `consultas` | Igualdad, rangos y ausencia de coincidencias. |
| `servicio` | Se rechazan entradas inválidas y ediciones de reservas ausentes antes de escribir. |

Las comprobaciones de Firestore usan datos aislados. Puedes ejecutar una fase a la vez mientras otros métodos siguen pendientes. Usa `todas` después de completar el recorrido.

## Solución completa

[Descargar solución del guiado](/fp-dam2-acda/descargas/codigo/reservas-guiado-solucion.zip){ .md-button download="reservas-guiado-solucion.zip" }

[Ver código, README y pruebas](https://github.com/MJSPlayground/fp-dam2-acda/tree/main/proyectos/firestore/guiado-solucion)

Cuando hayas comprobado el CRUD y los filtros, compara cómo se reparte el trabajo entre modelo, servicio y repositorio. Antes de continuar con [la ampliación del sistema de reservas](practica-final.md), elimina las reservas ficticias que ya no necesites.
