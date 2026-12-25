# Autenticación local · H2, parte 2.1

La API usa el mismo origen web que la tienda. El JWT se entrega en la cookie `jwt_token`, HttpOnly, con Path `/`, SameSite `Lax` y Secure cuando `app.cookie-secure=true`. En producción se exige HTTPS. La caducidad inicial es de 30 minutos y se configura mediante `JWT_EXPIRATION_MS`. Cada acceso crea un identificador de sesión aleatorio en `sesiones_usuario`. El servidor comprueba su vigencia, el usuario activo y los permisos actuales de la base de datos en cada solicitud.

| Método y ruta | Entrada | Resultado |
|---|---|---|
| GET `/api/auth/csrf` | Sin cuerpo | 200, cookie `XSRF-TOKEN` y nombres de cookie y cabecera |
| POST `/api/auth/registro` | JSON con `nombre`, `email` y `password`. `telefono` y `direccion` opcionales | 201, perfil CLIENTE y sesión iniciada |
| POST `/api/auth/login` | JSON con `username` y `password` | 200, perfil y cookie de sesión |
| GET `/api/auth/me` | Cookie de sesión vigente | 200 con perfil del titular |
| POST `/api/auth/logout` | Cookie de sesión, cuando exista | 204, revocación de la sesión actual y retirada de su cookie |

El perfil contiene `id`, `nombre`, `email`, `telefono`, `direccion`, `rol`, `roles`, `permisos` y `expiraEn`. El último campo es una fecha ISO 8601 en UTC. No incluye el JWT, la contraseña ni el identificador Google. Las respuestas de autenticación y los errores indican `Cache-Control: no-store`.

Para integrar el cliente Angular

1. Solicitar `GET /api/auth/csrf` antes del primer envío. El navegador conserva la cookie `XSRF-TOKEN`, que JavaScript puede leer.
2. Enviar su valor en `X-XSRF-TOKEN` en las escrituras al mismo origen. Es el convenio de CSRF que utiliza Angular.
3. En registro y acceso, conservar las cookies de respuesta. El servidor renueva CSRF al autenticarse y al salir. El cliente debe usar la cookie más reciente.
4. Consultar `/api/auth/me` al recuperar la sesión. Los permisos y la caducidad vienen del servidor. Los servicios y pantallas Angular integrados en 2.3 usan este contrato; consultar la [guía de interfaz](../../frontend-angular/README.md).
5. Tratar 401 como sesión ausente o no válida. Ante un 403 con `CSRF_INVALIDO`, renovar CSRF y pedir al usuario que repita la operación.

Se exige CSRF también en registro, acceso y salida. El JWT no se almacena en localStorage ni se acepta mediante `Authorization: Bearer`. La configuración actual corresponde a un único origen y no habilita CORS para sitios externos.

| Estado | Código de error | Significado |
|---|---|---|
| 400 | `DATOS_INVALIDOS` | JSON o datos de entrada no válidos |
| 401 | `CREDENCIALES_INVALIDAS` | El acceso local no fue aceptado |
| 401 | `NO_AUTENTICADO` | Falta una sesión válida |
| 403 | `CSRF_INVALIDO` | Falta CSRF o su valor no coincide |
| 403 | `ACCESO_DENEGADO` | El usuario autenticado carece del permiso |
| 409 | `CORREO_REGISTRADO` | El correo normalizado ya está registrado |

Los errores tienen los campos `codigo` y `mensaje`. La respuesta de credenciales es la misma para correo inexistente, contraseña incorrecta y cuenta inactiva.

El alta pública asigna CLIENTE y activo, incluso si el JSON intenta indicar otro rol o estado. Se normaliza el correo con espacios exteriores retirados y minúsculas. Se mantiene el mínimo de seis caracteres de V1 y se limita la contraseña a 72 bytes UTF-8, sin truncarla. Se conserva BCrypt. Nombre, correo, teléfono y dirección respetan los tamaños del esquema.

Las pantallas de V1 continúan disponibles. Sus formularios llevan CSRF automáticamente mediante Thymeleaf. El botón de salida envía POST. Abrir directamente `GET /auth/logout` muestra una confirmación y mantiene la sesión hasta enviar el formulario. El formulario dirigido a PayU no incorpora el token CSRF de la tienda.

Cerrar sesión elimina su registro del servidor, de modo que reutilizar la cookie retirada no permite entrar. Otras sesiones del mismo usuario permanecen vigentes. El acceso del navegador sustituye su sesión anterior. Las sesiones caducadas se depuran al iniciar sesión. Los JWT emitidos antes de esta actualización carecen del nuevo identificador persistente y requieren un nuevo acceso.

Antes de ejecutar esta versión sobre una instalación existente anterior a H2, aplicar `V007__sesiones_usuario.sql` y `V008__alta_administrador_inicial.sql` mediante el procedimiento Flyway de [configuración](configuracion.md#instalación-limpia-con-flyway), con credenciales de migración separadas. La migración añade una tabla y mantiene las seis migraciones anteriores. Hibernate sigue usando `validate`.

La demostración local se inicia con [IniciarDemo.java](../IniciarDemo.java), como explica [la guía](configuracion.md#probar-la-tienda-con-la-muestra-de-v2). Google, el alta controlada del primer administrador y los permisos del almacenero están documentados en [identidad y permisos](identidad-y-permisos.md).

Se utilizó la configuración SPA de [Spring Security para CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html#csrf-integration-javascript-spa). El uso de POST y la conservación de GET como confirmación siguen [la documentación de salida](https://docs.spring.io/spring-security/reference/servlet/authentication/logout.html).
