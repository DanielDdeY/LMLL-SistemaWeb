package com.proyectomdweb.proyectomdweb.auth;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.test.context.ActiveProfiles;

// Ejecutar con ops/mysql/probar_demo.py sobre una instancia desechable de MySQL 8.4.
@SpringBootTest(properties = {
        "spring.datasource.url=${DEMO_MYSQL_URL}",
        "spring.datasource.hikari.jdbc-url=${DEMO_MYSQL_URL}",
        "spring.datasource.hikari.connection-init-sql=SET time_zone = '+00:00'",
        "spring.datasource.username=app",
        "spring.datasource.password=${DEMO_MYSQL_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.cookie-secure=true"
})
@ActiveProfiles("demo")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class MysqlRolesPropiedadIT extends ContratoRolesPropiedad {}
