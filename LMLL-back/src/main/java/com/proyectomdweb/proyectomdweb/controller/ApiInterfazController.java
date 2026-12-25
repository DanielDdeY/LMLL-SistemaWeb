package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.dtos.*;
import com.proyectomdweb.proyectomdweb.service.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interfaz")
@RequiredArgsConstructor
public class ApiInterfazController {
    private final ProductoService productos;
    private final CategoriaService categorias;
    private final UsuarioService usuarios;
    private final VentaPresentacionService ventas;

    public record CategoriaResumen(Long id, String nombre) {}
    public record Inicio(List<ProductoDTO> productos, List<CategoriaResumen> categorias) {}
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Panel(long totalProductos, long pedidosPendientes, Long totalClientes, BigDecimal totalIngresos) {}

    @GetMapping("/inicio")
    public ResponseEntity<Inicio> inicio() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Inicio(productos.listarTodos(), categorias.listarTodas().stream()
                        .map(c -> new CategoriaResumen(c.getId(), c.getNombre())).toList()));
    }

    @GetMapping("/panel")
    @PreAuthorize("@permisos.tiene(authentication, 'panel.ver')")
    public ResponseEntity<Panel> panel(Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Panel(productos.listarTodos().size(), ventas.obtenerCantidadPedidosPendientes(),
                        admin ? (long) usuarios.obtenerTodosLosUsuarios().size() : null,
                        admin ? ventas.obtenerTotalIngresosReales() : null));
    }
}
