package com.proyectomdweb.proyectomdweb.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RelojConfig {
    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }
}
