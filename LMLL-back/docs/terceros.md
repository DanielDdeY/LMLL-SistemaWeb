# Dependencias, avisos y activos de terceros

**Actualización de H2, parte 2.2.** El [inventario CSV](dependencias.csv) cubre el módulo Maven de la copia. Los números corresponden al árbol resuelto por Maven y a las bibliotecas presentes en `BOOT-INF/lib`, comprobadas abriendo el JAR. Se revisaron avisos concretos del plan y de los proveedores. El análisis no certifica ausencia de vulnerabilidades ni resuelve los derechos de distribución comercial.

## Compilación comprobada

- Maven Wrapper 3.3.4 con Maven 3.9.14, compilador Maven 3.14.1, `release 21` y Lombok 1.18.48. Pruebas locales con Oracle JDK 21.0.4. Para entrega, utilizar un JDK 21 con parches vigentes y repetir la compilación en el entorno elegido. Hay [actualizaciones de mantenimiento posteriores](https://www.oracle.com/java/technologies/javase/21all-relnotes.html).
- La versión del padre [Spring Boot 4.0.11](https://github.com/spring-projects/spring-boot/releases/tag/v4.0.11) fija las versiones administradas. El POM fija los tres módulos de [JJWT 0.13.0](https://github.com/jwtk/jjwt/releases/tag/0.13.0) y POI OOXML 5.5.1. Se adaptó el uso de la API JWT y se volvió a leer el XLSX generado en la prueba.
- Se incorporaron el starter y el módulo de Spring Boot para Flyway 4.0.11 junto con `flyway-core` y `flyway-mysql` 11.14.1. El [POM padre de Flyway](https://repo.maven.apache.org/maven2/org/flywaydb/flyway-parent/11.14.1/flyway-parent-11.14.1.pom) declara Apache License 2.0.
- El árbol contiene **158 dependencias** de proyecto, 22 directas y 136 transitivas. Por alcance son 102 de compilación, 16 de ejecución y 40 de prueba. El empaquetador agrega `spring-boot-jarmode-tools`. El CSV tiene 159 filas de componentes y 104 bibliotecas incluidas en el JAR. Los starters sin código, DevTools, soporte Docker Compose, Lombok y dependencias de prueba quedan fuera del JAR verificado.
- Las licencias son las declaradas por cada POM o su padre. Para `spring-boot-jarmode-tools` se consultó el archivo LICENSE incluido. El CSV contiene la procedencia y la huella SHA-256 de cada biblioteca distribuida. La separación con `|` indica declaraciones múltiples y no determina por sí sola las opciones legales. El inventario excluye las dependencias internas de los plugins de compilación, el JDK y el contenido de las imágenes Docker.

Para volver a obtener el árbol desde el módulo, después de resolver las dependencias

```powershell
.\mvnw.cmd -o clean verify org.apache.maven.plugins:maven-dependency-plugin:3.10.0:tree "-DoutputType=json" "-DoutputFile=target/deps.json"
```

Antes de empaquetar una entrega, contrastar el nuevo árbol con el CSV y comprobar todas las entradas y huellas de `BOOT-INF/lib`. Conservar las licencias, avisos y demás materiales aplicables a los binarios finalmente incluidos.

## Avisos contrastados

| Componente | De V1 a la copia | Resultado de la revisión |
|---|---|---|
| Spring Framework | 7.0.7 → 7.0.12 | Supera el parche 7.0.8 de [CVE-2026-41843](https://spring.io/security/cve-2026-41843/) y alcanza el 7.0.12 de [CVE-2026-123896](https://spring.io/security/cve-2026-123896/). |
| Spring Security | 7.0.5 → 7.0.10 | Supera el 7.0.6 de [CVE-2026-41003](https://spring.io/security/cve-2026-41003/) y alcanza el 7.0.10 de [CVE-2026-59458](https://spring.io/security/cve-2026-59458/). No se identificaron SAML ni el servidor OAuth2 de recursos en esta copia. |
| Tomcat embebido | 11.0.21 → 11.0.30 | Incluye los cambios desde 11.0.22, entre ellos el señalado en la comparativa para CVE-2026-43515. Revisar la [lista de correcciones de Apache](https://tomcat.apache.org/security-11.html) al definir la plataforma real. |
| POI OOXML | 5.2.5 → 5.5.1 | [CVE-2025-31672](https://poi.apache.org/) afecta a la lectura anterior a 5.4.0. La aplicación exporta y la prueba lee el libro que genera. |
| Commons Compress | 1.25.0 → 1.28.0 | Supera el 1.26.0 indicado por [Apache para CVE-2024-25710 y CVE-2024-26308](https://commons.apache.org/proper/commons-compress/security.html). |
| Micrometer | 1.16.10 resuelta | Coincide con el parche de [CVE-2026-123887](https://spring.io/security/cve-2026-123887/). No se empaqueta el registro de Datadog. |

## Decisiones pendientes para distribuir el sistema

| Componente | Situación y siguiente comprobación |
|---|---|
| MySQL | El JAR contiene [Connector/J 26.10.0](https://dev.mysql.com/doc/relnotes/connector-j/en/news-26-10-0.html), cuyo POM declara GPLv2 con Universal FOSS Exception 1.0. Antes de entregar el binario, revisar la [excepción de Oracle](https://oss.oracle.com/licenses/universal-foss-exception/) y su [política de distribución](https://www.mysql.com/about/legal/licensing/oem/) considerando el acuerdo de licencia del código entregado al cliente. El servidor MySQL se obtiene por separado. Compose referencia la serie 8.4. |
| Backend | Spring y POI declaran Apache 2.0. El inventario incluye Logback con EPL 2.0 y LGPL 2.1, AspectJ Weaver con EPL 2.0 y bibliotecas con otras licencias. Preparar los textos y avisos para el paquete definitivo en H9, incluidos los de [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0.html). |
| Interfaz actual de V1 | Se referencian por CDN [Bootstrap 5.3.3](https://getbootstrap.com/docs/5.3/about/license/), [Bootstrap Icons 1.11.3](https://icons.getbootstrap.com/) y [Chart.js 4.5.1](https://github.com/chartjs/Chart.js/releases/tag/v4.5.1). Se fijó la versión de Chart.js. Revisar los avisos MIT y las [licencias de cada tipografía](https://developers.google.com/fonts/faq) que siga en la entrega. La disponibilidad del CDN no se probó en navegador. |
| Activos | Se conserva el logotipo y la presentación de referencia. Revisar la procedencia y los permisos de imágenes locales y remotas, incluidas las de tiendas, miniaturas y bancos de imágenes. Se retiró de la copia una imagen de pago sin referencias en la interfaz. |
| Autoría | El responsable del proyecto declaró tener permiso de sus compañeros para reutilizar el trabajo compartido y acordó distribuir porcentajes de la venta. Conservar la evidencia de ese acuerdo y distinguir los activos de terceros. No se asignó una licencia al código propio. |

## V2 como referencia futura

El archivo de bloqueo de V2 fija Angular y CLI 21.2.27, TypeScript 5.9.3 y RxJS 7.8.2. Los nueve paquetes sin marca de desarrollo declaran MIT, Apache 2.0 o 0BSD. Para H2 se prevé Node 22 compatible con la [matriz de Angular](https://angular.dev/reference/versions). Volver a comprobar parches, tipos y compilación al importar la interfaz. El paquete del [aviso de Angular Upgrade](https://github.com/angular/angular/security/advisories/GHSA-xv7p-c2jx-4fj7) está ausente del archivo de bloqueo revisado.

El controlador PostgreSQL de V2, afectado por el [aviso de pgJDBC 42.7.11](https://jdbc.postgresql.org/changelogs/2026-04-28-42.7.11-release/), queda fuera del módulo MySQL. [OpenPDF](https://github.com/LibrePDF/OpenPDF) tampoco forma parte de este JAR. Si se incorpora para los comprobantes, verificar la versión y la opción de licencia aplicable entre LGPL y MPL antes de distribuirla.

## Imágenes de la demostración local

Los seis JPEG de [productos de prueba](../src/test/resources/static/img/productos) se copiaron sin cambios de V2. Su documento `docs/BASE_DE_DATOS.md` identifica las siguientes fuentes de Wikimedia Commons y señala que las imágenes se redimensionaron a 900 px. Conservar los créditos y las licencias al compartir la muestra. Los archivos quedan fuera del JAR de producción.

| Archivo | Autor | Licencia | Fuente |
|---|---|---|---|
| `sudadera-con-capucha.jpg` | YoussefTahoun | [CC0](https://creativecommons.org/publicdomain/zero/1.0/) | [Hoodie m7agar.jpg](https://commons.wikimedia.org/wiki/File:Hoodie_m7agar.jpg) |
| `camisa-de-lino.jpg` | Ashjini | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) | [Arnaud Rousseau Dress Shirt…](https://commons.wikimedia.org/wiki/File:Arnaud_Rousseau_Dress_Shirt_with_a_Modern_Spread_Collar.jpg) |
| `polo-oversize.jpg` | Juan de Vojníkov | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) | [Ironed black T-shirt (001).JPG](https://commons.wikimedia.org/wiki/File:Ironed_black_T-shirt_(001).JPG) |
| `polo-basico-premium.jpg` | Juan de Vojníkov | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) | [Ironed black T-shirt (003).JPG](https://commons.wikimedia.org/wiki/File:Ironed_black_T-shirt_(003).JPG) |
| `jean-recto-clasico.jpg` | Hadret | [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/) | [Woman in red tea-shirt and blue jeans…](https://commons.wikimedia.org/wiki/File:Woman_in_red_tea-shirt_and_blue_jeans_in_Poland-17May2008.jpg) |
| `jean-skinny-ajustado.jpg` | Revers Jeans | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) | [Blauwe jeans, skinny jeans model…](https://commons.wikimedia.org/wiki/File:Blauwe_jeans,_skinny_jeans_model,_merk_Revers_Jeans,_maat_S36,_objectnr_86974-3(1).JPG) |

## Acceso Google y módulo Angular

H2, parte 2.2 incorpora spring-security-oauth2-jose y spring-security-oauth2-core 7.0.10, administrados por el padre existente, junto con Nimbus JOSE JWT 10.4. Los tres POM declaran Apache 2.0 y figuran en el inventario con sus hashes de biblioteca. La verificación de tokens utiliza esta implementación.

En H2, parte 2.2, el módulo de seguridad Angular conservó el archivo de bloqueo de V2. Se verificaron el compilador Angular, TypeScript y 12 pruebas con Node 24.15.0. La consulta de npm audit para dependencias de producción devolvió cero avisos en el momento del ensayo. La revisión de versiones y avisos deberá repetirse para la entrega final.


## Interfaz integrada de H2, parte 2.3

Angular/CLI 21.2.27 se conserva. El bloqueo incorpora las dependencias visuales que V2 obtenía por CDN: Bootstrap 5.3.3 y Bootstrap Icons 1.11.3, con licencia MIT, y las fuentes DM Sans y Cormorant Garamond de Fontsource 5.3.1, con SIL Open Font License 1.1. Las fuentes, iconos y estilos se sirven localmente; los textos originales de licencia se incluyen bajo `/ui/licenses/`. Los avisos generados por Angular se incluyen en `/ui/3rdpartylicenses.txt`.

Las variantes del logotipo, tres fotografías de portada, recurso de sustitución e iconos del sitio se copiaron de los recursos públicos de V2 sin cambiar sus archivos. Los créditos de imágenes y la licencia del código propio mantienen su revisión pendiente del paquete final de H9. La consulta `npm audit --omit=dev --json` de esta parte devolvió cero avisos para dependencias de producción. No sustituye la revisión previa a la entrega.
