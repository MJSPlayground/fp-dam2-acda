# Bases de datos documentales con Cloud Firestore

En este tema desarrollarás la persistencia de una agenda de reservas de espacios. Modelarás documentos, accederás a ellos desde Java, aplicarás reglas en un servicio y comprobarás el resultado en la aplicación y en la consola de Firestore.

!!! important "Cuenta para esta clase"

    La cuenta del centro no sirve para darte de alta en esta actividad. Entra en [Firebase Console](https://console.firebase.google.com/) con un Gmail personal. Si lo necesitas, crea uno para este tema. Trabaja en tu propio proyecto de prácticas, con datos ficticios y sin activar facturación.

## Antes de empezar

Recupera los [servicios y la inyección de Spring](../spring/componentes.md) y cómo [abrir y ejecutar un proyecto Maven](../ayuda/proyectos-maven.md). La interfaz de reservas y el arranque están preparados. Tu código se concentra en los documentos, las consultas y las reglas de negocio.

## Recorrido

1. [Modelo documental](documentos.md). Representa las reservas con campos, listas, mapas y un identificador.
2. [Configuración y acceso seguro](configuracion.md). Crea una base Firestore Standard y configura el acceso del programa Java.
3. [Persistencia y reglas de reserva](persistencia.md). Crea, lee, actualiza y elimina documentos. Comprueba los datos antes de guardar.
4. [Consultas, índices y paginación](consultas.md). Busca por ID, combina filtros y recorre resultados en orden.

El [proyecto guiado de reservas](proyecto.md) pone en práctica estas ideas por etapas. Al acabar, la [práctica final](practica-final.md) amplía la misma agenda con cancelaciones, disponibilidad y consultas por páginas. Encontrarás también [cinco fichas de repaso en preparación](repaso.md) y una [ampliación](ampliacion.md) sobre escrituras coordinadas, identidad y datos en tiempo real.
