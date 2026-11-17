package ventcontrol;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;

/**
 * Alertas y tareas programadas: controles que se ejecutan solos dentro del programa (cada tantos minutos y al iniciar
 * sesión) y dejan avisos en la base: stock bajo, productos por vencer, cuentas por cobrar y por pagar.
 *
 * Los avisos son compartidos por todas las PC: un control corre una sola vez por período aunque haya varias PC abiertas
 * (se coordinan por la base). Cada usuario ve solo los avisos de lo que tiene permiso de ver y marca los que ya vio.
 */
final class Alertas {

    static final String STOCK = "stock", VENCE = "vencimiento", COBRAR_PROX = "cobrar_proximas", COBRAR_VENC = "cobrar_vencidas",
            PAGAR_PROX = "pagar_proximas", PAGAR_VENC = "pagar_vencidas";

    static final String ALTA = "ALTA", MEDIA = "MEDIA";
    /** Modos de la lista: sin ver, ya vistas, resueltas (y descartadas, que ya no se ofrecen en pantalla). */
    static final int PENDIENTES = 0, DESCARTADAS = 1, RESUELTAS = 2, VISTAS = 3;
    static final String SEC_STOCK = "stock", SEC_COBRAR = "cobrar", SEC_PAGAR = "pagar";

    private static final long CLAVE_BLOQUEO = 74611L;
    private static final String SIN_SERVICIOS = "codprodu::text NOT IN ('5', '9999999', '10000')";

    /** Definición fija de un control; lo configurable (activo y valor) vive en la base. */
    static final class Control {
        final String clave, nombre, descripcion, unidad, permiso;
        final int valorDefecto;

        Control(String clave, String nombre, String descripcion, String unidad, int valorDefecto, String permiso) {
            this.clave = clave;
            this.nombre = nombre;
            this.descripcion = descripcion;
            this.unidad = unidad;
            this.valorDefecto = valorDefecto;
            this.permiso = permiso;
        }
    }

    /** Estado de un control: lo configurado y lo último que se ejecutó. */
    static final class Tarea {
        Control control;
        boolean activa;
        int valor;
        Timestamp ultima;
        String resultado = "";
    }

    /** Un aviso para mostrar en la lista. */
    static final class Aviso {
        long id;
        String tarea, seccion, tipo, severidad, titulo, detalle;
        Timestamp desde;
        boolean vista;
    }

    private static final Map<String, Control> CONTROLES = new LinkedHashMap<String, Control>();

    static {
        c(new Control(STOCK, "Stock bajo o agotado",
                "Productos con stock igual o menor a su mínimo (si el producto no tiene mínimo, se usa el valor de abajo).",
                "unidades", 5, "productos.ver"));
        c(new Control(VENCE, "Productos por vencer",
                "Productos con stock que vencen dentro del plazo indicado, o que ya vencieron.",
                "días antes", 30, "productos.ver"));
        c(new Control(COBRAR_PROX, "Cobros próximos a vencer",
                "Clientes con cuotas que vencen dentro del plazo indicado.",
                "días antes", 7, "cuentas_cobrar.ver"));
        c(new Control(COBRAR_VENC, "Cobros vencidos",
                "Clientes con cuotas vencidas hace al menos los días indicados.",
                "días de atraso", 1, "cuentas_cobrar.ver"));
        c(new Control(PAGAR_PROX, "Pagos próximos a vencer",
                "Proveedores con cuotas que vencen dentro del plazo indicado.",
                "días antes", 7, "cuentas_pagar.ver"));
        c(new Control(PAGAR_VENC, "Pagos vencidos",
                "Proveedores con cuotas vencidas hace al menos los días indicados.",
                "días de atraso", 1, "cuentas_pagar.ver"));
    }

    /** Sección de la pantalla a la que pertenece un control: stock (y vencimientos), cuentas a cobrar o cuentas a pagar. */
    static String seccion(String tarea) {
        if (COBRAR_PROX.equals(tarea) || COBRAR_VENC.equals(tarea)) {
            return SEC_COBRAR;
        }
        if (PAGAR_PROX.equals(tarea) || PAGAR_VENC.equals(tarea)) {
            return SEC_PAGAR;
        }
        return SEC_STOCK;
    }

    /** Si el usuario puede ver al menos un control de esa sección. */
    static boolean puedeVerSeccion(String sec) {
        for (Control k : CONTROLES.values()) {
            if (seccion(k.clave).equals(sec) && (Sesion.esAdmin() || Sesion.puede(k.permiso))) {
                return true;
            }
        }
        return false;
    }

