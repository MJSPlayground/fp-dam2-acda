# Consultas, índices y paginación

La [lectura por ID](persistencia.md#referencia-lectura-y-resultado) parte de una referencia exacta. Para listar varias reservas necesitamos expresar qué documentos queremos y en qué orden. En Java construimos una `Query` y el servicio de Firestore aplica las condiciones.

## Igualdad y combinación

Usa `whereEqualTo` para encontrar las reservas de una sala. Si se seleccionó una fecha, encadena una segunda condición. Cada llamada devuelve **otra consulta**: reasigna la variable para conservar el filtro anterior y añadir el nuevo.

```java
Query consulta = reservas.whereEqualTo("espacio", "SALA-A");
consulta = consulta.whereEqualTo("fecha", "2027-02-15");
consulta = consulta.orderBy(FieldPath.documentId());

ApiFuture<QuerySnapshot> lectura = consulta.get();
QuerySnapshot documentos = esperar(lectura);

List<Reserva> resultado = new ArrayList<>();
for (QueryDocumentSnapshot documento : documentos.getDocuments()) {
    resultado.add(mapear(documento));
}
```

`reservas` es la referencia a la colección. Encadenar filtros y ordenar prepara la consulta. `get()` inicia el trabajo en Firestore y devuelve un `ApiFuture`; Java usa `esperar` para obtener los documentos antes de construir el resultado. El bucle convierte únicamente lo que Firestore devolvió. Si no hay coincidencias, devuelve una lista vacía. [Consultas Firestore](https://firebase.google.com/docs/firestore/query-data/queries).

Un filtro opcional se añade cuando tiene valor. El servicio comprueba el catálogo de espacios, las fechas y el mínimo de asistentes. La práctica final añade igualdad de estado y de responsable. La búsqueda por responsable usa el texto exacto que quedó guardado, con sus mayúsculas.

## Rango y ordenación

El mínimo de asistentes es un rango abierto por arriba. Este ejemplo pide cinco asistentes o más:

```java
Query consulta = reservas.whereGreaterThanOrEqualTo("asistentes", 5);
consulta = consulta.orderBy("asistentes");
consulta = consulta.orderBy(FieldPath.documentId());
```

El proyecto ordena primero por el campo del rango y añade el ID de documento para resolver empates. Sin mínimo, el listado utiliza el orden de ID. Los datos deben conservar su tipo numérico. Si una reserva carece del campo `asistentes`, una consulta que ordena por él no la incluye. [Ordenar y limitar resultados](https://firebase.google.com/docs/firestore/query-data/order-limit-data).

Puedes combinar igualdades de sala y fecha con el rango de asistentes. En la práctica final también puedes incluir estado y responsable. Esas combinaciones forman un contrato concreto del proyecto: Firestore admite otros filtros y combinaciones con sus propios límites. [Rangos y filtros sobre varios campos](https://firebase.google.com/docs/firestore/query-data/multiple-range-fields).

## Crear los índices del proyecto

Un índice asocia valores de campos con documentos. Para responder una pregunta, Firestore recorre entradas de índice en un orden útil. Los índices simples se crean automáticamente y Firestore puede combinarlos para consultas de igualdad. Al combinar esas igualdades con el rango y ordenación por asistentes hacen falta índices compuestos. El archivo `firestore.indexes.json` de la descarga describe las combinaciones del proyecto. El archivo sirve de referencia: copiar el archivo al proyecto Maven no crea ningún índice.

1. Abre tu proyecto en Firebase Console y elige **Firestore → Índices → Índices compuestos**.
2. Usa la colección `reservas` y el alcance **Colección**. Para una combinación como «SALA-A y mínimo de cinco asistentes», crea un índice con `espacio` y `asistentes` ascendentes. Para añadir la fecha, utiliza la definición que incluye `espacio`, `fecha` y `asistentes` ascendentes. El ID ascendente actúa como orden de desempate y Firestore lo añade al final si no se indica otro orden explícito.
3. Repite con las combinaciones que vayas a utilizar según el archivo de la variante. Si un filtro pide un índice que aún falta, el error de Firestore suele incluir un enlace de creación. Verifica proyecto, campos y orden antes de confirmar.
4. Espera a que el índice figure habilitado y ejecuta de nuevo la consulta con datos que conozcas.

La cuenta con la que administras el proyecto debe poder crear índices. La identidad Java solo necesita consultar. [Gestión de índices de Firestore](https://firebase.google.com/docs/firestore/query-data/indexing) y [orden predeterminado del ID en el índice](https://firebase.google.com/docs/firestore/query-data/index-overview).

## Limitar resultados

`limit` restringe la cantidad de documentos que devuelve Firestore. Para ver los cinco primeros en orden de ID:

```java
Query consulta = reservas.orderBy(FieldPath.documentId());
consulta = consulta.limit(5);
```

## Cursores y orden estable

Un cursor recuerda una posición en ese orden. `startAfter` empieza después, mientras que `startAt` incluye la posición. Si el último ID de la página anterior era `reserva-aula`, la continuación se prepara así:

```java
Query consulta = reservas.orderBy(FieldPath.documentId());
consulta = consulta.startAfter("reserva-aula");
consulta = consulta.limit(5);
```

El cursor contiene el valor que marca la posición. Puedes seguir después de ese ID aunque se haya borrado el documento. Si ordenaras por asistentes e ID, necesitarías ambos valores para marcar la posición sin ambigüedad. Aplica la continuación con el mismo orden y filtros usados al producir la página. [Cursores de consulta](https://firebase.google.com/docs/firestore/query-data/query-cursors).

La vista paginada de la práctica final utiliza únicamente el orden de ID y es independiente del listado filtrado. La consulta puede pedir un documento más de los que caben en la página para saber si queda continuación. Si lo hay, el cursor es el ID del último documento **mostrado**, porque el extra pertenece a la página siguiente. Si la colección cambia entre consultas, estás recorriendo datos vivos.

## Consultar la agenda antes de guardar

La comprobación de disponibilidad consulta en Firestore las reservas activas de la sala y fecha elegidas. Después, el servicio compara los intervalos en Java. Al guardar, la coordinación preparada recupera en Firestore la agenda de la fecha de destino. El servicio descarta las canceladas, comprueba los horarios de la sala y compara el nombre normalizado para contar el cupo entre todas las salas. El coste depende de las reservas que se leen para esa fecha. Estas comparaciones pertenecen al guardado y se ejecutan fuera del listado paginado.

**Consultar disponibilidad** informa del estado actual. La decisión al guardar debe coordinar lectura y escritura para que dos intentos incompatibles no se confirmen. La práctica final incluye esa coordinación. Aplica las reglas en el servicio y realiza los cambios desde la aplicación final; las escrituras manuales en la consola no pasan por sus comprobaciones. [Escrituras agrupadas y transacciones](ampliacion.md#escrituras-agrupadas-y-transacciones).

## Comprobar el listado

En la [etapa de consultas del guiado](proyecto.md#etapa-3-consultas), crea reservas con salas, fechas y asistentes distintos. Filtra por separado, luego combina filtros y verifica que solo aparezcan los documentos esperados. Comprueba el mínimo permitido, entre 1 y 30, y una consulta válida sin coincidencias. Si la tabla queda vacía cuando esperabas filas, contrasta campos, tipos e ID del proyecto en la consola.
