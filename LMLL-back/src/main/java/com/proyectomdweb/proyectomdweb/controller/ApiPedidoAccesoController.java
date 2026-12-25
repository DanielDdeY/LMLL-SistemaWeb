package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.model.Usuario;
import com.proyectomdweb.proyectomdweb.service.PedidoAccesoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ApiPedidoAccesoController {
    private final PedidoAccesoService pedidos;

    @GetMapping("/api/pedidos/{id}")
    public ResponseEntity<?> propio(@PathVariable Long id, @AuthenticationPrincipal Usuario usuario) {
        return pedidos.propio(id, usuario.getId()).map(p -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(p))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/api/pedidos")
    public ResponseEntity<?> propios(@AuthenticationPrincipal Usuario usuario,
                                     @RequestParam(defaultValue = "0") int pagina,
                                     @RequestParam(defaultValue = "20") int cantidad) {
        if (pagina < 0 || cantidad < 1 || cantidad > 50 || (long) pagina * cantidad > Integer.MAX_VALUE) return ResponseEntity.badRequest().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(pedidos.propios(usuario.getId(), pagina, cantidad));
    }

    @GetMapping("/api/admin/pedidos/{id}")
    public ResponseEntity<?> operativo(@PathVariable Long id) {
        return pedidos.operativo(id).map(p -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(p))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<?> numeroInvalido() {
        return ResponseEntity.badRequest().body(
                new ErroresAuthController.Error("DATOS_INVALIDOS", "Revisa los números de la consulta"));
    }
}
