package com.legadoseguro.service;

import com.legadoseguro.dao.GuiaLegalRepository;
import com.legadoseguro.model.GuiaLegal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Asistente virtual de orientación: busca la pregunta en la guía del sistema (tabla guia_legal).
 * Puntúa cada tema por las palabras que coinciden (título ×3, palabras clave ×2, contenido ×1).
 * No guarda las preguntas ni usa servicios externos (igual que en LegadoSeguro JS).
 */
@Service
@Transactional(readOnly = true)
public class AsistenteService {

    public record Tema(Integer id, String tema) {
    }

    public record Respuesta(Integer id, String tema, String contenido) {
    }

    public record Resultado(Respuesta respuesta, List<Tema> relacionados) {
    }

    public static final int PREGUNTA_MIN = 3;
    public static final int PREGUNTA_MAX = 300;

    private static final Set<String> COMUNES = Set.of("como", "cual", "cuales", "cuando", "donde", "que", "quien", "puedo",
            "puede", "pueden", "hacer", "tengo", "quiero", "para", "por", "una", "uno", "unos", "unas", "los", "las", "del",
            "mis", "sus", "con", "sin", "hay", "esta", "este", "eso", "esto", "sobre", "tiene", "tienen", "seria", "debo",
            "necesito", "sera", "cada", "mas", "muy", "pero");

    private final GuiaLegalRepository guias;

    public AsistenteService(GuiaLegalRepository guias) {
        this.guias = guias;
    }

    public List<Tema> temas() {
        return guias.findAllByOrderByIdAsc().stream().map(g -> new Tema(g.getId(), g.getTema())).toList();
    }

    public Respuesta tema(Integer id) {
        return guias.findById(id).map(g -> new Respuesta(g.getId(), g.getTema(), g.getContenido()))
                .orElseThrow(() -> new ReglaNegocioException("Tema no encontrado"));
    }

    public Resultado buscar(String pregunta) {
        if (pregunta == null || pregunta.trim().length() < PREGUNTA_MIN || pregunta.length() > PREGUNTA_MAX) {
            throw new ReglaNegocioException("Escribe tu pregunta (entre 3 y 300 caracteres)");
        }
        List<String> palabras = palabras(pregunta).stream().filter(p -> p.length() >= 3 && !COMUNES.contains(p)).limit(12).toList();
        if (palabras.isEmpty()) {
            return new Resultado(null, List.of());
        }
        record Puntaje(GuiaLegal guia, int valor) {
        }
        List<Puntaje> lista = new ArrayList<>();
        for (GuiaLegal g : guias.findAllByOrderByIdAsc()) {
            List<String> tema = palabras(g.getTema());
            List<String> clave = palabras(g.getPalabrasClave());
            List<String> contenido = palabras(g.getContenido());
            int valor = 0;
            for (String p : palabras) {
                valor += 3 * coincide(tema, p) + 2 * coincide(clave, p) + coincide(contenido, p);
            }
            if (valor > 0) {
                lista.add(new Puntaje(g, valor));
            }
        }
        lista.sort(Comparator.comparingInt(Puntaje::valor).reversed().thenComparing(x -> x.guia().getId()));
        if (lista.isEmpty()) {
            return new Resultado(null, List.of());
        }
        GuiaLegal mejor = lista.get(0).guia();
        return new Resultado(new Respuesta(mejor.getId(), mejor.getTema(), mejor.getContenido()),
                lista.stream().skip(1).limit(2).map(x -> new Tema(x.guia().getId(), x.guia().getTema())).toList());
    }

    /** Coincide si una palabra empieza igual (raíz común de 5 letras: "herederos" ~ "heredero"). */
    private static int coincide(List<String> texto, String p) {
        String raiz = p.length() > 5 ? p.substring(0, 5) : p;
        return texto.stream().anyMatch(t -> t.equals(p) || (raiz.length() >= 4 && t.startsWith(raiz))) ? 1 : 0;
    }

    /** Minúsculas, sin tildes (la ñ se conserva) y separado en palabras. */
    static List<String> palabras(String texto) {
        if (texto == null) {
            return List.of();
        }
        String sinTildes = Normalizer.normalize(texto.toLowerCase().replace("ñ", "\u0001"), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace("\u0001", "ñ");
        return Arrays.stream(sinTildes.split("[^\\p{L}\\p{N}]+")).filter(s -> !s.isBlank()).toList();
    }
}
