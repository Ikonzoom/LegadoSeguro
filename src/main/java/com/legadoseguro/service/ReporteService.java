package com.legadoseguro.service;

import com.legadoseguro.dao.ActividadUsuarioRepository;
import com.legadoseguro.dao.AuditoriaRepository;
import com.legadoseguro.dao.ProcesoLiberacionRepository;
import com.legadoseguro.model.Auditoria;
import com.legadoseguro.model.ProcesoLiberacion;
import com.legadoseguro.model.Usuario;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M8 — Reportes del propietario, historial y exportación a Excel con Apache POI (librería del sílabo). */
@Service
@Transactional(readOnly = true)
public class ReporteService {

    public record Fila(LocalDateTime fecha, String accion, String detalle, String ip) {
    }

    public record Reporte(int totalActivos, long sinHeredero, Map<String, Long> porTipo, Map<String, BigDecimal> dinero,
            long herederos, long verificados, Map<String, Long> procesos) {
    }

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ActivoService activos;
    private final BeneficiarioService beneficiarios;
    private final ProcesoLiberacionRepository procesos;
    private final AuditoriaRepository auditoria;
    private final ActividadUsuarioRepository actividad;

    public ReporteService(ActivoService activos, BeneficiarioService beneficiarios, ProcesoLiberacionRepository procesos,
            AuditoriaRepository auditoria, ActividadUsuarioRepository actividad) {
        this.activos = activos;
        this.beneficiarios = beneficiarios;
        this.procesos = procesos;
        this.auditoria = auditoria;
        this.actividad = actividad;
    }

    public Reporte reporte(Usuario u) {
        var lista = activos.listar(u);
        Map<String, Long> porTipo = new TreeMap<>();
        Map<String, BigDecimal> dinero = new TreeMap<>();
        for (var a : lista) {
            porTipo.merge(a.tipo() + (a.financiero() ? " (financiero)" : ""), 1L, Long::sum);
            if (a.monto() != null && a.moneda() != null) {
                dinero.merge(a.moneda(), a.monto(), BigDecimal::add);
            }
        }
        var herederos = beneficiarios.activosDe(u);
        Map<String, Long> porEstado = new LinkedHashMap<>();
        for (ProcesoLiberacion p : procesos.findByPropietarioIdOrderByIdDesc(u.getId())) {
            porEstado.merge(p.getEstado(), 1L, Long::sum);
        }
        return new Reporte(lista.size(), lista.stream().filter(a -> a.herederos().isEmpty()).count(), porTipo, dinero,
                herederos.size(), herederos.stream().filter(b -> b.isCorreoVerificado()).count(), porEstado);
    }

    /** Auditoría del usuario + sus ingresos, de lo más reciente a lo más antiguo (100 filas). */
    public List<Fila> historial(Usuario u) {
        List<Fila> filas = new ArrayList<>();
        auditoria.findByUsuarioIdOrderByFechaDesc(u.getId(), PageRequest.of(0, 100))
                .forEach(a -> filas.add(new Fila(a.getFecha(), legible(a.getAccion()), a.getDescripcion(), a.getIpOrigen())));
        actividad.findTop10ByUsuarioIdOrderByFechaDesc(u.getId())
                .forEach(a -> filas.add(new Fila(a.getFecha(), legible(a.getTipoEvento()), null, a.getIpOrigen())));
        filas.sort(Comparator.comparing(Fila::fecha).reversed());
        return filas.size() > 100 ? filas.subList(0, 100) : filas;
    }

    /** Para las vistas: ${legible.de(accion)}. */
    public static final class Legible {
        public String de(String accion) {
            return legible(accion);
        }
    }

