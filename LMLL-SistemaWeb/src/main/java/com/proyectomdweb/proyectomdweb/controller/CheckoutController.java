package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.service.UsuarioService;
import com.proyectomdweb.proyectomdweb.service.VentaPresentacionService;
import com.proyectomdweb.proyectomdweb.repository.VentaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.util.Map;

@Controller
@ConditionalOnProperty(name = "app.payu.env", havingValue = "sandbox")
@RequestMapping("/pago")
@RequiredArgsConstructor
public class CheckoutController {

    private final VentaPresentacionService  ventaService;
    private final VentaRepository           ventaRepository;
    private final UsuarioService            usuarioService; 

    private static final String PAYU_URL = "https://sandbox.checkout.payulatam.com/ppp-web-gateway-payu/";

    @Value("${app.payu.api-key}")
    private String apiKey;
    @Value("${app.payu.merchant-id}")
    private String merchantId;
    @Value("${app.payu.account-id}")
    private String accountId;
    @Value("${app.payu.response-url}")
    private String responseUrl;

    @GetMapping
    public String mostrarPaginaPago() {
        return "pago";
    }

    @PostMapping("/procesar-local")
    public String procesarLocalYPrepararPayU(
            @RequestParam("total")           BigDecimal total, 
            @RequestParam("tipoComprobante") String tipoComprobante,
            Principal principal,
            Model model) {

        // 1. Extraer el email del token JWT e ir a buscar al usuario real a MySQL
        // 2. Se solicita la entidad real a través del UsuarioService
        // 3. Se crea el registro intermedio en la BD con estado PENDIENTE
        // 4. Parámetros requeridos por el WebCheckout de PayU
        // 5. Generar la Firma Digital de Seguridad (Fórmula de PayU)
        String  emailLogueado   = principal.getName(); //*<-- 1
        Usuario usuarioLogueado = usuarioService.obtenerUsuarioEntidadPorEmail(emailLogueado); //*<-- 2
        Venta   ventaPendiente  = ventaService.crearVentaInicialPendiente(total, tipoComprobante, usuarioLogueado); //*<-- 3
        String  referenceCode   = "LMLL-VENTA-" + ventaPendiente.getId(); //*<--*4
        String  currency        = "PEN";                                 //*<--*4
        String  cadenaParaFirma = apiKey + "~" + merchantId + "~" + referenceCode + "~" + total + "~" + currency; //*<--*5
        String  signature       = generarHashMD5(cadenaParaFirma);                                                 //*<--*5

        // 6. Inyectar datos en el modelo para la página de redirección
        model.addAttribute("payuUrl", PAYU_URL);
        model.addAttribute("merchantId", merchantId);
        model.addAttribute("accountId", accountId);
        model.addAttribute("description", "Compra de ropa exclusiva en La Moda te LLama");
        model.addAttribute("referenceCode", referenceCode);
        model.addAttribute("amount", total);
        model.addAttribute("tax", "0"); 
        model.addAttribute("taxReturnBase", "0");
        model.addAttribute("currency", currency);
        model.addAttribute("signature", signature);
        model.addAttribute("buyerEmail", usuarioLogueado.getEmail());      
        model.addAttribute("buyerFullName", usuarioLogueado.getNombre());
        model.addAttribute("test", "1"); 
        model.addAttribute("responseUrl", responseUrl);

        return "payu-redirect"; 
    }

    @GetMapping("/respuesta")
    public String capturarRespuestaPayU(@RequestParam Map<String, String> parametrosPayU, Model model) {
        try {
            // 1. Extrae los datos clave del diccionario de PayU
            String referenceCode = parametrosPayU.get("referenceCode");
            String transactionState = parametrosPayU.get("transactionState");
            
            // Prioriza leer el nombre legible de la tarjeta, si no viene, se lee el genérico
            String metodoUsado = parametrosPayU.getOrDefault("lapPaymentMethod", 
                                 parametrosPayU.getOrDefault("polPaymentMethodType", "Desconocido"));

            if (referenceCode == null) {
                return "redirect:/"; // Seguridad: Si alguien entra a la URL manualmente, lo bota a inicio
            }

            // 2. Limpia el ID y buscar la venta
            Long ventaId = Long.parseLong(referenceCode.replace("LMLL-VENTA-", "").trim());
            Venta venta = ventaRepository.findById(ventaId)
                    .orElseThrow(() -> new RuntimeException("No se encontró la venta en la base de datos"));

            // 3. Procesa el estado (PayU envía "4" cuando la tarjeta fue Aprobada)
            if ("4".equals(transactionState)) {
                
                // Evita actualizar doble si el usuario recarga la página
                if (venta.getPedido().getEstado() != EstadoPedido.PAGADO) {
                    ventaService.completarVentaExitosa(venta, metodoUsado);
                }
                
                model.addAttribute("status", "EXITOSO");
                model.addAttribute("mensaje", "Tu pago fue procesado con éxito. ¡Gracias por tu compra!");
            } else {
                model.addAttribute("status", "RECHAZADO");
                model.addAttribute("mensaje", "La transacción fue rechazada o se encuentra pendiente.");
            }

            model.addAttribute("venta", venta);
            return "pago-resultado";

        } catch (Exception e) {
            // Si cualquier cosa falla (ej. el ID fue manipulado), atrapa el error 
            model.addAttribute("status", "ERROR");
            model.addAttribute("mensaje", "Hubo un problema verificando tu pago, pero no te preocupes. Si se hizo un cobro, contáctanos.");
            return "pago-resultado";
        }
    }

    // Utilidad estándar de Java para cálculo de firmas de seguridad hash
    private String generarHashMD5(String cadena) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] array = md.digest(cadena.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : array) {
                sb.append(Integer.toHexString((b & 0xFF) | 0x100).substring(1, 3));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }
}
