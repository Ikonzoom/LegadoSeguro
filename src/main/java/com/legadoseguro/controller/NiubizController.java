package com.legadoseguro.controller;

import com.legadoseguro.model.Pago;
import com.legadoseguro.service.SuscripcionService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Respuesta del formulario de Niubiz: el navegador del cliente envía aquí el transactionToken después de pagar.
 * Es pública (Niubiz no envía nuestra cookie) y está exenta de CSRF; el pedido se busca por su número y solo se
 * procesa una vez (PENDIENTE → PROCESANDO).
 */
@Controller
public class NiubizController {

    private final SuscripcionService suscripciones;

    public NiubizController(SuscripcionService suscripciones) {
        this.suscripciones = suscripciones;
    }

    @PostMapping("/pago/niubiz/respuesta")
    public String respuesta(@RequestParam Integer pedido, @RequestParam(required = false) String transactionToken) {
        if (transactionToken != null && !transactionToken.isBlank()) {
            Pago p = suscripciones.confirmarNiubiz(pedido, transactionToken);
            pedido = p.getNumeroPedido();
        }
        return "redirect:/suscripcion?pedido=" + pedido;
    }
}
