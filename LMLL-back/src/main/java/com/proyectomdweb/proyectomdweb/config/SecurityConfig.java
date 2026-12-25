package com.proyectomdweb.proyectomdweb.config;

import com.proyectomdweb.proyectomdweb.service.CustomUserDetailsService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.*;
import org.springframework.http.HttpMethod;

@Configuration
@EnableWebSecurity
@org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
public class SecurityConfig {
    @Bean
    CookieCsrfTokenRepository csrfRepository(@Value("${app.cookie-secure}") boolean segura) {
        var repo = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repo.setCookieCustomizer(c -> c.path("/").secure(segura).sameSite("Lax"));
        return repo;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwt,
                                          CookieCsrfTokenRepository csrfRepository) throws Exception {
        http.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfRepository))
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR, jakarta.servlet.DispatcherType.FORWARD).permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/auth/login", "/auth/registro", "/auth/logout",
                        "/auth/google/vincular", "/admin", "/admin/dashboard", "/mis-pedidos", "/mis-pedidos/*",
                        "/acceso-denegado").permitAll()
                .requestMatchers("/ui/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/interfaz/inicio").permitAll()
                .requestMatchers("/css/**", "/js/**", "/img/**", "/favicon.ico").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf", "/api/auth/google/config").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/registro", "/api/auth/logout", "/api/auth/google").permitAll()
                .requestMatchers("/admin/estadisticas/**", "/api/admin/ingresos/**",
                        "/admin/productos/eliminar/**").hasRole("ADMIN")
                .requestMatchers("/api/admin/**", "/admin/**", "/legacy/admin/**").hasAnyRole("ADMIN", "ALMACENERO")
                .requestMatchers("/api/**", "/legacy/auth/google/vincular").authenticated()
                .requestMatchers("/", "/productos", "/productos/**", "/carrito", "/pago/**", "/pedidos**", "/auth/**").permitAll()
                .anyRequest().permitAll())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(c -> c.disable())
            .logout(l -> l.disable())
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((req, res, ex) -> {
                    if (ErroresAcceso.esApi(req)) {
                        ErroresAcceso.json(res, 401, "NO_AUTENTICADO", "Inicia sesión para continuar");
                    } else {
                        res.sendRedirect(req.getContextPath() + "/auth/login");
                    }
                })
                .accessDeniedHandler((req, res, ex) -> {
                    if (ErroresAcceso.esApi(req)) {
                        boolean csrf = ex instanceof CsrfException;
                        ErroresAcceso.json(res, 403, csrf ? "CSRF_INVALIDO" : "ACCESO_DENEGADO",
                                csrf ? "Actualiza la protección CSRF e inténtalo de nuevo" : "No tienes permiso para esta operación");
                    } else {
                        res.sendError(HttpServletResponse.SC_FORBIDDEN);
                    }
                }))
            .addFilterBefore(jwt, CsrfFilter.class);
        return http.build();
    }

    @Bean
    DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService detalles, PasswordEncoder encoder) {
        var provider = new DaoAuthenticationProvider(detalles);
        provider.setPasswordEncoder(encoder);
        return provider;
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
