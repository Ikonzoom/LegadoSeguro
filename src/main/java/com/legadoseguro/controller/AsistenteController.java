package com.legadoseguro.controller;

import com.legadoseguro.service.AsistenteService;
import com.legadoseguro.util.LimitePorMinuto;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/** Asistente virtual (público): preguntas frecuentes sobre cómo funciona LegadoSeguro. */
@RestController
@RequestMapping("/asistente")
public class AsistenteController {

    private final AsistenteService asistente;
    private final LimitePorMinuto limite;

    public AsistenteController(AsistenteService asistente, LimitePorMinuto limite) {
        this.asistente = asistente;
        this.limite = limite;
    }

    @GetMapping("/temas")
    public List<AsistenteService.Tema> temas() {
        return asistente.temas();
    }

    @GetMapping("/temas/{id}")
    public AsistenteService.Respuesta tema(@PathVariable Integer id) {
        return asistente.tema(id);
    }

    @GetMapping("/buscar")
    public AsistenteService.Resultado buscar(@RequestParam String q) {
        limite.verificar("asistente", 30);
        return asistente.buscar(q);
    }
}
