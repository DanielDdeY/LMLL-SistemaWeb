import java.nio.file.*;
import java.util.Arrays;

public class CrearAdministrador {
    public static void main(String[] args) throws Exception {
        var consola = System.console();
        if (consola == null) throw new IllegalStateException("Abre una consola interactiva");
        var jar = Path.of("target", "proyectomdweb-0.0.1-SNAPSHOT.jar");
        if (!Files.isRegularFile(jar)) throw new IllegalStateException("Compila el proyecto antes de ejecutar el alta");
        String nombre = consola.readLine("Nombre del administrador: ");
        String email = consola.readLine("Correo del administrador: ");
        char[] clave = consola.readPassword("Clave nueva (12 caracteres a 72 bytes): ");
        char[] repetida = consola.readPassword("Repite la clave: ");
        if (clave == null || repetida == null) return;
        try {
            if (!Arrays.equals(clave, repetida)) throw new IllegalArgumentException("Las claves no coinciden");
            boolean windows = System.getProperty("os.name").startsWith("Windows");
            var java = Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java");
            var proceso = new ProcessBuilder(java.toString(), "-jar", jar.toString());
            var env = proceso.environment();
            env.put("INIT_ADMIN_ENABLED", "true");
            env.put("INIT_ADMIN_NOMBRE", nombre);
            env.put("INIT_ADMIN_EMAIL", email);
            env.put("INIT_ADMIN_PASSWORD", new String(clave));
            env.put("SPRING_MAIN_WEB_APPLICATION_TYPE", "none");
            env.put("SPRING_MAIN_BANNER_MODE", "off");
            env.put("PAYU_ENV", "disabled");
            env.put("DEMO_DATA_ENABLED", "false");
            int resultado = proceso.inheritIO().start().waitFor();
            env.remove("INIT_ADMIN_PASSWORD");
            System.exit(resultado);
        } finally {
            Arrays.fill(clave, ' ');
            Arrays.fill(repetida, ' ');
        }
    }
}
