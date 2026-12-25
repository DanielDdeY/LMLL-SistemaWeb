# Identidad, roles y administrador inicial · H2, parte 2.2

El sistema reconoce ADMIN, ALMACENERO y CLIENTE. El perfil de `GET /api/auth/me` añade `permisos` a los campos de [autenticación local](autenticacion-local.md). El servidor calcula esos permisos con el rol vigente de la base de datos. Se mantienen BCrypt, cookies HttpOnly, CSRF y sesiones revocables.

| Acción | ADMIN | ALMACENERO | CLIENTE |
|---|---|---|---|
| Panel e indicadores operativos | Sí | Sí | No |
| Crear y editar productos | Sí | Sí | No |
| Dar de baja o eliminar productos | Sí | No | No |
| Inventario y reposición | Sí | Sí | No |
| Gestión de pedidos, resúmenes y reclamos | Sí | Sí | Solo recursos propios |
| Entrega con PIN | Sí | Sí | Confirmación de recepción propia |
| Excepción de entrega sin PIN | Sí | No | No |
| Ingresos completos y XLSX financiero | Sí | No | No |
| Configurar tarifas y crear cupones | Sí | No | No |

La tabla representa los permisos acordados para el sistema final. Las operaciones de inventario, entregas, cupones, tarifas, resúmenes y reclamos se incorporan en sus respectivos hitos. En esta parte se verificaron los accesos existentes de productos, panel y Excel, las consultas mínimas de pedidos y las restricciones a nivel de servicio.

El almacenero entra ahora al panel después de iniciar sesión. No se consultan ni renderizan ingresos completos ni el listado global de clientes para ese rol. La eliminación de productos usa POST con CSRF y queda reservada a ADMIN. El almacenero tampoco puede dar de baja una prenda enviando `disponibilidad=false` en una edición. El GET antiguo de eliminación devuelve 405.

| Ruta de consulta | Alcance |
|---|---|
| GET `/api/pedidos` | Página de pedidos del titular de la sesión. Parámetros `pagina` desde 0 y `cantidad` entre 1 y 50 |
| GET `/api/pedidos/{id}` | Pedido propio. Devuelve 404 tanto si no existe como si pertenece a otra cuenta |
| GET `/api/admin/pedidos/{id}` | Consulta operativa para ADMIN o ALMACENERO |

Estas consultas devuelven un resumen con identificador, seguimiento, estado, fecha y total. No incluyen dirección, teléfono, identidad del titular ni hash del PIN. No cambian el pedido ni acreditan pagos.

**Google.** Configurar `GOOGLE_ENABLED=true` y el Client ID web en `GOOGLE_CLIENT_ID`. Registrar el origen concreto de la tienda en la consola de Google. El identificador debe corresponder a esa aplicación. El acceso está desactivado por defecto. Las pantallas actuales cargan el botón oficial únicamente cuando la configuración lo habilita.

| Método y ruta | Función |
|---|---|
| GET `/api/auth/google/config` | Estado de habilitación y Client ID público |
| POST `/api/auth/google` | Recibe JSON con `credential` y establece la misma sesión local por cookie |
| POST `/api/auth/google/vincular` | Vincula Google con la cuenta de la sesión actual, mediante acción explícita |
| GET `/auth/google/vincular` | Pantalla transitoria de vinculación para usuarios autenticados |

El servidor utiliza Nimbus a través de Spring Security para comprobar la firma de Google, el emisor, la audiencia y el vencimiento. Requiere correo verificado y un `sub` válido. El sujeto de Google identifica la cuenta vinculada. Las claves se obtienen del endpoint fijo de Google mediante TLS y la caché de la biblioteca.

Una identidad nueva crea CLIENTE. Si el correo pertenece a una cuenta local sin vincular, el acceso devuelve 409 con `GOOGLE_VINCULACION_REQUERIDA`. Se debe entrar mediante la contraseña y usar el enlace de vinculación. La operación exige sesión, CSRF, el mismo correo y una identidad que no pertenezca a otra cuenta. No se cambia el rol ni la contraseña existente. Una cuenta desactivada no puede entrar con Google.

Los errores `GOOGLE_CREDENCIAL_INVALIDA` y `GOOGLE_NO_DISPONIBLE` corresponden a 401 y 503. Los conflictos de asociación devuelven 409. No se devuelven credenciales en errores ni se almacenan tokens Google en el navegador.

La integración está probada con una identidad firmada de ensayo y con cuentas simuladas en H2 y MySQL. **La prueba con una cuenta real de Google y el origen definitivo sigue pendiente**, porque faltan el Client ID y el alojamiento concreto.

**Primer administrador.** Aplicar las ocho migraciones antes de ejecutar el alta. Sobre una base existente con V007, basta aplicar V008 mediante el procedimiento Flyway de [configuración](configuracion.md#instalación-limpia-con-flyway). Mantener luego Flyway desactivado y retirar las credenciales de migración del entorno de ejecución.

Desde el directorio que contiene `pom.xml`, con las variables habituales del perfil `dev` o `prod` y de la conexión MySQL ya configuradas, ejecutar

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
& "$env:JAVA_HOME\bin\java.exe" CrearAdministrador.java
```

[CrearAdministrador.java](../CrearAdministrador.java) pide nombre, correo y dos veces la contraseña con entrada oculta. La clave requiere al menos 12 caracteres y como máximo 72 bytes UTF-8. El comando pasa los datos solamente al proceso hijo y lo ejecuta sin servidor web. No publica una ruta de alta administrativa.

El backend valida `INIT_ADMIN_ENABLED=true` únicamente en modo `SPRING_MAIN_WEB_APPLICATION_TYPE=none`, fuera de los perfiles de prueba y demostración. La función está desactivada en los arranques habituales. Para automatización controlada, el proceso también admite `INIT_ADMIN_NOMBRE`, `INIT_ADMIN_EMAIL` y `INIT_ADMIN_PASSWORD`. Evitar guardar estas variables en archivos o registros.

La transacción bloquea el control singleton de `alta_admin_control`, exige que nunca se haya completado el alta y que no exista ningún ADMIN, incluso inactivo. También rechaza un correo ocupado. No promueve cuentas creadas mediante registro público. Al finalizar crea el hash BCrypt, cierra el control y registra `ALTA_ADMIN_INICIAL` en auditoría. Una segunda ejecución se rechaza. Desactivar o cambiar después el rol del primer administrador no reabre el alta inicial.

**Angular.** El [módulo de seguridad](../../frontend-angular/README.md) contiene servicio de sesión por cookie, guardas, menús derivados de V2 y directiva de acciones. Usa los permisos de la respuesta del servidor. Retira los antiguos `jwt_token` y `auth_user` de localStorage y conserva el carrito. En 2.3 se integraron portada, cuenta, pedidos propios y resumen del panel. Catálogo, bolsa, CRUD de productos y estadísticas conservan sus vistas anteriores hasta sus hitos. La interfaz y la API se empaquetan en el mismo JAR.

La verificación de Google sigue [la guía del proveedor](https://developers.google.com/identity/gsi/web/guides/verify-google-id-token). La protección de servicios utiliza [autorización de métodos de Spring Security](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html).
