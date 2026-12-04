package com.legadoseguro.service;

import com.legadoseguro.dao.PagoRepository;
import com.legadoseguro.model.Pago;
import com.legadoseguro.model.Usuario;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comprobante de pago en PDF con formato de ticket de 80 mm (boleta de venta o factura electrónica).
 * Lleva los mismos datos que la vista comprobante.html. Es un DOCUMENTO DE DEMOSTRACIÓN: una boleta o factura
 * con validez tributaria solo la emite el comercio con su RUC a través de un operador autorizado por la SUNAT.
 */
@Service
public class ComprobantePdfService {

    /** El PDF generado y el nombre con que se descarga o se adjunta. */
    public record Archivo(String nombre, byte[] contenido) {
    }

    private static final float ANCHO = 226.77f; // 80 mm
    private static final float MARGEN = 14f;
    private static final BigDecimal FACTOR_IGV = new BigDecimal("1.18"); // el precio del plan ya incluye el IGV
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private static final Font MARCA = new Font(Font.TIMES_ROMAN, 15, Font.BOLD);
    private static final Font NEGRITA = new Font(Font.TIMES_ROMAN, 9.5f, Font.BOLD);
    private static final Font TITULO = new Font(Font.TIMES_ROMAN, 11, Font.BOLD);
    private static final Font NORMAL = new Font(Font.TIMES_ROMAN, 8.5f, Font.NORMAL);
    private static final Font NORMAL_NEGRITA = new Font(Font.TIMES_ROMAN, 8.5f, Font.BOLD);
    private static final Font IMPORTE = new Font(Font.TIMES_ROMAN, 9, Font.NORMAL);
    private static final Font TOTAL = new Font(Font.TIMES_ROMAN, 9, Font.BOLD);
    private static final Font PIE = new Font(Font.TIMES_ROMAN, 8, Font.NORMAL);
    private static final Font PIE_NEGRITA = new Font(Font.TIMES_ROMAN, 8, Font.BOLD);
    private static final Font PIE_CURSIVA = new Font(Font.TIMES_ROMAN, 7.5f, Font.ITALIC);

    private final PagoRepository pagos;
    private final String ruc;

    public ComprobantePdfService(PagoRepository pagos, @Value("${COMERCIO_RUC:}") String ruc) {
        this.pagos = pagos;
        this.ruc = ruc;
    }

    /** Nombre del archivo, como en LegadoSeguro JS: Boleta_B001-00000001.pdf o Factura_F001-00000001.pdf. */
    public static String nombreArchivo(Pago p) {
        return (esFactura(p) ? "Factura_" : "Boleta_") + SuscripcionService.comprobante(p) + ".pdf";
    }

    /** Genera el comprobante de un pago buscándolo por su id (la validación de dueño la hace quien llama). */
    @Transactional(readOnly = true)
    public Archivo generar(Integer idPago) {
        Pago p = pagos.findById(idPago).orElseThrow(() -> new ReglaNegocioException("No encontramos ese pago"));
        return generar(p);
    }

