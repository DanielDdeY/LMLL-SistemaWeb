package com.proyectomdweb.proyectomdweb.auth;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.UsuarioRepository;
import com.proyectomdweb.proyectomdweb.service.AltaAdminService;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.*;

abstract class ContratoAltaAdmin {
    @Autowired AltaAdminService alta;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder encoder;
    final Set<String> correos = new HashSet<>();
    String correo() {
        String email = "admin-" + UUID.randomUUID() + "@example.test";
        correos.add(email);
        return email;
    }

    @AfterEach
    void retirar() {
        for (String email : correos) {
            usuarios.findByEmail(email).ifPresent(u -> {
                db.update("delete from auditoria where actor_id=? or (entidad='USUARIO' and entidad_id=?)", u.getId(), u.getId());
                db.update("delete from alta_admin_control where administrador_id=?", u.getId());
                usuarios.deleteById(u.getId());
            });
        }
        // Si la operación se revirtió por validación o conflicto, no queda un control pendiente.
        db.update("delete from alta_admin_control where administrador_id is null");
    }

    @Test
    void creaUnaCuentaAdminConBcryptYRegistroDeAuditoria() {
        String email = correo(), clave = UUID.randomUUID().toString();
        alta.crear("Inicial", email.toUpperCase(Locale.ROOT), clave);
        var admin = usuarios.findByEmail(email).orElseThrow();
        assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(admin.isEnabled()).isTrue();
        assertThat(encoder.matches(clave, admin.getPassword())).isTrue();
        assertThat(db.queryForObject("select count(*) from alta_admin_control where administrador_id=?", Integer.class, admin.getId())).isOne();
        assertThat(db.queryForObject("select count(*) from auditoria where accion='ALTA_ADMIN_INICIAL' and actor_id=?", Integer.class, admin.getId())).isOne();
        assertThatThrownBy(() -> alta.crear("Segundo", correo(), UUID.randomUUID().toString()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(db.queryForObject("select count(*) from usuarios where rol='ADMIN'", Integer.class)).isOne();
    }

    @Test
    void noPromueveCuentasExistentesNiReabreUnAltaCompletada() {
        String email = correo();
        var cliente = new Usuario();
        cliente.setNombre("Cliente");
        cliente.setEmail(email);
        cliente.setPassword(encoder.encode(UUID.randomUUID().toString()));
        usuarios.saveAndFlush(cliente);
        assertThatThrownBy(() -> alta.crear("No promover", email, UUID.randomUUID().toString()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(usuarios.findByEmail(email).orElseThrow().getRol()).isEqualTo(Rol.CLIENTE);
        String inicial = correo();
        alta.crear("Inicial", inicial, UUID.randomUUID().toString());
        db.update("update usuarios set rol='CLIENTE',activo=false where email=?", inicial);
        assertThatThrownBy(() -> alta.crear("Intento posterior", correo(), UUID.randomUUID().toString()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void validaLaClaveYNoDejaFilasSiFalla() {
        assertThatThrownBy(() -> alta.crear("Inicial", correo(), "corta"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(db.queryForObject("select count(*) from alta_admin_control", Integer.class)).isZero();
        assertThat(usuarios.existsByRol(Rol.ADMIN)).isFalse();
    }

    @Test
    void dosAltasSimultaneasCreanUnSoloAdministrador() throws Exception {
        String a = correo(), b = correo();
        var listas = new CountDownLatch(2);
        var iniciar = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var resultados = new ArrayList<Future<Boolean>>();
            for (String email : List.of(a, b)) {
                resultados.add(pool.submit(() -> {
                    listas.countDown();
                    if (!iniciar.await(10, TimeUnit.SECONDS)) throw new TimeoutException();
                    try {
                        alta.crear("Inicial", email, UUID.randomUUID().toString());
                        return true;
                    } catch (IllegalStateException ex) {
                        return false;
                    }
                }));
            }
            assertThat(listas.await(10, TimeUnit.SECONDS)).isTrue();
            iniciar.countDown();
            assertThat(List.of(resultados.get(0).get(20, TimeUnit.SECONDS), resultados.get(1).get(20, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(db.queryForObject("select count(*) from usuarios where rol='ADMIN'", Integer.class)).isOne();
        assertThat(db.queryForObject("select count(*) from alta_admin_control where administrador_id is not null", Integer.class)).isOne();
    }
}
