package claseConectar;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Properties;

/**
 * Datos de conexión a PostgreSQL. Se guardan en un archivo del usuario (en Windows: %APPDATA%\VentControl\conexion.properties) para que
 * cada instalación apunte a su propio servidor sin recompilar. La clave se guarda ofuscada (no en texto plano a simple vista), pero no
 * cifrada de verdad: quien tenga acceso al archivo y a este programa puede recuperarla.
 */
public final class ConfigConexion {

    private static final String LLAVE = "VentControl-cfg-1";
    private static final String PREFIJO = "o1:";

    public String host = "localhost";
    public int puerto = 5432;
    public String base = "ventcontrol";
    public String usuario = "postgres";
    public String clave = "";

    private static ConfigConexion actual;

    public ConfigConexion() {
    }

    public ConfigConexion copia() {
        ConfigConexion c = new ConfigConexion();
        c.host = host;
        c.puerto = puerto;
        c.base = base;
        c.usuario = usuario;
        c.clave = clave;
        return c;
    }

    /** Archivo de configuración (se puede cambiar con -Dventcontrol.config=ruta). */
    public static File archivo() {
        String o = System.getProperty("ventcontrol.config");
        if (o != null && o.length() > 0) {
            return new File(o);
        }
        String app = System.getenv("APPDATA");
        File dir = app != null && app.length() > 0 ? new File(app, "VentControl") : new File(System.getProperty("user.home"), ".ventcontrol");
        return new File(dir, "conexion.properties");
    }

    public static boolean existe() {
        return archivo().isFile();
    }

    /** La configuración en uso (la lee del archivo la primera vez; si no hay archivo, valores por defecto). */
    public static synchronized ConfigConexion actual() {
        if (actual == null) {
            actual = cargar();
        }
        return actual;
    }

    public static synchronized void fijar(ConfigConexion c) {
        actual = c.copia();
    }

    public static ConfigConexion cargar() {
        ConfigConexion c = new ConfigConexion();
        File f = archivo();
        boolean propio = f.isFile();
        if (!propio) {
            // sin configuración del usuario: valores sugeridos por el instalador (sin contraseña), si los hay
            f = porDefecto();
            if (f == null) {
                return c;
            }
        }
        Properties p = new Properties();
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            p.load(in);
        } catch (IOException e) {
            return c;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignorada) {
                    // nada
                }
            }
        }
        c.host = p.getProperty("host", c.host).trim();
        try {
            c.puerto = Integer.parseInt(p.getProperty("puerto", "" + c.puerto).trim());
        } catch (NumberFormatException e) {
            // se queda el valor por defecto
        }
        c.base = p.getProperty("base", c.base).trim();
        c.usuario = p.getProperty("usuario", c.usuario).trim();
        c.clave = propio ? desofuscar(p.getProperty("clave", "")) : "";
        return c;
    }

    /** conexion.default.properties junto al programa: lo deja el instalador con el servidor/puerto elegidos. */
    private static File porDefecto() {
        try {
            File jar = new File(ConfigConexion.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dir = jar.isFile() ? jar.getParentFile() : jar;
            File f = new File(dir, "conexion.default.properties");
            return f.isFile() ? f : null;
        } catch (Exception e) {
            return null;
        }
    }

    public void guardar() throws IOException {
        File f = archivo();
        File dir = f.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("No se pudo crear la carpeta " + dir);
        }
        Properties p = new Properties();
        p.setProperty("host", host);
        p.setProperty("puerto", "" + puerto);
        p.setProperty("base", base);
        p.setProperty("usuario", usuario);
        p.setProperty("clave", ofuscar(clave));
        OutputStream out = null;
        try {
            out = new FileOutputStream(f);
            p.store(out, "VentControl - conexion a PostgreSQL");
        } finally {
            if (out != null) {
                out.close();
            }
        }
    }

    private String hostUrl() {
        String h = host.trim();
        return h.indexOf(':') >= 0 && !h.startsWith("[") ? "[" + h + "]" : h;
    }

    public String url() {
        return "jdbc:postgresql://" + hostUrl() + ":" + puerto + "/" + base;
    }

    /** Conexión a la base "postgres" del mismo servidor (para crear la base de datos). */
    public String urlServidor() {
        return "jdbc:postgresql://" + hostUrl() + ":" + puerto + "/postgres";
    }

    /** Se ejecuta con cada conexión nueva a la base del programa (el módulo de sucursales fija la sucursal de trabajo). */
    public interface Gancho {

        void alConectar(Connection c) throws Exception;
    }

    private static volatile Gancho gancho;

    public static void fijarGancho(Gancho g) {
        gancho = g;
    }

    public Connection abrir() throws Exception {
        Connection c = conectarA(url());
        Gancho g = gancho;
        if (g != null) {
            try {
                g.alConectar(c);
            } catch (Exception e) {
                try {
                    c.close();
                } catch (Exception ignorada) {
                    // nada
                }
                throw e;
            }
        }
        return c;
    }

    /** Conexión sin gancho (sin filtro de sucursal). */
    public Connection abrirPlano() throws Exception {
        return conectarA(url());
    }

    public Connection abrirServidor() throws Exception {
        return conectarA(urlServidor());
    }

    private Connection conectarA(String url) throws Exception {
        Class.forName("org.postgresql.Driver");
        DriverManager.setLoginTimeout(8);
        return DriverManager.getConnection(url, usuario, clave);
    }

    // ------------------------------------------------------------------ ofuscación de la clave

    private static String ofuscar(String s) {
        if (s == null || s.length() == 0) {
            return "";
        }
        try {
            byte[] b = s.getBytes("UTF-8");
            StringBuilder sb = new StringBuilder(PREFIJO);
            for (int i = 0; i < b.length; i++) {
                int v = (b[i] ^ LLAVE.charAt(i % LLAVE.length())) & 0xff;
                sb.append(Character.forDigit(v >> 4, 16)).append(Character.forDigit(v & 15, 16));
            }
            return sb.toString();
        } catch (java.io.UnsupportedEncodingException e) {
            return s;
        }
    }

    private static String desofuscar(String s) {
        if (s == null || !s.startsWith(PREFIJO)) {
            return s == null ? "" : s;
        }
        String h = s.substring(PREFIJO.length());
        byte[] b = new byte[h.length() / 2];
        for (int i = 0; i < b.length; i++) {
            int v = (Character.digit(h.charAt(2 * i), 16) << 4) | Character.digit(h.charAt(2 * i + 1), 16);
            b[i] = (byte) (v ^ LLAVE.charAt(i % LLAVE.length()));
        }
        try {
            return new String(b, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            return "";
        }
    }
}