    /** Genera el comprobante de un pago aprobado. */
    public Archivo generar(Pago p) {
        if (!"COMPLETADO".equals(p.getEstado()) || p.getSerie() == null) {
            throw new ReglaNegocioException("Solo los pagos aprobados tienen comprobante");
        }
        boolean factura = esFactura(p);
        String titulo = factura ? "FACTURA ELECTRÓNICA" : "BOLETA DE VENTA ELECTRÓNICA";
        String numero = SuscripcionService.comprobante(p);
        BigDecimal total = p.getMonto();
        BigDecimal subtotal = total.divide(FACTOR_IGV, 2, RoundingMode.HALF_UP);
        BigDecimal igv = total.subtract(subtotal);
        Usuario u = p.getSuscripcion().getUsuario();
        String cliente = factura ? StringUtils.defaultString(p.getRazonSocial())
                : (StringUtils.defaultString(u.getApellidos()) + " " + StringUtils.defaultString(u.getNombres())).trim().toUpperCase();
        String documento = factura ? "RUC: " + StringUtils.defaultString(p.getRucCliente()) : "DNI: " + StringUtils.defaultString(u.getDni());
        String tarjeta = (StringUtils.defaultString(p.getMarca()) + " " + StringUtils.defaultString(p.getTarjetaEnmascarada())).trim();
        String plan = StringUtils.defaultString(p.getSuscripcion().getPlan().getNombre()).toUpperCase();

        // Todo el ticket es una tabla de dos columnas (texto e importe) con ancho fijo de 80 mm
        PdfPTable t = new PdfPTable(new float[] {62f, 38f});
        t.setHorizontalAlignment(Element.ALIGN_CENTER);

        centro(t, "LEGADOSEGURO", MARCA);
        centro(t, "Proyecto académico UTP", NEGRITA);
        centro(t, "R.U.C.: " + (StringUtils.isBlank(ruc) ? "por definir" : ruc.trim()), TITULO);
        espacio(t, 8);
        centro(t, titulo, TITULO);
        centro(t, numero, TITULO);
        espacio(t, 6);

        linea(t, "Tipo de transacción: AL CONTADO (TARJETA)", NORMAL);
        linea(t, "Fecha de emisión: " + (p.getFechaPago() == null ? "" : p.getFechaPago().format(FECHA)), NORMAL);
        linea(t, "Cliente: " + cliente, NORMAL);
        linea(t, documento, NORMAL);
        linea(t, "Pedido: " + (p.getNumeroPedido() == null ? "" : p.getNumeroPedido()), NORMAL);
        linea(t, "Autorización: " + StringUtils.defaultString(p.getCodigoAutorizacion()), NORMAL);
        linea(t, "Tarjeta: " + tarjeta, NORMAL);
        separador(t);

        fila(t, "CANT.   DESCRIPCIÓN", "IMPORTE", NORMAL_NEGRITA);
        fila(t, "1   SUSCRIPCIÓN PLAN " + plan + " (1 MES)", "S/ " + total.toPlainString(), NORMAL);
        separador(t);

        fila(t, "SUB TOTAL", subtotal.toPlainString(), IMPORTE);
        fila(t, "IGV (18.00)%", igv.toPlainString(), IMPORTE);
        fila(t, "TOTAL S/", total.toPlainString(), TOTAL);
        separador(t);

        centro(t, "DOCUMENTO DE DEMOSTRACIÓN", PIE_NEGRITA);
        centro(t, "Ambiente de pruebas: no se cobró dinero real y este documento no tiene validez tributaria.", PIE_CURSIVA);
        centro(t, "LIMA - Perú", PIE);

        // Con el ancho fijo se conoce la altura de cada fila: la página mide justo lo que ocupa el ticket
        t.setTotalWidth(ANCHO - 2 * MARGEN);
        t.setLockedWidth(true);
        float alto = 0;
        for (int i = 0; i < t.size(); i++) {
            alto += t.getRowHeight(i);
        }

        Document doc = new Document(new Rectangle(ANCHO, alto + 2 * MARGEN + 12), MARGEN, MARGEN, MARGEN, MARGEN);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try {
            PdfWriter.getInstance(doc, salida);
            doc.addTitle(titulo + " " + numero);
            doc.addAuthor("LegadoSeguro");
            doc.open();
            doc.add(t);
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el comprobante en PDF", e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
        return new Archivo(nombreArchivo(p), salida.toByteArray());
    }

    private static boolean esFactura(Pago p) {
        return "F001".equals(p.getSerie()) || (p.getSerie() == null && "FACTURA".equals(p.getTipoComprobante()));
    }

    private static PdfPCell celda(String texto, Font fuente, int alineacion, int columnas) {
        PdfPCell c = new PdfPCell(new Phrase(texto, fuente));
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(alineacion);
        c.setColspan(columnas);
        c.setPadding(0);
        c.setPaddingBottom(2.5f);
        return c;
    }

    private static void centro(PdfPTable t, String texto, Font fuente) {
        t.addCell(celda(texto, fuente, Element.ALIGN_CENTER, 2));
    }

    private static void linea(PdfPTable t, String texto, Font fuente) {
        t.addCell(celda(texto, fuente, Element.ALIGN_LEFT, 2));
    }

    private static void fila(PdfPTable t, String izquierda, String derecha, Font fuente) {
        t.addCell(celda(izquierda, fuente, Element.ALIGN_LEFT, 1));
        t.addCell(celda(derecha, fuente, Element.ALIGN_RIGHT, 1));
    }

    private static void espacio(PdfPTable t, float alto) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setColspan(2);
        c.setFixedHeight(alto);
        t.addCell(c);
    }

    /** Línea divisoria del ticket (equivale a la fila de «=» del comprobante de JS). */
    private static void separador(PdfPTable t) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderWidthBottom(0.6f);
        c.setColspan(2);
        c.setFixedHeight(4);
        t.addCell(c);
        espacio(t, 4);
    }
}
