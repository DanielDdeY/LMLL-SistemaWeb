package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.dtos.UsuarioRegistroDTO;
import com.proyectomdweb.proyectomdweb.service.JwtService;
import com.proyectomdweb.proyectomdweb.service.UsuarioService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserDetailsService    userDetailsService;
    private final JwtService            jwtService;
    private final UsuarioService        usuarioService;

    @Value("${app.cookie-secure}")
    private boolean cookieSegura;

    private Cookie cookieSesion(String token, int segundos) {
        Cookie cookie = new Cookie("jwt_token", token);
        cookie.setHttpOnly(true);
        cookie.setSecure(cookieSegura);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setPath("/");
        cookie.setMaxAge(segundos);
        return cookie;
    }

    @GetMapping("/login")
    public String mostrarLogin() {
        return "login"; // vista login.html
    }

    @PostMapping("/login")
    public String procesarLogin(@RequestParam("username") String username, 
                                @RequestParam("password") String password, 
                                HttpServletResponse response) {
        try {
            // 1. Autentica al usuario
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, password));
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);
            
            // 2. Crea Token JWT
            String token = jwtService.generarToken(userDetails);
            
            response.addCookie(cookieSesion(token, jwtService.vigenciaSegundos()));

            //  4. Verifica si es administrador
            boolean isAdmin = userDetails.getAuthorities().stream()
                    .anyMatch(rol -> rol.getAuthority().equals("ROLE_ADMIN"));
            
            if (isAdmin) {
                return "redirect:/admin/dashboard"; // Ruta al panel de control de admin
            } 
            // 5. Manda clientes normales al index.html de la tienda
            return "redirect:/"; 
        } catch (Exception e) {
            return "redirect:/auth/login?error=true"; 
        }
    }
    // Metodo para cerrar sesión destruyendo la cookie
    @GetMapping("/logout")
    public String cerrarSesion(HttpServletResponse response) {
        response.addCookie(cookieSesion("", 0));
        return "redirect:/";
    }

    //-- METODOS DE REGISTRO DE USUARIO --//

    @GetMapping("/registro")
    public String mostrarRegistro() {
        return "registro"; // Apunta a registro.html
    }

    @PostMapping("/registro")
    public String procesarRegistro(@Valid @ModelAttribute UsuarioRegistroDTO registroDTO) {

        // 1. Verifica si el correo ya está registrado
        if (usuarioService.existePorEmail(registroDTO.getEmail())) {
            return "redirect:/auth/registro?error=email";
        }
        // 2. El UsuarioService se encarga de mapear, encriptar y guardar internamente
        usuarioService.registrarNuevoUsuario(registroDTO);

        // 3. Redirige al login con un mensaje de éxito
        return "redirect:/auth/login?exito=registro";
    }


        
}
