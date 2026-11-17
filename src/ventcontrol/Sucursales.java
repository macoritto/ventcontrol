package ventcontrol;

import claseConectar.ConfigConexion;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Varias sucursales sobre una sola base de datos.
 *
 * <p>Se activa con el parámetro "Maneja sucursales = SÍ". Con "NO" el sistema se comporta exactamente como antes
 * (los datos quedan marcados como de la "Casa central" pero nada de esto se usa).</p>
 *
 * <p>Cómo funciona sin tocar cada consulta del programa: las tablas de movimientos (ventas, compras, gastos, caja,
 * turnos, pagos, inventarios, devoluciones, retiros, cajas) reciben una columna {@code sucursal_id}, y en el esquema
 * {@code vc_suc} se crean vistas con el mismo nombre que muestran solo los datos de la sucursal activa. Cada conexión
 * del programa queda con {@code search_path = vc_suc, public} (ver {@link ConfigConexion.Gancho}), de modo que el
 * código existente lee y escribe "venta", "compra", etc. y en realidad trabaja sobre su sucursal. Lo mismo ocurre con
 * {@code producto}: la vista muestra el stock de la sucursal y los triggers mantienen aparte el stock de cada una
 * ({@code stock_sucursal}) y el total en la tabla real.</p>
 *
 * <p>La vista consolidada ("Todas las sucursales") usa solo el esquema {@code public} y es de solo consulta.</p>
 */
public final class Sucursales {

    public static final String CLAVE = "sucursales.maneja";
    private static final int VERSION = 3;

    /** Tablas de movimientos que se separan por sucursal (si existen en la base). */
    static final String[] TABLAS = {"venta", "compra", "gastos", "retiro", "pago", "pago_proveedor", "turno", "cajas", "caja",
        "inventario", "devolucion"};

    /** Una sucursal. */
    public static final class Suc {

        public int id;
        public String nombre = "", direccion = "", ciudad = "", telefono = "", establecimiento = "001", punto = "001";
        public boolean activa = true, principal;

        @Override
        public String toString() {
            return nombre;
        }
    }

    private static boolean maneja;
    private static int actual;
    private static Suc datosActual;
    private static String errorActivacion = "";

    private Sucursales() {
    }

    // ------------------------------------------------------------------ estado

    /** true si el parámetro está en SÍ y la base quedó lista. */
    public static boolean maneja() {
        return maneja;
    }

    /** Id de la sucursal activa; 0 = todas (vista consolidada); 1.. = una sucursal. Sin sucursales siempre es 0. */
    public static int actual() {
        return actual;
    }

    public static boolean consolidada() {
        return maneja && actual == 0;
    }

    /** Nombre para mostrar de la sucursal activa ("" cuando no se manejan sucursales). */
    public static String nombreActual() {
        if (!maneja) {
            return "";
        }
        return actual == 0 ? "Todas las sucursales" : (datosActual == null ? "" : datosActual.nombre);
    }

    public static String errorActivacion() {
        return errorActivacion;
    }

    /** Valor propio de la sucursal activa para datos que salen en tickets e informes (null = usar el de la empresa). */
    static String sobreescribir(String clave) {
        if (!maneja || actual <= 0 || datosActual == null) {
            return null;
        }
        String v = null;
        if (Parametros.EMPRESA_DIRECCION.equals(clave)) {
            v = datosActual.direccion;
        } else if (Parametros.EMPRESA_CIUDAD.equals(clave)) {
            v = datosActual.ciudad;
        } else if (Parametros.EMPRESA_TELEFONO.equals(clave)) {
            v = datosActual.telefono;
        } else if (Parametros.TIMBRADO_ESTABLECIMIENTO.equals(clave)) {
            v = datosActual.establecimiento;
        } else if (Parametros.TIMBRADO_PUNTO.equals(clave)) {
            v = datosActual.punto;
        }
        return v == null || v.trim().length() == 0 ? null : v.trim();
    }

    // ------------------------------------------------------------------ conexiones

    private static final class Gancho implements ConfigConexion.Gancho {

        public void alConectar(Connection c) throws SQLException {
            if (!maneja) {
                return;
            }
            Statement st = c.createStatement();
            try {
                if (actual > 0) {
                    st.execute("SET ventcontrol.sucursal = '" + actual + "'");
                    st.execute("SET search_path = vc_suc, public");
                } else {
                    st.execute("SET search_path = public");
                    st.execute("SET default_transaction_read_only = on");
                }
            } finally {
                st.close();
            }
        }
    }

    /** Conexión sin el filtro de sucursal (siempre sobre las tablas reales); todo lo de este archivo usa nombres public.xxx. */
    private static Connection abrir() throws Exception {
        return ConfigConexion.actual().abrirPlano();
    }

    private static void cerrar(Connection c) {
        if (c != null) {
            try {
                c.close();
            } catch (SQLException e) {
                // nada
            }
        }
    }

    // ------------------------------------------------------------------ inicio

