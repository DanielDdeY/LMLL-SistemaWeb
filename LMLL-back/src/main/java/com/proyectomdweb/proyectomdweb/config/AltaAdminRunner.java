package com.proyectomdweb.proyectomdweb.config;

import com.proyectomdweb.proyectomdweb.service.AltaAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true")
@RequiredArgsConstructor
public class AltaAdminRunner implements ApplicationRunner {
    private final AltaAdminService alta;
    private final Environment env;
    private final ConfigurableApplicationContext contexto;

    @Override
    public void run(ApplicationArguments args) {
        try {
            alta.crear(env.getProperty("INIT_ADMIN_NOMBRE"), env.getProperty("INIT_ADMIN_EMAIL"),
                    env.getProperty("INIT_ADMIN_PASSWORD"));
            System.out.println("Administrador inicial creado. El comando ha finalizado.");
        } finally {
            contexto.close();
        }
    }
}
