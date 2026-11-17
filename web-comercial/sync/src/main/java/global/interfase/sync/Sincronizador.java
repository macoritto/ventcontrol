package global.interfase.sync;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Copia el catálogo publicable del sistema del local (vista public.producto_web) a la web. Solo manda lo que cambió:
 * compara una huella de cada producto con la que ya tiene la nube.
 */
final class Sincronizador {

    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern MILES = Pattern.compile("^\\d{1,3}(\\.\\d{3})+(,\\d+)?$");

    static final class Resumen {
        int leidos;
        int cambiados;
        int imagenesSubidas;
        int ocultados;
        int imagenesBorradas;

        @Override
        public String toString() {
            return leidos + " productos publicables, " + cambiados + " nuevos o modificados, " + imagenesSubidas
                    + " fotos subidas, " + ocultados + " ocultados, " + imagenesBorradas + " fotos sin uso borradas";
        }
    }

    private static final class Prod {
        String codigo, nombre, descripcion, unidad, codigoBarras, marca, tipo, imagenHash, huella;
        long precio;
        boolean disponible;

        Map<String, Object> json() {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("codigo", codigo);
            m.put("nombre", nombre);
            m.put("descripcion", descripcion);
            m.put("precio", precio);
            m.put("disponible", disponible);
            m.put("unidad", unidad);
            m.put("codigoBarras", codigoBarras);
            m.put("marca", marca);
            m.put("tipo", tipo);
            m.put("imagenHash", imagenHash);
            m.put("huella", huella);
            return m;
        }
    }

    private final Config cfg;
    private final Api api;

    Sincronizador(Config cfg) {
        this.cfg = cfg;
        this.api = new Api(cfg.apiUrl, cfg.apiClave);
    }

