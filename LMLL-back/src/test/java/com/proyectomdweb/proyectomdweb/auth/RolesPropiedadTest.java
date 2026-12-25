package com.proyectomdweb.proyectomdweb.auth;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.test.context.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties", properties = "app.cookie-secure=true")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class RolesPropiedadTest extends ContratoRolesPropiedad {}
