package ventcontrol;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;

/**
 * Pedidos de la tienda online. El sistema consulta a la web cada 30 segundos, baja los pedidos que ya están pagados y los
 * guarda en las tablas pedido_web y pedido_web_item. Desde el gestor se marca cómo va cada envío (nuevo, preparado, enviado,
 * entregado o cancelado) y ese estado se informa a la web, para que el cliente lo vea en su pedido.
 *
 * Es solo un gestor de envíos: no registra la venta ni descuenta stock.
 */
final class PedidosWeb {

    static final String NUEVO = "NUEVO", PREPARADO = "PREPARADO", ENVIADO = "ENVIADO", ENTREGADO = "ENTREGADO", CANCELADO = "CANCELADO";
    static final String[] ESTADOS = {NUEVO, PREPARADO, ENVIADO, ENTREGADO, CANCELADO};

    /** Un producto del pedido. */
    static final class Linea {
        String codigo, nombre;
        int cantidad;
        long precio, subtotal;
    }

    /** Un pedido pagado en la web. */
    static final class Pedido {
        long id, numeroWeb;
        Timestamp pagado, recibido;
        String nombre, documento, telefono, email, entrega, ciudad, direccion, referencia, notas, estado, guia;
        long subtotal, envio, total;
        final List<Linea> lineas = new ArrayList<Linea>();

        boolean esEnvio() {
            return "envio".equals(entrega);
        }
    }

    /** Lo que se hace cuando llegan pedidos nuevos (se llama en el hilo de pantalla). */
    interface AlNuevos {
        void nuevos(List<Pedido> pedidos);
    }

    private static final long INTERVALO_SEG = 30;
    private static boolean listo;
    private static ScheduledExecutorService reloj;
    private static volatile Runnable alCambiar;
    private static volatile AlNuevos alNuevos;
    private static volatile String ultimoError = "";
    private static long ultimoAvisado;

