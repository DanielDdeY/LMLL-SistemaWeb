package com.proyectomdweb.proyectomdweb.auth;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource("classpath:application-test.properties")
class AltaAdminTest extends ContratoAltaAdmin {}
