package com.legadoseguro.controller;

import com.legadoseguro.service.ConsultaPeruService;
import com.legadoseguro.util.LimitePorMinuto;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Autocompletar nombres por DNI (RENIEC) y razón social por RUC (SUNAT) en los formularios (apiperu.dev). */
@RestController
@RequestMapping("/consulta")
public class ConsultaController {

    private final ConsultaPeruService consulta;
    private final LimitePorMinuto limite;

    public ConsultaController(ConsultaPeruService consulta, LimitePorMinuto limite) {
        this.consulta = consulta;
        this.limite = limite;
    }

    @GetMapping("/dni/{dni}")
    public ResponseEntity<?> dni(@PathVariable String dni) {
        limite.verificar("consulta-dni", 10);
        try {
            return ResponseEntity.ok(consulta.dni(dni));
        } catch (ConsultaPeruService.ErrorConsulta e) {
            return ResponseEntity.status(e.getEstado()).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/ruc/{ruc}")
    public ResponseEntity<?> ruc(@PathVariable String ruc) {
        limite.verificar("consulta-ruc", 10);
        try {
            return ResponseEntity.ok(consulta.ruc(ruc));
        } catch (ConsultaPeruService.ErrorConsulta e) {
            return ResponseEntity.status(e.getEstado()).body(Map.of("error", e.getMessage()));
        }
    }
}
