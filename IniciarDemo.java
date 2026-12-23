import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Ejecutar desde el directorio del módulo con java IniciarDemo.java (JDK 21). */
public class IniciarDemo {
    public static void main(String[] args) throws Exception {
        if (!Files.isRegularFile(Path.of("pom.xml"))) {
            throw new IllegalStateException("Ejecuta desde la carpeta proyectomdweb");
        }
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        var proceso = windows
                ? new ProcessBuilder("cmd.exe", "/d", "/c", "mvnw.cmd", "-ntp", "spring-boot:test-run")
                : new ProcessBuilder("./mvnw", "-ntp", "spring-boot:test-run");
        var env = proceso.environment();
        // La demostración interactiva siempre parte de la configuración H2 de pruebas.
        env.keySet().removeIf(k -> k.toUpperCase(java.util.Locale.ROOT).startsWith("SPRING_"));
        env.put("JAVA_HOME", System.getProperty("java.home"));
        env.put("SPRING_PROFILES_ACTIVE", "demo");
        env.put("SERVER_PORT", "8080");
        env.put("SPRING_DEVTOOLS_LIVERELOAD_ENABLED", "false");
        env.put("SPRING_DEVTOOLS_RESTART_ENABLED", "false");
        env.put("DEMO_DATA_ENABLED", "true");
        var usadas = new HashSet<String>();
        for (String rol : List.of("ADMIN", "ALMACENERO", "CLIENTE")) {
            String nombre = "DEMO_" + rol + "_PASSWORD";
            String clave = env.get(nombre);
            if (clave == null) {
                var consola = System.console();
                if (consola == null) {
                    throw new IllegalStateException("Abre una terminal interactiva o proporciona " + nombre);
                }
                char[] entrada = consola.readPassword("Clave de prueba para %s (12 caracteres a 72 bytes): ", rol);
                if (entrada == null) return;
                clave = new String(entrada);
                Arrays.fill(entrada, ' ');
            }
            if (clave.strip().length() < 12 || clave.getBytes(StandardCharsets.UTF_8).length > 72 || !usadas.add(clave)) {
                throw new IllegalArgumentException("Usa tres claves de prueba distintas de 12 caracteres a 72 bytes");
            }
            env.put(nombre, clave);
        }
        System.out.println("Al finalizar el arranque, abre http://127.0.0.1:8080/productos. Ctrl+C para terminar.");
        System.exit(proceso.inheritIO().start().waitFor());
    }
}
