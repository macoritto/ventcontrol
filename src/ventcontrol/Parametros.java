package ventcontrol;

import claseConectar.conectar;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

/**
 * Parámetros del sistema guardados en la tabla {@code parametro}: datos de la empresa, logo, formato de moneda,
 * impuestos, timbrado y otros. Los lee el menú, los reportes y las pantallas. La clase es pública y sus métodos estáticos
 * no lanzan excepciones: los reportes (.jrxml) la llaman directamente, por ejemplo {@code ventcontrol.Parametros.empresaNombre()}.
 * <p>
 * Si la base no responde, devuelven los valores por defecto para que nunca falle un menú ni un reporte.
 */
public class Parametros {

    // ------------------------------------------------------------------ claves
    public static final String EMPRESA_NOMBRE = "empresa.nombre";
    public static final String EMPRESA_RUC = "empresa.ruc";
    public static final String EMPRESA_DIRECCION = "empresa.direccion";
    public static final String EMPRESA_CIUDAD = "empresa.ciudad";
    public static final String EMPRESA_TELEFONO = "empresa.telefono";
    public static final String EMPRESA_CORREO = "empresa.correo";
    public static final String EMPRESA_LEMA = "empresa.lema";
    public static final String MONEDA_NOMBRE = "moneda.nombre";
    public static final String MONEDA_SIMBOLO = "moneda.simbolo";
    public static final String MONEDA_DECIMALES = "moneda.decimales";
    public static final String TICKET_PIE = "ticket.pie";
    public static final String IVA_TASA1 = "iva.tasa1";
    public static final String IVA_TASA2 = "iva.tasa2";
    public static final String VENTAS_DIAS_CREDITO = "ventas.dias_credito";
    public static final String STOCK_MINIMO = "stock.minimo";
    public static final String TIMBRADO_NUMERO = "timbrado.numero";
    public static final String TIMBRADO_DESDE = "timbrado.vigencia_desde";
    public static final String TIMBRADO_HASTA = "timbrado.vigencia_hasta";
    public static final String TIMBRADO_ESTABLECIMIENTO = "timbrado.establecimiento";
    public static final String TIMBRADO_PUNTO = "timbrado.punto_expedicion";
    /** "SI" o "NO": si la empresa trabaja con varias sucursales (ver {@link Sucursales}). */
    public static final String SUCURSALES_MANEJA = Sucursales.CLAVE;
    public static final String TALLER_COMISIONES = OrdenesDb.PARAM_COMISIONES;
    /** Clave de la fila que guarda la imagen del logo (columna imagen). */
    static final String LOGO = "empresa.logo";

    /** Un parámetro: clave, grupo (pestaña), texto para mostrar y valor inicial. */
    static final class Def {

        final String clave, grupo, etiqueta, defecto;

        Def(String clave, String grupo, String etiqueta, String defecto) {
            this.clave = clave;
            this.grupo = grupo;
            this.etiqueta = etiqueta;
            this.defecto = defecto;
        }
    }

    private static final Map<String, Def> CATALOGO = new LinkedHashMap<String, Def>();

    private static void d(String clave, String grupo, String etiqueta, String defecto) {
        CATALOGO.put(clave, new Def(clave, grupo, etiqueta, defecto));
    }

    static {
        String g = "Empresa";
        d(EMPRESA_NOMBRE, g, "Nombre de la empresa", "MACO ELECTRONICOS");
        d(EMPRESA_RUC, g, "RUC", "");
        d(EMPRESA_DIRECCION, g, "Dirección", "RUTA PYA. 03 KM 226");
        d(EMPRESA_CIUDAD, g, "Ciudad / país", "YASY KAÑY - PY");
        d(EMPRESA_TELEFONO, g, "Teléfono", "0984-276-120");
        d(EMPRESA_CORREO, g, "Correo electrónico", "albertomacoritto1@hotmail.com");
        d(EMPRESA_LEMA, g, "Lema o slogan (opcional)", "");
        g = "Moneda y formato";
        d(MONEDA_NOMBRE, g, "Nombre de la moneda", "Guaraníes");
        d(MONEDA_SIMBOLO, g, "Símbolo", "Gs.");
        d(MONEDA_DECIMALES, g, "Decimales", "0");
        d(TICKET_PIE, g, "Mensaje al pie de tickets", "GRACIAS POR SU PREFERENCIA!!");
        g = "Ventas e impuestos";
        d(IVA_TASA1, g, "IVA reducido (%)", "5");
        d(IVA_TASA2, g, "IVA general (%)", "10");
        d(VENTAS_DIAS_CREDITO, g, "Días de crédito por defecto", "30");
        d(STOCK_MINIMO, g, "Stock mínimo para alertas", "5");
        g = "Timbrado";
        d(TIMBRADO_NUMERO, g, "Número de timbrado", "");
        d(TIMBRADO_DESDE, g, "Vigencia desde (dd/mm/aaaa)", "");
        d(TIMBRADO_HASTA, g, "Vigencia hasta (dd/mm/aaaa)", "");
        d(TIMBRADO_ESTABLECIMIENTO, g, "Establecimiento", "001");
        d(TIMBRADO_PUNTO, g, "Punto de expedición", "001");
        g = "Sucursales";
        d(SUCURSALES_MANEJA, g, "Manejar varias sucursales", "NO");
        g = "Taller y gomería";
        d(TALLER_COMISIONES, g, "Pagar comisiones por mano de obra", "NO");
    }

