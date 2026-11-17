package ventcontrol;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.awt.Component;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Exporta una tabla simple (informe) a Excel (.xlsx, escrito a mano como el resto del sistema) o a PDF (iText).
 * Los números van como números en Excel (se pueden sumar y ordenar) y con separador de miles en el PDF.
 */
final class TablaExport {

    /** Contenido de un informe. */
    static final class Tabla {

        String titulo = "";
        String subtitulo = "";
        String hoja = "Informe";
        String[] cabecera = new String[0];
        /** Anchos relativos de columna (para Excel y PDF); null = automático. */
        double[] anchos;
        /** Cada fila: String o Number por celda. */
        final List<Object[]> filas = new ArrayList<Object[]>();
        /** Fila de totales (null o vacía = sin totales); las celdas sin total van en null. */
        Object[] totales;
    }

    private TablaExport() {
    }

    private static final DecimalFormatSymbols SIMBOLOS = new DecimalFormatSymbols(new Locale("es", "PY"));
    private static final DecimalFormat MILES = new DecimalFormat("#,##0", SIMBOLOS);
    private static final DecimalFormat DEC = new DecimalFormat("#,##0.##", SIMBOLOS);

    static String texto(Object o) {
        if (o == null) {
            return "";
        }
        if (o instanceof Number) {
            double d = ((Number) o).doubleValue();
            return d == Math.rint(d) ? MILES.format(d) : DEC.format(d);
        }
        return o.toString();
    }

    // ------------------------------------------------------------------ Excel

    private static String esc(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '&') {
                sb.append("&amp;");
            } else if (ch == '<') {
                sb.append("&lt;");
            } else if (ch == '>') {
                sb.append("&gt;");
            } else if (ch == '"') {
                sb.append("&quot;");
            } else if (ch == '\t' || ch == '\n' || ch == '\r' || ch >= ' ') {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static String col(int i) {
        String s = "";
        int n = i;
        do {
            s = (char) ('A' + n % 26) + s;
            n = n / 26 - 1;
        } while (n >= 0);
        return s;
    }

    private static void celda(StringBuilder sb, int c, int r, Object v, int estiloTexto, int estiloEntero, int estiloDec) {
        if (v == null) {
            sb.append("<c r=\"").append(col(c)).append(r).append("\" s=\"").append(estiloTexto).append("\"/>");
        } else if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            boolean entero = d == Math.rint(d);
            sb.append("<c r=\"").append(col(c)).append(r).append("\" s=\"").append(entero ? estiloEntero : estiloDec).append("\"><v>")
                    .append(new java.math.BigDecimal(d).setScale(entero ? 0 : 3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString())
                    .append("</v></c>");
        } else {
            sb.append("<c r=\"").append(col(c)).append(r).append("\" s=\"").append(estiloTexto)
                    .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(esc(v.toString())).append("</t></is></c>");
        }
    }

    private static String estilos() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.##\"/></numFmts>"
                + "<fonts count=\"5\">"
                + "<font><sz val=\"10\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"16\"/><color rgb=\"FF102C48\"/><name val=\"Calibri\"/></font>"
                + "<font><sz val=\"10\"/><color rgb=\"FF606A76\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"10\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"10\"/><color rgb=\"FF102C48\"/><name val=\"Calibri\"/></font>"
                + "</fonts>"
                + "<fills count=\"4\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF102C48\"/></patternFill></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE5F2FD\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"2\"><border><left/><right/><top/><bottom/><diagonal/></border>"
                + "<border><left style=\"thin\"><color rgb=\"FFD6DBE2\"/></left><right style=\"thin\"><color rgb=\"FFD6DBE2\"/></right>"
                + "<top style=\"thin\"><color rgb=\"FFD6DBE2\"/></top><bottom style=\"thin\"><color rgb=\"FFD6DBE2\"/></bottom><diagonal/></border></borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"9\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"3\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"3\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"4\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"3\" fontId=\"4\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\"/>"
                + "</cellXfs>"
                + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
    }

    private static void agregar(ZipOutputStream zip, String nombre, String contenido) throws IOException {
        zip.putNextEntry(new ZipEntry(nombre));
        zip.write(contenido.getBytes("UTF-8"));
        zip.closeEntry();
    }

