package ventcontrol;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

/**
 * Logos de las marcas, guardados en la base (tabla public.marca_logo, un PNG por marca). Se muestran en la franja
 * "Marcas con las que trabajamos" de la web: el sincronizador los copia a la nube junto con el catálogo.
 *
 * El logo se guarda como PNG con transparencia, sin márgenes vacíos y de a lo sumo {@link #MAX_ANCHO} x {@link #MAX_ALTO} px.
 * La vista public.marca_logo_web (nombre de la marca + imagen) es lo único que lee el usuario de solo lectura de la web.
 */
final class MarcaLogos {

    static final int MAX_ANCHO = 520;
    static final int MAX_ALTO = 180;
    /** La API de la web rechaza logos de más de 512 KB. */
    private static final int MAX_BYTES = 400 * 1024;

    private static boolean esquemaListo;

    private MarcaLogos() {
    }

    static final class Fila {
        final int id;
        final String nombre;
        final byte[] datos;

        Fila(int id, String nombre, byte[] datos) {
            this.id = id;
            this.nombre = nombre;
            this.datos = datos;
        }
    }

    // ------------------------------------------------------------------ base de datos

    private static Connection abrir() throws SQLException {
        try {
            return claseConectar.ConfigConexion.actual().abrirPlano();
        } catch (SQLException e) {
            throw e;
        } catch (Exception e) {
            throw new SQLException(e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    private static void cerrar(Connection cn) {
        if (cn != null) {
            try {
                cn.close();
            } catch (SQLException ignorar) {
                // sin accion
            }
        }
    }

    /** Crea la tabla y la vista si no existen (idempotente). */
    static synchronized void asegurarEsquema() throws SQLException {
        if (esquemaListo) {
            return;
        }
        Connection cn = abrir();
        try {
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'marca_logo'");
            boolean existe = rs.next();
            rs.close();
            if (!existe) {
                st.execute("CREATE TABLE public.marca_logo ("
                        + "id_marca integer PRIMARY KEY, "
                        + "datos bytea NOT NULL, "
                        + "tipo text NOT NULL DEFAULT 'image/png', "
                        + "hash text NOT NULL, "
                        + "fecha timestamp NOT NULL DEFAULT now())");
            }
            st.execute("CREATE OR REPLACE VIEW public.marca_logo_web AS "
                    + "SELECT m.nombre AS nombre, l.datos AS datos FROM public.marca_logo l "
                    + "JOIN public.marca m ON m.id_marca = l.id_marca");
            st.close();
            esquemaListo = true;
        } finally {
            cerrar(cn);
        }
    }

    /** Todas las marcas, con su logo (datos nulos si todavía no tiene). */
    static List<Fila> listar() throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT m.id_marca, m.nombre, l.datos FROM public.marca m "
                    + "LEFT JOIN public.marca_logo l ON l.id_marca = m.id_marca ORDER BY upper(m.nombre)");
            List<Fila> r = new ArrayList<Fila>();
            while (rs.next()) {
                String nombre = rs.getString(2);
                r.add(new Fila(rs.getInt(1), nombre == null ? "" : nombre.trim(), rs.getBytes(3)));
            }
            rs.close();
            st.close();
            return r;
        } finally {
            cerrar(cn);
        }
    }

