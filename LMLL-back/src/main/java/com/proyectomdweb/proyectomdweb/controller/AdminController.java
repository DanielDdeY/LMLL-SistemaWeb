package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.service.ProductoService;
import com.proyectomdweb.proyectomdweb.service.UsuarioService;
import com.proyectomdweb.proyectomdweb.service.VentaPresentacionService; 
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/legacy/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ProductoService          productoService;
    private final UsuarioService           usuarioService;
    private final VentaPresentacionService ventaService; 

    @GetMapping("/dashboard")
    public String mostrarDashboard(Model model, org.springframework.security.core.Authentication auth) {
        
        model.addAttribute("totalProductos", productoService.listarTodos().size());
        if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            model.addAttribute("totalClientes", usuarioService.obtenerTodosLosUsuarios().size());
            model.addAttribute("totalIngresos", ventaService.obtenerTotalIngresosReales());
        }
        model.addAttribute("pedidosPendientes", ventaService.obtenerCantidadPedidosPendientes());

        return "admin/dashboard"; 
    }
}