    static void escribirExcel(File destino, Tabla t) throws IOException {
        int n = t.cabecera.length;
        final int cabFila = 4;
        int primera = cabFila + 1;
        int ultima = primera + Math.max(t.filas.size(), 1) - 1;
        double[] ancho = new double[n];
        for (int i = 0; i < n; i++) {
            ancho[i] = t.anchos != null && i < t.anchos.length ? t.anchos[i] : Math.max(10, t.cabecera[i].length() + 3);
        }
        StringBuilder sh = new StringBuilder();
        sh.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
                .append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>")
                .append("<sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\"><pane ySplit=\"").append(cabFila)
                .append("\" topLeftCell=\"A").append(primera).append("\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
                .append("<sheetFormatPr defaultRowHeight=\"15\"/><cols>");
        for (int i = 0; i < n; i++) {
            sh.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1).append("\" width=\"").append(ancho[i]).append("\" customWidth=\"1\"/>");
        }
        sh.append("</cols><sheetData>");
        sh.append("<row r=\"1\" ht=\"24\" customHeight=\"1\">");
        celda(sh, 0, 1, t.titulo, 1, 1, 1);
        sh.append("</row><row r=\"2\">");
        celda(sh, 0, 2, t.subtitulo, 2, 2, 2);
        sh.append("</row><row r=\"").append(cabFila).append("\" ht=\"22\" customHeight=\"1\">");
        for (int i = 0; i < n; i++) {
            celda(sh, i, cabFila, t.cabecera[i], 3, 3, 3);
        }
        sh.append("</row>");
        int r = primera;
        for (Object[] f : t.filas) {
            sh.append("<row r=\"").append(r).append("\">");
            for (int i = 0; i < n; i++) {
                celda(sh, i, r, i < f.length ? f[i] : null, 4, 5, 6);
            }
            sh.append("</row>");
            r++;
        }
        if (t.totales != null && t.totales.length > 0) {
            sh.append("<row r=\"").append(r).append("\">");
            for (int i = 0; i < n; i++) {
                celda(sh, i, r, i < t.totales.length ? t.totales[i] : null, 7, 8, 8);
            }
            sh.append("</row>");
        }
        sh.append("</sheetData>");
        if (!t.filas.isEmpty()) {
            sh.append("<autoFilter ref=\"A").append(cabFila).append(":").append(col(n - 1)).append(ultima).append("\"/>");
        }
        sh.append("<pageMargins left=\"0.5\" right=\"0.5\" top=\"0.6\" bottom=\"0.6\" header=\"0.3\" footer=\"0.3\"/>");
        sh.append("<pageSetup orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/>");
        sh.append("</worksheet>");

        String hoja = esc(t.hoja.length() > 28 ? t.hoja.substring(0, 28) : t.hoja);
        String libro = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<sheets><sheet name=\"" + hoja + "\" sheetId=\"1\" r:id=\"rId1\"/></sheets>"
                + "</workbook>";
        String relsLibro = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                + "</Relationships>";
        String rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
        String tipos = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
                + "</Types>";
        ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(destino));
        try {
            agregar(zip, "[Content_Types].xml", tipos);
            agregar(zip, "_rels/.rels", rels);
            agregar(zip, "xl/workbook.xml", libro);
            agregar(zip, "xl/_rels/workbook.xml.rels", relsLibro);
            agregar(zip, "xl/styles.xml", estilos());
            agregar(zip, "xl/worksheets/sheet1.xml", sh.toString());
        } finally {
            zip.close();
        }
    }

    // ------------------------------------------------------------------ PDF

    private static final Color NAVY = new Color(16, 44, 72);
    private static final Color AZUL = new Color(0, 132, 190);
    private static final Color GRIS = new Color(96, 106, 118);
    private static final Color ZEBRA = new Color(246, 248, 251);
    private static final Color BORDE = new Color(214, 219, 226);
    private static final Color TOTAL = new Color(229, 242, 253);

    /** Pie de página: fecha de emisión y número de página. */
    private static final class Pie extends PdfPageEventHelper {

        private final BaseFont bf;
        private final String izq;

        Pie(BaseFont bf, String izq) {
            this.bf = bf;
            this.izq = izq;
        }

        @Override
        public void onEndPage(PdfWriter w, Document d) {
            PdfContentByte cb = w.getDirectContent();
            cb.beginText();
            cb.setFontAndSize(bf, 8);
            cb.setColorFill(GRIS);
            cb.showTextAligned(Element.ALIGN_LEFT, izq, d.left(), d.bottom() - 18, 0);
            cb.showTextAligned(Element.ALIGN_RIGHT, "Página " + w.getPageNumber(), d.right(), d.bottom() - 18, 0);
            cb.endText();
        }
    }

    static void escribirPdf(File destino, Tabla t) throws Exception {
        BaseFont bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        BaseFont bfB = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        Font txt = new Font(bf, 8.5f, Font.NORMAL, Color.BLACK);
        Font txtB = new Font(bfB, 8.5f, Font.NORMAL, NAVY);
        Font cab = new Font(bfB, 8.5f, Font.NORMAL, Color.WHITE);
        Document doc = new Document(PageSize.A4.rotate(), 32, 32, 30, 46);
        PdfWriter w = PdfWriter.getInstance(doc, new FileOutputStream(destino));
        w.setPageEvent(new Pie(bf, "Emitido el " + new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date()) + "  ·  " + t.titulo));
        doc.open();

        PdfPTable banda = new PdfPTable(1);
        banda.setWidthPercentage(100);
        PdfPCell b = new PdfPCell();
        b.setBackgroundColor(NAVY);
        b.setBorder(Rectangle.BOTTOM);
        b.setBorderColor(AZUL);
        b.setBorderWidthBottom(3f);
        b.setPadding(10);
        b.addElement(new Paragraph(t.titulo.toUpperCase(), new Font(bfB, 14, Font.NORMAL, Color.WHITE)));
        b.addElement(new Paragraph(t.subtitulo, new Font(bf, 8.5f, Font.NORMAL, new Color(170, 192, 214))));
        banda.addCell(b);
        doc.add(banda);
        doc.add(new Paragraph(" ", new Font(bf, 6)));

        int n = t.cabecera.length;
        PdfPTable tab = new PdfPTable(n);
        tab.setWidthPercentage(100);
        if (t.anchos != null && t.anchos.length == n) {
            float[] a = new float[n];
            for (int i = 0; i < n; i++) {
                a[i] = (float) t.anchos[i];
            }
            tab.setWidths(a);
        }
        tab.setHeaderRows(1);
        for (int i = 0; i < n; i++) {
            PdfPCell c = new PdfPCell(new Phrase(t.cabecera[i], cab));
            c.setBackgroundColor(NAVY);
            c.setBorderColor(NAVY);
            c.setPadding(5);
            c.setHorizontalAlignment(esNumerica(t, i) ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            tab.addCell(c);
        }
        int k = 0;
        for (Object[] f : t.filas) {
            for (int i = 0; i < n; i++) {
                Object v = i < f.length ? f[i] : null;
                PdfPCell c = new PdfPCell(new Phrase(texto(v), txt));
                c.setBorderColor(BORDE);
                c.setPadding(4);
                c.setBackgroundColor(k % 2 == 0 ? Color.WHITE : ZEBRA);
                c.setHorizontalAlignment(v instanceof Number ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                tab.addCell(c);
            }
            k++;
        }
        if (t.totales != null && t.totales.length > 0) {
            for (int i = 0; i < n; i++) {
                Object v = i < t.totales.length ? t.totales[i] : null;
                PdfPCell c = new PdfPCell(new Phrase(texto(v), txtB));
                c.setBorderColor(BORDE);
                c.setPadding(5);
                c.setBackgroundColor(TOTAL);
                c.setHorizontalAlignment(v instanceof Number ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                tab.addCell(c);
            }
        }
        if (t.filas.isEmpty()) {
            PdfPCell c = new PdfPCell(new Phrase("Sin datos para mostrar.", txt));
            c.setColspan(n);
            c.setPadding(10);
            tab.addCell(c);
        }
        doc.add(tab);
        doc.close();
    }

    private static boolean esNumerica(Tabla t, int col) {
        for (Object[] f : t.filas) {
            if (col < f.length && f[col] != null) {
                return f[col] instanceof Number;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ interfaz

    private static File carpeta() {
        File docs = new File(System.getProperty("user.home"), "Documents");
        return docs.isDirectory() ? docs : new File(System.getProperty("user.home"));
    }

    /** Pide dónde guardar, genera el libro de Excel y lo abre. */
    static void exportarExcel(Component padre, Tabla t, String nombreBase) {
        JFileChooser fc = new JFileChooser();
        fc.setCurrentDirectory(carpeta());
        fc.setDialogTitle("Guardar informe en Excel");
        fc.setFileFilter(new FileNameExtensionFilter("Libro de Excel (*.xlsx)", "xlsx"));
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), nombreBase + "_" + new SimpleDateFormat("yyyyMMdd_HHmm").format(new Date()) + ".xlsx"));
        if (fc.showSaveDialog(padre) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".xlsx")) {
            f = new File(f.getParentFile(), f.getName() + ".xlsx");
        }
        if (f.exists() && JOptionPane.showConfirmDialog(padre, "El archivo ya existe. ¿Desea reemplazarlo?", "Exportar a Excel",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            escribirExcel(f, t);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(padre, "No se pudo exportar a Excel:\n" + ex.getMessage(), "Exportar a Excel", JOptionPane.ERROR_MESSAGE);
            return;
        }
        abrir(padre, f);
    }

    /** Genera el PDF en un archivo temporal y lo abre con el visor del equipo. */
    static void exportarPdf(Component padre, Tabla t, String nombreBase) {
        try {
            File f = File.createTempFile(nombreBase + "_", ".pdf");
            f.deleteOnExit();
            escribirPdf(f, t);
            abrir(padre, f);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(padre, "No se pudo generar el PDF:\n" + ex.getMessage(), "Exportar a PDF", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void abrir(Component padre, File f) {
        try {
            java.awt.Desktop.getDesktop().open(f);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(padre, "El archivo se guardó en:\n" + f.getAbsolutePath(), "Documento", JOptionPane.INFORMATION_MESSAGE);
        }
    }
}
