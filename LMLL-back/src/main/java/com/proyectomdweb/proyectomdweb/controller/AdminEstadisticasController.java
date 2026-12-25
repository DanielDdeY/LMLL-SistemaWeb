package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.dtos.GraficaDataDTO;
import com.proyectomdweb.proyectomdweb.model.Venta;
import com.proyectomdweb.proyectomdweb.repository.VentaRepository;
import com.proyectomdweb.proyectomdweb.service.PresentacionDatosService;
import com.proyectomdweb.proyectomdweb.service.ReporteVentasService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.util.List;

@org.springframework.security.access.prepost.PreAuthorize("@permisos.tiene(authentication, 'ingresos.ver')")
@Controller
@RequestMapping("/admin/estadisticas")
@RequiredArgsConstructor
public class AdminEstadisticasController {

    private final PresentacionDatosService presentacionDatosService;
    private final VentaRepository ventaRepository;
    private final ReporteVentasService reporteVentasService;

    // --- 1. RUTA PARA LA VISTA HTML --- //
    @GetMapping
    public String mostrarPanelIngresos() {
        return "admin/panel-ingresos"; 
    }

    // --- 2. RUTAS PARA EL JAVASCRIPT (AJAX) --- //
    @GetMapping("/api/ingresos/mensual")
    @ResponseBody // <--- Obliga a Spring a devolver JSON en lugar de buscar un HTML
    public List<GraficaDataDTO> getMensual(@RequestParam int anio, @RequestParam int mes) {
        return presentacionDatosService.obtenerIngresosMensuales(anio, mes);
    }

    @GetMapping("/api/ingresos/anual")
    @ResponseBody 
    public List<GraficaDataDTO> getAnual(@RequestParam int anio) {
        return presentacionDatosService.obtenerIngresosAnuales(anio);
    }
        // --- RUTA PARA EXPORTAR A EXCEL --- //
    @GetMapping("/exportar")
    public void exportarVentasExcel(HttpServletResponse response) throws IOException {
        // Configuramos el archivo de salida
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=Reporte_Ventas_LMLL.xlsx");

        // Extraemos los datos y generamos el documento
        List<Venta> listaVentas = ventaRepository.findAll();
        reporteVentasService.exportarVentasExcel(listaVentas, response);
    }
}