    private static void c(Control x) {
        CONTROLES.put(x.clave, x);
    }

    private static boolean listo;
    private static ScheduledExecutorService reloj;
    private static volatile Runnable alCambiar;
    private static volatile boolean avisoPendiente;
    private static volatile Runnable alAvisarInicio;

    private Alertas() {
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

    /** Crea las tablas de alertas (idempotente). Corre al iniciar y, por seguridad, antes de cada uso. */
    static synchronized void asegurarEsquema() throws SQLException {
        if (listo) {
            return;
        }
        Connection cn = abrir();
        try {
            Statement st = cn.createStatement();
            st.execute("CREATE TABLE IF NOT EXISTS public.alerta_param (clave varchar(40) PRIMARY KEY, valor varchar(200))");
            st.execute("CREATE TABLE IF NOT EXISTS public.alerta_tarea (clave varchar(40) PRIMARY KEY, activa boolean NOT NULL DEFAULT true, "
                    + "valor integer NOT NULL DEFAULT 0)");
            st.execute("CREATE TABLE IF NOT EXISTS public.alerta_ejecucion (clave varchar(40) NOT NULL, sucursal integer NOT NULL DEFAULT 0, "
                    + "ultima timestamp, resultado varchar(200), PRIMARY KEY (clave, sucursal))");
            st.execute("CREATE TABLE IF NOT EXISTS public.alerta (id serial PRIMARY KEY, tarea varchar(40) NOT NULL, clave varchar(80) NOT NULL, "
                    + "sucursal integer NOT NULL DEFAULT 0, severidad varchar(8) NOT NULL DEFAULT 'MEDIA', titulo varchar(250), detalle text, "
                    + "estado varchar(12) NOT NULL DEFAULT 'ACTIVA', creada timestamp NOT NULL DEFAULT now(), actualizada timestamp NOT NULL DEFAULT now(), "
                    + "descartada_por integer, UNIQUE (tarea, clave))");
            st.execute("CREATE TABLE IF NOT EXISTS public.alerta_visto (alerta_id integer NOT NULL REFERENCES public.alerta(id) ON DELETE CASCADE, "
                    + "usuario_id integer NOT NULL, fecha timestamp NOT NULL DEFAULT now(), PRIMARY KEY (alerta_id, usuario_id))");
            st.execute("CREATE INDEX IF NOT EXISTS ix_alerta_estado ON public.alerta (estado)");
            for (Control k : CONTROLES.values()) {
                st.execute("INSERT INTO public.alerta_tarea (clave, activa, valor) SELECT '" + k.clave + "', true, " + k.valorDefecto
                        + " WHERE NOT EXISTS (SELECT 1 FROM public.alerta_tarea WHERE clave = '" + k.clave + "')");
            }
            st.execute("INSERT INTO public.alerta_param (clave, valor) SELECT 'activas', 'SI' WHERE NOT EXISTS (SELECT 1 FROM public.alerta_param WHERE clave = 'activas')");
            st.execute("INSERT INTO public.alerta_param (clave, valor) SELECT 'intervalo_min', '15' WHERE NOT EXISTS (SELECT 1 FROM public.alerta_param WHERE clave = 'intervalo_min')");
            st.execute("INSERT INTO public.alerta_param (clave, valor) SELECT 'aviso_inicio', 'SI' WHERE NOT EXISTS (SELECT 1 FROM public.alerta_param WHERE clave = 'aviso_inicio')");
            st.close();
            listo = true;
        } finally {
            cerrar(cn);
        }
    }

    private static void cerrar(Connection cn) {
        if (cn != null) {
            try {
                cn.close();
            } catch (SQLException e) {
                // sin acción
            }
        }
    }

    // ------------------------------------------------------------------ configuración

    static List<Control> controles() {
        return new ArrayList<Control>(CONTROLES.values());
    }

    static String param(String clave, String defecto) {
        try {
            asegurarEsquema();
            Connection cn = abrir();
            try {
                PreparedStatement ps = cn.prepareStatement("SELECT valor FROM public.alerta_param WHERE clave = ?");
                ps.setString(1, clave);
                ResultSet rs = ps.executeQuery();
                String v = rs.next() ? rs.getString(1) : null;
                rs.close();
                ps.close();
                return v == null ? defecto : v;
            } finally {
                cerrar(cn);
            }
        } catch (SQLException e) {
            return defecto;
        }
    }

    static boolean activas() {
        return "SI".equalsIgnoreCase(param("activas", "SI"));
    }

    static int intervaloMin() {
        try {
            return Math.max(1, Math.min(1440, Integer.parseInt(param("intervalo_min", "15").trim())));
        } catch (NumberFormatException e) {
            return 15;
        }
    }

    static boolean avisoAlIniciar() {
        return "SI".equalsIgnoreCase(param("aviso_inicio", "SI"));
    }

    /** Guarda la configuración general y la de cada control (en una sola transacción). */
    static void guardarConfig(boolean activas, int intervalo, boolean avisoInicio, List<Tarea> tareas) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            cn.setAutoCommit(false);
            fijarParam(cn, "activas", activas ? "SI" : "NO");
            fijarParam(cn, "intervalo_min", String.valueOf(Math.max(1, Math.min(1440, intervalo))));
            fijarParam(cn, "aviso_inicio", avisoInicio ? "SI" : "NO");
            PreparedStatement ps = cn.prepareStatement("UPDATE public.alerta_tarea SET activa = ?, valor = ? WHERE clave = ?");
            for (Tarea t : tareas) {
                ps.setBoolean(1, t.activa);
                ps.setInt(2, Math.max(0, t.valor));
                ps.setString(3, t.control.clave);
                ps.executeUpdate();
            }
            ps.close();
            cn.commit();
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorar) {
                // sin acción
            }
            throw e;
        } finally {
            cerrar(cn);
        }
    }

    private static void fijarParam(Connection cn, String clave, String valor) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("UPDATE public.alerta_param SET valor = ? WHERE clave = ?");
        ps.setString(1, valor);
        ps.setString(2, clave);
        int n = ps.executeUpdate();
        ps.close();
        if (n == 0) {
            ps = cn.prepareStatement("INSERT INTO public.alerta_param (clave, valor) VALUES (?, ?)");
            ps.setString(1, clave);
            ps.setString(2, valor);
            ps.executeUpdate();
            ps.close();
        }
    }

    /** Los controles con su configuración y la última vez que corrieron (en la sucursal actual). */
    static List<Tarea> tareas() throws SQLException {
        asegurarEsquema();
        List<Tarea> r = new ArrayList<Tarea>();
        Connection cn = abrir();
        try {
            Map<String, Tarea> mapa = new HashMap<String, Tarea>();
            for (Control k : CONTROLES.values()) {
                Tarea t = new Tarea();
                t.control = k;
                t.activa = true;
                t.valor = k.valorDefecto;
                mapa.put(k.clave, t);
                r.add(t);
            }
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT clave, activa, valor FROM public.alerta_tarea");
            while (rs.next()) {
                Tarea t = mapa.get(rs.getString(1));
                if (t != null) {
                    t.activa = rs.getBoolean(2);
                    t.valor = rs.getInt(3);
                }
            }
            rs.close();
            PreparedStatement ps = cn.prepareStatement("SELECT ultima, resultado FROM public.alerta_ejecucion WHERE clave = ? AND sucursal = ?");
            for (Tarea t : r) {
                ps.setString(1, t.control.clave);
                ps.setInt(2, sucursalDe(t.control.clave));
                ResultSet r2 = ps.executeQuery();
                if (r2.next()) {
                    t.ultima = r2.getTimestamp(1);
                    t.resultado = r2.getString(2) == null ? "" : r2.getString(2);
                }
                r2.close();
            }
            ps.close();
            st.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    // ------------------------------------------------------------------ ejecución de los controles

    private static boolean esPorSucursal(String clave) {
        return STOCK.equals(clave);
    }

    /** Sucursal con la que se guarda un control: solo el stock depende de la sucursal de trabajo. */
    private static int sucursalDe(String clave) {
        if (!esPorSucursal(clave) || !Sucursales.maneja()) {
            return 0;
        }
        return Math.max(0, Sucursales.actual());
    }

    /** Un aviso calculado por un control, antes de guardarlo. */
    private static final class Item {
        final String clave, severidad, titulo, detalle;

        Item(String clave, String severidad, String titulo, String detalle) {
            this.clave = clave;
            this.severidad = severidad;
            this.titulo = titulo;
            this.detalle = detalle;
        }
    }

    /**
     * Corre los controles activos. Sin "forzar" solo corre los que ya cumplieron su período (así varias PC no repiten el trabajo).
     * Devuelve cuántos controles corrió, o -1 si otra PC estaba ejecutando en ese momento.
     */
    static int ejecutar(boolean forzar) throws SQLException {
        asegurarEsquema();
        if (Sucursales.maneja() && Sucursales.consolidada()) {
            return 0; // la vista de todas las sucursales es solo de consulta
        }
        int intervalo = intervaloMin();
        Connection cn = abrir();
        int corridos = 0;
        try {
            cn.setAutoCommit(false);
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT pg_try_advisory_xact_lock(" + CLAVE_BLOQUEO + ")");
            rs.next();
            boolean tengo = rs.getBoolean(1);
            rs.close();
            st.close();
            if (!tengo) {
                cn.rollback();
                return -1;
            }
            for (Tarea t : tareas()) {
                if (!t.activa) {
                    continue;
                }
                int suc = sucursalDe(t.control.clave);
                if (!forzar && !vencido(cn, t.control.clave, suc, intervalo)) {
                    continue;
                }
                String resultado;
                java.sql.Savepoint sp = cn.setSavepoint();
                try {
                    List<Item> items = calcular(t);
                    resultado = guardar(cn, t.control.clave, suc, items);
                    cn.releaseSavepoint(sp);
                } catch (SQLException ex) {
                    // un control con problemas no frena a los demás: se deshace solo ese y se deja anotado
                    cn.rollback(sp);
                    resultado = "Error: " + (ex.getMessage() == null ? ex.toString() : ex.getMessage().replace('\n', ' '));
                }
                anotar(cn, t.control.clave, suc, resultado);
                corridos++;
            }
            PreparedStatement del = cn.prepareStatement("DELETE FROM public.alerta WHERE estado = 'RESUELTA' AND actualizada < now() - interval '30 days'");
            del.executeUpdate();
            del.close();
            cn.commit();
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorar) {
                // sin acción
            }
            throw e;
        } finally {
            cerrar(cn);
        }
        return corridos;
    }

    private static boolean vencido(Connection cn, String clave, int suc, int intervaloMin) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("SELECT ultima IS NULL OR ultima < now() - (? * interval '1 minute') FROM public.alerta_ejecucion "
                + "WHERE clave = ? AND sucursal = ?");
        ps.setInt(1, intervaloMin);
        ps.setString(2, clave);
        ps.setInt(3, suc);
        ResultSet rs = ps.executeQuery();
        boolean v = !rs.next() || rs.getBoolean(1);
        rs.close();
        ps.close();
        return v;
    }

    private static void anotar(Connection cn, String clave, int suc, String resultado) throws SQLException {
        String r = resultado.length() > 190 ? resultado.substring(0, 190) : resultado;
        PreparedStatement ps = cn.prepareStatement("UPDATE public.alerta_ejecucion SET ultima = now(), resultado = ? WHERE clave = ? AND sucursal = ?");
        ps.setString(1, r);
        ps.setString(2, clave);
        ps.setInt(3, suc);
        int n = ps.executeUpdate();
        ps.close();
        if (n == 0) {
            ps = cn.prepareStatement("INSERT INTO public.alerta_ejecucion (clave, sucursal, ultima, resultado) VALUES (?, ?, now(), ?)");
            ps.setString(1, clave);
            ps.setInt(2, suc);
            ps.setString(3, r);
            ps.executeUpdate();
            ps.close();
        }
    }

    /** Número seguro desde un texto (los productos guardan el stock como texto). */
    private static String num(String col) {
        return "(CASE WHEN " + col + "::text ~ '^\\s*-?[0-9]+([.,][0-9]+)?\\s*$' THEN replace(trim(" + col + "::text), ',', '.')::numeric ELSE 0 END)";
    }

    private static String fecha(String col) {
        return "(CASE WHEN " + col + "::text ~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}' THEN substring(" + col + "::text from 1 for 10)::date END)";
    }

    private static String enteros(double d) {
        if (d == Math.rint(d)) {
            return String.valueOf((long) d);
        }
        return String.format(java.util.Locale.ROOT, "%.2f", d);
    }

    private static String dma(java.util.Date d) {
        return new SimpleDateFormat("dd/MM/yyyy").format(d);
    }

    private static List<Item> calcular(Tarea t) throws SQLException {
        String k = t.control.clave;
        List<Item> r = new ArrayList<Item>();
        // Estas consultas usan la conexión normal: en modo sucursales ven el stock de la sucursal de trabajo.
        Connection cn = new claseConectar.conectar().conexion();
        try {
            Statement st = cn.createStatement();
            if (STOCK.equals(k)) {
                String minimo = num("historial");
                String stock = num("stock");
                ResultSet rs = st.executeQuery("SELECT codprodu::text, nomprodu, " + stock + " AS stock, " + minimo + " AS minimo FROM producto "
                        + "WHERE coalesce(activo,true) AND " + SIN_SERVICIOS + " AND " + stock + " <= (CASE WHEN " + minimo + " > 0 THEN " + minimo
                        + " ELSE " + Math.max(0, t.valor) + " END) ORDER BY " + stock + ", nomprodu");
                while (rs.next()) {
                    double s = rs.getDouble(3), m = rs.getDouble(4);
                    String lim = m > 0 ? "mínimo " + enteros(m) : "límite " + t.valor;
                    String det = s <= 0 ? "Sin stock (" + lim + ")" : "Stock " + enteros(s) + " (" + lim + ")";
                    r.add(new Item(rs.getString(1), s <= 0 ? ALTA : MEDIA, rs.getString(2), det));
                }
                rs.close();
            } else if (VENCE.equals(k)) {
                String f = fecha("vencimiento");
                ResultSet rs = st.executeQuery("SELECT codprodu::text, nomprodu, " + f + " AS vence, " + num("stock") + " AS stock FROM producto "
                        + "WHERE coalesce(activo,true) AND " + SIN_SERVICIOS + " AND " + f + " IS NOT NULL AND " + num("stock") + " > 0 AND " + f
                        + " <= current_date + " + Math.max(0, t.valor) + " ORDER BY " + f);
                java.util.Date hoy = new java.util.Date();
                while (rs.next()) {
                    java.sql.Date v = rs.getDate(3);
                    boolean vencido = v.before(new java.sql.Date(hoy.getTime() - (hoy.getTime() % 86400000L)));
                    String det = (vencido ? "Venció el " : "Vence el ") + dma(v) + " · stock " + enteros(rs.getDouble(4));
                    r.add(new Item(rs.getString(1), vencido ? ALTA : MEDIA, rs.getString(2), det));
                }
                rs.close();
            } else if (COBRAR_PROX.equals(k) || COBRAR_VENC.equals(k)) {
                cuotas(st, r, true, COBRAR_VENC.equals(k), t.valor);
            } else if (PAGAR_PROX.equals(k) || PAGAR_VENC.equals(k)) {
                cuotas(st, r, false, PAGAR_VENC.equals(k), t.valor);
            }
            st.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    /** Cuotas por cobrar (clientes) o por pagar (proveedores), agrupadas por persona. */
    private static void cuotas(Statement st, List<Item> r, boolean clientes, boolean vencidas, int valor) throws SQLException {
        String tabla = clientes ? "cuota_detalle" : "cuota_prov";
        String plan = clientes ? "plan_cuotas" : "plan_cuotas_prov";
        String col = clientes ? "cliente_id" : "proveedor_id";
        String nombre = clientes ? "(SELECT trim(coalesce(cl.nombre,'') || ' ' || coalesce(cl.apellido,'')) FROM cliente cl WHERE cl.id::text = p." + col + ")"
                : "(SELECT pr.nombre FROM proveedor pr WHERE pr.codprov::text = p." + col + ")";
        String cond = vencidas ? "c.vencimiento <= current_date - " + Math.max(1, valor)
                : "c.vencimiento >= current_date AND c.vencimiento <= current_date + " + Math.max(0, valor);
        ResultSet rs = st.executeQuery("SELECT p." + col + " AS id, " + nombre + " AS nombre, count(*) AS cuotas, sum(c.monto - c.pagado) AS saldo, "
                + "min(c.vencimiento) AS primera, max(c.vencimiento) AS ultima FROM " + tabla + " c JOIN " + plan + " p ON p.id = c.plan_id "
                + "WHERE c.estado <> 'Condonada' AND c.pagado < c.monto AND " + cond + " GROUP BY p." + col + " ORDER BY min(c.vencimiento)");
        long hoyMs = System.currentTimeMillis();
        while (rs.next()) {
            String nom = rs.getString(2);
            if (nom == null || nom.trim().length() == 0) {
                nom = (clientes ? "Cliente " : "Proveedor ") + rs.getString(1);
            }
            int n = rs.getInt(3);
            long saldo = rs.getBigDecimal(4).longValue();
            java.sql.Date primera = rs.getDate(5);
            String det;
            String sev;
            if (vencidas) {
                long dias = Math.max(1, (hoyMs - primera.getTime()) / 86400000L);
                det = n + (n == 1 ? " cuota vencida" : " cuotas vencidas") + " · Gs. " + UiCaja.monto(saldo) + " · la más antigua venció el "
                        + dma(primera) + " (hace " + dias + (dias == 1 ? " día)" : " días)");
                sev = ALTA;
            } else {
                det = n + (n == 1 ? " cuota" : " cuotas") + " · Gs. " + UiCaja.monto(saldo) + " · próximo vencimiento el " + dma(primera);
                sev = MEDIA;
            }
            r.add(new Item(rs.getString(1), sev, nom, det));
        }
        rs.close();
    }

    /** Aplica el resultado de un control: altas nuevas, avisos que cambian y avisos que ya no corresponden. */
    private static String guardar(Connection cn, String tarea, int suc, List<Item> items) throws SQLException {
        Map<String, Object[]> previos = new HashMap<String, Object[]>();
        PreparedStatement ps = cn.prepareStatement("SELECT id, clave, estado, titulo, detalle, severidad FROM public.alerta WHERE tarea = ? AND sucursal = ?");
        ps.setString(1, tarea);
        ps.setInt(2, suc);
        ResultSet rs = ps.executeQuery();
        while (rs.next()) {
            previos.put(rs.getString(2), new Object[]{rs.getInt(1), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6)});
        }
        rs.close();
        ps.close();
        int nuevas = 0;
        java.util.Set<String> vigentes = new java.util.HashSet<String>();
        PreparedStatement ins = cn.prepareStatement("INSERT INTO public.alerta (tarea, clave, sucursal, severidad, titulo, detalle) VALUES (?, ?, ?, ?, ?, ?)");
        PreparedStatement upd = cn.prepareStatement("UPDATE public.alerta SET severidad = ?, titulo = ?, detalle = ?, actualizada = now() WHERE id = ?");
        PreparedStatement rea = cn.prepareStatement("UPDATE public.alerta SET estado = 'ACTIVA', severidad = ?, titulo = ?, detalle = ?, creada = now(), "
                + "actualizada = now(), descartada_por = NULL WHERE id = ?");
        PreparedStatement olv = cn.prepareStatement("DELETE FROM public.alerta_visto WHERE alerta_id = ?");
        for (Item it : items) {
            String clave = it.clave.length() > 80 ? it.clave.substring(0, 80) : it.clave;
            vigentes.add(clave);
            String tit = it.titulo == null ? "" : (it.titulo.length() > 240 ? it.titulo.substring(0, 240) : it.titulo);
            Object[] p = previos.get(clave);
            if (p == null) {
                ins.setString(1, tarea);
                ins.setString(2, clave);
                ins.setInt(3, suc);
                ins.setString(4, it.severidad);
                ins.setString(5, tit);
                ins.setString(6, it.detalle);
                ins.executeUpdate();
                nuevas++;
            } else if ("RESUELTA".equals(p[1])) {
                rea.setString(1, it.severidad);
                rea.setString(2, tit);
                rea.setString(3, it.detalle);
                rea.setInt(4, (Integer) p[0]);
                rea.executeUpdate();
                olv.setInt(1, (Integer) p[0]);
                olv.executeUpdate();
                nuevas++;
            } else if (!eq(tit, p[2]) || !eq(it.detalle, p[3]) || !eq(it.severidad, p[4])) {
                upd.setString(1, it.severidad);
                upd.setString(2, tit);
                upd.setString(3, it.detalle);
                upd.setInt(4, (Integer) p[0]);
                upd.executeUpdate();
                if (ALTA.equals(it.severidad) && !ALTA.equals(p[4])) {
                    olv.setInt(1, (Integer) p[0]); // pasó a más grave: vuelve a figurar como sin ver
                    olv.executeUpdate();
                }
            }
        }
        ins.close();
        upd.close();
        rea.close();
        olv.close();
        PreparedStatement res = cn.prepareStatement("UPDATE public.alerta SET estado = 'RESUELTA', actualizada = now() WHERE id = ?");
        int resueltas = 0;
        for (Map.Entry<String, Object[]> e : previos.entrySet()) {
            if (!vigentes.contains(e.getKey()) && !"RESUELTA".equals(e.getValue()[1])) {
                res.setInt(1, (Integer) e.getValue()[0]);
                res.executeUpdate();
                resueltas++;
            }
        }
        res.close();
        return items.size() + (items.size() == 1 ? " aviso" : " avisos") + (nuevas > 0 ? " (" + nuevas + " nuevos)" : "")
                + (resueltas > 0 ? ", " + resueltas + " resueltos" : "");
    }

    private static boolean eq(String a, Object b) {
        String x = a == null ? "" : a;
        String y = b == null ? "" : b.toString();
        return x.equals(y);
    }

    // ------------------------------------------------------------------ consulta de avisos

    /** Códigos de control que el usuario actual puede ver (según sus permisos). */
    private static List<String> visibles() {
        List<String> r = new ArrayList<String>();
        for (Control k : CONTROLES.values()) {
            if (Sesion.esAdmin() || Sesion.puede(k.permiso)) {
                r.add(k.clave);
            }
        }
        return r;
    }

    private static String enLista(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append('\'').append(s).append('\'');
        }
        return sb.toString();
    }

    private static String alcanceSucursal() {
        if (Sucursales.maneja() && !Sucursales.consolidada()) {
            return "a.sucursal IN (0," + Math.max(0, Sucursales.actual()) + ")";
        }
        return "TRUE";
    }

    /** {sin ver, sin ver de prioridad alta} para el usuario. */
    static int[] contar(int usuarioId) {
        List<String> v = visibles();
        if (v.isEmpty()) {
            return new int[]{0, 0};
        }
        try {
            asegurarEsquema();
            Connection cn = abrir();
            try {
                PreparedStatement ps = cn.prepareStatement("SELECT count(*), coalesce(sum(CASE WHEN a.severidad = 'ALTA' THEN 1 ELSE 0 END), 0) FROM public.alerta a "
                        + "WHERE a.estado = 'ACTIVA' AND a.tarea IN (" + enLista(v) + ") AND " + alcanceSucursal()
                        + " AND NOT EXISTS (SELECT 1 FROM public.alerta_visto x WHERE x.alerta_id = a.id AND x.usuario_id = ?)");
                ps.setInt(1, usuarioId);
                ResultSet rs = ps.executeQuery();
                rs.next();
                int[] r = {rs.getInt(1), rs.getInt(2)};
                rs.close();
                ps.close();
                return r;
            } finally {
                cerrar(cn);
            }
        } catch (SQLException e) {
            return new int[]{0, 0};
        }
    }

    /** Avisos sin ver por control, para el resumen al iniciar sesión. */
    static Map<String, Integer> resumenSinVer(int usuarioId) {
        Map<String, Integer> r = new LinkedHashMap<String, Integer>();
        List<String> v = visibles();
        if (v.isEmpty()) {
            return r;
        }
        try {
            asegurarEsquema();
            Connection cn = abrir();
            try {
                PreparedStatement ps = cn.prepareStatement("SELECT a.tarea, count(*) FROM public.alerta a WHERE a.estado = 'ACTIVA' AND a.tarea IN ("
                        + enLista(v) + ") AND " + alcanceSucursal() + " AND NOT EXISTS (SELECT 1 FROM public.alerta_visto x WHERE x.alerta_id = a.id "
                        + "AND x.usuario_id = ?) GROUP BY a.tarea");
                ps.setInt(1, usuarioId);
                ResultSet rs = ps.executeQuery();
                Map<String, Integer> tmp = new HashMap<String, Integer>();
                while (rs.next()) {
                    tmp.put(rs.getString(1), rs.getInt(2));
                }
                rs.close();
                ps.close();
                for (Control k : CONTROLES.values()) {
                    if (tmp.containsKey(k.clave)) {
                        r.put(k.nombre, tmp.get(k.clave));
                    }
                }
            } finally {
                cerrar(cn);
            }
        } catch (SQLException e) {
            // sin acción
        }
        return r;
    }

    static List<Aviso> listar(int usuarioId, int modo) throws SQLException {
        List<Aviso> r = new ArrayList<Aviso>();
        List<String> v = visibles();
        if (v.isEmpty()) {
            return r;
        }
        asegurarEsquema();
        String visto = "EXISTS (SELECT 1 FROM public.alerta_visto x WHERE x.alerta_id = a.id AND x.usuario_id = ?)";
        String estado = modo == DESCARTADAS ? "a.estado = 'DESCARTADA'" : modo == RESUELTAS ? "a.estado = 'RESUELTA'"
                : modo == VISTAS ? "a.estado = 'ACTIVA' AND " + visto : "a.estado = 'ACTIVA' AND NOT " + visto;
        boolean conParametroVisto = modo == VISTAS || modo == PENDIENTES;
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT a.id, a.tarea, a.severidad, a.titulo, a.detalle, a.creada, "
                    + "EXISTS (SELECT 1 FROM public.alerta_visto x WHERE x.alerta_id = a.id AND x.usuario_id = ?) FROM public.alerta a "
                    + "WHERE " + estado + " AND a.tarea IN (" + enLista(v) + ") AND " + alcanceSucursal()
                    + " ORDER BY (a.severidad = 'ALTA') DESC, a.tarea, a.titulo");
            ps.setInt(1, usuarioId);
            if (conParametroVisto) {
                ps.setInt(2, usuarioId);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Aviso a = new Aviso();
                a.id = rs.getLong(1);
                a.tarea = rs.getString(2);
                Control c = CONTROLES.get(a.tarea);
                a.tipo = c == null ? a.tarea : c.nombre;
                a.seccion = seccion(a.tarea);
                a.severidad = rs.getString(3);
                a.titulo = rs.getString(4);
                a.detalle = rs.getString(5);
                a.desde = rs.getTimestamp(6);
                a.vista = rs.getBoolean(7);
                r.add(a);
            }
            rs.close();
            ps.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    static void marcarVistas(int usuarioId, List<Long> ids) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement("INSERT INTO public.alerta_visto (alerta_id, usuario_id) SELECT ?, ? WHERE EXISTS "
                    + "(SELECT 1 FROM public.alerta WHERE id = ?) AND NOT EXISTS (SELECT 1 FROM public.alerta_visto WHERE alerta_id = ? AND usuario_id = ?)");
            for (Long id : ids) {
                ps.setLong(1, id);
                ps.setInt(2, usuarioId);
                ps.setLong(3, id);
                ps.setLong(4, id);
                ps.setInt(5, usuarioId);
                ps.executeUpdate();
            }
            ps.close();
        } finally {
            cerrar(cn);
        }
    }

    /** Descarta avisos (dejan de molestar mientras la situación siga igual) o los vuelve a activar. */
    static void cambiarEstado(int usuarioId, List<Long> ids, boolean descartar) throws SQLException {
        asegurarEsquema();
        Connection cn = abrir();
        try {
            PreparedStatement ps = cn.prepareStatement(descartar
                    ? "UPDATE public.alerta SET estado = 'DESCARTADA', descartada_por = ?, actualizada = now() WHERE id = ? AND estado = 'ACTIVA'"
                    : "UPDATE public.alerta SET estado = 'ACTIVA', descartada_por = NULL, actualizada = now() WHERE id = ? AND estado = 'DESCARTADA'");
            for (Long id : ids) {
                if (descartar) {
                    ps.setInt(1, usuarioId);
                    ps.setLong(2, id);
                } else {
                    ps.setLong(1, id);
                }
                ps.executeUpdate();
            }
            ps.close();
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ programador (corre dentro del programa)

    /**
     * Arranca la revisión automática: unos segundos después de iniciar y luego cada minuto se fija si algún control
     * cumplió su período. {@code alCambiar} se llama (en el hilo de pantalla) cuando hay que refrescar el contador;
     * {@code alAvisarInicio}, una sola vez por sesión, si hay avisos sin ver y el aviso de inicio está activado.
     */
    static synchronized void iniciarProgramador(Runnable cambio, Runnable avisoInicio) {
        detener();
        alCambiar = cambio;
        alAvisarInicio = avisoInicio;
        avisoPendiente = true;
        reloj = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "alertas-programador");
                t.setDaemon(true);
                return t;
            }
        });
        reloj.scheduleWithFixedDelay(new Runnable() {
            public void run() {
                revisar();
            }
        }, 3, 60, TimeUnit.SECONDS);
    }

    static synchronized void detener() {
        if (reloj != null) {
            reloj.shutdownNow();
            reloj = null;
        }
        alCambiar = null;
        alAvisarInicio = null;
    }

    /** Una vuelta del programador: corre lo que corresponda y avisa a la pantalla. */
    private static void revisar() {
        try {
            if (activas()) {
                ejecutar(false);
            }
        } catch (Throwable e) {
            System.err.println("Alertas: no se pudo revisar: " + e.getMessage());
        }
        final Runnable c = alCambiar;
        if (c != null) {
            SwingUtilities.invokeLater(c);
        }
        if (avisoPendiente) {
            avisoPendiente = false;
            final Runnable a = alAvisarInicio;
            if (a != null && activas() && avisoAlIniciar()) {
                SwingUtilities.invokeLater(a);
            }
        }
    }

    /** Pide una revisión inmediata en segundo plano (por ejemplo, al cambiar de sucursal). */
    static void revisarYa() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    if (activas()) {
                        ejecutar(false);
                    }
                } catch (Throwable e) {
                    System.err.println("Alertas: " + e.getMessage());
                }
                Runnable c = alCambiar;
                if (c != null) {
                    SwingUtilities.invokeLater(c);
                }
            }
        }, "alertas-ya");
        t.setDaemon(true);
        t.start();
    }
}
