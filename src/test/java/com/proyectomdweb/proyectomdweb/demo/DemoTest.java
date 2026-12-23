package com.proyectomdweb.proyectomdweb.demo;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.demo=true")
@ActiveProfiles("demo")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class DemoTest {
    private static final String ADMIN = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void claves(DynamicPropertyRegistry env) {
        env.add("DEMO_ADMIN_PASSWORD", () -> ADMIN);
        env.add("DEMO_ALMACENERO_PASSWORD", UUID.randomUUID()::toString);
        env.add("DEMO_CLIENTE_PASSWORD", UUID.randomUUID()::toString);
    }

    @Autowired MuestraDemo muestra;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;

    @Test
    void accesoLocalYCatalogoConFotos() throws Exception {
        mvc.perform(post("/auth/login").with(csrf()).param("username", "admin@example.test").param("password", ADMIN))
                .andExpect(redirectedUrl("/admin/dashboard")).andExpect(cookie().exists("jwt_token"));
        mvc.perform(get("/productos")).andExpect(status().isOk());
        var fotos = db.queryForList("select imagen_url from productos", String.class);
        assertThat(fotos).hasSize(6).doesNotHaveDuplicates();
        for (var foto : fotos) {
            mvc.perform(get(foto)).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"));
        }
    }

    @Test
    @Transactional
    void repetirNoModificaDatosNiClaves() {
        db.update("update producto_detalles set stock=8 where id=3");
        List<String> claves = db.queryForList("select password from usuarios order by id", String.class);
        muestra.run(null);
        assertThat(db.queryForList("select password from usuarios order by id", String.class).equals(claves)).isTrue();
        assertThat(db.queryForObject("select stock from producto_detalles where id=3", Integer.class)).isEqualTo(8);
        assertThat(db.queryForObject("select count(*) from pedidos", Integer.class)).isEqualTo(5);
    }

    @Test
    @Transactional
    void rechazaMezclarDatosSinMarcaDeCarga() {
        db.update("delete from auditoria");
        assertThatThrownBy(() -> muestra.run(null)).hasMessageContaining("base vacía");
    }
}