    /** Logo de una marca (PNG), o null si no tiene. */
    static byte[] obtener(int idMarca) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT datos FROM public.marca_logo WHERE id_marca = ?");
            ps.setInt(1, idMarca);
            ResultSet rs = ps.executeQuery();
            byte[] r = rs.next() ? rs.getBytes(1) : null;
            rs.close();
            ps.close();
            return r;
        } finally {
            cerrar(cn);
        }
    }

    /** Guarda (o cambia) el logo de una marca. */
    static void guardar(int idMarca, byte[] png) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("UPDATE public.marca_logo SET datos = ?, tipo = 'image/png', hash = ?, fecha = now() WHERE id_marca = ?");
            ps.setBytes(1, png);
            ps.setString(2, sha256(png));
            ps.setInt(3, idMarca);
            int n = ps.executeUpdate();
            ps.close();
            if (n == 0) {
                ps = cn.prepareStatement("INSERT INTO public.marca_logo (id_marca, datos, tipo, hash) VALUES (?, ?, 'image/png', ?)");
                ps.setInt(1, idMarca);
                ps.setBytes(2, png);
                ps.setString(3, sha256(png));
                ps.executeUpdate();
                ps.close();
            }
        } finally {
            cerrar(cn);
        }
    }

    static void quitar(int idMarca) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("DELETE FROM public.marca_logo WHERE id_marca = ?");
            ps.setInt(1, idMarca);
            ps.executeUpdate();
            ps.close();
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ imagen

    /** Lee el archivo y lo deja como PNG con transparencia, recortado a su contenido y reducido para la web. */
    static byte[] procesar(File f) throws IOException {
        BufferedImage src = leer(f);
        BufferedImage cur = recortar(aArgb(src));
        double k = Math.min(1.0, Math.min((double) MAX_ANCHO / cur.getWidth(), (double) MAX_ALTO / cur.getHeight()));
        byte[] png = null;
        for (int intento = 0; intento < 6; intento++) {
            int nw = Math.max(1, (int) Math.round(cur.getWidth() * k));
            int nh = Math.max(1, (int) Math.round(cur.getHeight() * k));
            BufferedImage r = reducir(cur, nw, nh);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            if (!ImageIO.write(r, "png", bos)) {
                throw new IOException("no se pudo generar el PNG");
            }
            png = bos.toByteArray();
            if (png.length <= MAX_BYTES) {
                return png;
            }
            k *= 0.75;
        }
        throw new IOException("el logo pesa demasiado aun reducido");
    }

    static BufferedImage leer(File f) throws IOException {
        BufferedImage img = null;
        try {
            img = ImageIO.read(f);
        } catch (IOException e) {
            img = null;
        } catch (RuntimeException e) {
            img = null;
        }
        if (img == null) {
            ImageIcon ic = new ImageIcon(f.getAbsolutePath());
            if (ic.getIconWidth() <= 0 || ic.getIconHeight() <= 0) {
                throw new IOException("el archivo no es una imagen valida");
            }
            img = new BufferedImage(ic.getIconWidth(), ic.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.drawImage(ic.getImage(), 0, 0, null);
            g.dispose();
        }
        return img;
    }

    private static BufferedImage aArgb(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_INT_ARGB) {
            return src;
        }
        BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return dst;
    }

    /**
     * Saca los márgenes vacíos: si la imagen tiene transparencia, los bordes transparentes; si es opaca (JPG, PNG con
     * fondo blanco), los bordes casi blancos. Así todos los logos quedan del mismo "tamaño visual" en la franja.
     */
    static BufferedImage recortar(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        long transparentes = 0;
        for (int i = 0; i < px.length; i++) {
            if (((px[i] >>> 24) & 0xff) < 250) {
                transparentes++;
            }
        }
        boolean conTransparencia = transparentes > px.length / 100;
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = px[y * w + x];
                int a = (p >>> 24) & 0xff;
                boolean contenido;
                if (conTransparencia) {
                    contenido = a > 16;
                } else {
                    int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
                    contenido = a > 16 && (r < 244 || g < 244 || b < 244);
                }
                if (contenido) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < minX || maxY < minY) {
            return img; // imagen vacía o toda blanca: se deja tal cual
        }
        return img.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    /** Achica de a mitades para que no quede dentado. */
    private static BufferedImage reducir(BufferedImage src, int nw, int nh) {
        BufferedImage cur = copiar(src, src.getWidth(), src.getHeight());
        while (cur.getWidth() / 2 >= nw && cur.getHeight() / 2 >= nh) {
            cur = copiar(cur, cur.getWidth() / 2, cur.getHeight() / 2);
        }
        if (cur.getWidth() != nw || cur.getHeight() != nh) {
            cur = copiar(cur, nw, nh);
        }
        return cur;
    }

    private static BufferedImage copiar(BufferedImage src, int w, int h) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    private static String sha256(byte[] datos) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(datos);
            StringBuilder sb = new StringBuilder();
            for (byte b : h) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
