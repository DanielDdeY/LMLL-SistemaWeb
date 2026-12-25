package com.proyectomdweb.proyectomdweb.config;

import java.net.URI;
import java.util.Set;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
public class Entorno {

    // Validar antes de inicializar el pool de conexiones, JPA o los controladores.
    @Bean
    static BeanFactoryPostProcessor validarAntesDeConectar(Environment env) {
        return factory -> validar(env);
    }

    static void validar(Environment env) {
        String[] perfiles = env.getActiveProfiles();
        exigir(perfiles.length == 1 && Set.of("dev", "test", "demo", "prod").contains(perfiles[0]),
                "SPRING_PROFILES_ACTIVE (dev, test, demo o prod)");
        boolean prueba = perfiles[0].equals("test");
        boolean produccion = perfiles[0].equals("prod");
        String url = valor(env, "spring.datasource.url");
        String ddl = valor(env, "spring.jpa.hibernate.ddl-auto");
        String urlPool = valor(env, "spring.datasource.hikari.jdbc-url");
        exigir(urlPool.isBlank() || urlPool.equals(url), "SPRING_DATASOURCE_HIKARI_JDBC_URL");
        exigir("false".equals(valor(env, "spring.docker.compose.enabled")), "SPRING_DOCKER_COMPOSE_ENABLED");
        exigir("never".equals(valor(env, "spring.sql.init.mode")), "SPRING_SQL_INIT_MODE");
        boolean migrar = env.getProperty("spring.flyway.enabled", Boolean.class, false);
        boolean demo = perfiles[0].equals("demo");
        exigir(Boolean.toString(demo).equals(valor(env, "app.demo")), "DEMO_DATA_ENABLED");
        if (demo) {
            exigir(Entorno.class.getResource("/db/demo/catalogo.sql") != null, "recursos de prueba");
            exigir("127.0.0.1".equals(valor(env, "server.address")), "SERVER_ADDRESS");
            exigir("disabled".equals(valor(env, "app.payu.env")), "PAYU_ENV");
            exigir(!migrar, "FLYWAY_ENABLED");
            exigir(url.equals("jdbc:h2:mem:lmll_demo;MODE=MySQL;DB_CLOSE_DELAY=-1")
                    || url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]{1,5}/lmll_demo\\?allowPublicKeyRetrieval=true&useSSL=false"),
                    "base aislada de demo");
        }
        if (demo && url.startsWith("jdbc:h2:")) {
            exigir("create-drop".equals(ddl), "DDL de demo en memoria");
        } else if (prueba) {
            exigir(!migrar, "FLYWAY_ENABLED");
            exigir(url.equals("jdbc:h2:mem:lmll_test;MODE=MySQL;DB_CLOSE_DELAY=-1"), "base en memoria de test");
            exigir(Set.of("none", "create-drop").contains(ddl), "DDL de test");
        } else {
            exigir(url.matches("jdbc:mysql://[^/@\\s]+/[\\w-]+(\\?[^\\s]*)?")
                    && !url.matches("(?i).*([?&])(user|password)=.*"), "DB_URL");
            exigir(!valor(env, "spring.datasource.username").isBlank(), "DB_USERNAME");
            exigir(!valor(env, "spring.datasource.password").isBlank(), "DB_PASSWORD");
            exigir("validate".equals(ddl), "SPRING_JPA_HIBERNATE_DDL_AUTO");
            if (migrar) {
                String usuario = valor(env, "spring.flyway.user");
                exigir(!usuario.isBlank() && !usuario.equalsIgnoreCase(valor(env, "spring.datasource.username")),
                        "FLYWAY_USER");
                exigir(!valor(env, "spring.flyway.password").isBlank(), "FLYWAY_PASSWORD");
                exigir(valor(env, "spring.flyway.url").isBlank(), "SPRING_FLYWAY_URL");
                exigir("false".equals(valor(env, "spring.flyway.baseline-on-migrate")), "FLYWAY_BASELINE_ON_MIGRATE");
                exigir("true".equals(valor(env, "spring.flyway.clean-disabled")), "FLYWAY_CLEAN_DISABLED");
                exigir("true".equals(valor(env, "spring.flyway.validate-on-migrate")), "FLYWAY_VALIDATE_ON_MIGRATE");
                exigir("classpath:db/migration".equals(valor(env, "spring.flyway.locations")), "FLYWAY_LOCATIONS");
            }
        }

        String origen = valor(env, "app.url-publica");
        exigir(origenValido(origen, produccion), "APP_URL_PUBLICA");
        String secure = valor(env, "app.cookie-secure");
        exigir("true".equals(secure) || ("false".equals(secure) && origen.startsWith("http://")
                && !produccion), "COOKIE_SECURE");
        exigir(valor(env, "app.jwt.secret").matches("[a-fA-F0-9]{64}"), "JWT_SECRET");
        long ms;
        try {
            ms = Long.parseLong(valor(env, "app.jwt.expiration-ms"));
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("JWT_EXPIRATION_MS debe ser un entero");
        }
        exigir(ms >= 1000 && ms % 1000 == 0 && ms / 1000 <= Integer.MAX_VALUE, "JWT_EXPIRATION_MS");

        if (env.getProperty("app.google.enabled", Boolean.class, false)) {
            exigir(valor(env, "app.google.client-id").matches("[A-Za-z0-9-]+\\.apps\\.googleusercontent\\.com"), "GOOGLE_CLIENT_ID");
        }
        if (env.getProperty("app.bootstrap-admin.enabled", Boolean.class, false)) {
            exigir("none".equals(valor(env, "spring.main.web-application-type")), "SPRING_MAIN_WEB_APPLICATION_TYPE");
            exigir(!prueba && !demo && "disabled".equals(valor(env, "app.payu.env")), "modo de alta inicial");
        }

        // V1 aún procesa el retorno del navegador. El cobro real se habilitará en H6.
        String modo = valor(env, "app.payu.env");
        exigir("disabled".equals(modo) || (!produccion && "sandbox".equals(modo)), "PAYU_ENV");
        if ("sandbox".equals(modo)) {
            exigir(valor(env, "app.payu.merchant-id").matches("[0-9]+"), "PAYU_MERCHANT_ID");
            exigir(valor(env, "app.payu.account-id").matches("[0-9]+"), "PAYU_ACCOUNT_ID");
            exigir(!valor(env, "app.payu.api-key").isBlank(), "PAYU_API_KEY");
            exigir(valor(env, "app.payu.response-url").equals(origen + "/pago/respuesta"), "PAYU_RESPONSE_URL");
        } else if (produccion) {
            for (String propiedad : Set.of("merchant-id", "account-id", "api-key")) {
                exigir(valor(env, "app.payu." + propiedad).isBlank(), "credenciales PayU en prod");
            }
        }
    }

    private static boolean origenValido(String valor, boolean produccion) {
        try {
            URI uri = URI.create(valor);
            return uri.getHost() != null && uri.getUserInfo() == null && uri.getRawPath().isEmpty()
                    && uri.getQuery() == null && uri.getFragment() == null
                    && ("https".equals(uri.getScheme()) || (!produccion && "http".equals(uri.getScheme())));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static String valor(Environment env, String propiedad) {
        return env.getProperty(propiedad, "");
    }

    private static void exigir(boolean condicion, String nombre) {
        if (!condicion) {
            throw new IllegalStateException("Revisar configuración de " + nombre);
        }
    }
}
