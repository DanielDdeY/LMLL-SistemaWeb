package com.proyectomdweb.proyectomdweb.service;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.PedidoRepository;
import com.proyectomdweb.proyectomdweb.repository.VentaRepository;
import com.proyectomdweb.proyectomdweb.service.VentaPresentacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class VentaPresentacionServiceIm implements VentaPresentacionService {

    private final PedidoRepository pedidoRepository;
    private final VentaRepository  ventaRepository;

    @Override
    @Transactional
    public Venta crearVentaInicialPendiente(BigDecimal total, String tipoComprobanteStr, Usuario usuario) {
        Pedido pedidoNuevo = new Pedido();
        pedidoNuevo.setUsuarioId(usuario.getId());
        pedidoNuevo.setSubtotal(total);
        pedidoNuevo.setTotal(total);
        pedidoNuevo.setEstado(EstadoPedido.PENDIENTE);
        pedidoNuevo = pedidoRepository.save(pedidoNuevo);

        BigDecimal divisorIgv = new BigDecimal("1.18");
        BigDecimal subtotal   = total.divide(divisorIgv, 2, RoundingMode.HALF_UP);
        BigDecimal igv        = total.subtract(subtotal);

        String prefijo = tipoComprobanteStr.equalsIgnoreCase("FACTURA") ? "F001-" : "B001-";
        String serieCorrelativo = String.format(Locale.ROOT, "%s%06d", prefijo, pedidoNuevo.getId());

        Venta venta = new Venta();
        venta.setPedido(pedidoNuevo);
        venta.setTipoComprobante(TipoComprobante.valueOf(tipoComprobanteStr.toUpperCase(Locale.ROOT)));
        venta.setSerieCorrelativo(serieCorrelativo);

        venta.setFechaEmision(LocalDateTime.now(ZoneOffset.UTC));
        venta.setSubtotal(subtotal);
        venta.setIgv(igv);
        venta.setTotal(total);

        return ventaRepository.save(venta);
    }

    @Override
    @Transactional
    public void completarVentaExitosa(Venta venta, String metodoUsadoPayU) {
        Pedido pedido = venta.getPedido();
        pedido.setEstado(EstadoPedido.PAGADO);
        pedidoRepository.save(pedido);

        MetodoPago metodoFinal = null;

        if (metodoUsadoPayU != null) {
            String metodoStr = metodoUsadoPayU.toLowerCase(Locale.ROOT);
            if (metodoStr.contains("plin")) {
                metodoFinal = MetodoPago.PLIN;
            } else if (metodoStr.contains("debit")) {
                metodoFinal = MetodoPago.TARJETA_DEBITO;
            } else if (metodoStr.contains("credit")) {
                metodoFinal = MetodoPago.TARJETA_CREDITO;
            } else if (metodoStr.contains("yape")) {
                metodoFinal = MetodoPago.YAPE;
            } else if (metodoStr.contains("cash") || metodoStr.contains("efectivo")) {
                metodoFinal = MetodoPago.EFECTIVO;
            } else if (metodoStr.contains("paypal")) {
                metodoFinal = MetodoPago.PAYPAL;
            }
        }

        venta.setMetodoPago(metodoFinal);
        venta.setFechaAcreditacion(LocalDateTime.now(ZoneOffset.UTC));
        venta.setFechaEmision(venta.getFechaAcreditacion());
        ventaRepository.save(venta);
    }

    // IMPLEMENTACIÓN DE LAS ESTADÍSTICAS REALES
    @Override
    @Transactional(readOnly = true)
    public BigDecimal obtenerTotalIngresosReales() {
        return ventaRepository.sumarTotalIngresosPorEstado(EstadoPedido.PAGADO);
    }

    @Override
    @Transactional(readOnly = true)
    public long obtenerCantidadPedidosPendientes() {
        return pedidoRepository.countByEstado(EstadoPedido.PENDIENTE);
    }
}