    private PedidosWeb() {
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

    static synchronized void asegurarEsquema() throws SQLException {
        if (listo) {
            return;
        }
        Connection cn = abrir();
        try {
            Statement st = cn.createStatement();
            st.execute("CREATE TABLE IF NOT EXISTS public.pedido_web_param (clave varchar(40) PRIMARY KEY, valor varchar(300))");
            st.execute("CREATE TABLE IF NOT EXISTS public.pedido_web (id serial PRIMARY KEY, numero_web bigint NOT NULL UNIQUE, "
                    + "token varchar(40), pagado_en timestamp, recibido timestamp NOT NULL DEFAULT now(), cliente varchar(150), "
                    + "documento varchar(30), telefono varchar(30), email varchar(150), entrega varchar(10) NOT NULL, ciudad varchar(100), "
                    + "direccion varchar(250), referencia varchar(250), notas varchar(400), subtotal bigint NOT NULL DEFAULT 0, "
                    + "envio bigint NOT NULL DEFAULT 0, total bigint NOT NULL DEFAULT 0, estado varchar(12) NOT NULL DEFAULT 'NUEVO', "
                    + "guia varchar(80), pendiente_nube boolean NOT NULL DEFAULT false, actualizado timestamp NOT NULL DEFAULT now(), "
                    + "usuario_id integer)");
            st.execute("CREATE TABLE IF NOT EXISTS public.pedido_web_item (pedido_id integer NOT NULL "
                    + "REFERENCES public.pedido_web(id) ON DELETE CASCADE, codigo varchar(80), nombre varchar(250), "
                    + "cantidad integer NOT NULL, precio_unit bigint NOT NULL DEFAULT 0, subtotal bigint NOT NULL DEFAULT 0)");
            st.close();
            listo = true;
        } finally {
            cerrar(cn);
        }
    }

    private static void cerrar(Connection cn) {
        try {
            if (cn != null) {
                cn.close();
            }
        } catch (SQLException ignorada) {
            // nada que hacer
        }
    }

    // ------------------------------------------------------------------ conexión con la web

    static String param(String clave) {
        try {
            asegurarEsquema();
            Connection cn = abrir();
            try {
                PreparedStatement ps = cn.prepareStatement("SELECT valor FROM public.pedido_web_param WHERE clave = ?");
                ps.setString(1, clave);
                ResultSet rs = ps.executeQuery();
                String v = rs.next() ? rs.getString(1) : "";
                rs.close();
                ps.close();
                return v == null ? "" : v.trim();
            } finally {
                cerrar(cn);
            }
        } catch (SQLException e) {
            return "";
        }
    }

    static String urlApi() {
        String u = param("api_url");
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }

    static String claveApi() {
        return param("api_clave");
    }

    static boolean configurado() {
        return !urlApi().isEmpty() && !claveApi().isEmpty();
    }

    static void guardarConexion(String url, String clave) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            fijarParam(cn, "api_url", url.trim());
            fijarParam(cn, "api_clave", clave.trim());
        } finally {
            cerrar(cn);
        }
    }

    private static void fijarParam(Connection cn, String clave, String valor) throws SQLException {
        PreparedStatement up = cn.prepareStatement("UPDATE public.pedido_web_param SET valor = ? WHERE clave = ?");
        up.setString(1, valor);
        up.setString(2, clave);
        int n = up.executeUpdate();
        up.close();
        if (n == 0) {
            PreparedStatement in = cn.prepareStatement("INSERT INTO public.pedido_web_param (clave, valor) VALUES (?, ?)");
            in.setString(1, clave);
            in.setString(2, valor);
            in.executeUpdate();
            in.close();
        }
    }

    static String ultimoError() {
        return ultimoError;
    }

    /** Llama a la web. Devuelve el cuerpo de la respuesta o lanza IOException con un mensaje que se pueda mostrar. */
    private static String pedir(String metodo, String url, String clave, String cuerpo) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod(metodo);
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setRequestProperty("X-Sync-Key", clave);
            c.setRequestProperty("Accept", "application/json");
            if (cuerpo != null) {
                byte[] datos = cuerpo.getBytes("UTF-8");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                c.setFixedLengthStreamingMode(datos.length);
                OutputStream os = c.getOutputStream();
                os.write(datos);
                os.close();
            }
            int codigo = c.getResponseCode();
            InputStream is = codigo >= 400 ? c.getErrorStream() : c.getInputStream();
            String texto = is == null ? "" : leer(is);
            if (codigo == 401) {
                throw new IOException("La web rechazó la clave (401). Revise la clave del sincronizador.");
            }
            if (codigo == 503) {
                throw new IOException("La web no tiene configurada la clave de sincronización (503).");
            }
            if (codigo >= 400) {
                throw new HttpError(codigo, "La web respondió " + codigo + (texto.length() > 0 && texto.length() < 200 ? ": " + texto : ""));
            }
            return texto;
        } finally {
            c.disconnect();
        }
    }

    /** Error HTTP con su código, para distinguir "no existe" (404) de una caída. */
    private static final class HttpError extends IOException {
        final int codigo;

        HttpError(int codigo, String mensaje) {
            super(mensaje);
            this.codigo = codigo;
        }
    }

    private static String leer(InputStream is) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) > 0) {
            bo.write(buf, 0, n);
        }
        is.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    /** Prueba la conexión con la web sin guardar nada. Devuelve un mensaje: "OK ..." o el motivo del problema. */
    static String probar(String url, String clave) {
        String u = url.trim();
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            return "La dirección tiene que empezar con https:// (por ejemplo https://www.macocar.com.py).";
        }
        try {
            Object r = MiniJson.leer(pedir("GET", u + "/api/sync/pedidos/nuevos", clave.trim(), null));
            int n = r instanceof List ? ((List<?>) r).size() : 0;
            return "OK: conectado a la tienda. Pedidos pagados esperando para bajar: " + n + ".";
        } catch (Exception e) {
            return "No se pudo conectar: " + (e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    // ------------------------------------------------------------------ bajar pedidos y subir estados

    private static String texto(Map<?, ?> m, String k) {
        Object o = m.get(k);
        return o == null ? "" : o.toString();
    }

    private static long entero(Map<?, ?> m, String k) {
        Object o = m.get(k);
        return o instanceof Number ? ((Number) o).longValue() : 0L;
    }

    /** Baja los pedidos pagados nuevos. Devuelve cuántos guardó, o -1 si todavía no está configurada la conexión. */
    static int descargar() throws Exception {
        String url = urlApi(), clave = claveApi();
        if (url.isEmpty() || clave.isEmpty()) {
            return -1;
        }
        asegurarEsquema();
        Object r = MiniJson.leer(pedir("GET", url + "/api/sync/pedidos/nuevos", clave, null));
        int nuevos = 0;
        if (r instanceof List) {
            for (Object o : (List<?>) r) {
                Map<?, ?> m = (Map<?, ?>) o;
                if (guardarSiEsNuevo(m)) {
                    nuevos++;
                }
                // se avisa a la web que ya lo tenemos (si falla, en la próxima vuelta se vuelve a intentar sin duplicar)
                try {
                    pedir("POST", url + "/api/sync/pedidos/" + entero(m, "numero") + "/sincronizado", clave, "{}");
                } catch (IOException e) {
                    System.err.println("Pedidos web: no se pudo confirmar el pedido " + entero(m, "numero") + ": " + e.getMessage());
                }
            }
        }
        subirEstados(url, clave);
        return nuevos;
    }

    private static boolean guardarSiEsNuevo(Map<?, ?> m) throws SQLException {
        long numero = entero(m, "numero");
        Connection cn = abrir();
        try {
            cn.setAutoCommit(false);
            PreparedStatement ya = cn.prepareStatement("SELECT 1 FROM public.pedido_web WHERE numero_web = ?");
            ya.setLong(1, numero);
            ResultSet rs = ya.executeQuery();
            boolean existe = rs.next();
            rs.close();
            ya.close();
            if (existe) {
                cn.rollback();
                return false;
            }
            Map<?, ?> cli = m.get("cliente") instanceof Map ? (Map<?, ?>) m.get("cliente") : new java.util.HashMap<Object, Object>();
            Map<?, ?> ent = m.get("entrega") instanceof Map ? (Map<?, ?>) m.get("entrega") : new java.util.HashMap<Object, Object>();
            PreparedStatement ps = cn.prepareStatement("INSERT INTO public.pedido_web (numero_web, token, pagado_en, cliente, documento, "
                    + "telefono, email, entrega, ciudad, direccion, referencia, notas, subtotal, envio, total) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
            int k = 1;
            ps.setLong(k++, numero);
            ps.setString(k++, texto(m, "token"));
            String pagado = texto(m, "pagadoEn");
            Timestamp tp;
            try {
                tp = pagado.length() >= 16 ? Timestamp.valueOf(pagado.substring(0, 16) + ":00") : new Timestamp(System.currentTimeMillis());
            } catch (IllegalArgumentException e) {
                tp = new Timestamp(System.currentTimeMillis());
            }
            ps.setTimestamp(k++, tp);
            ps.setString(k++, texto(cli, "nombre"));
            ps.setString(k++, texto(cli, "documento"));
            ps.setString(k++, texto(cli, "telefono"));
            ps.setString(k++, texto(cli, "email"));
            ps.setString(k++, "envio".equals(texto(ent, "tipo")) ? "envio" : "retiro");
            ps.setString(k++, texto(ent, "ciudad"));
            ps.setString(k++, texto(ent, "direccion"));
            ps.setString(k++, texto(ent, "referencia"));
            ps.setString(k++, texto(m, "notas"));
            ps.setLong(k++, entero(m, "subtotal"));
            ps.setLong(k++, entero(m, "envio"));
            ps.setLong(k, entero(m, "total"));
            ps.executeUpdate();
            ps.close();
            PreparedStatement qi = cn.prepareStatement("SELECT id FROM public.pedido_web WHERE numero_web = ?");
            qi.setLong(1, numero);
            ResultSet gk = qi.executeQuery();
            gk.next();
            long id = gk.getLong(1);
            gk.close();
            qi.close();
            if (m.get("lineas") instanceof List) {
                PreparedStatement li = cn.prepareStatement("INSERT INTO public.pedido_web_item (pedido_id, codigo, nombre, cantidad, "
                        + "precio_unit, subtotal) VALUES (?, ?, ?, ?, ?, ?)");
                for (Object o : (List<?>) m.get("lineas")) {
                    Map<?, ?> l = (Map<?, ?>) o;
                    li.setLong(1, id);
                    li.setString(2, texto(l, "codigo"));
                    li.setString(3, texto(l, "nombre"));
                    li.setInt(4, (int) entero(l, "cantidad"));
                    li.setLong(5, entero(l, "precioUnit"));
                    li.setLong(6, entero(l, "subtotal"));
                    li.addBatch();
                }
                li.executeBatch();
                li.close();
            }
            cn.commit();
            return true;
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorada) {
                // sigue el error original
            }
            if ("23505".equals(e.getSQLState())) {
                return false; // otra PC lo guardó al mismo tiempo
            }
            throw e;
        } finally {
            cerrar(cn);
        }
    }

    /** Informa a la web los cambios de estado que todavía no subieron. */
    private static void subirEstados(String url, String clave) throws SQLException {
        List<Object[]> pendientes = new ArrayList<Object[]>();
        Connection cn = abrir();
        try {
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT id, numero_web, estado, guia FROM public.pedido_web WHERE pendiente_nube");
            while (rs.next()) {
                pendientes.add(new Object[]{rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4)});
            }
            rs.close();
            st.close();
            for (Object[] p : pendientes) {
                String cuerpo = "{\"despacho\":" + MiniJson.comillas(((String) p[2]).toLowerCase()) + ",\"guia\":"
                        + MiniJson.comillas(p[3] == null ? "" : (String) p[3]) + "}";
                boolean hecho = false;
                try {
                    pedir("POST", url + "/api/sync/pedidos/" + p[1] + "/despacho", clave, cuerpo);
                    hecho = true;
                } catch (HttpError e) {
                    hecho = e.codigo == 404; // la web no lo tiene como pagado: no hay nada que informar
                } catch (IOException e) {
                    System.err.println("Pedidos web: no se pudo informar el estado del pedido " + p[1] + ": " + e.getMessage());
                }
                if (hecho) {
                    PreparedStatement ps = cn.prepareStatement("UPDATE public.pedido_web SET pendiente_nube = false WHERE id = ? "
                            + "AND estado = ? AND COALESCE(guia, '') = ?");
                    ps.setLong(1, (Long) p[0]);
                    ps.setString(2, (String) p[2]);
                    ps.setString(3, p[3] == null ? "" : (String) p[3]);
                    ps.executeUpdate();
                    ps.close();
                }
            }
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ consultas y cambios

    private static final String COLUMNAS = "id, numero_web, pagado_en, recibido, cliente, documento, telefono, email, entrega, ciudad, "
            + "direccion, referencia, notas, subtotal, envio, total, estado, guia";

    private static Pedido leerPedido(ResultSet rs) throws SQLException {
        Pedido p = new Pedido();
        p.id = rs.getLong(1);
        p.numeroWeb = rs.getLong(2);
        p.pagado = rs.getTimestamp(3);
        p.recibido = rs.getTimestamp(4);
        p.nombre = rs.getString(5);
        p.documento = rs.getString(6);
        p.telefono = rs.getString(7);
        p.email = rs.getString(8);
        p.entrega = rs.getString(9);
        p.ciudad = rs.getString(10);
        p.direccion = rs.getString(11);
        p.referencia = rs.getString(12);
        p.notas = rs.getString(13);
        p.subtotal = rs.getLong(14);
        p.envio = rs.getLong(15);
        p.total = rs.getLong(16);
        p.estado = rs.getString(17);
        p.guia = rs.getString(18);
        return p;
    }

    private static void cargarLineas(Connection cn, List<Pedido> lista) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("SELECT codigo, nombre, cantidad, precio_unit, subtotal FROM public.pedido_web_item "
                + "WHERE pedido_id = ? ORDER BY nombre");
        for (Pedido p : lista) {
            ps.setLong(1, p.id);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Linea l = new Linea();
                l.codigo = rs.getString(1);
                l.nombre = rs.getString(2);
                l.cantidad = rs.getInt(3);
                l.precio = rs.getLong(4);
                l.subtotal = rs.getLong(5);
                p.lineas.add(l);
            }
            rs.close();
        }
        ps.close();
    }

    /** Pedidos del estado indicado (o todos si es null), los más nuevos primero. */
    static List<Pedido> listar(String estado) throws SQLException {
        asegurarEsquema();
        List<Pedido> r = new ArrayList<Pedido>();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT " + COLUMNAS + " FROM public.pedido_web"
                    + (estado == null ? "" : " WHERE estado = ?") + " ORDER BY id DESC LIMIT 500");
            if (estado != null) {
                ps.setString(1, estado);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                r.add(leerPedido(rs));
            }
            rs.close();
            ps.close();
            cargarLineas(cn, r);
        } finally {
            cerrar(cn);
        }
        return r;
    }

    /** Cantidad de pedidos por estado (para los contadores del gestor y del botón). */
    static java.util.Map<String, Integer> contar() throws SQLException {
        asegurarEsquema();
        java.util.Map<String, Integer> r = new java.util.HashMap<String, Integer>();
        Connection cn = abrir();
        try {
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT estado, count(*) FROM public.pedido_web GROUP BY estado");
            while (rs.next()) {
                r.put(rs.getString(1), rs.getInt(2));
            }
            rs.close();
            st.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    static int sinAtender() {
        try {
            Integer n = contar().get(NUEVO);
            return n == null ? 0 : n;
        } catch (SQLException e) {
            return 0;
        }
    }

    /** Cambia el estado de un pedido y lo deja marcado para informarlo a la web. */
    static void cambiarEstado(long id, String estado, String guia, int usuarioId) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("UPDATE public.pedido_web SET estado = ?, guia = ?, pendiente_nube = true, "
                    + "actualizado = now(), usuario_id = ? WHERE id = ?");
            ps.setString(1, estado);
            ps.setString(2, guia == null || guia.trim().isEmpty() ? null : guia.trim());
            ps.setInt(3, usuarioId);
            ps.setLong(4, id);
            ps.executeUpdate();
            ps.close();
        } finally {
            cerrar(cn);
        }
        sincronizarYa();
    }

    /** Baja pedidos y sube estados ahora mismo, en segundo plano. */
    static void sincronizarYa() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                vuelta();
            }
        }, "pedidos-web-ya");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ textos

    /** Cómo se llama el estado según sea envío o retiro. */
    static String etiqueta(String estado, boolean envio) {
        if (PREPARADO.equals(estado)) {
            return "Preparado";
        }
        if (ENVIADO.equals(estado)) {
            return envio ? "Enviado" : "Listo para retirar";
        }
        if (ENTREGADO.equals(estado)) {
            return envio ? "Entregado" : "Retirado";
        }
        if (CANCELADO.equals(estado)) {
            return "Cancelado";
        }
        return "Nuevo";
    }

    static String gs(long v) {
        return UiCaja.monto(v) + " Gs.";
    }

    /** Los datos para pegar en el courier o en un mensaje. */
    static String textoEnvio(Pedido p) {
        StringBuilder sb = new StringBuilder();
        sb.append("PEDIDO WEB N.º ").append(p.numeroWeb).append(p.esEnvio() ? " - ENVÍO" : " - RETIRO EN EL LOCAL").append('\n');
        sb.append("Nombre: ").append(p.nombre).append('\n');
        sb.append("CI/RUC: ").append(p.documento).append('\n');
        sb.append("Teléfono: ").append(p.telefono).append('\n');
        if (p.esEnvio()) {
            sb.append("Ciudad: ").append(p.ciudad).append('\n');
            sb.append("Dirección: ").append(p.direccion).append('\n');
            if (p.referencia != null && p.referencia.length() > 0) {
                sb.append("Referencia: ").append(p.referencia).append('\n');
            }
        }
        if (p.notas != null && p.notas.length() > 0) {
            sb.append("Notas: ").append(p.notas).append('\n');
        }
        sb.append("Contenido:\n");
        for (Linea l : p.lineas) {
            sb.append("  ").append(l.cantidad).append(" x ").append(l.nombre).append(" (cód. ").append(l.codigo).append(")\n");
        }
        sb.append("Total pagado: ").append(gs(p.total));
        return sb.toString();
    }

    // ------------------------------------------------------------------ revisión automática

    /**
     * Arranca la revisión automática: unos segundos después de iniciar y luego cada 30 segundos baja los pedidos nuevos.
     * {@code cambio} refresca el contador y {@code nuevos} muestra la alerta. Al iniciar, avisa también de los pedidos que
     * todavía están en estado Nuevo (quedaron sin atender).
     */
    static synchronized void iniciarProgramador(Runnable cambio, AlNuevos nuevos) {
        detener();
        alCambiar = cambio;
        alNuevos = nuevos;
        ultimoAvisado = 0;
        reloj = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "pedidos-web");
                t.setDaemon(true);
                return t;
            }
        });
        reloj.scheduleWithFixedDelay(new Runnable() {
            public void run() {
                vuelta();
            }
        }, 4, INTERVALO_SEG, TimeUnit.SECONDS);
    }

    static synchronized void detener() {
        if (reloj != null) {
            reloj.shutdownNow();
            reloj = null;
        }
        alCambiar = null;
        alNuevos = null;
    }

    /** Una vuelta: baja lo nuevo, sube los estados y avisa a la pantalla. */
    private static void vuelta() {
        try {
            if (descargar() >= 0) {
                ultimoError = "";
            }
        } catch (Throwable e) {
            ultimoError = e.getMessage() == null ? e.toString() : e.getMessage();
            System.err.println("Pedidos web: " + ultimoError);
        }
        final List<Pedido> aviso = pedidosParaAvisar();
        final Runnable c = alCambiar;
        final AlNuevos n = alNuevos;
        if (c != null) {
            SwingUtilities.invokeLater(c);
        }
        if (n != null && !aviso.isEmpty()) {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() {
                    n.nuevos(aviso);
                }
            });
        }
    }

    /** Pedidos en estado Nuevo que esta PC todavía no mostró en una alerta. */
    private static synchronized List<Pedido> pedidosParaAvisar() {
        List<Pedido> r = new ArrayList<Pedido>();
        try {
            asegurarEsquema();
            Connection cn = abrir();
            try {
                PreparedStatement ps = cn.prepareStatement("SELECT " + COLUMNAS + " FROM public.pedido_web WHERE estado = 'NUEVO' "
                        + "AND id > ? ORDER BY id");
                ps.setLong(1, ultimoAvisado);
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    r.add(leerPedido(rs));
                }
                rs.close();
                ps.close();
                cargarLineas(cn, r);
            } finally {
                cerrar(cn);
            }
            for (Pedido p : r) {
                ultimoAvisado = Math.max(ultimoAvisado, p.id);
            }
        } catch (SQLException e) {
            System.err.println("Pedidos web: " + e.getMessage());
        }
        return r;
    }
}