    private Parametros() {
    }

    /** Parámetros agrupados por pestaña, en el orden del catálogo. */
    static Map<String, List<Def>> porGrupo() {
        Map<String, List<Def>> m = new LinkedHashMap<String, List<Def>>();
        for (Def x : CATALOGO.values()) {
            List<Def> l = m.get(x.grupo);
            if (l == null) {
                l = new ArrayList<Def>();
                m.put(x.grupo, l);
            }
            l.add(x);
        }
        return m;
    }

    static Def definicion(String clave) {
        return CATALOGO.get(clave);
    }

    // ------------------------------------------------------------------ caché

    private static final long VIGENCIA_MS = 60 * 1000L;
    private static Map<String, String> cache = new HashMap<String, String>();
    private static byte[] logoBytes;
    private static Image logoImagen;
    private static long cargadoEn;
    private static boolean esquemaListo;
    private static boolean cargaEnCurso;

    /** Lee la tabla y reemplaza la caché. Nunca lanza excepciones. */
    public static synchronized void recargar() {
        if (cargaEnCurso) {
            return;
        }
        cargaEnCurso = true;
        Connection cn = null;
        try {
            asegurarEsquema();
            cn = new conectar().conexion();
            PreparedStatement ps = cn.prepareStatement("SELECT clave, valor, imagen FROM parametro");
            ResultSet rs = ps.executeQuery();
            Map<String, String> nuevo = new HashMap<String, String>();
            byte[] logo = null;
            while (rs.next()) {
                String clave = rs.getString(1);
                if (clave == null) {
                    continue;
                }
                clave = clave.trim();
                String v = rs.getString(2);
                nuevo.put(clave, v == null ? "" : v);
                if (LOGO.equals(clave)) {
                    logo = rs.getBytes(3);
                }
            }
            rs.close();
            ps.close();
            cache = nuevo;
            if (!sonIguales(logo, logoBytes)) {
                logoBytes = logo;
                logoImagen = null;
            }
        } catch (Exception e) {
            java.util.logging.Logger.getLogger(Parametros.class.getName()).log(java.util.logging.Level.WARNING,
                    "No se pudieron leer los parámetros; se usan los valores por defecto.", e);
        } finally {
            cargadoEn = System.currentTimeMillis();
            cargaEnCurso = false;
            if (cn != null) {
                try {
                    cn.close();
                } catch (SQLException ignorada) {
                    // nada
                }
            }
        }
    }

    private static boolean sonIguales(byte[] a, byte[] b) {
        return java.util.Arrays.equals(a, b);
    }

    private static synchronized void asegurar() {
        if (System.currentTimeMillis() - cargadoEn > VIGENCIA_MS) {
            recargar();
        }
    }