    public static String legible(String accion) {
        return switch (accion) {
            case "INICIO_SESION" -> "Inicio de sesión";
            case "REGISTRO" -> "Registro de cuenta";
            case "REGISTRAR_USUARIO" -> "Cuenta creada";
            case "NUEVO_ACTIVO" -> "Activo registrado";
            case "EDITAR_ACTIVO" -> "Activo editado";
            case "ELIMINAR_ACTIVO" -> "Activo eliminado";
            case "NUEVO_HEREDERO" -> "Heredero designado";
            case "EDITAR_HEREDERO" -> "Heredero editado";
            case "ELIMINAR_HEREDERO" -> "Heredero eliminado";
            case "GUARDAR_REGLA" -> "Regla guardada";
            case "INICIAR_PROCESO" -> "Proceso iniciado";
            case "CANCELAR_PROCESO" -> "Proceso cancelado";
            case "SIGO_AQUI" -> "Confirmó que sigue aquí";
            case "PAGO_PLAN" -> "Pago de plan";
            default -> accion;
        };
    }

    // ---------- Excel ----------

    public byte[] excelPropietario(Usuario u) {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle titulo = estiloTitulo(libro);
            Sheet hoja = libro.createSheet("Activos");
            encabezado(hoja, titulo, "Activo", "Tipo", "Banco", "Moneda", "Monto", "Herederos");
            int i = 1;
            for (var a : activos.listar(u)) {
                fila(hoja, i++, a.nombre(), a.tipo(), a.entidad(), a.moneda(), a.monto() == null ? null : a.monto().toPlainString(),
                        String.join(", ", a.herederos()));
            }
            ajustar(hoja, 6);
            Sheet h2 = libro.createSheet("Herederos");
            encabezado(h2, titulo, "Nombres", "Apellidos", "DNI", "Correo", "Parentesco", "Verificado", "Activos");
            i = 1;
            for (var b : beneficiarios.listar(u)) {
                fila(h2, i++, b.heredero().getNombres(), b.heredero().getApellidos(), b.heredero().getDni(),
                        b.heredero().getCorreo(), b.heredero().getParentesco(), b.heredero().isCorreoVerificado() ? "Sí" : "No",
                        String.join(", ", b.activos()));
            }
            ajustar(h2, 7);
            Sheet h3 = libro.createSheet("Historial");
            encabezado(h3, titulo, "Fecha", "Acción", "Detalle", "IP");
            i = 1;
            for (Fila f : historial(u)) {
                fila(h3, i++, f.fecha().format(F), f.accion(), f.detalle(), f.ip());
            }
            ajustar(h3, 4);
            libro.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el Excel", e);
        }
    }

    public byte[] excelAuditoria(List<Auditoria> filas) {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet("Auditoría");
            encabezado(hoja, estiloTitulo(libro), "Fecha", "Usuario", "Acción", "Entidad", "Descripción", "IP");
            int i = 1;
            for (Auditoria a : filas) {
                fila(hoja, i++, a.getFecha().format(F), a.getUsuario() != null ? a.getUsuario().getCorreo() : "Sistema",
                        a.getAccion(), a.getEntidad(), a.getDescripcion(), a.getIpOrigen());
            }
            ajustar(hoja, 6);
            libro.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el Excel", e);
        }
    }

    private static CellStyle estiloTitulo(XSSFWorkbook libro) {
        CellStyle s = libro.createCellStyle();
        Font f = libro.createFont();
        f.setBold(true);
        s.setFont(f);
        return s;
    }

    private static void encabezado(Sheet hoja, CellStyle estilo, String... titulos) {
        Row r = hoja.createRow(0);
        for (int c = 0; c < titulos.length; c++) {
            r.createCell(c).setCellValue(titulos[c]);
            r.getCell(c).setCellStyle(estilo);
        }
    }

    private static void fila(Sheet hoja, int n, String... valores) {
        Row r = hoja.createRow(n);
        for (int c = 0; c < valores.length; c++) {
            r.createCell(c).setCellValue(valores[c] == null ? "" : valores[c]);
        }
    }

    private static void ajustar(Sheet hoja, int columnas) {
        for (int c = 0; c < columnas; c++) {
            hoja.autoSizeColumn(c);
        }
    }
}
