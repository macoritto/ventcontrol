/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package ventcontrol;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.swing.ImageIcon;

/**
 * Utilidades para seleccionar, guardar y previsualizar la imagen de un
 * producto.
 *
 * Las fotos viven en la base de datos (tabla public.producto_imagen, reducidas a {@link #MAX_LADO} px en JPEG), asi
 * que todas las computadoras ven las mismas y entran en el backup. La columna "imagen" de producto sigue guardando
 * el nombre de la foto, que es la clave en esa tabla. La carpeta local "img_productos" quedo como cache: si la foto
 * no esta en la carpeta de esta PC, se baja de la base la primera vez que se muestra.
 *
 * Las fotos que ya estaban en carpetas locales se suben solas a la base (una vez por PC, en segundo plano).
 *
 * @author Usuario
 */
public class ImagenProductoUtil {

    public static final String CARPETA_IMAGENES = "img_productos";

    private static String ultimaCarpeta;

    /**
     * Abre el selector de archivos del sistema (en Windows, el cuadro "Abrir" normal) filtrado a imagenes.
     * @return el archivo elegido, o null si el usuario cancelo.
     */
    public static File elegirImagen(java.awt.Component parent) {
        java.awt.Window ventana = parent == null ? null : javax.swing.SwingUtilities.getWindowAncestor(parent);
        if (ventana == null && parent instanceof java.awt.Window) {
            ventana = (java.awt.Window) parent;
        }
        java.awt.FileDialog dlg;
        String titulo = "Seleccionar imagen del producto";
        if (ventana instanceof java.awt.Dialog) {
            dlg = new java.awt.FileDialog((java.awt.Dialog) ventana, titulo, java.awt.FileDialog.LOAD);
        } else if (ventana instanceof java.awt.Frame) {
            dlg = new java.awt.FileDialog((java.awt.Frame) ventana, titulo, java.awt.FileDialog.LOAD);
        } else {
            dlg = new java.awt.FileDialog((java.awt.Frame) null, titulo, java.awt.FileDialog.LOAD);
        }
        // en Windows este patron funciona como filtro del cuadro; en otros sistemas se ignora y se valida abajo
        dlg.setFile("*.jpg;*.jpeg;*.png;*.gif");
        dlg.setFilenameFilter(new java.io.FilenameFilter() {
            public boolean accept(File dir, String name) {
                return esImagen(name);
            }
        });
        if (ultimaCarpeta != null) {
            dlg.setDirectory(ultimaCarpeta);
        }
        dlg.setVisible(true);
        String nombre = dlg.getFile();
        String carpeta = dlg.getDirectory();
        dlg.dispose();
        if (nombre == null || carpeta == null) {
            return null;
        }
        if (!esImagen(nombre)) {
            javax.swing.JOptionPane.showMessageDialog(parent, "El archivo elegido no es una imagen (jpg, jpeg, png o gif).",
                    "Imagen del producto", javax.swing.JOptionPane.WARNING_MESSAGE);
            return null;
        }
        ultimaCarpeta = carpeta;
        return new File(carpeta, nombre);
    }

