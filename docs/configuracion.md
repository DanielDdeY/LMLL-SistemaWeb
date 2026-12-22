# Configuración de La Moda te Llama

**Estado inicial del proyecto** · El módulo compila y se prueba sin un servidor de datos. El esquema de MySQL se incorporará en H1.

## Probar la copia

Desde el directorio que contiene `pom.xml`, seleccionar un JDK 21. El Wrapper de Maven descarga su distribución y los artefactos que falten en la primera compilación. Para Windows PowerShell

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\mvnw.cmd clean verify
```

Con la caché ya preparada, `.\mvnw.cmd -o clean verify` permite repetir la prueba sin consultar repositorios. Las pruebas no requieren `.env`, Docker, claves del comercio ni una base externa. El perfil `test` y sus datos de prueba están únicamente en `src/test/resources`. La clase de caracterización reemplaza los repositorios y la prueba de arranque usa H2 en memoria.

## Perfiles

| Perfil | Conexión y esquema | Aplicación y pago |
|---|---|---|
| `dev` | MySQL explícito. Hibernate usa `none`. No hay inicialización automática del SQL. | Solo interfaz local por defecto. Permite `disabled` y `sandbox`. La sesión puede usar HTTP local. |
| `test` | La URL se limita a la instancia H2 de prueba. La prueba de contexto crea y elimina tablas en memoria. | Identificadores inventados, claves temporales y formulario inspeccionado por MockMvc. |
| `prod` | MySQL explícito y `validate`. Exige un esquema previamente migrado. | Origen HTTPS, cookie segura, demostración desactivada y PayU deshabilitado sin credenciales. H6 incorporará la confirmación del servidor. |

Spring exige un único perfil activo. Si faltan variables obligatorias, el proceso se detiene antes de iniciar el pool de datos. H0 desactiva la ejecución automática de Compose y de scripts SQL. Los valores que necesita la aplicación se proporcionan **al proceso Java**. Docker Compose lee su propio `.env` para interpolar `compose.yaml`. Spring no importa ese archivo automáticamente.

## Preparar desarrollo local

1. Tomar [la plantilla](../.env.example) como referencia para el entorno del proceso en el IDE o la terminal. Para Compose se puede crear un `.env` privado junto a la plantilla. Mantener las credenciales de MySQL sincronizadas. No copiar el archivo real dentro de `src`.
2. Generar valores independientes para las dos contraseñas de MySQL y la clave de sesión. El siguiente ejemplo de PowerShell crea valores efímeros sin imprimirlos ni guardarlos en el historial. Usarlo solo al preparar una instancia nueva. Si el volumen ya existe, reutilizar de forma segura los valores configurados para ese volumen.
3. Para verificar únicamente la sintaxis, ejecutar `docker compose config --quiet`. Para preparar la base vacía local, `docker compose up -d mysql`. El proyecto `lmll-h0-dev` usa un volumen propio y publica MySQL en `127.0.0.1:13319`. No montar el SQL heredado. El arranque de la aplicación contra una base vacía solo sirve para verificar conectividad hasta H1.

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

Tras iniciar MySQL y compilar, se puede comprobar el arranque con `java -jar target/proyectomdweb-0.0.1-SNAPSHOT.jar` desde Java 21. La aplicación no necesita la contraseña de root. Retirarla del entorno del proceso Java después de inicializar el contenedor. Al cerrar la terminal se pierden los valores efímeros. Conservarlos en un gestor privado si se reutilizará el volumen.

## Variables activas

| Variable | Valor y efecto |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Elegir `dev` o `prod` fuera de las pruebas. |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Obligatorios fuera de test. Formato `jdbc:mysql://host:puerto/base`. Proporcionar usuario y contraseña por separado. Para el servidor real, usar una cuenta de aplicación con privilegios limitados y configurar TLS según la plataforma. |
| `MYSQL_ROOT_PASSWORD` | Solo en Compose local. Cambiar la variable en un volumen inicializado no rota la contraseña de MySQL. |
| `SERVER_PORT`, `APP_URL_PUBLICA` | Puerto predeterminado 8080. En dev el origen predeterminado es `http://localhost:8080` con el puerto seleccionado. En prod especificar HTTPS. Sin ruta, barra final, consulta ni credenciales. |
| `JWT_SECRET` | 32 bytes aleatorios expresados en 64 caracteres hexadecimales. Un valor privado distinto por ambiente, compartido por las instancias de ese ambiente. Cambiarlo invalida las sesiones existentes. |
| `JWT_EXPIRATION_MS`, `COOKIE_SECURE` | La vigencia predeterminada es 1 800 000 ms. Debe ser positiva y múltiplo de 1 000. Cookie HttpOnly, SameSite=Lax, ruta raíz, misma duración que el JWT. Usar `true` en HTTPS. |
| `DEMO_DATA_ENABLED` | Mantener `false`. La carga aislada de demostración se desarrollará en H1. |
| `PAYU_ENV` | `disabled` por defecto. El controlador `/pago` de V1 solo se registra al elegir `sandbox` en dev o en las pruebas. Así se evitan registros a medio crear cuando faltan claves. |
| `PAYU_MERCHANT_ID`, `PAYU_ACCOUNT_ID`, `PAYU_API_KEY` | Ambos identificadores numéricos y clave obligatorios al habilitar sandbox. Usar solo datos de ensayo. El endpoint de salida está limitado al sandbox. |
| `PAYU_RESPONSE_URL` | Si se omite, se forma con `APP_URL_PUBLICA` y `/pago/respuesta`. Si se proporciona, debe coincidir exactamente. El retorno actual sigue siendo el de V1. No habilitar cobros reales. |

Las variables comentadas para migraciones, correo, Google, empresa, identidad, conversión de moneda, confirmación y conciliación se reservan para sus hitos. Configurarlas hoy no activa los servicios.

## Retirada y rotación de valores antiguos

- El responsable de MySQL debe sustituir las contraseñas históricas de aplicación y administración si eran válidas o se reutilizaron. Verificar los nuevos accesos y revocar los anteriores. Eliminar una cadena de la copia no cambia el historial original ni las credenciales del servicio.
- Los valores de PayU de V1 correspondían al ejemplo de pruebas. Verificar con el responsable del comercio si algún entorno utilizó valores privados en su lugar. Generar una clave de sesión propia por entorno. La sesión anterior deja de ser válida al cambiarla.
- Los valores predeterminados de correo, JWT y base de V2 siguen fuera de este módulo. Si se usaron credenciales reales, corresponde al titular renovarlas antes de integrar esos servicios. No se probaron ni se revocaron credenciales de terceros.
- Mantener `.env`, respaldos y claves fuera de Git y del contexto Docker. Evitar volcar la configuración resuelta a registros o incidencias. Para informar un error basta con el nombre de la variable y el perfil.
