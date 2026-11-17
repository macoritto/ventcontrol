package global.interfase.catalogo;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

/**
 * Servidor de prueba SIN Spring que expone las mismas rutas que los controladores, sobre el mismo CatalogoDao.
 * Sirve para probar el sincronizador y la web sin tener Java/Maven armado. No se despliega.
 * Uso: java ServidorPrueba <jdbcUrl> <usuario> <clave> <puerto> <claveSync>
 */
public class ServidorPrueba {

    static final ObjectMapper JSON = new ObjectMapper();

    public static void main(String[] a) throws Exception {
        final String url = a[0], user = a[1], pass = a[2];
        final String claveSync = a[4];
        DataSource ds = new DataSource() {
            public Connection getConnection() throws SQLException {
                return DriverManager.getConnection(url, user, pass);
            }
            public Connection getConnection(String u, String p) throws SQLException {
                return DriverManager.getConnection(url, u, p);
            }
            public java.io.PrintWriter getLogWriter() { return null; }
            public void setLogWriter(java.io.PrintWriter out) { }
            public void setLoginTimeout(int s) { }
            public int getLoginTimeout() { return 0; }
            public java.util.logging.Logger getParentLogger() { return null; }
            public <T> T unwrap(Class<T> c) throws SQLException { throw new SQLException(); }
            public boolean isWrapperFor(Class<?> c) { return false; }
        };
        try (Connection cn = ds.getConnection()) {
            String sql = new String(ServidorPrueba.class.getResourceAsStream("/schema.sql").readAllBytes(), StandardCharsets.UTF_8);
            for (String s : sql.split(";")) {
                if (!s.replaceAll("--.*", "").isBlank()) {
                    cn.createStatement().execute(s);
                }
            }
        }
        CatalogoDao dao = new CatalogoDao(ds);
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(a[3])), 0);
        srv.createContext("/api", ex -> {
            try {
                ruta(dao, ex, claveSync);
            } catch (Exception e) {
                e.printStackTrace();
                enviar(ex, 500, "application/json", ("{\"error\":\"" + e.getMessage() + "\"}").getBytes(StandardCharsets.UTF_8), null);
            }
        });
        srv.start();
        System.out.println("Servidor de prueba en http://127.0.0.1:" + a[3]);
    }

    static void ruta(CatalogoDao dao, HttpExchange ex, String claveSync) throws Exception {
        String path = ex.getRequestURI().getPath();
        String metodo = ex.getRequestMethod();
        Map<String, String> q = consulta(ex.getRequestURI().getRawQuery());
        if (path.startsWith("/api/sync/")) {
            String k = ex.getRequestHeaders().getFirst("X-Sync-Key");
            if (claveSync.length() < 20) { json(ex, 503, Map.of("error", "no configurada")); return; }
            if (k == null || !MessageDigest.isEqual(k.getBytes(StandardCharsets.UTF_8), claveSync.getBytes(StandardCharsets.UTF_8))) {
                json(ex, 401, Map.of("error", "clave inválida")); return;
            }
            if (path.equals("/api/sync/estado") && metodo.equals("GET")) { json(ex, 200, dao.estado()); return; }
            if (path.startsWith("/api/sync/imagenes/") && metodo.equals("PUT")) {
                String[] p = path.substring("/api/sync/imagenes/".length()).split("/");
                byte[] datos = ex.getRequestBody().readAllBytes();
                if (p.length != 2 || !p[0].matches("[0-9a-f]{64}") || !(p[1].equals("grande") || p[1].equals("mini")) || datos.length == 0) {
                    json(ex, 400, Map.of("error", "imagen inválida")); return;
                }
                dao.guardarImagen(p[0], p[1], datos);
                json(ex, 200, Map.of("guardada", true)); return;
            }
            if (path.equals("/api/sync/productos") && metodo.equals("POST")) {
                List<Modelos.ProductoSync> lote = JSON.readValue(ex.getRequestBody(),
                        JSON.getTypeFactory().constructCollectionType(List.class, Modelos.ProductoSync.class));
                json(ex, 200, Map.of("guardados", dao.guardarProductos(lote))); return;
            }
            if (path.equals("/api/sync/cerrar") && metodo.equals("POST")) {
                List<String> v = JSON.readValue(ex.getRequestBody(),
                        JSON.getTypeFactory().constructCollectionType(List.class, String.class));
                if (v.isEmpty()) { json(ex, 400, Map.of("error", "vacía")); return; }
                json(ex, 200, dao.cerrar(new HashSet<>(v))); return;
            }
            json(ex, 404, Map.of("error", "no existe")); return;
        }
        if (path.equals("/api/productos")) {
            json(ex, 200, dao.buscar(q.get("q"), q.get("tipo"), q.get("marca"), "true".equals(q.get("disponibles")), q.get("orden"),
                    entero(q.get("pagina"), 1), entero(q.get("tam"), 24)));
            return;
        }
        if (path.startsWith("/api/productos/")) {
            var p = dao.producto(URLDecoder.decode(path.substring("/api/productos/".length()), StandardCharsets.UTF_8));
            if (p.isPresent()) { json(ex, 200, p.get()); } else { json(ex, 404, Map.of("error", "no existe")); }
            return;
        }
        if (path.equals("/api/filtros")) { json(ex, 200, dao.filtros()); return; }
        if (path.equals("/api/mapa")) { json(ex, 200, dao.mapa()); return; }
        if (path.equals("/api/salud")) { json(ex, 200, Map.of("estado", "ok")); return; }
        if (path.startsWith("/api/imagenes/")) {
            String[] p = path.substring("/api/imagenes/".length()).split("/");
            var img = p.length == 2 && p[0].matches("[0-9a-f]{64}") ? dao.imagen(p[0], p[1]) : java.util.Optional.<byte[]>empty();
            if (img.isPresent()) { enviar(ex, 200, "image/jpeg", img.get(), "public, max-age=31536000, immutable"); }
            else { json(ex, 404, Map.of("error", "no existe")); }
            return;
        }
        json(ex, 404, Map.of("error", "no existe"));
    }

    static int entero(String s, int def) {
        try { return s == null ? def : Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    static Map<String, String> consulta(String raw) {
        Map<String, String> m = new java.util.HashMap<>();
        if (raw == null) return m;
        for (String par : raw.split("&")) {
            int i = par.indexOf('=');
            if (i > 0) m.put(URLDecoder.decode(par.substring(0, i), StandardCharsets.UTF_8), URLDecoder.decode(par.substring(i + 1), StandardCharsets.UTF_8));
        }
        return m;
    }

    static void json(HttpExchange ex, int cod, Object o) throws IOException {
        enviar(ex, cod, "application/json", JSON.writeValueAsBytes(o), null);
    }

    static void enviar(HttpExchange ex, int cod, String tipo, byte[] b, String cache) throws IOException {
        ex.getResponseHeaders().set("Content-Type", tipo);
        if (cache != null) ex.getResponseHeaders().set("Cache-Control", cache);
        ex.sendResponseHeaders(cod, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }
}