    /** Error al preparar la baja de productos (vacío si todo salió bien). */
    private static String errorBaja = "";

    /**
     * Lee el parámetro y, si está en SÍ, deja la base preparada (tablas, vistas, triggers). Si está en NO y quedaron
     * vistas de antes, las quita. No muestra ventanas. Debe llamarse una vez al iniciar sesión, antes de abrir el menú.
     */
    public static boolean iniciar() {
        maneja = false;
        actual = 0;
        datosActual = null;
        errorActivacion = "";
        Connection cn = null;
        try {
            ConfigConexion.fijarGancho(null);
            // columnas de baja de productos: se completan siempre, haya o no sucursales (las consultas de ventas y productos las usan)
            try {
                ProductoBaja.asegurarEsquema();
                errorBaja = "";
            } catch (Exception e) {
                errorBaja = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            try {
                Alertas.asegurarEsquema();
            } catch (Exception e) {
                System.err.println("Alertas: no se pudo preparar la base: " + e.getMessage());
            }
            // fotos de productos: las que esta PC tenga en su carpeta local se suben a la base (segundo plano, una vez)
            ImagenProductoUtil.iniciarMigracion();
            cn = abrir();
            if (!parametroActivo(cn)) {
                desactivar(cn);
                return false;
            }
            if (versionServidor(cn) < 90300) {
                throw new SQLException("El manejo de sucursales necesita PostgreSQL 9.3 o más nuevo.");
            }
            // las tablas de los demás módulos se completan antes de crear las vistas por sucursal
            EsquemaBase.prepararModulos();
            activar(cn);
            maneja = true;
            ConfigConexion.fijarGancho(new Gancho());
            return true;
        } catch (Exception ex) {
            maneja = false;
            errorActivacion = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            return false;
        } finally {
            cerrar(cn);
        }
    }

    /**
     * Para el inicio de sesión: prepara el modo sucursales y, si corresponde, pregunta en cuál se trabaja. Si algo falla,
     * avisa y el sistema sigue funcionando como una sola sucursal.
     */
    public static void alIniciarSesion(java.awt.Window dueno, int usuarioId) {
        boolean ok = iniciar();
        if (errorBaja.length() > 0) {
            javax.swing.JOptionPane.showMessageDialog(dueno, "No se pudo preparar la baja de productos en la base de datos.\n"
                    + "Las pantallas de productos y ventas pueden fallar hasta resolverlo (el usuario de PostgreSQL debe poder modificar la tabla producto).\n\n"
                    + errorBaja, "Base de datos", javax.swing.JOptionPane.WARNING_MESSAGE);
        }
        if (!ok) {
            if (errorActivacion.length() > 0) {
                javax.swing.JOptionPane.showMessageDialog(dueno, "No se pudo activar el manejo de sucursales; el sistema trabaja como una sola sucursal.\n\n"
                        + errorActivacion, "Sucursales", javax.swing.JOptionPane.WARNING_MESSAGE);
            }
            return;
        }
        SucursalSelector.elegir(dueno, usuarioId, true);
    }

    private static boolean parametroActivo(Connection cn) {
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT valor FROM parametro WHERE clave = ?");
            try {
                ps.setString(1, CLAVE);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    String v = rs.getString(1);
                    return v != null && (v.trim().equalsIgnoreCase("SI") || v.trim().equalsIgnoreCase("SÍ"));
                }
            } finally {
                ps.close();
            }
        } catch (SQLException e) {
            // la tabla de parámetros todavía no existe: sin sucursales
        }
        return false;
    }

    private static int versionServidor(Connection cn) throws SQLException {
        Statement st = cn.createStatement();
        try {
            ResultSet rs = st.executeQuery("SHOW server_version_num");
            return rs.next() ? Integer.parseInt(rs.getString(1).trim()) : 0;
        } finally {
            st.close();
        }
    }

    private static boolean existeEsquemaVistas(Connection cn) throws SQLException {
        Statement st = cn.createStatement();
        try {
            ResultSet rs = st.executeQuery("SELECT 1 FROM pg_namespace WHERE nspname = 'vc_suc'");
            return rs.next();
        } finally {
            st.close();
        }
    }

    /** Con el parámetro en NO: quita las vistas y el numerador de facturas; los datos y las columnas quedan. */
    private static void desactivar(Connection cn) {
        try {
            if (!existeEsquemaVistas(cn)) {
                return;
            }
            cn.setAutoCommit(false);
            Statement st = cn.createStatement();
            try {
                st.execute("SELECT pg_advisory_xact_lock(74610)");
                st.execute("DROP SCHEMA vc_suc CASCADE");
                if (existeTabla(cn, "venta")) {
                    st.execute("DROP TRIGGER IF EXISTS vc_venta_nro ON public.venta");
                }
                st.execute("DELETE FROM public.sucursal_meta WHERE clave = 'firma'");
            } finally {
                st.close();
            }
            cn.commit();
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorada) {
                // nada
            }
        }
    }

    private static boolean existeTabla(Connection cn, String tabla) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' "
                + "AND table_name = ? AND table_type = 'BASE TABLE'");
        try {
            ps.setString(1, tabla);
            return ps.executeQuery().next();
        } finally {
            ps.close();
        }
    }

    private static List<String> columnas(Connection cn, String tabla) throws SQLException {
        List<String> l = new ArrayList<String>();
        PreparedStatement ps = cn.prepareStatement("SELECT column_name FROM information_schema.columns WHERE table_schema = 'public' "
                + "AND table_name = ? ORDER BY ordinal_position");
        try {
            ps.setString(1, tabla);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                l.add(rs.getString(1));
            }
        } finally {
            ps.close();
        }
        return l;
    }

    private static String q(String ident) {
        return "\"" + ident.replace("\"", "\"\"") + "\"";
    }

    private static String firma(Connection cn) throws SQLException {
        StringBuilder sb = new StringBuilder("v" + VERSION);
        for (String t : TABLAS) {
            sb.append('|').append(t).append(':');
            if (existeTabla(cn, t)) {
                for (String c : columnas(cn, t)) {
                    sb.append(c).append(',');
                }
            }
        }
        sb.append("|producto:");
        for (String c : columnas(cn, "producto")) {
            sb.append(c).append(',');
        }
        // md5 en Java para no depender de funciones del servidor
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
            byte[] d = md.digest(sb.toString().getBytes("UTF-8"));
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < d.length; i++) {
                h.append(Character.forDigit((d[i] >> 4) & 15, 16)).append(Character.forDigit(d[i] & 15, 16));
            }
            return h.toString();
        } catch (Exception e) {
            return sb.toString();
        }
    }

    private static void ejecutar(Statement st, String sql) throws SQLException {
        st.execute(sql);
    }

    /** Crea o actualiza todo lo necesario. Es seguro llamarlo en cada inicio: si nada cambió, casi no hace nada. */
    private static void activar(Connection cn) throws SQLException {
        cn.setAutoCommit(false);
        Statement st = cn.createStatement();
        try {
            ejecutar(st, "SELECT pg_advisory_xact_lock(74610)");
            crearTablasBase(cn, st);
            String firmaActual = firma(cn);
            String guardada = meta(cn, "firma");
            boolean listo = firmaActual.equals(guardada) && existeEsquemaVistas(cn) && !hayTablasSueltas(cn);
            if (!listo) {
                crearFunciones(st);
                for (String t : TABLAS) {
                    if (existeTabla(cn, t)) {
                        prepararTabla(cn, st, t);
                    }
                }
                if (existeTabla(cn, "venta")) {
                    prepararNumeracion(cn, st);
                }
                reconstruirVistas(cn, st);
                ponerMeta(cn, "firma", firma(cn));
            }
            reconciliarStock(st);
            cn.commit();
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorada) {
                // nada
            }
            throw e;
        } finally {
            st.close();
        }
    }

    /** Tablas creadas por error dentro del esquema de vistas (taparían a las reales): se eliminan al reconstruir. */
    private static boolean hayTablasSueltas(Connection cn) throws SQLException {
        Statement st = cn.createStatement();
        try {
            ResultSet rs = st.executeQuery("SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace "
                    + "WHERE n.nspname = 'vc_suc' AND c.relkind = 'r'");
            return rs.next();
        } finally {
            st.close();
        }
    }

    private static String meta(Connection cn, String clave) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("SELECT valor FROM public.sucursal_meta WHERE clave = ?");
        try {
            ps.setString(1, clave);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getString(1) : null;
        } finally {
            ps.close();
        }
    }

    private static void ponerMeta(Connection cn, String clave, String valor) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("UPDATE public.sucursal_meta SET valor = ? WHERE clave = ?");
        try {
            ps.setString(1, valor);
            ps.setString(2, clave);
            if (ps.executeUpdate() == 0) {
                PreparedStatement ins = cn.prepareStatement("INSERT INTO public.sucursal_meta (clave, valor) VALUES (?, ?)");
                try {
                    ins.setString(1, clave);
                    ins.setString(2, valor);
                    ins.executeUpdate();
                } finally {
                    ins.close();
                }
            }
        } finally {
            ps.close();
        }
    }

    private static void crearTablasBase(Connection cn, Statement st) throws SQLException {
        ejecutar(st, "CREATE TABLE IF NOT EXISTS public.sucursal ("
                + "id integer PRIMARY KEY, nombre varchar(80) NOT NULL, direccion varchar(200), ciudad varchar(80), "
                + "telefono varchar(60), establecimiento varchar(10), punto varchar(10), "
                + "activa boolean NOT NULL DEFAULT true, principal boolean NOT NULL DEFAULT false)");
        ejecutar(st, "CREATE TABLE IF NOT EXISTS public.sucursal_usuario ("
                + "usuario_id integer NOT NULL, sucursal_id integer NOT NULL, PRIMARY KEY (usuario_id, sucursal_id))");
        ejecutar(st, "CREATE TABLE IF NOT EXISTS public.stock_sucursal ("
                + "sucursal_id integer NOT NULL, codprodu integer NOT NULL, stock numeric(18,4) NOT NULL DEFAULT 0, "
                + "PRIMARY KEY (sucursal_id, codprodu))");
        ejecutar(st, "CREATE TABLE IF NOT EXISTS public.sucursal_correlativo ("
                + "sucursal_id integer PRIMARY KEY, ultimo bigint NOT NULL DEFAULT 0)");
        ejecutar(st, "CREATE TABLE IF NOT EXISTS public.sucursal_meta (clave varchar(40) PRIMARY KEY, valor text)");
        ejecutar(st, "CREATE TABLE IF NOT EXISTS public.transferencia ("
                + "id integer PRIMARY KEY, fecha timestamp NOT NULL DEFAULT now(), origen integer NOT NULL, destino integer NOT NULL, "
                + "usuario_id integer, observacion varchar(200))");
        ejecutar(st, "CREATE TABLE IF NOT EXISTS public.transferencia_item ("
                + "transferencia_id integer NOT NULL, codprodu integer NOT NULL, cantidad numeric(18,4) NOT NULL)");
        // la sucursal principal ("Casa central") recibe todos los datos que ya existían
        ResultSet rs = st.executeQuery("SELECT 1 FROM public.sucursal");
        boolean hay = rs.next();
        rs.close();
        if (!hay) {
            PreparedStatement ps = cn.prepareStatement("INSERT INTO public.sucursal (id, nombre, direccion, ciudad, telefono, "
                    + "establecimiento, punto, activa, principal) VALUES (1, 'Casa central', ?, ?, ?, ?, ?, true, true)");
            try {
                ps.setString(1, Parametros.get(Parametros.EMPRESA_DIRECCION));
                ps.setString(2, Parametros.get(Parametros.EMPRESA_CIUDAD));
                ps.setString(3, Parametros.get(Parametros.EMPRESA_TELEFONO));
                ps.setString(4, Parametros.get(Parametros.TIMBRADO_ESTABLECIMIENTO));
                ps.setString(5, Parametros.get(Parametros.TIMBRADO_PUNTO));
                ps.executeUpdate();
            } finally {
                ps.close();
            }
        }
    }

    private static void crearFunciones(Statement st) throws SQLException {
        ejecutar(st, "CREATE OR REPLACE FUNCTION public.vc_sucursal_actual() RETURNS integer AS $f$ "
                + "DECLARE v text; "
                + "BEGIN "
                + "  BEGIN v := current_setting('ventcontrol.sucursal'); EXCEPTION WHEN OTHERS THEN v := NULL; END; "
                + "  IF v IS NULL OR v = '' THEN "
                + "    SELECT id::text INTO v FROM public.sucursal WHERE principal ORDER BY id LIMIT 1; "
                + "  END IF; "
                + "  RETURN v::integer; "
                + "END $f$ LANGUAGE plpgsql STABLE");
        ejecutar(st, "CREATE OR REPLACE FUNCTION public.vc_num(t text) RETURNS numeric AS $f$ "
                + "BEGIN "
                + "  IF t IS NULL OR trim(t) !~ '^-?[0-9]+(\\.[0-9]+)?([eE][-+]?[0-9]+)?$' THEN RETURN 0; END IF; "
                + "  RETURN trim(t)::numeric; "
                + "END $f$ LANGUAGE plpgsql IMMUTABLE");
        ejecutar(st, "CREATE OR REPLACE FUNCTION public.vc_fmt_stock(n numeric) RETURNS varchar AS $f$ "
                + "DECLARE s text; "
                + "BEGIN "
                + "  s := n::text; "
                + "  IF position('.' in s) > 0 THEN s := rtrim(rtrim(s, '0'), '.'); END IF; "
                + "  IF position('.' in s) = 0 THEN s := s || '.0'; END IF; "
                + "  RETURN s; "
                + "END $f$ LANGUAGE plpgsql IMMUTABLE");
    }

    /** Agrega sucursal_id (todo lo existente pasa a la sucursal principal) y un índice. */
    private static void prepararTabla(Connection cn, Statement st, String t) throws SQLException {
        if (!columnas(cn, t).contains("sucursal_id")) {
            ejecutar(st, "ALTER TABLE public." + q(t) + " ADD COLUMN sucursal_id integer");
            ejecutar(st, "UPDATE public." + q(t) + " SET sucursal_id = (SELECT min(id) FROM public.sucursal WHERE principal)");
            ejecutar(st, "ALTER TABLE public." + q(t) + " ALTER COLUMN sucursal_id SET DEFAULT public.vc_sucursal_actual()");
        }
        ResultSet rs = st.executeQuery("SELECT 1 FROM pg_indexes WHERE schemaname = 'public' AND indexname = 'ix_vc_" + t + "_suc'");
        boolean hay = rs.next();
        rs.close();
        if (!hay) {
            ejecutar(st, "CREATE INDEX ix_vc_" + t + "_suc ON public." + q(t) + " (sucursal_id)");
        }
    }

    /** Número de documento por sucursal: EEE-PPP-NNNNNNN (establecimiento, punto de expedición, correlativo de la sucursal). */
    private static void prepararNumeracion(Connection cn, Statement st) throws SQLException {
        if (!columnas(cn, "venta").contains("nro_documento")) {
            ejecutar(st, "ALTER TABLE public.venta ADD COLUMN nro_documento varchar(20)");
        }
    }

    private static void reconstruirVistas(Connection cn, Statement st) throws SQLException {
        ejecutar(st, "DROP SCHEMA IF EXISTS vc_suc CASCADE");
        ejecutar(st, "CREATE SCHEMA vc_suc");
        for (String t : TABLAS) {
            if (existeTabla(cn, t)) {
                ejecutar(st, "CREATE VIEW vc_suc." + q(t) + " AS SELECT * FROM public." + q(t)
                        + " WHERE sucursal_id = public.vc_sucursal_actual()");
            }
        }
        // producto: el stock que se ve (y se modifica) es el de la sucursal activa
        List<String> cols = columnas(cn, "producto");
        if (!cols.contains("stock") || !cols.contains("codprodu")) {
            throw new SQLException("La tabla producto no tiene las columnas codprodu y stock.");
        }
        StringBuilder sel = new StringBuilder();
        StringBuilder lista = new StringBuilder();
        StringBuilder valIns = new StringBuilder();
        StringBuilder setUpd = new StringBuilder();
        for (String c : cols) {
            if (sel.length() > 0) {
                sel.append(", ");
                lista.append(", ");
                valIns.append(", ");
            }
            lista.append(q(c));
            if (c.equals("stock")) {
                sel.append("public.vc_fmt_stock(coalesce((SELECT s.stock FROM public.stock_sucursal s WHERE s.sucursal_id = "
                        + "public.vc_sucursal_actual() AND s.codprodu = p.codprodu), 0)) AS stock");
                valIns.append("public.vc_fmt_stock(n)");
            } else {
                sel.append("p.").append(q(c));
                valIns.append("NEW.").append(q(c));
                if (setUpd.length() > 0) {
                    setUpd.append(", ");
                }
                setUpd.append(q(c)).append(" = NEW.").append(q(c));
            }
        }
        ejecutar(st, "CREATE VIEW vc_suc.producto AS SELECT " + sel + " FROM public.producto p");

        ejecutar(st, "CREATE OR REPLACE FUNCTION public.vc_producto_ins() RETURNS trigger AS $f$ "
                + "DECLARE n numeric; s integer; "
                + "BEGIN "
                + "  s := public.vc_sucursal_actual(); n := public.vc_num(NEW.stock); "
                + "  INSERT INTO public.producto (" + lista + ") VALUES (" + valIns + "); "
                + "  INSERT INTO public.stock_sucursal (sucursal_id, codprodu, stock) VALUES (s, NEW.codprodu, n); "
                + "  RETURN NEW; "
                + "END $f$ LANGUAGE plpgsql");
        ejecutar(st, "CREATE OR REPLACE FUNCTION public.vc_producto_upd() RETURNS trigger AS $f$ "
                + "DECLARE n numeric; o numeric; s integer; "
                + "BEGIN "
                + "  s := public.vc_sucursal_actual(); "
                + "  n := public.vc_num(NEW.stock); "
                + "  SELECT x.stock INTO o FROM public.stock_sucursal x WHERE x.sucursal_id = s AND x.codprodu = OLD.codprodu; "
                + "  o := coalesce(o, 0); "
                + "  UPDATE public.producto SET " + setUpd + " WHERE codprodu = OLD.codprodu; "
                + "  IF n <> o THEN "
                + "    UPDATE public.stock_sucursal SET stock = n WHERE sucursal_id = s AND codprodu = OLD.codprodu; "
                + "    IF NOT FOUND THEN "
                + "      INSERT INTO public.stock_sucursal (sucursal_id, codprodu, stock) VALUES (s, OLD.codprodu, n); "
                + "    END IF; "
                + "    UPDATE public.producto SET stock = public.vc_fmt_stock(public.vc_num(stock) + (n - o)) WHERE codprodu = OLD.codprodu; "
                + "  END IF; "
                + "  RETURN NEW; "
                + "END $f$ LANGUAGE plpgsql");
        ejecutar(st, "CREATE OR REPLACE FUNCTION public.vc_producto_del() RETURNS trigger AS $f$ "
                + "BEGIN "
                + "  DELETE FROM public.producto WHERE codprodu = OLD.codprodu; "
                + "  DELETE FROM public.stock_sucursal WHERE codprodu = OLD.codprodu; "
                + "  RETURN OLD; "
                + "END $f$ LANGUAGE plpgsql");
        ejecutar(st, "CREATE TRIGGER vc_producto_ins INSTEAD OF INSERT ON vc_suc.producto FOR EACH ROW EXECUTE PROCEDURE public.vc_producto_ins()");
        ejecutar(st, "CREATE TRIGGER vc_producto_upd INSTEAD OF UPDATE ON vc_suc.producto FOR EACH ROW EXECUTE PROCEDURE public.vc_producto_upd()");
        ejecutar(st, "CREATE TRIGGER vc_producto_del INSTEAD OF DELETE ON vc_suc.producto FOR EACH ROW EXECUTE PROCEDURE public.vc_producto_del()");

        if (existeTabla(cn, "venta")) {
            ejecutar(st, "CREATE OR REPLACE FUNCTION public.vc_venta_nro() RETURNS trigger AS $f$ "
                    + "DECLARE n bigint; e text; p text; "
                    + "BEGIN "
                    + "  IF NEW.nro_documento IS NOT NULL AND NEW.nro_documento <> '' THEN RETURN NEW; END IF; "
                    + "  UPDATE public.sucursal_correlativo SET ultimo = ultimo + 1 WHERE sucursal_id = NEW.sucursal_id RETURNING ultimo INTO n; "
                    + "  IF n IS NULL THEN "
                    + "    INSERT INTO public.sucursal_correlativo (sucursal_id, ultimo) VALUES (NEW.sucursal_id, 1); n := 1; "
                    + "  END IF; "
                    + "  SELECT coalesce(nullif(establecimiento, ''), '001'), coalesce(nullif(punto, ''), '001') INTO e, p "
                    + "    FROM public.sucursal WHERE id = NEW.sucursal_id; "
                    + "  NEW.nro_documento := lpad(coalesce(e, '001'), 3, '0') || '-' || lpad(coalesce(p, '001'), 3, '0') || '-' || lpad(n::text, 7, '0'); "
                    + "  RETURN NEW; "
                    + "END $f$ LANGUAGE plpgsql");
            ejecutar(st, "DROP TRIGGER IF EXISTS vc_venta_nro ON public.venta");
            ejecutar(st, "CREATE TRIGGER vc_venta_nro BEFORE INSERT ON public.venta FOR EACH ROW EXECUTE PROCEDURE public.vc_venta_nro()");
        }
    }

    /**
     * Mantiene la regla "el stock de producto es el total de las sucursales": las filas de la sucursal principal absorben
     * cualquier diferencia (por ejemplo, si se trabajó un tiempo con el parámetro en NO).
     */
    private static void reconciliarStock(Statement st) throws SQLException {
        ejecutar(st, "INSERT INTO public.stock_sucursal (sucursal_id, codprodu, stock) "
                + "SELECT (SELECT min(id) FROM public.sucursal WHERE principal), p.codprodu, 0 FROM public.producto p "
                + "WHERE NOT EXISTS (SELECT 1 FROM public.stock_sucursal s WHERE s.codprodu = p.codprodu "
                + "AND s.sucursal_id = (SELECT min(id) FROM public.sucursal WHERE principal))");
        ejecutar(st, "UPDATE public.stock_sucursal s SET stock = public.vc_num(p.stock) - coalesce((SELECT sum(o.stock) "
                + "FROM public.stock_sucursal o WHERE o.codprodu = s.codprodu AND o.sucursal_id <> s.sucursal_id), 0) "
                + "FROM public.producto p WHERE p.codprodu = s.codprodu "
                + "AND s.sucursal_id = (SELECT min(id) FROM public.sucursal WHERE principal) "
                + "AND s.stock <> public.vc_num(p.stock) - coalesce((SELECT sum(o.stock) FROM public.stock_sucursal o "
                + "WHERE o.codprodu = s.codprodu AND o.sucursal_id <> s.sucursal_id), 0)");
    }

    // ------------------------------------------------------------------ sucursal de la sesión

    /** Sucursales que puede usar el usuario: las asignadas; si no tiene ninguna asignada, todas las activas. */
    public static List<Suc> permitidas(int usuarioId) {
        List<Suc> todas = listar(true);
        Set<Integer> asignadas = asignadasA(usuarioId);
        if (asignadas.isEmpty()) {
            return todas;
        }
        List<Suc> r = new ArrayList<Suc>();
        for (Suc s : todas) {
            if (asignadas.contains(s.id)) {
                r.add(s);
            }
        }
        return r.isEmpty() ? todas : r;
    }

    /** true si el usuario puede ver la vista consolidada (administradores y usuarios sin sucursal asignada). */
    public static boolean puedeConsolidar(int usuarioId) {
        return Sesion.esAdmin() || asignadasA(usuarioId).isEmpty();
    }

    private static Set<Integer> asignadasA(int usuarioId) {
        Set<Integer> r = new HashSet<Integer>();
        Connection cn = null;
        try {
            cn = abrir();
            PreparedStatement ps = cn.prepareStatement("SELECT sucursal_id FROM public.sucursal_usuario WHERE usuario_id = ?");
            ps.setInt(1, usuarioId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                r.add(rs.getInt(1));
            }
            ps.close();
        } catch (Exception e) {
            // sin asignaciones
        } finally {
            cerrar(cn);
        }
        return r;
    }

    /** Cambia la sucursal de trabajo (0 = todas). Las conexiones nuevas ya usan la nueva; las ventanas abiertas conservan lo que muestran. */
    public static void fijarActual(int id) {
        actual = Math.max(0, id);
        datosActual = actual == 0 ? null : obtener(actual);
        if (actual > 0 && datosActual == null) {
            actual = 0;
        }
        Parametros.recargar();
    }

    // ------------------------------------------------------------------ datos de sucursales

    public static List<Suc> listar(boolean soloActivas) {
        List<Suc> l = new ArrayList<Suc>();
        Connection cn = null;
        try {
            cn = abrir();
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT id, nombre, direccion, ciudad, telefono, establecimiento, punto, activa, principal "
                    + "FROM public.sucursal" + (soloActivas ? " WHERE activa" : "") + " ORDER BY principal DESC, id");
            while (rs.next()) {
                l.add(leer(rs));
            }
            st.close();
        } catch (Exception e) {
            // lista vacía
        } finally {
            cerrar(cn);
        }
        return l;
    }

    private static Suc leer(ResultSet rs) throws SQLException {
        Suc s = new Suc();
        s.id = rs.getInt(1);
        s.nombre = nz(rs.getString(2));
        s.direccion = nz(rs.getString(3));
        s.ciudad = nz(rs.getString(4));
        s.telefono = nz(rs.getString(5));
        s.establecimiento = nz(rs.getString(6));
        s.punto = nz(rs.getString(7));
        s.activa = rs.getBoolean(8);
        s.principal = rs.getBoolean(9);
        return s;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    public static Suc obtener(int id) {
        for (Suc s : listar(false)) {
            if (s.id == id) {
                return s;
            }
        }
        return null;
    }

    /** Inserta (id 0) o modifica una sucursal. Devuelve su id. */
    public static int guardar(Suc s) throws SQLException {
        Connection cn = null;
        try {
            cn = abrir();
            if (s.id <= 0) {
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery("SELECT coalesce(max(id), 0) + 1 FROM public.sucursal");
                rs.next();
                s.id = rs.getInt(1);
                st.close();
                PreparedStatement ps = cn.prepareStatement("INSERT INTO public.sucursal (id, nombre, direccion, ciudad, telefono, "
                        + "establecimiento, punto, activa, principal) VALUES (?, ?, ?, ?, ?, ?, ?, ?, false)");
                ps.setInt(1, s.id);
                poner(ps, 2, s);
                ps.executeUpdate();
                ps.close();
            } else {
                PreparedStatement ps = cn.prepareStatement("UPDATE public.sucursal SET nombre = ?, direccion = ?, ciudad = ?, "
                        + "telefono = ?, establecimiento = ?, punto = ?, activa = ? WHERE id = ?");
                poner(ps, 1, s);
                ps.setInt(8, s.id);
                ps.executeUpdate();
                ps.close();
            }
            return s.id;
        } catch (Exception e) {
            if (e instanceof SQLException) {
                throw (SQLException) e;
            }
            throw new SQLException(e.getMessage());
        } finally {
            cerrar(cn);
        }
    }

    private static void poner(PreparedStatement ps, int i, Suc s) throws SQLException {
        ps.setString(i, s.nombre.trim());
        ps.setString(i + 1, s.direccion.trim());
        ps.setString(i + 2, s.ciudad.trim());
        ps.setString(i + 3, s.telefono.trim());
        ps.setString(i + 4, s.establecimiento.trim());
        ps.setString(i + 5, s.punto.trim());
        ps.setBoolean(i + 6, s.activa);
    }

    /** Usuarios con una marca de si están asignados a la sucursal: {id, nombre, Boolean asignado}. */
    public static List<Object[]> usuarios(int sucursalId) {
        List<Object[]> l = new ArrayList<Object[]>();
        Connection cn = null;
        try {
            cn = abrir();
            PreparedStatement ps = cn.prepareStatement("SELECT u.id, u.usuario, (su.usuario_id IS NOT NULL) FROM public.usuario u "
                    + "LEFT JOIN public.sucursal_usuario su ON su.usuario_id = u.id AND su.sucursal_id = ? ORDER BY u.usuario");
            ps.setInt(1, sucursalId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                l.add(new Object[]{rs.getInt(1), rs.getString(2), rs.getBoolean(3)});
            }
            ps.close();
        } catch (Exception e) {
            // vacío
        } finally {
            cerrar(cn);
        }
        return l;
    }

    /** Reemplaza los usuarios asignados a la sucursal. */
    public static void asignar(int sucursalId, List<Integer> usuarios) throws SQLException {
        Connection cn = null;
        try {
            cn = abrir();
            cn.setAutoCommit(false);
            PreparedStatement del = cn.prepareStatement("DELETE FROM public.sucursal_usuario WHERE sucursal_id = ?");
            del.setInt(1, sucursalId);
            del.executeUpdate();
            del.close();
            PreparedStatement ins = cn.prepareStatement("INSERT INTO public.sucursal_usuario (usuario_id, sucursal_id) VALUES (?, ?)");
            for (Integer u : usuarios) {
                ins.setInt(1, u);
                ins.setInt(2, sucursalId);
                ins.executeUpdate();
            }
            ins.close();
            cn.commit();
        } catch (Exception e) {
            if (cn != null) {
                try {
                    cn.rollback();
                } catch (SQLException ignorada) {
                    // nada
                }
            }
            if (e instanceof SQLException) {
                throw (SQLException) e;
            }
            throw new SQLException(e.getMessage());
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ transferencias

    /**
     * Pasa mercadería de una sucursal a otra: descuenta del origen, suma al destino y registra la transferencia, todo en
     * una transacción. El stock total del producto no cambia. {@code items}: {codprodu (Integer), cantidad (Double)}.
     */
    public static int transferir(int origen, int destino, List<Object[]> items, String obs, int usuarioId) throws SQLException {
        if (origen == destino) {
            throw new SQLException("El origen y el destino deben ser distintos.");
        }
        if (items.isEmpty()) {
            throw new SQLException("No hay productos para transferir.");
        }
        Connection cn = null;
        try {
            cn = abrir();
            cn.setAutoCommit(false);
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT coalesce(max(id), 0) + 1 FROM public.transferencia");
            rs.next();
            int id = rs.getInt(1);
            st.close();
            PreparedStatement cab = cn.prepareStatement("INSERT INTO public.transferencia (id, fecha, origen, destino, usuario_id, observacion) "
                    + "VALUES (?, now(), ?, ?, ?, ?)");
            cab.setInt(1, id);
            cab.setInt(2, origen);
            cab.setInt(3, destino);
            cab.setInt(4, usuarioId);
            cab.setString(5, obs == null ? "" : obs);
            cab.executeUpdate();
            cab.close();
            PreparedStatement sel = cn.prepareStatement("SELECT stock FROM public.stock_sucursal WHERE sucursal_id = ? AND codprodu = ? FOR UPDATE");
            PreparedStatement nom = cn.prepareStatement("SELECT nomprodu FROM public.producto WHERE codprodu = ?");
            PreparedStatement upd = cn.prepareStatement("UPDATE public.stock_sucursal SET stock = stock + ? WHERE sucursal_id = ? AND codprodu = ?");
            PreparedStatement ins = cn.prepareStatement("INSERT INTO public.stock_sucursal (sucursal_id, codprodu, stock) VALUES (?, ?, ?)");
            PreparedStatement it = cn.prepareStatement("INSERT INTO public.transferencia_item (transferencia_id, codprodu, cantidad) VALUES (?, ?, ?)");
            for (Object[] x : items) {
                int cod = ((Integer) x[0]).intValue();
                java.math.BigDecimal cant = new java.math.BigDecimal(x[1].toString());
                if (cant.signum() <= 0) {
                    throw new SQLException("La cantidad debe ser mayor que cero.");
                }
                sel.setInt(1, origen);
                sel.setInt(2, cod);
                ResultSet r = sel.executeQuery();
                java.math.BigDecimal hay = r.next() ? r.getBigDecimal(1) : java.math.BigDecimal.ZERO;
                r.close();
                if (hay.compareTo(cant) < 0) {
                    nom.setInt(1, cod);
                    ResultSet rn = nom.executeQuery();
                    String n = rn.next() ? rn.getString(1) : String.valueOf(cod);
                    rn.close();
                    throw new SQLException("No alcanza el stock de \"" + n + "\" en la sucursal de origen (hay "
                            + hay.stripTrailingZeros().toPlainString() + ", se pidieron " + cant.stripTrailingZeros().toPlainString() + ").");
                }
                upd.setBigDecimal(1, cant.negate());
                upd.setInt(2, origen);
                upd.setInt(3, cod);
                upd.executeUpdate();
                upd.setBigDecimal(1, cant);
                upd.setInt(2, destino);
                upd.setInt(3, cod);
                if (upd.executeUpdate() == 0) {
                    ins.setInt(1, destino);
                    ins.setInt(2, cod);
                    ins.setBigDecimal(3, cant);
                    ins.executeUpdate();
                }
                it.setInt(1, id);
                it.setInt(2, cod);
                it.setBigDecimal(3, cant);
                it.executeUpdate();
            }
            cn.commit();
            return id;
        } catch (SQLException e) {
            if (cn != null) {
                try {
                    cn.rollback();
                } catch (SQLException ignorada) {
                    // nada
                }
            }
            throw e;
        } catch (Exception e) {
            if (cn != null) {
                try {
                    cn.rollback();
                } catch (SQLException ignorada) {
                    // nada
                }
            }
            throw new SQLException(e.getMessage());
        } finally {
            cerrar(cn);
        }
    }

    /** Conexión para las pantallas de sucursales (siempre sobre las tablas reales, sin las vistas de la sucursal activa). */
    static Connection conexion() throws Exception {
        return abrir();
    }
}
