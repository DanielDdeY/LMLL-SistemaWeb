# Conversión de ensayo de V1

El servidor local se crea en una carpeta temporal con puerto y contraseñas efímeros. No acepta URL de base, credenciales del comercio, un volcado alternativo ni nombres externos de esquema.

## Repetir la prueba en Windows

Desde la carpeta que contiene `pom.xml`, usar Java 21, Python 3.11 o posterior y una distribución completa de MySQL 8.4. Se necesitan `mysqld`, `mysql`, `mysqldump` y `mysqladmin`. Ajustar la ruta del directorio `bin` a la distribución local. No hace falta instalar un servicio ni iniciar Docker.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\mvnw.cmd clean verify
$salida = Join-Path $env:TEMP ('lmll-resultados-' + [guid]::NewGuid().ToString('N'))
python -X utf8 .\ops\mysql\importar_v1\ensayar.py --mysql-bin 'C:\MySQL\mysql-8.4.13.1-winx64\bin' --salida $salida
```

La carpeta de salida debe ser nueva. El proceso devuelve 0 al superar las pruebas. Solo los informes CSV persisten al cerrar el servidor. La prueba no instala datos en el proyecto que se abre en el navegador. Tampoco emite comprobantes ni solicita pagos.

## Orden y controles

1. [Diagnóstico](../00_preflight.sql) sobre la base temporal vacía y sobre las ocho tablas de la muestra, con sus 53 columnas esperadas. Se corrigen en memoria el guion que precede al INSERT de usuario y los dos comentarios sin espacio. No se reescribe la fuente.
2. Respaldo consistente de V1 y restauración en `v1_ensayo`. Se comparan los volcados ordenados por clave primaria. Solo se normaliza la declaración redundante del juego de caracteres en columnas con colación utf8mb4 explícita. El contenido de los INSERT y los contadores deben coincidir.
3. [Revisión previa](10_revision.sql) de claves, productos, fechas, cantidades y sumas. `BLOQUEO` detiene el lote. `REVISAR` conserva la fila y señala información incompleta. `CONSERVAR` identifica los redondeos contables originales.
4. Arranque del JAR y creación de `h12_destino` mediante Flyway. Un par de esquemas auxiliares sirve para probar casos sintéticos sin alterar la fuente restaurada ni el destino de referencia.
5. [Conversión](20_convertir.sql) en una transacción con comprobación de destino vacío. El orquestador añade [la conciliación](../verificar_conciliacion.sql) antes de confirmar. Una diferencia de claves, cardinalidad o valores aborta el lote. Cerrar la sesión sin COMMIT revierte la transacción. Una segunda ejecución sobre el mismo destino se rechaza.
6. Respaldo del destino y restauración en `h12_restaurada`. Hibernate valida el segundo esquema sin ejecutar migraciones. Se repiten totales, [correspondencias](30_correspondencias.sql), redondeos, períodos y stock en ambos esquemas. No se usa el precio actual para recuperar importes de pedido o venta.

## Criterios de conservación

- Se mantienen los ID originales de las ocho tablas. En `pedido_items` se guardan la fecha, las unidades y el precio bruto de `pedido_detalles`. El subtotal es su producto exacto. Nombre, SKU, talla y color provienen de la variante de la copia V1. El valor `V1_LINEA_Y_CATALOGO` identifica esta combinación de fuentes y no constituye evidencia de que el catálogo fuera idéntico al comprar.
- `ventas_detalles` conserva sus propias claves, el precio unitario neto y el subtotal original. Se enlaza mediante `venta_id` y después `ventas.pedido_id`. Las unidades de ambas tablas describen la misma mercancía y se comparan sin sumarlas entre sí.
- Para esta muestra se asumen soles y hora peruana UTC−05:00 en las fechas locales. La conversión a UTC conserva la fecha individual de cada línea. La primera fecha disponible determina `V1_PRIMERA_LINEA`. Sin líneas, `V1_SIN_FECHA` conserva la cabecera incompleta y la fecha nula. No se copian fechas de emisión al campo de acreditación.
- El subtotal comercial del pedido toma el total histórico sin reconstruir descuentos ni fletes. Se conservan por separado la base y el IGV de la venta. Las ventas pagadas de V1 sin fecha propia de cobro se agrupan por emisión, como en el informe histórico. Se omite el medio provisional en pedidos pendientes o cancelados. No se fabrican reservas, confirmaciones, domicilios, fechas de entrega ni datos fiscales.
- El código de seguimiento y la clave de operación se generan para el ensayo. Las cuentas quedan inactivas y sin privilegios. No se reutilizan credenciales de usuarios.
- Una migración real requeriría identificar y autorizar la fuente, verificar moneda, zona horaria y titularidad, conservar un respaldo protegido, probar la recuperación y resolver las diferencias antes de cambiar la conexión. Este ensayo no realiza esa operación.
