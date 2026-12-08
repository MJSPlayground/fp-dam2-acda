# Ampliación

La agenda permite explorar escrituras coordinadas, identidad de usuario y datos en tiempo real. Los ejemplos de esta página ilustran mecanismos de Firestore en tu proyecto de prácticas.

## Escrituras agrupadas y transacciones

En [JDBC](../jdbc/transacciones.md) una conexión compartía varias escrituras con `commit` y `rollback`. Firestore ofrece otros mecanismos; no se copian llamadas JDBC sobre su SDK.

Una **escritura agrupada** (`WriteBatch`) confirma varias escrituras juntas cuando no es necesario leer datos para decidir sus valores. Este fragmento utiliza documentos demostrativos de otra colección, en un entorno de pruebas:

```java
WriteBatch lote = db.batch();
lote.set(db.collection("avisos").document("aviso-a"),
    Map.of("texto", "Revisión de sala", "pendiente", true));
lote.set(db.collection("avisos").document("aviso-b"),
    Map.of("texto", "Preparar equipo", "pendiente", true));
lote.commit().get();
```

La confirmación se espera antes de comunicar éxito. Agrupar esas escrituras no valida una condición que otro proceso pueda cambiar mientras tanto.

Una **transacción** lee documentos y decide escrituras de forma coordinada. En un contador demostrativo, leemos el valor anterior y guardamos el siguiente:

```java
DocumentReference contador = db.collection("contadores").document("visitas");
Long siguiente = db.runTransaction(transaccion -> {
    DocumentSnapshot actual = transaccion.get(contador).get();
    Object guardado = actual.exists() ? actual.get("valor") : 0L;
    if (!(guardado instanceof Long valor)) {
        throw new IllegalStateException("El contador debe almacenar un entero");
    }
    long nuevo = Math.addExact(valor, 1L);
    transaccion.set(contador, Map.of("valor", nuevo));
    return nuevo;
}).get();
```

El ejemplo no sustituye el diseño de conflictos del proyecto. La función de transacción puede ejecutarse de nuevo ante contención: no se envían correos, no se cobra y no se modifica un estado externo dentro de ella. Las lecturas necesarias deben organizarse antes de las escrituras. La [guía de transacciones y lotes](https://firebase.google.com/docs/firestore/manage-data/transactions) detalla sus garantías y restricciones.

Para impedir reservas simultáneas entre múltiples servidores hay que definir qué documentos representan la ocupación y qué cambios se coordinan; no basta con envolver una consulta cualquiera en una función y dar por resuelto el problema. Esa evolución requiere pruebas de concurrencia y un modelo específico.

## Firebase Authentication

Firebase Authentication gestiona la identidad de las personas mediante proveedores de acceso. **Autenticar** contesta quién es el usuario; **autorizar** decide qué puede hacer. Una persona autenticada no tiene por ello permiso para cancelar todas las reservas.

Al integrar Firebase Authentication en una agenda se podría guardar el `uid` del usuario como propietario de la reserva. El backend debe obtenerlo de una identidad verificada y decidir qué operaciones le corresponden. El campo visible «Responsable» seguiría siendo un dato de presentación: escribir allí el nombre de otra persona no otorgaría su permiso.

Las [reglas de seguridad con autenticación](https://firebase.google.com/docs/firestore/security/rules-conditions#authentication) muestran cómo utilizar `request.auth.uid` si un cliente trabaja directamente con Firestore. Java usa la identidad IAM que introdujiste en [Configuración](configuracion.md); por eso una aplicación con acceso de servidor debe comprobar los permisos de sus usuarios en sus propios casos de uso.

## Firestore en tiempo real y listeners

Una consulta puntual devuelve los datos disponibles cuando se ejecuta. Un listener observa cambios mientras su registro siga activo. El cliente Java permite suscribir una consulta y recibir nuevas instantáneas:

```java
ListenerRegistration registro = db.collection("reservas")
    .whereEqualTo("espacio", "SALA-A")
    .addSnapshotListener((instantanea, error) -> {
        if (error != null) {
            log.error("No se pudo observar la agenda", error);
            return;
        }
        if (instantanea != null) {
            log.debug("Reservas observadas: {}", instantanea.size());
        }
    });
// Al terminar el componente que observa:
registro.remove();
```

Este fragmento supone un logger preparado. El callback puede ejecutarse en otro hilo: protege el acceso a datos compartidos.

La [guía de actualizaciones en tiempo real](https://firebase.google.com/docs/firestore/query-data/listen) explica las instantáneas y el cierre de listeners. Escuchar continuamente puede implicar más actividad y costes que consultar cuando se necesita; también exige gestionar reconexión, fallos y ciclo de vida.

La vista de reservas seguiría necesitando un modo de recibir los cambios observados. Mantén un registro del listener por cada observación necesaria y ciérralo cuando deje de tener un consumidor.
