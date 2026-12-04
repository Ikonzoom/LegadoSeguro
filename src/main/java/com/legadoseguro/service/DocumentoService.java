package com.legadoseguro.service;

import com.legadoseguro.dao.ActivoBeneficiarioRepository;
import com.legadoseguro.dao.DocumentoHerederoRepository;
import com.legadoseguro.dao.RequisitoDocumentalRepository;
import com.legadoseguro.model.ActivoBeneficiario;
import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.model.DocumentoHeredero;
import com.legadoseguro.model.RequisitoDocumental;
import com.legadoseguro.model.TipoActivo;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Checklist de documentos de cada heredero: se calcula según los tipos de activo que recibe. */
@Service
@Transactional
public class DocumentoService {

    public record ItemChecklist(Integer idRequisito, String nombre, String descripcion, boolean obligatorio,
            String estado, String ubicacion, List<String> aplicaA) {
        public boolean entregado() {
            return "ENTREGADO".equals(estado);
        }
    }

    private final RequisitoDocumentalRepository requisitos;
    private final DocumentoHerederoRepository documentos;
    private final ActivoBeneficiarioRepository asignaciones;

    public DocumentoService(RequisitoDocumentalRepository requisitos, DocumentoHerederoRepository documentos,
            ActivoBeneficiarioRepository asignaciones) {
        this.requisitos = requisitos;
        this.documentos = documentos;
        this.asignaciones = asignaciones;
    }

    /** Aplica si no tiene tipos (todos los herederos) o si algún activo que recibe es de uno de sus tipos. */
    @Transactional(readOnly = true)
    public List<ItemChecklist> checklist(Beneficiario b) {
        List<ActivoBeneficiario> recibe = asignaciones.activosDelHeredero(b.getId());
        Map<Integer, DocumentoHeredero> estados = documentos.findByBeneficiarioId(b.getId()).stream()
                .collect(Collectors.toMap(d -> d.getRequisito().getId(), d -> d));
        List<ItemChecklist> lista = new ArrayList<>();
        for (RequisitoDocumental r : requisitos.activosConTipos()) {
            Set<Integer> tiposReq = r.getTipos().stream().map(TipoActivo::getId).collect(Collectors.toSet());
            Set<String> motivos = new TreeSet<>();
            for (ActivoBeneficiario ab : recibe) {
                if (tiposReq.contains(ab.getActivo().getTipo().getId())) {
                    motivos.add(ab.getActivo().getNombre());
                }
            }
            if (tiposReq.isEmpty() || !motivos.isEmpty()) {
                DocumentoHeredero d = estados.get(r.getId());
                lista.add(new ItemChecklist(r.getId(), r.getNombre(), r.getDescripcion(), r.isObligatorio(),
                        d == null ? "PENDIENTE" : d.getEstado(), d == null ? null : d.getUbicacion(), List.copyOf(motivos)));
            }
        }
        lista.sort(Comparator.comparing(ItemChecklist::obligatorio).reversed().thenComparing(ItemChecklist::nombre));
        return lista;
    }

    /** El propietario anota dónde está el original de cada documento. */
    public void guardarUbicaciones(Beneficiario b, Map<Integer, String> ubicaciones) {
        Set<Integer> aplicables = checklist(b).stream().map(ItemChecklist::idRequisito).collect(Collectors.toSet());
        ubicaciones.forEach((idReq, ubicacion) -> {
            if (!aplicables.contains(idReq)) {
                throw new ReglaNegocioException("Alguno de los documentos no le corresponde a este heredero");
            }
            if (ubicacion != null && ubicacion.length() > 200) {
                throw new ReglaNegocioException("La nota de ubicación no es válida (máximo 200 caracteres)");
            }
            DocumentoHeredero d = fila(b, idReq);
            d.setUbicacion(ubicacion == null || ubicacion.isBlank() ? null : ubicacion.trim());
            documentos.save(d);
        });
    }

    /** El heredero marca un documento como reunido o pendiente. */
    public void marcar(Beneficiario b, Integer idRequisito, boolean entregado) {
        boolean aplica = checklist(b).stream().anyMatch(i -> i.idRequisito().equals(idRequisito));
        if (!aplica) {
            throw new ReglaNegocioException("Documento no encontrado");
        }
        DocumentoHeredero d = fila(b, idRequisito);
        d.setEstado(entregado ? "ENTREGADO" : "PENDIENTE");
        d.setFechaEntrega(entregado ? LocalDateTime.now() : null);
        documentos.save(d);
    }

    /** Exigidos = los obligatorios que aplican; si no hay obligatorios, todos los que aplican. */
    @Transactional(readOnly = true)
    public boolean documentosListos(Beneficiario b) {
        List<ItemChecklist> lista = checklist(b);
        List<ItemChecklist> exigidos = lista.stream().filter(ItemChecklist::obligatorio).toList();
        if (exigidos.isEmpty()) {
            exigidos = lista;
        }
        return !exigidos.isEmpty() && exigidos.stream().allMatch(ItemChecklist::entregado);
    }

    private DocumentoHeredero fila(Beneficiario b, Integer idRequisito) {
        return documentos.findByBeneficiarioIdAndRequisitoId(b.getId(), idRequisito).orElseGet(() -> {
            DocumentoHeredero d = new DocumentoHeredero();
            d.setBeneficiario(b);
            d.setRequisito(requisitos.getReferenceById(idRequisito));
            return d;
        });
    }
}