    private static boolean esImagen(String nombre) {
        String n = nombre == null ? "" : nombre.toLowerCase();
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".gif");
    }

    /** Lado mas largo, en pixeles, con el que se guarda la foto en la base. */
    public static final int MAX_LADO = 1000;

    private static final Pattern NOMBRE_LOCAL = Pattern.compile("^producto_(.+)_\\d+\\.[A-Za-z]+$");
    private static boolean esquemaListo;
    private static boolean migracionIniciada;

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

    /** Crea la tabla de fotos si no existe (idempotente). Se llama al iniciar y antes de guardar o leer. */
    public static synchronized void asegurarEsquema() throws SQLException {
        if (esquemaListo) {
            return;
        }
        Connection cn = abrir();
        try {
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'producto_imagen'");
            boolean existe = rs.next();
            rs.close();
            if (!existe) {
                st.execute("CREATE TABLE public.producto_imagen ("
                        + "nombre text PRIMARY KEY, "
                        + "codprodu text, "
                        + "tipo text NOT NULL DEFAULT 'image/jpeg', "
                        + "datos bytea NOT NULL, "
                        + "hash text NOT NULL, "
                        + "bytes integer NOT NULL, "
                        + "fecha timestamp NOT NULL DEFAULT now())");
            }
            rs = st.executeQuery("SELECT 1 FROM pg_indexes WHERE schemaname = 'public' AND indexname = 'producto_imagen_cod'");
            boolean idx = rs.next();
            rs.close();
            if (!idx) {
                st.execute("CREATE INDEX producto_imagen_cod ON public.producto_imagen (codprodu)");
            }
            st.close();
            esquemaListo = true;
        } finally {
            cerrar(cn);
        }
    }

    /** Guarda la foto en la base si ese nombre todavia no esta. Devuelve true si la inserto. */
    private static boolean insertar(Connection cn, String nombre, String codprodu, byte[] datos) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("INSERT INTO public.producto_imagen (nombre, codprodu, tipo, datos, hash, bytes) "
                + "SELECT ?, ?, 'image/jpeg', ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM public.producto_imagen WHERE nombre = ?)");
        ps.setString(1, nombre);
        ps.setString(2, codprodu);
        ps.setBytes(3, datos);
        ps.setString(4, hash(datos));
        ps.setInt(5, datos.length);
        ps.setString(6, nombre);
        int n = ps.executeUpdate();
        ps.close();
        return n > 0;
    }

    /** Foto guardada en la base, o null si no esta. */
    public static byte[] descargar(String nombre) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT datos FROM public.producto_imagen WHERE nombre = ?");
            ps.setString(1, nombre);
            ResultSet rs = ps.executeQuery();
            byte[] d = rs.next() ? rs.getBytes(1) : null;
            rs.close();
            ps.close();
            return d;
        } finally {
            cerrar(cn);
        }
    }

    private static String hash(byte[] datos) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(datos);
            StringBuilder sb = new StringBuilder();
            for (byte b : h) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ guardar

    /**
     * Guarda la foto elegida en la base (reducida) y deja una copia en la cache de esta PC. Devuelve el nombre con el
     * que quedo guardada: es lo que se persiste en la columna "imagen" de producto.
     */
    public static String copiarImagen(File origen, String codprodu) throws IOException {
        byte[] datos = reducir(origen);
        String limpio = codprodu == null ? "" : codprodu.replaceAll("[^A-Za-z0-9_-]", "_");
        String nombre = "producto_" + limpio + "_" + System.currentTimeMillis() + ".jpg";
        Connection cn = null;
        try {
            asegurarEsquema();
            cn = abrir();
            insertar(cn, nombre, codprodu, datos);
        } catch (SQLException e) {
            throw new IOException("no se pudo guardar en la base: " + e.getMessage(), e);
        } finally {
            cerrar(cn);
        }
        escribirCache(nombre, datos);
        return nombre;
    }

    private static void escribirCache(String nombre, byte[] datos) {
        try {
            Path carpeta = Paths.get(CARPETA_IMAGENES);
            if (!Files.exists(carpeta)) {
                Files.createDirectories(carpeta);
            }
            Files.write(carpeta.resolve(nombre), datos);
        } catch (IOException e) {
            // la cache es solo una comodidad: si no se puede escribir, se vuelve a pedir a la base
            System.err.println("Imagenes: no se pudo escribir la cache local: " + e.getMessage());
        }
    }

    /** Lee la imagen de un archivo y la deja como JPEG de a lo sumo MAX_LADO px por lado (fondo blanco si tenia transparencia). */
    static byte[] reducir(File f) throws IOException {
        BufferedImage src = leer(f);
        int w = src.getWidth(), h = src.getHeight();
        double k = Math.min(1.0, (double) MAX_LADO / Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * k));
        int nh = Math.max(1, (int) Math.round(h * k));
        BufferedImage cur = src;
        if (cur.getType() != BufferedImage.TYPE_INT_RGB) {
            cur = copiar(cur, w, h);
        }
        // se achica de a mitades para que no quede dentada
        while (cur.getWidth() / 2 >= nw && cur.getHeight() / 2 >= nh) {
            cur = copiar(cur, cur.getWidth() / 2, cur.getHeight() / 2);
        }
        if (cur.getWidth() != nw || cur.getHeight() != nh) {
            cur = copiar(cur, nw, nh);
        }
        return jpeg(cur);
    }

    private static BufferedImage leer(File f) throws IOException {
        BufferedImage img = null;
        try {
            img = ImageIO.read(f);
        } catch (IOException e) {
            img = null;
        } catch (RuntimeException e) {
            img = null;
        }
        if (img == null) {
            // algunos JPEG (por ejemplo CMYK) los lee el toolkit de AWT y no ImageIO
            ImageIcon ic = new ImageIcon(f.getAbsolutePath());
            if (ic.getIconWidth() <= 0 || ic.getIconHeight() <= 0) {
                throw new IOException("el archivo no es una imagen valida");
            }
            img = new BufferedImage(ic.getIconWidth(), ic.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = img.createGraphics();
            g.drawImage(ic.getImage(), 0, 0, null);
            g.dispose();
        }
        return img;
    }

    private static BufferedImage copiar(BufferedImage src, int w, int h) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = dst.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    private static byte[] jpeg(BufferedImage img) throws IOException {
        ImageWriter wr = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            ImageWriteParam p = wr.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(0.85f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ImageOutputStream ios = ImageIO.createImageOutputStream(bos);
            wr.setOutput(ios);
            wr.write(null, new IIOImage(img, null, null), p);
            ios.close();
            return bos.toByteArray();
        } finally {
            wr.dispose();
        }
    }

    // ------------------------------------------------------------------ migracion de las fotos locales

    /**
     * Sube a la base las fotos que esta PC tiene en su carpeta "img_productos" y que todavia no estan, y quita de la
     * base las que ningun producto usa desde hace mas de dos dias (fotos reemplazadas). Corre una sola vez por
     * ejecucion, en segundo plano, y nunca muestra ventanas ni frena el inicio.
     */
    public static synchronized void iniciarMigracion() {
        if (migracionIniciada) {
            return;
        }
        migracionIniciada = true;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    int n = migrarLocales();
                    if (n > 0) {
                        System.err.println("Imagenes: se subieron " + n + " fotos locales a la base.");
                    }
                } catch (Exception e) {
                    System.err.println("Imagenes: no se pudo migrar las fotos locales: " + e.getMessage());
                    migracionIniciada = false; // se reintenta en el proximo inicio de sesion
                }
            }
        }, "imagenes-migracion");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** Hace el trabajo de la migracion; devuelve cuantas fotos subio. */
    static int migrarLocales() throws Exception {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            Set<String> usadas = new HashSet<String>();
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT imagen FROM public.producto WHERE imagen IS NOT NULL AND imagen <> ''");
            while (rs.next()) {
                usadas.add(rs.getString(1));
            }
            rs.close();
            Set<String> enBase = new HashSet<String>();
            rs = st.executeQuery("SELECT nombre FROM public.producto_imagen");
            while (rs.next()) {
                enBase.add(rs.getString(1));
            }
            rs.close();
            int subidas = 0;
            File[] locales = Paths.get(CARPETA_IMAGENES).toFile().listFiles();
            if (locales != null) {
                for (File f : locales) {
                    String nombre = f.getName();
                    if (!f.isFile() || enBase.contains(nombre) || !usadas.contains(nombre)) {
                        continue;
                    }
                    Matcher m = NOMBRE_LOCAL.matcher(nombre);
                    String cod = m.matches() ? m.group(1) : null;
                    try {
                        if (insertar(cn, nombre, cod, reducir(f))) {
                            subidas++;
                        }
                    } catch (IOException e) {
                        System.err.println("Imagenes: se omite " + nombre + ": " + e.getMessage());
                    }
                }
            }
            // fotos reemplazadas: ningun producto las usa. Se esperan dos dias por si alguna esta recien cargada.
            st.executeUpdate("DELETE FROM public.producto_imagen WHERE fecha < now() - interval '2 days' "
                    + "AND NOT EXISTS (SELECT 1 FROM public.producto p WHERE p.imagen = producto_imagen.nombre)");
            st.close();
            return subidas;
        } finally {
            cerrar(cn);
        }
    }

    /**
     * Carga una miniatura ya guardada (por nombre de archivo, dentro de la
     * carpeta de imagenes de la aplicacion) escalada al tamaño dado.
     * @return el icono escalado, o null si no hay imagen o no se encuentra.
     */
    public static ImageIcon cargarMiniatura(String nombreArchivo, int ancho, int alto) {
        if (nombreArchivo == null || nombreArchivo.trim().isEmpty()) {
            return null;
        }
        Path nombreSolo = Paths.get(nombreArchivo.trim()).getFileName();
        if (nombreSolo == null) {
            return null;
        }
        File archivo = Paths.get(CARPETA_IMAGENES).resolve(nombreSolo).toFile();
        if (!archivo.exists()) {
            // la foto se cargo desde otra PC: se baja de la base y queda en la cache de esta
            try {
                byte[] datos = descargar(nombreSolo.toString());
                if (datos == null) {
                    return null;
                }
                escribirCache(nombreSolo.toString(), datos);
                if (!archivo.exists()) {
                    return iconoDesdeBytes(datos, ancho, alto);
                }
            } catch (SQLException e) {
                System.err.println("Imagenes: no se pudo leer la foto de la base: " + e.getMessage());
                return null;
            }
        }
        return cargarMiniaturaDesdeArchivo(archivo, ancho, alto);
    }

    private static ImageIcon iconoDesdeBytes(byte[] datos, int ancho, int alto) {
        try {
            File tmp = File.createTempFile("producto_", ".jpg");
            try {
                Files.write(tmp.toPath(), datos);
                return cargarMiniaturaDesdeArchivo(tmp, ancho, alto);
            } finally {
                tmp.delete();
            }
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Carga una miniatura a partir de un archivo cualquiera (por ejemplo, el
     * que el usuario acaba de elegir, antes de copiarlo a la carpeta de la
     * aplicacion) escalada al tamaño dado.
     * @return el icono escalado, o null si el archivo no existe.
     */
    public static ImageIcon cargarMiniaturaDesdeArchivo(File archivo, int ancho, int alto) {
        if (archivo == null || !archivo.exists()) {
            return null;
        }
        ImageIcon original = new ImageIcon(archivo.getAbsolutePath());
        int ow = original.getIconWidth(), oh = original.getIconHeight();
        if (ow <= 0 || oh <= 0) {
            return null;
        }
        // Se ajusta dentro del recuadro conservando la proporción (antes se deformaba) y sin agrandar de más.
        double factor = Math.min((double) ancho / ow, (double) alto / oh);
        int w = Math.max(1, (int) Math.round(ow * factor));
        int h = Math.max(1, (int) Math.round(oh * factor));
        java.awt.image.BufferedImage dst = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = dst.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(original.getImage(), 0, 0, w, h, null);
        g.dispose();
        return new ImageIcon(dst);
    }
}