    /** Crea la tabla y carga los valores iniciales que falten (los que ya existen no se tocan). */
    static synchronized void asegurarEsquema() throws SQLException {
        if (esquemaListo) {
            return;
        }
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            PreparedStatement ps = cn.prepareStatement("CREATE TABLE IF NOT EXISTS parametro ("
                    + "clave varchar(80) PRIMARY KEY, "
                    + "valor text, "
                    + "imagen bytea, "
                    + "usuariomodificacion varchar(60), "
                    + "fechamodificacion timestamp)");
            ps.executeUpdate();
            ps.close();
            for (Def x : CATALOGO.values()) {
                PreparedStatement ins = cn.prepareStatement("INSERT INTO parametro (clave, valor, fechamodificacion) "
                        + "SELECT ?, ?, now() WHERE NOT EXISTS (SELECT 1 FROM parametro WHERE clave = ?)");
                ins.setString(1, x.clave);
                ins.setString(2, x.defecto);
                ins.setString(3, x.clave);
                ins.executeUpdate();
                ins.close();
            }
            PreparedStatement logo = cn.prepareStatement("INSERT INTO parametro (clave, valor, fechamodificacion) "
                    + "SELECT ?, '', now() WHERE NOT EXISTS (SELECT 1 FROM parametro WHERE clave = ?)");
            logo.setString(1, LOGO);
            logo.setString(2, LOGO);
            logo.executeUpdate();
            logo.close();
            cn.commit();
            esquemaListo = true;
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorada) {
                // nada
            }
            throw e;
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorada) {
                // nada
            }
        }
    }

    // ------------------------------------------------------------------ lectura

    /** Valor de un parámetro; si no existe o está vacío en la base, el valor por defecto del catálogo. Nunca null. */
    public static String get(String clave) {
        String propio = Sucursales.sobreescribir(clave);
        if (propio != null) {
            return propio;
        }
        return getEmpresa(clave);
    }

    /** Igual que {@link #get} pero siempre el valor de la empresa (sin los datos propios de la sucursal activa). */
    public static String getEmpresa(String clave) {
        asegurar();
        String v = cache.get(clave);
        if (v == null) {
            Def x = CATALOGO.get(clave);
            return x == null ? "" : x.defecto;
        }
        return v;
    }

    public static int getInt(String clave, int porDefecto) {
        try {
            return Integer.parseInt(get(clave).trim());
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    public static double getDouble(String clave, double porDefecto) {
        try {
            return Double.parseDouble(get(clave).trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    // atajos para los reportes y las pantallas
    public static String empresaNombre() {
        return get(EMPRESA_NOMBRE).trim();
    }

    public static String empresaRuc() {
        return get(EMPRESA_RUC).trim();
    }

    public static String empresaDireccion() {
        return get(EMPRESA_DIRECCION).trim();
    }

    public static String empresaCiudad() {
        return get(EMPRESA_CIUDAD).trim();
    }

    public static String empresaTelefono() {
        return get(EMPRESA_TELEFONO).trim();
    }

    public static String empresaCorreo() {
        return get(EMPRESA_CORREO).trim();
    }

    public static String empresaLema() {
        return get(EMPRESA_LEMA).trim();
    }

    /** "TELEF.: 0984-..." o vacío si no hay teléfono. */
    public static String lineaTelefono() {
        String t = empresaTelefono();
        return t.length() == 0 ? "" : "TELEF.: " + t;
    }

    /** "CORREO: ..." o vacío si no hay correo. */
    public static String lineaCorreo() {
        String c = empresaCorreo();
        return c.length() == 0 ? "" : "CORREO: " + c;
    }

    /** "RUC: ..." o vacío si no hay RUC. */
    public static String lineaRuc() {
        String r = empresaRuc();
        return r.length() == 0 ? "" : "RUC: " + r;
    }

    public static String ticketPie() {
        return get(TICKET_PIE).trim();
    }

    public static String monedaSimbolo() {
        return get(MONEDA_SIMBOLO).trim();
    }

    public static int stockMinimo() {
        return Math.max(0, getInt(STOCK_MINIMO, 5));
    }

    /** Importe con separador de miles, los decimales configurados y el símbolo de la moneda (ej. "Gs. 1.250.000"). */
    public static String formatoMonto(double v) {
        int dec = Math.max(0, Math.min(4, getInt(MONEDA_DECIMALES, 0)));
        StringBuilder patron = new StringBuilder("#,##0");
        if (dec > 0) {
            patron.append('.');
            for (int i = 0; i < dec; i++) {
                patron.append('0');
            }
        }
        java.text.DecimalFormat df = new java.text.DecimalFormat(patron.toString(),
                new java.text.DecimalFormatSymbols(new java.util.Locale("es", "PY")));
        String s = monedaSimbolo();
        return (s.length() == 0 ? "" : s + " ") + df.format(v);
    }

    // ------------------------------------------------------------------ logo

    /** ¿Hay un logo cargado? */
    public static boolean hayLogo() {
        asegurar();
        return logoBytes != null && logoBytes.length > 0;
    }

    /** Imagen del logo, o null si no hay (los reportes ocultan la imagen en ese caso). */
    public static synchronized Image logo() {
        asegurar();
        if (logoBytes == null || logoBytes.length == 0) {
            return null;
        }
        if (logoImagen == null) {
            try {
                logoImagen = ImageIO.read(new ByteArrayInputStream(logoBytes));
            } catch (Exception e) {
                logoImagen = null;
            }
        }
        return logoImagen;
    }

    /** Logo reducido para pantalla (cabe en el cuadrado indicado, sin deformarse); null si no hay logo. */
    static ImageIcon logoIcono(int maximo) {
        Image img = logo();
        if (img == null) {
            return null;
        }
        return new ImageIcon(escalar(img, maximo, maximo));
    }

    /** Escala una imagen para que quepa en ancho x alto manteniendo la proporción (con buena calidad). */
    static BufferedImage escalar(Image src, int maxAncho, int maxAlto) {
        int w = src.getWidth(null), h = src.getHeight(null);
        if (w <= 0 || h <= 0) {
            return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        }
        double f = Math.min(maxAncho / (double) w, maxAlto / (double) h);
        int nw = Math.max(1, (int) Math.round(w * f)), nh = Math.max(1, (int) Math.round(h * f));
        BufferedImage cur = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = cur.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        // reducción en pasos para que quede nítida
        while (w > nw * 2 || h > nh * 2) {
            int pw = Math.max(nw, w / 2), ph = Math.max(nh, h / 2);
            cur = paso(cur, pw, ph);
            w = pw;
            h = ph;
        }
        return paso(cur, nw, nh);
    }

    private static BufferedImage paso(BufferedImage src, int w, int h) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    // ------------------------------------------------------------------ escritura

    /**
     * Guarda los valores indicados (clave → valor). Si {@code cambiaLogo} es true, también reemplaza el logo
     * ({@code logoPng} null = quitarlo).
     */
    static void guardar(Map<String, String> valores, boolean cambiaLogo, byte[] logoPng, String usuario) throws SQLException {
        asegurarEsquema();
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            for (Map.Entry<String, String> e : valores.entrySet()) {
                upsert(cn, e.getKey(), e.getValue(), usuario);
            }
            if (cambiaLogo) {
                PreparedStatement ps = cn.prepareStatement("UPDATE parametro SET imagen = ?, usuariomodificacion = ?, fechamodificacion = now() WHERE clave = ?");
                ps.setBytes(1, logoPng);
                ps.setString(2, usuario == null ? "" : usuario);
                ps.setString(3, LOGO);
                if (ps.executeUpdate() == 0) {
                    ps.close();
                    PreparedStatement ins = cn.prepareStatement("INSERT INTO parametro (clave, valor, imagen, usuariomodificacion, fechamodificacion) VALUES (?, '', ?, ?, now())");
                    ins.setString(1, LOGO);
                    ins.setBytes(2, logoPng);
                    ins.setString(3, usuario == null ? "" : usuario);
                    ins.executeUpdate();
                    ins.close();
                } else {
                    ps.close();
                }
            }
            cn.commit();
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorada) {
                // nada
            }
            throw e;
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorada) {
                // nada
            }
        }
        recargar();
    }

    private static void upsert(Connection cn, String clave, String valor, String usuario) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("UPDATE parametro SET valor = ?, usuariomodificacion = ?, fechamodificacion = now() WHERE clave = ?");
        ps.setString(1, valor == null ? "" : valor);
        ps.setString(2, usuario == null ? "" : usuario);
        ps.setString(3, clave);
        int n = ps.executeUpdate();
        ps.close();
        if (n == 0) {
            PreparedStatement ins = cn.prepareStatement("INSERT INTO parametro (clave, valor, usuariomodificacion, fechamodificacion) VALUES (?, ?, ?, now())");
            ins.setString(1, clave);
            ins.setString(2, valor == null ? "" : valor);
            ins.setString(3, usuario == null ? "" : usuario);
            ins.executeUpdate();
            ins.close();
        }
    }

    /** Claves del catálogo (para validar). */
    static List<String> claves() {
        return Collections.unmodifiableList(new ArrayList<String>(CATALOGO.keySet()));
    }
}
