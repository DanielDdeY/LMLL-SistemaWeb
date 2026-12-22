package com.proyectomdweb.proyectomdweb.service;

import org.apache.poi.ss.usermodel.*;
import com.proyectomdweb.proyectomdweb.config.ZonaNegocio;
import lombok.RequiredArgsConstructor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import com.proyectomdweb.proyectomdweb.model.Venta;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReporteVentasService {
    private final ZonaNegocio zona;

    public void exportarVentasExcel(List<Venta> ventas, HttpServletResponse response) throws IOException {
        // 1. Crear el libro y la hoja de Excel
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Reporte de Ventas LMLL");

            // 2. Estilo para la cabecera (Gris oscuro con texto en negrita)
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // 3. Crear la fila de cabecera
            Row headerRow = sheet.createRow(0);
            String[] headers = {"ID Venta", "Fecha de Emisión", "Comprobante", "Serie/Correlativo", "Método Pago", "Subtotal", "IGV", "Total"};
            
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // 4. Formateador para la fecha
            DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

            // 5. Llenar los datos de las ventas
            int rowIndex = 1;
            for (Venta venta : ventas) {
                Row row = sheet.createRow(rowIndex++);

                row.createCell(0).setCellValue(venta.getId());
                
                String fecha = (venta.getFechaEmision() != null) ? zona.local(venta.getFechaEmision()).format(dateFormatter) : "N/A";
                row.createCell(1).setCellValue(fecha);
                
                row.createCell(2).setCellValue(venta.getTipoComprobante().name());
                row.createCell(3).setCellValue(venta.getSerieCorrelativo());
                row.createCell(4).setCellValue(venta.getMetodoPago() == null ? "N/A" : venta.getMetodoPago().name());
                
                // Extraer valor de BigDecimal a Double para Excel
                row.createCell(5).setCellValue(venta.getSubtotal().doubleValue());
                row.createCell(6).setCellValue(venta.getIgv().doubleValue());
                row.createCell(7).setCellValue(venta.getTotal().doubleValue());
            }

            // 6. Auto-ajustar el ancho de las columnas
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            // 7. Escribir el archivo en la respuesta HTTP
            workbook.write(response.getOutputStream());
        }
    }
}
