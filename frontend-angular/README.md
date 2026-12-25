# Interfaz Angular · H2, parte 2.3

La portada, cuenta, pedidos propios y estructura del panel usan Angular con los componentes visuales, logotipos, fotografías y temas de V2. La API y la interfaz se sirven desde el mismo proceso Spring. El catálogo, la bolsa, el CRUD de productos y las estadísticas mantienen sus páginas anteriores durante los hitos que les corresponden.

## Ejecución recomendada

Desde el módulo [Spring](../proyectomdweb/docs/configuracion.md), usar JDK 21 y Node 24 compatible. La compilación normal ejecuta `npm ci`, compila Angular y coloca sus recursos bajo `/ui/` dentro del JAR.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\mvnw.cmd clean verify
& "$env:JAVA_HOME\bin\java.exe" IniciarDemo.java
```

Abrir [la portada](http://127.0.0.1:8080/). El lanzador pide las tres claves de prueba y carga la muestra reducida en H2 en memoria. Cada arranque elimina la muestra anterior. PayU y Google quedan desactivados en esta demostración.

La compilación necesita Node y npm; el JAR de producción ya compilado solo necesita Java y MySQL. La opción de Maven `"-Dfrontend.skip=true"` sirve únicamente para verificaciones rápidas cuando los recursos Angular generados ya están actualizados. Omitirla al preparar un paquete entregable. Con todas las dependencias en caché puede usarse Maven `-o`, que también solicita a npm trabajar sin conexión.

## Desarrollo de la interfaz

Con el backend de prueba en 8080, ejecutar desde este directorio

```powershell
npm.cmd ci
npm.cmd run typecheck
npm.cmd test
npm.cmd start
```

Abrir `http://127.0.0.1:4200` manteniendo ese host durante la sesión. El proxy reenvía API, imágenes y rutas heredadas al backend; las cookies y CSRF usan el mismo origen desde el navegador. La comprobación principal y el despliegue usan el puerto de Spring, sin servidor de desarrollo Angular.

## Rutas y seguridad

| Ruta | Pantalla y protección |
|---|---|
| `/` | Portada con productos disponibles y enlaces al catálogo existente |
| `/auth/login`, `/auth/registro` | Formularios Angular y botón oficial Google cuando se habilite |
| `/auth/logout` | Confirmación; visitar la página no cierra la sesión. El botón hace POST con CSRF |
| `/auth/google/vincular` | Vinculación explícita para la cuenta autenticada |
| `/mis-pedidos`, `/mis-pedidos/:id` | Lista y detalle del titular, sin modificar pagos ni estados |
| `/admin/dashboard` | Resumen por permisos. Solo ADMIN recibe ingresos y número de cuentas |
| `/productos`, `/carrito`, `/admin/productos`, `/admin/estadisticas` | Vistas de V1 conservadas, con enlaces normales y permisos en el servidor |
| `/legacy`, `/legacy/auth/*`, `/legacy/admin/dashboard` | Vistas previas de respaldo |

Los GET de la interfaz se recargan directamente en Spring. Los POST de los formularios anteriores siguen disponibles. No se convierten recursos ni API ausentes en HTML de Angular. Los errores conservan su estado HTTP y el cuerpo `{codigo,mensaje}`; la interfaz presenta mensajes controlados.

La sesión usa cookie HttpOnly y CSRF. El perfil permanece en memoria. Se retiran únicamente las claves antiguas `jwt_token` y `auth_user` de localStorage; la bolsa `carritoLlama` se conserva. Las guardas y menús facilitan la navegación; el servidor decide el acceso. Un 401 invalida el perfil local y lleva al acceso cuando la operación requería una sesión. No se reenvían automáticamente operaciones POST.

La zona técnica del proceso Java y de JDBC es UTC. Los pedidos muestran la hora de Perú. El tema se conserva y las fuentes, iconos y recursos visuales se sirven localmente. El SDK de Google se carga únicamente al habilitar el proveedor. Faltan el Client ID real y el origen autorizado para comprobarlo en el dominio del cliente.

## Procedencia y dependencias

Se mantienen Angular/CLI 21.2.27 y las versiones fijadas por el bloqueo de V2. En 2.3 se actualizó el bloqueo para añadir Bootstrap 5.3.3, Bootstrap Icons 1.11.3, DM Sans y Cormorant Garamond de Fontsource 5.3.1, y la dependencia transitiva de Bootstrap. Se usan la cuadrícula y utilidades CSS de Bootstrap para conservar el presupuesto de tamaño.

Los avisos de JavaScript y las licencias de fuentes e iconos se copian al paquete en `/ui/3rdpartylicenses.txt` y `/ui/licenses/`. La procedencia adicional se recoge en [terceros](../proyectomdweb/docs/terceros.md). El manifiesto `/ui/build-info.json` identifica por SHA-256 el conjunto de fuentes de interfaz de esa compilación.

Las pantallas siguientes usarán las guardas y el [contrato de identidad](../proyectomdweb/docs/identidad-y-permisos.md). No se copiaron el simulador de pagos, las recomendaciones de talla ni funciones descartadas de V2.
