# Configuración de La Moda te Llama

**H2 · Parte 2.3** · Las ocho migraciones de MySQL crean el esquema y el registro de sesiones revocables. El perfil de prueba usa H2 en memoria. El registro público asigna CLIENTE incluso con el correo de administrador de V1. En la sección de [instalación limpia](#instalación-limpia-con-flyway) se explica cómo preparar una base local permanente. Evitar la exposición pública de esta versión. La protección CSRF está activa. El [alta controlada del primer administrador](identidad-y-permisos.md) se ejecuta mediante un comando local sin servidor web. Esa guía también describe Google y los permisos. El [contrato de autenticación local](autenticacion-local.md) detalla las rutas, las cookies y la actualización desde V006.

## Probar la copia

Desde el directorio que contiene `pom.xml`, seleccionar un JDK 21 y disponer de Node 24 compatible y npm. La compilación normal instala las dependencias bloqueadas de Angular y empaqueta su interfaz en el JAR. El servidor entregable ya compilado no necesita Node. El Wrapper de Maven descarga su distribución y los artefactos que falten en la primera compilación. Para Windows PowerShell

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\mvnw.cmd clean verify
```

Con la caché ya preparada, `.\mvnw.cmd -o clean verify` permite repetir la prueba sin consultar repositorios. Las pruebas no requieren `.env`, Docker, claves del comercio ni una base externa. El perfil `test` y sus datos de prueba están únicamente en `src/test/resources`. La clase de caracterización reemplaza los repositorios y la prueba de arranque usa H2 en memoria.

Para recorrer las páginas localmente sin MySQL, tras compilar, ejecutar

```powershell
.\mvnw.cmd -o spring-boot:test-run "-Dspring-boot.run.profiles=test" "-Dspring-boot.run.arguments=--server.address=127.0.0.1 --app.payu.env=disabled"
```

Abrir [la tienda local](http://127.0.0.1:8080). El perfil `test` comienza con el catálogo vacío. Al detener el proceso con Ctrl+C, H2 pierde los registros. No se incluye H2 en el JAR.

## Probar la tienda con la muestra de V2

Desde una terminal PowerShell en la carpeta de `pom.xml`, con el puerto 8080 libre, ejecutar

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
& "$env:JAVA_HOME\bin\java.exe" IniciarDemo.java
```

[IniciarDemo.java](../IniciarDemo.java) pide tres claves de prueba distintas, en el orden de la tabla. Usa al menos 12 caracteres y hasta 72 bytes por clave. La consola oculta lo que escribes. Para automatización también acepta `DEMO_ADMIN_PASSWORD`, `DEMO_ALMACENERO_PASSWORD` y `DEMO_CLIENTE_PASSWORD` en el entorno del proceso. Evita guardar estas claves en archivos o usar contraseñas reales.

| Cuenta | Rol | Destino después de iniciar sesión |
|---|---|---|
| `admin@example.test` | ADMIN | Panel de administración |
| `almacenero@example.test` | ALMACENERO | Panel operativo |
| `cliente@example.test` | CLIENTE | Tienda |

Cuando termine el arranque, abrir [la portada Angular](http://127.0.0.1:8080/) o [el acceso local](http://127.0.0.1:8080/auth/login). Conservar la dirección 127.0.0.1 durante la sesión. Para salir, pulsar Ctrl+C. Cada ejecución crea una nueva base H2 en memoria y al cerrar se pierden los cambios de esa sesión. No necesita Docker, MySQL ni `.env`. Maven puede requerir internet para descargar componentes faltantes.

La portada, cuenta, pedidos propios y resumen del panel usan Angular con la presentación de V2. La portada muestra cinco productos disponibles de las seis prendas de prueba. Catálogo, bolsa, CRUD de productos y estadísticas conservan sus vistas anteriores hasta sus hitos; el catálogo heredado puede mostrar la prenda inactiva y ofrece su filtro de disponibilidad. ADMIN y ALMACENERO entran al panel con sus permisos actuales. Los cinco estados de pedido pueden consultarse en Mis pedidos. La zona técnica Java/JDBC es UTC y Angular presenta las fechas en hora peruana. El flujo nuevo de reservas y pagos sigue en H4–H6. No introducir datos personales ni realizar cobros.

La [guía Angular](../../frontend-angular/README.md) detalla rutas, respaldos, errores y desarrollo con proxy. Para probar el paquete completo, usar 127.0.0.1:8080; no se necesita iniciar otro servidor web.

### Prueba independiente en MySQL 8.4

Con JDK 21, Python 3 y los binarios de MySQL 8.4 disponibles, ajustar la ruta local de ejemplo y ejecutar desde el módulo

```powershell
.\mvnw.cmd clean verify
python -B .\ops\mysql\probar_demo.py --mysql-bin 'C:\mysql-8.4\bin'
```

[El ensayo](../ops/mysql/probar_demo.py) requiere el JAR recién compilado y reutiliza la caché de Maven en modo sin conexión. Inicializa un servidor temporal en 127.0.0.1 y comprueba la identidad del directorio de datos antes de crear el esquema. Aplica las ocho migraciones con una cuenta separada y valida el JAR bajo `prod` sin cargar datos. Arranca dos veces `demo` con permisos de lectura y escritura de datos, ejecuta los contratos MySQL de muestra, acceso local, Google y propiedad de pedidos y compara las filas de las 23 tablas. También comprueba el alta inicial concurrente y el comando real sin servidor web. Al terminar cierra su servidor y retira los datos temporales. Los resultados de JUnit quedan en `target/surefire-reports`. La prueba explícita de MySQL es independiente de `clean verify`.

## Perfiles

| Perfil | Conexión y esquema | Aplicación y pago |
|---|---|---|
| `dev` | MySQL explícito. Hibernate usa `validate`. La migración requiere activación explícita. | Solo interfaz local por defecto. Permite `disabled` y `sandbox`. La sesión puede usar HTTP local. |
| `test` | La URL se limita a la instancia H2 de prueba. La prueba de contexto crea y elimina tablas en memoria. | Identificadores inventados, claves temporales y formulario inspeccionado por MockMvc. |
| `demo` | H2 en memoria para la tienda local. El ensayo automatizado usa `lmll_demo` en MySQL de bucle local con Hibernate en `validate`. | Requiere recursos de prueba, `DEMO_DATA_ENABLED=true`, servidor en 127.0.0.1, Flyway apagado y PayU desactivado. |
| `prod` | MySQL explícito y `validate`. Exige un esquema previamente migrado. | Origen HTTPS, cookie segura, demostración desactivada y PayU deshabilitado sin credenciales. H6 incorporará la confirmación del servidor. |

Spring exige un único perfil activo. Si faltan variables obligatorias, el proceso se detiene antes de iniciar el pool de datos. La aplicación desactiva la ejecución automática de Compose y de scripts SQL. Los valores que necesita la aplicación se proporcionan **al proceso Java**. Docker Compose lee su propio `.env` para interpolar `compose.yaml`. Spring no importa ese archivo automáticamente.

## Preparar desarrollo local

1. Tomar [la plantilla](../.env.example) como referencia para el entorno del proceso en el IDE o la terminal. Para Compose se puede crear un `.env` privado junto a la plantilla. Mantener las credenciales de MySQL sincronizadas. No copiar el archivo real dentro de `src`.
2. Generar valores independientes para las dos contraseñas de MySQL y la clave de sesión. El siguiente ejemplo de PowerShell crea valores efímeros sin imprimirlos ni guardarlos en el historial. Usarlo solo al preparar una instancia nueva. Si el volumen ya existe, reutilizar de forma segura los valores configurados para ese volumen.
3. Para verificar únicamente la sintaxis, ejecutar `docker compose config --quiet`. Para preparar la base vacía local, `docker compose up -d mysql`. El proyecto `lmll-h0-dev` usa un volumen propio y publica MySQL en `127.0.0.1:13319`. No montar el SQL heredado. Ejecutar la instalación con Flyway antes del primer arranque ordinario. Un esquema vacío falla deliberadamente con `validate` si se omite la migración.

```powershell
function New-LmllRandomHex {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
}
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:DB_URL = 'jdbc:mysql://127.0.0.1:13319/lmll_h0_dev'
$env:DB_USERNAME = 'lmll_dev'
$env:DB_PASSWORD = New-LmllRandomHex
$env:MYSQL_ROOT_PASSWORD = New-LmllRandomHex
$env:JWT_SECRET = New-LmllRandomHex
$env:PAYU_ENV = 'disabled'
```

Conservar los valores del entorno en un gestor privado si se va a reutilizar el volumen. No generar contraseñas nuevas para un volumen ya inicializado. El ejemplo de Compose usa las variables `DB_USERNAME`, `DB_PASSWORD` y `MYSQL_ROOT_PASSWORD` en la creación de la base. El proceso Java no necesita la credencial de root.

## Instalación limpia con Flyway

Usar una base **vacía y dedicada** en MySQL 8.4 con `utf8mb4_unicode_ci`. La base de trabajo de Compose se llama `lmll_h0_dev` por continuidad con H0. No conectar la aplicación a V1 o V2. La [conversión de ensayo](../ops/mysql/importar_v1/README.md) solo procesa la muestra de V1 saneada. No usarla para convertir datos reales ni para inicializar la tienda.

**Si ya se aplicó V005 de la parte 1.1**, respaldar la base local antes de actualizar. Mantener las cuentas existentes y repetir los pasos 2 y 3 con el nuevo JAR. Flyway aplicará solo V006. La nueva versión distingue la fecha de emisión del comprobante histórico de la acreditación y admite pedidos históricos sin fecha. La tabla de usuarios y el catálogo permanecen sin datos de muestra en una instalación limpia.

1. Preparar dos cuentas distintas para la misma base. La cuenta de aplicación necesita permisos operativos. La de despliegue necesita además crear tablas, claves e índices. El ensayo se hizo con dos cuentas limitadas a una única base. El siguiente ejemplo para **Compose recién inicializado**, con los nombres de la plantilla, se ejecuta en una sesión administrativa local de MySQL. Para entrar se puede usar `docker compose exec mysql mysql -uroot -p`. No ejecutar sobre cuentas compartidas ni sobre una base anterior.
   
```sql
CREATE USER 'lmll_migrador'@'%' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON lmll_h0_dev.* TO 'lmll_migrador'@'%';
REVOKE ALL PRIVILEGES ON lmll_h0_dev.* FROM 'lmll_dev'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON lmll_h0_dev.* TO 'lmll_dev'@'%';
```

La contraseña generada aparece una vez en la sesión de administración. Guardarla en privado. El comodín de host es para la red del contenedor local con el puerto publicado solo en loopback. En el alojamiento delimitar las cuentas a los orígenes autorizados y excluir la tabla de historial de las escrituras de la aplicación.

2. Con el entorno de la aplicación ya definido, cargar la contraseña del migrador desde el gestor privado en `FLYWAY_PASSWORD`. Iniciar el JAR de forma temporal. Si se usa Compose, quitar `MYSQL_ROOT_PASSWORD` del entorno Java después de arrancar el contenedor. El servidor debe estar disponible antes de ejecutar este bloque.

```powershell
Remove-Item Env:MYSQL_ROOT_PASSWORD -ErrorAction SilentlyContinue
$env:FLYWAY_ENABLED = 'true'
$env:FLYWAY_USER = 'lmll_migrador'
try {
    & "$env:JAVA_HOME\bin\java.exe" -jar target/proyectomdweb-0.0.1-SNAPSHOT.jar
} finally {
    $env:FLYWAY_ENABLED = 'false'
    Remove-Item Env:FLYWAY_USER, Env:FLYWAY_PASSWORD -ErrorAction SilentlyContinue
}
```

3. Verificar que Flyway aplica ocho versiones en una base vacía y que Hibernate valida el esquema. Al ver `Started ProyectomdwebApplication`, detener con Ctrl+C. Confirmar que las credenciales de migración ya no están en la terminal. Arrancar normalmente con `& "$env:JAVA_HOME\bin\java.exe" -jar target/proyectomdweb-0.0.1-SNAPSHOT.jar`. Para comprobar las versiones desde MySQL se puede ejecutar [el informe de solo lectura](../ops/mysql/verificar_esquema.sql).
4. Si se repite el paso 2 sobre la misma instalación, Flyway verifica las sumas y omite las versiones ya aplicadas. No modificar las migraciones publicadas. Añadir una versión posterior para cambios futuros. Si una sentencia falla, revisar el historial y el estado físico antes de reintentar. No habilitar `baseline` ni `clean` para sortear un error.
5. En desarrollo, para probar el panel en una **base local desechable**, registrar primero una cuenta propia, asignar el rol de forma explícita con una cuenta autorizada de MySQL y volver a iniciar sesión. Por ejemplo, para una cuenta de prueba creada con ese correo, `UPDATE usuarios SET rol = 'ADMIN' WHERE email = 'prueba@example.test' AND rol = 'CLIENTE'`. Verificar que se modificó una sola fila. La muestra de usuarios y catálogo corresponde a 1.3.

## Variables activas

| Variable | Valor y efecto |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Elegir `dev` o `prod` fuera de las pruebas. |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Obligatorios fuera de test. Formato `jdbc:mysql://host:puerto/base`. Proporcionar usuario y contraseña por separado. Para el servidor real, usar una cuenta de aplicación con privilegios limitados y configurar TLS según la plataforma. |
| `MYSQL_ROOT_PASSWORD` | Solo en Compose local. Cambiar la variable en un volumen inicializado no rota la contraseña de MySQL. |
| `SERVER_PORT`, `APP_URL_PUBLICA` | Puerto predeterminado 8080. En dev el origen predeterminado es `http://localhost:8080` con el puerto seleccionado. En prod especificar HTTPS. Sin ruta, barra final, consulta ni credenciales. |
| `JWT_SECRET` | 32 bytes aleatorios expresados en 64 caracteres hexadecimales. Un valor privado distinto por ambiente, compartido por las instancias de ese ambiente. Cambiarlo invalida las sesiones existentes. |
| `JWT_EXPIRATION_MS`, `COOKIE_SECURE` | La vigencia predeterminada es 1 800 000 ms. Debe ser positiva y múltiplo de 1 000. Cookie HttpOnly, SameSite=Lax, ruta raíz, misma duración que el JWT. Usar `true` en HTTPS. |
| `FLYWAY_ENABLED`, `FLYWAY_USER`, `FLYWAY_PASSWORD` | Por defecto `false`. La ejecución explícita requiere la cuenta de despliegue en la misma base. No definir `SPRING_FLYWAY_URL` ni usar una conexión alternativa del pool. |
| `APP_TIME_ZONE` | Por defecto `America/Lima`. Los datos técnicos se guardan en UTC y se convierten para las fechas del Excel y los cortes de ingresos. |
| `DEMO_DATA_ENABLED` | Mantener `false` en `dev`, `test` y `prod`. Solo el lanzador y el ensayo activan la muestra de prueba. |
| `PAYU_ENV` | `disabled` por defecto. El controlador `/pago` de V1 solo se registra al elegir `sandbox` en dev o en las pruebas. Así se evitan registros a medio crear cuando faltan claves. |
| `PAYU_MERCHANT_ID`, `PAYU_ACCOUNT_ID`, `PAYU_API_KEY` | Ambos identificadores numéricos y clave obligatorios al habilitar sandbox. Usar solo datos de ensayo. El endpoint de salida está limitado al sandbox. |
| `PAYU_RESPONSE_URL` | Si se omite, se forma con `APP_URL_PUBLICA` y `/pago/respuesta`. Si se proporciona, debe coincidir exactamente. El retorno actual sigue siendo el de V1. No habilitar cobros reales. |

Las variables comentadas para correo, empresa, identidad, conversión de moneda, confirmación y conciliación se reservan para sus hitos. Configurarlas hoy no activa los servicios.

## Retirada y rotación de valores antiguos

- El responsable de MySQL debe sustituir las contraseñas históricas de aplicación y administración si eran válidas o se reutilizaron. Verificar los nuevos accesos y revocar los anteriores. Eliminar una cadena de la copia no cambia el historial original ni las credenciales del servicio.
- Los valores de PayU de V1 correspondían al ejemplo de pruebas. Verificar con el responsable del comercio si algún entorno utilizó valores privados en su lugar. Generar una clave de sesión propia por entorno. La sesión anterior deja de ser válida al cambiarla.
- Los valores predeterminados de correo, JWT y base de V2 siguen fuera de este módulo. Si se usaron credenciales reales, corresponde al titular renovarlas antes de integrar esos servicios. No se probaron ni se revocaron credenciales de terceros.
- Mantener `.env`, respaldos y claves fuera de Git y del contexto Docker. Evitar volcar la configuración resuelta a registros o incidencias. Para informar un error basta con el nombre de la variable y el perfil.
