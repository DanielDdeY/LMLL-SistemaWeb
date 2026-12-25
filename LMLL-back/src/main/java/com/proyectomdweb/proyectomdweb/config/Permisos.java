package com.proyectomdweb.proyectomdweb.config;

import com.proyectomdweb.proyectomdweb.model.Permiso;
import com.proyectomdweb.proyectomdweb.model.Rol;
import java.util.Arrays;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("permisos")
public class Permisos {
    public boolean tiene(Authentication auth, String codigo) {
        if (auth == null || !auth.isAuthenticated()) return false;
        return Arrays.stream(Permiso.values()).filter(p -> p.codigo().equals(codigo))
                .anyMatch(p -> auth.getAuthorities().stream().anyMatch(a ->
                        a.getAuthority().equals("ROLE_ADMIN") || (a.getAuthority().equals("ROLE_ALMACENERO")
                                && p.permite(Rol.ALMACENERO))));
    }
}
