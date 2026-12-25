package com.proyectomdweb.proyectomdweb.config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** La base usa UTC. Los cortes de informes se definen en la zona del negocio. */
@Component
public class ZonaNegocio {
    private final ZoneId zona;

    public ZonaNegocio(@Value("${app.time-zone}") String zona) {
        this.zona = ZoneId.of(zona);
    }

    public LocalDateTime inicioUtc(LocalDate fecha) {
        return fecha.atStartOfDay(zona).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    public LocalDateTime local(LocalDateTime utc) {
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zona).toLocalDateTime();
    }
}
