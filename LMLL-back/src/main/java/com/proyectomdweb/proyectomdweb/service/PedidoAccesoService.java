package com.proyectomdweb.proyectomdweb.service;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.PedidoRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PedidoAccesoService {
    public record Resumen(Long id, String codigoSeguimiento, EstadoPedido estado,
                          LocalDateTime fechaPedido, BigDecimal total) {
        static Resumen de(Pedido p) {
            return new Resumen(p.getId(), p.getCodigoSeguimiento(), p.getEstado(), p.getFechaPedido(), p.getTotal());
        }
    }
    public record Pagina(List<Resumen> contenido, int numero, long totalElementos, int totalPaginas) {}
    private final PedidoRepository pedidos;

    @PreAuthorize("#titular == authentication.principal.id")
    public Optional<Resumen> propio(Long id, Long titular) {
        return pedidos.findByIdAndUsuarioId(id, titular).map(Resumen::de);
    }

    @PreAuthorize("#titular == authentication.principal.id")
    public Pagina propios(Long titular, int pagina, int cantidad) {
        var resultados = pedidos.findByUsuarioIdOrderByFechaPedidoDescIdDesc(titular, PageRequest.of(pagina, cantidad));
        return new Pagina(resultados.map(Resumen::de).toList(), resultados.getNumber(),
                resultados.getTotalElements(), resultados.getTotalPages());
    }

    @PreAuthorize("@permisos.tiene(authentication, 'pedidos.ver')")
    public Optional<Resumen> operativo(Long id) {
        return pedidos.findById(id).map(Resumen::de);
    }
}
