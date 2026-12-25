package com.proyectomdweb.proyectomdweb.config;

import java.security.SecureRandom;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EntornoTest {
    private final MockEnvironment env = new MockEnvironment()
            .withProperty("spring.docker.compose.enabled", "false")
            .withProperty("spring.sql.init.mode", "never")
            .withProperty("spring.jpa.hibernate.ddl-auto", "validate")
            .withProperty("spring.datasource.url", "jdbc:mysql://db.example.invalid/tienda")
            .withProperty("spring.datasource.username", "tienda")
            .withProperty("spring.datasource.password", aleatorio())
            .withProperty("app.url-publica", "https://tienda.example.invalid")
            .withProperty("app.cookie-secure", "true")
            .withProperty("app.jwt.secret", aleatorio())
            .withProperty("app.jwt.expiration-ms", "1800000")
            .withProperty("app.demo", "false")
            .withProperty("app.payu.env", "disabled");

    private static String aleatorio() {
        return HexFormat.of().formatHex(new SecureRandom().generateSeed(32));
    }

    @Test
    void requiereExactamenteUnPerfil() {
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("SPRING_PROFILES_ACTIVE");
        env.setActiveProfiles("dev", "prod");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("SPRING_PROFILES_ACTIVE");
    }

    @Test
    void permiteProduccionSinCobrosNiDatosDeDemostracion() {
        env.setActiveProfiles("prod");
        assertThatCode(() -> Entorno.validar(env)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({
        "spring.datasource.url, '', DB_URL",
        "spring.datasource.username, '', DB_USERNAME",
        "spring.datasource.password, '', DB_PASSWORD",
        "spring.jpa.hibernate.ddl-auto, update, DDL_AUTO",
        "spring.docker.compose.enabled, true, DOCKER_COMPOSE",
        "spring.sql.init.mode, always, SQL_INIT",
        "app.url-publica, http://tienda.example.invalid, APP_URL_PUBLICA",
        "app.cookie-secure, false, COOKIE_SECURE",
        "app.demo, true, DEMO_DATA",
        "app.jwt.secret, '', JWT_SECRET",
        "app.jwt.secret, corta, JWT_SECRET",
        "app.jwt.expiration-ms, 0, JWT_EXPIRATION_MS",
        "app.payu.env, sandbox, PAYU_ENV",
        "app.payu.env, production, PAYU_ENV",
        "app.payu.api-key, ejemplo, PayU"
    })
    void rechazaProduccionInsegura(String propiedad, String valor, String mensaje) {
        env.setActiveProfiles("prod");
        env.setProperty(propiedad, valor);
        assertThatThrownBy(() -> Entorno.validar(env))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining(mensaje);
    }

    @Test
    void migracionRequiereUnaCuentaSeparadaYProteccionDelHistorial() {
        env.setActiveProfiles("dev");
        env.setProperty("spring.flyway.enabled", "true");
        env.setProperty("spring.flyway.user", "tienda");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("FLYWAY_USER");
        env.setProperty("spring.flyway.user", "despliegue");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("FLYWAY_PASSWORD");
        env.setProperty("spring.flyway.password", aleatorio());
        env.setProperty("spring.flyway.baseline-on-migrate", "true");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("BASELINE");
        env.setProperty("spring.flyway.baseline-on-migrate", "false");
        env.setProperty("spring.flyway.clean-disabled", "true");
        env.setProperty("spring.flyway.validate-on-migrate", "true");
        env.setProperty("spring.flyway.locations", "classpath:db/migration");
        assertThatCode(() -> Entorno.validar(env)).doesNotThrowAnyException();
    }

    @Test
    void testRechazaUnaConexionMysql() {
        env.setActiveProfiles("test");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("base en memoria");
    }

    @Test
    void sandboxExigeClaveYRetornoAlMismoOrigen() {
        env.setActiveProfiles("dev");
        env.setProperty("app.payu.env", "sandbox");
        env.setProperty("app.payu.merchant-id", "100");
        env.setProperty("app.payu.account-id", "200");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("PAYU_API_KEY");
        env.setProperty("app.payu.api-key", aleatorio());
        env.setProperty("app.payu.response-url", "https://otro.example.invalid/pago/respuesta");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("PAYU_RESPONSE_URL");
        env.setProperty("app.payu.response-url", "https://tienda.example.invalid/pago/respuesta");
        assertThatCode(() -> Entorno.validar(env)).doesNotThrowAnyException();
    }

    @Test
    void demoExigeActivacionBaseAisladaInterfazLocalYSinPagos() {
        env.setActiveProfiles("demo");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("DEMO_DATA_ENABLED");
        env.setProperty("app.demo", "true");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("SERVER_ADDRESS");
        env.setProperty("server.address", "127.0.0.1");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("base aislada");
        env.setProperty("spring.datasource.url", "jdbc:mysql://127.0.0.1:3307/lmll_demo?allowPublicKeyRetrieval=true&useSSL=false");
        assertThatCode(() -> Entorno.validar(env)).doesNotThrowAnyException();
        env.setProperty("app.payu.env", "sandbox");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("PAYU_ENV");
    }

    @ParameterizedTest
    @CsvSource({"dev", "test", "prod"})
    void ningunOtroPerfilCargaLaMuestra(String perfil) {
        env.setActiveProfiles(perfil);
        env.setProperty("app.demo", "true");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("DEMO_DATA_ENABLED");
    }
    @Test
    void googleHabilitadoRequiereClientIdDeAplicacion() {
        env.setActiveProfiles("dev");
        env.setProperty("app.google.enabled", "true");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("GOOGLE_CLIENT_ID");
        env.setProperty("app.google.client-id", "prueba.apps.googleusercontent.com");
        assertThatCode(() -> Entorno.validar(env)).doesNotThrowAnyException();
    }

    @Test
    void altaInicialSoloEnModoSinServidorWeb() {
        env.setActiveProfiles("dev");
        env.setProperty("app.bootstrap-admin.enabled", "true");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("SPRING_MAIN_WEB_APPLICATION_TYPE");
        env.setProperty("spring.main.web-application-type", "none");
        assertThatCode(() -> Entorno.validar(env)).doesNotThrowAnyException();
        env.setProperty("app.payu.env", "sandbox");
        assertThatThrownBy(() -> Entorno.validar(env)).hasMessageContaining("modo de alta inicial");
    }
}