    Resumen ejecutar() throws Exception {
        Resumen r = new Resumen();
        DriverManager.setLoginTimeout(15);
        Connection cn = DriverManager.getConnection(cfg.localUrl, cfg.localUsuario, cfg.localClave);
        try {
            List<Prod> prods = leerLocal(cn);
            r.leidos = prods.size();
            if (prods.isEmpty()) {
                throw new IOException("La vista producto_web no devolvió productos: no se toca la web para no vaciarla por error.");
            }

            JsonNode estado = api.get("/api/sync/estado");
            Map<String, String> huellasNube = new LinkedHashMap<String, String>();
            Iterator<Map.Entry<String, JsonNode>> it = estado.get("huellas").fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                huellasNube.put(e.getKey(), e.getValue().asText());
            }
            Set<String> imagenesNube = new HashSet<String>();
            for (JsonNode n : estado.get("imagenes")) {
                imagenesNube.add(n.asText());
            }

            List<Prod> cambios = new ArrayList<Prod>();
            for (Prod p : prods) {
                if (!p.huella.equals(huellasNube.get(p.codigo))) {
                    cambios.add(p);
                }
            }
            r.cambiados = cambios.size();

            // 1) fotos que la nube todavía no tiene (de cualquier producto publicable)
            Set<String> hashes = new LinkedHashSet<String>();
            for (Prod p : prods) {
                if (p.imagenHash != null) {
                    hashes.add(p.imagenHash);
                }
            }
            for (String h : hashes) {
                boolean falta = !imagenesNube.contains(h + "/grande") || !imagenesNube.contains(h + "/mini");
                if (falta && subirFoto(cn, h)) {
                    r.imagenesSubidas++;
                }
            }

            // 2) productos nuevos o cambiados, por lotes
            for (int i = 0; i < cambios.size(); i += cfg.loteProductos) {
                List<Map<String, Object>> lote = new ArrayList<Map<String, Object>>();
                for (Prod p : cambios.subList(i, Math.min(cambios.size(), i + cfg.loteProductos))) {
                    lote.add(p.json());
                }
                api.post("/api/sync/productos", lote);
            }

            // 3) ocultar lo que ya no está publicado
            List<String> vigentes = new ArrayList<String>();
            for (Prod p : prods) {
                vigentes.add(p.codigo);
            }
            JsonNode cierre = api.post("/api/sync/cerrar", vigentes);
            r.ocultados = cierre.path("ocultados").asInt();
            r.imagenesBorradas = cierre.path("imagenesBorradas").asInt();
            return r;
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorar) {
                // sin acción
            }
        }
    }

    // ------------------------------------------------------------------ lectura del local

    private List<Prod> leerLocal(Connection cn) throws SQLException {
        Statement st = cn.createStatement();
        try {
            Set<String> cols = new HashSet<String>();
            ResultSet rs0 = st.executeQuery("SELECT * FROM public.producto_web LIMIT 0");
            ResultSetMetaData md = rs0.getMetaData();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                cols.add(md.getColumnLabel(i).toLowerCase());
            }
            rs0.close();
            boolean conHash = cols.contains("imagen_hash");
            if (!conHash) {
                Log.info("Aviso: producto_web no tiene imagen_hash; abrí el sistema actualizado una vez para que la cree. Se sincroniza sin fotos.");
            }
            ResultSet rs = st.executeQuery("SELECT codigo, nombre, descripcion, precio, stock, unidad, codigo_barras, marca, tipo"
                    + (conHash ? ", imagen_hash" : "") + " FROM public.producto_web ORDER BY codigo");
            List<Prod> r = new ArrayList<Prod>();
            while (rs.next()) {
                Prod p = new Prod();
                p.codigo = limpio(rs.getString(1));
                p.nombre = limpio(rs.getString(2));
                if (p.codigo == null || p.nombre == null) {
                    continue;
                }
                p.descripcion = limpio(rs.getString(3));
                p.precio = numero(rs.getString(4));
                p.disponible = numero(rs.getString(5)) > 0;
                p.unidad = limpio(rs.getString(6));
                p.codigoBarras = limpio(rs.getString(7));
                p.marca = limpio(rs.getString(8));
                p.tipo = limpio(rs.getString(9));
                String h = conHash ? limpio(rs.getString(10)) : null;
                p.imagenHash = h != null && HASH.matcher(h).matches() ? h : null;
                p.huella = huella(p);
                r.add(p);
            }
            rs.close();
            return r;
        } finally {
            st.close();
        }
    }

    private boolean subirFoto(Connection cn, String hash) throws SQLException, IOException {
        PreparedStatement ps = cn.prepareStatement("SELECT datos FROM public.producto_imagen WHERE hash = ? LIMIT 1");
        try {
            ps.setString(1, hash);
            ResultSet rs = ps.executeQuery();
            byte[] datos = rs.next() ? rs.getBytes(1) : null;
            rs.close();
            if (datos == null || datos.length == 0) {
                return false;
            }
            byte[] mini;
            try {
                mini = Imagenes.miniatura(datos);
            } catch (IOException e) {
                Log.error("Se omite la foto " + hash.substring(0, 8) + "…", e);
                return false;
            }
            api.putImagen("/api/sync/imagenes/" + hash + "/grande", datos);
            api.putImagen("/api/sync/imagenes/" + hash + "/mini", mini);
            return true;
        } finally {
            ps.close();
        }
    }

    // ------------------------------------------------------------------ utilidades

    static String limpio(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** Número desde texto o numérico: tolera "35000", "35.000", "1.5", "1,5". Vacío o inválido da 0. */
    static long numero(String s) {
        if (s == null) {
            return 0;
        }
        String t = s.trim().replace(" ", "");
        if (t.isEmpty()) {
            return 0;
        }
        if (MILES.matcher(t).matches()) {
            t = t.replace(".", "").replace(',', '.');
        } else {
            t = t.replace(',', '.');
        }
        try {
            return Math.round(Double.parseDouble(t));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String huella(Prod p) {
        String base = String.valueOf(p.codigo) + '\u0001' + p.nombre + '\u0001' + p.descripcion + '\u0001' + p.precio + '\u0001'
                + p.disponible + '\u0001' + p.unidad + '\u0001' + p.codigoBarras + '\u0001' + p.marca + '\u0001' + p.tipo
                + '\u0001' + p.imagenHash;
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(base.getBytes("UTF-8"));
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
