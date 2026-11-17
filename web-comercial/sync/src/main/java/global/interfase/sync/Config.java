package global.interfase.sync;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** Configuración del sincronizador (archivo sync.properties junto al jar). */
final class Config {

    final String localUrl;
    final String localUsuario;
    final String localClave;
    final String apiUrl;
    final String apiClave;
    final int intervaloMinutos;
    final int loteProductos;
    final File archivoLog;

    private Config(Properties p) {
        localUrl = req(p, "local.url");
        localUsuario = req(p, "local.usuario");
        localClave = p.getProperty("local.clave", "");
        String u = req(p, "api.url");
        apiUrl = u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
        apiClave = req(p, "api.clave");
        if (apiClave.length() < 20) {
            throw new IllegalArgumentException("api.clave es muy corta (mínimo 20 caracteres)");
        }
        intervaloMinutos = Math.max(1, entero(p, "intervalo.minutos", 15));
        loteProductos = Math.max(1, Math.min(500, entero(p, "lote.productos", 100)));
        archivoLog = new File(p.getProperty("log.archivo", "sync.log"));
    }

    static Config cargar(File f) throws IOException {
        if (!f.isFile()) {
            throw new IOException("No encuentro el archivo de configuración: " + f.getAbsolutePath());
        }
        Properties p = new Properties();
        InputStream in = new FileInputStream(f);
        try {
            p.load(new java.io.InputStreamReader(in, "UTF-8"));
        } finally {
            in.close();
        }
        return new Config(p);
    }

    private static String req(Properties p, String k) {
        String v = p.getProperty(k);
        if (v == null || v.trim().isEmpty()) {
            throw new IllegalArgumentException("Falta '" + k + "' en la configuración");
        }
        return v.trim();
    }

    private static int entero(Properties p, String k, int def) {
        try {
            return Integer.parseInt(p.getProperty(k, String.valueOf(def)).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
