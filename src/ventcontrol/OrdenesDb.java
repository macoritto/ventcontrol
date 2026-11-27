package ventcontrol;

import claseConectar.conectar;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos de las órdenes de trabajo del taller y la gomería: empleados (con salario y comisión), vehículos de los clientes,
 * las órdenes con sus servicios y repuestos, y las comisiones que se generan al cobrar. El cobro en sí lo hace la venta
 * normal (caja, stock, medios de pago): la orden solo guarda en qué venta se cobró.
 */
final class OrdenesDb {

    static final String PARAM_COMISIONES = "taller.comisiones";
    static final String[] AREAS = {"TALLER", "GOMERIA"};
    static final String ABIERTA = "ABIERTA", EN_PROCESO = "EN PROCESO", TERMINADA = "TERMINADA", COBRADA = "COBRADA",
            CANCELADA = "CANCELADA";
    static final String[] ESTADOS = {ABIERTA, EN_PROCESO, TERMINADA, COBRADA, CANCELADA};
    static final String REPUESTO = "REPUESTO", SERVICIO = "SERVICIO";

    private static boolean esquemaListo = false;

    private OrdenesDb() {
    }

    // ------------------------------------------------------------------ modelos

    static final class Empleado {

        int id;
        String nombre = "", ci = "", telefono = "", cargo = "", area = "AMBOS";
        long salario;
        double comisionPct;
        boolean activo = true;

        @Override
        public String toString() {
            return nombre;
        }
    }

    static final class Vehiculo {

        int id, clienteId;
        String patente = "", marca = "", modelo = "", anio = "", color = "", notas = "";

        @Override
        public String toString() {
            String x = patente;
            String d = (marca + " " + modelo).trim();
            return d.isEmpty() ? x : x + " - " + d;
        }
    }

    static final class Item {

        int id, empleadoId;
        String tipo = SERVICIO, codprodu = "", descripcion = "";
        double cantidad = 1;
        long costo, precio;
        /** null = usar la comisión del empleado. */
        Double comisionPct;

        long subtotal() {
            return Math.round(cantidad * precio);
        }
    }

    static final class Orden {

        int id, numero, clienteId, vehiculoId, km, empleadoId, usuarioId;
        String area = "TALLER", problema = "", diagnostico = "", estado = ABIERTA, ventaCod;
        Timestamp fecha;
        long total;
        String clienteNombre = "", vehiculoTxt = "", empleadoNombre = "";
        final List<Item> items = new ArrayList<Item>();

        long calcularTotal() {
            long t = 0;
            for (Item i : items) {
                t += i.subtotal();
            }
            return t;
        }

        boolean editable() {
            return !COBRADA.equals(estado) && !CANCELADA.equals(estado);
        }
    }

    static final class Comision {

        int id, ordenId, ordenNumero, empleadoId;
        String empleado = "", ventaCod;
        long base, monto;
        double pct;
        Timestamp fecha, fechaPago;
        boolean pagada;
    }

    // ------------------------------------------------------------------ esquema y parámetros

    static synchronized void asegurarEsquema() throws SQLException {
        if (esquemaListo) {
            return;
        }
        Connection cn = new conectar().conexion();
        try {
            Statement st = cn.createStatement();
            st.executeUpdate("CREATE TABLE IF NOT EXISTS empleado (id serial PRIMARY KEY, nombre varchar(120) NOT NULL)");
            String[] colsEmp = {"ci varchar(30)", "telefono varchar(40)", "cargo varchar(60)",
                "area varchar(10) DEFAULT 'AMBOS'", "salario bigint DEFAULT 0", "comision_pct numeric(5,2) DEFAULT 0",
                "activo boolean DEFAULT true"};
            for (String c : colsEmp) {
                agregarColumna(cn, "empleado", c);
            }
            st.executeUpdate("CREATE TABLE IF NOT EXISTS vehiculo (id serial PRIMARY KEY, cliente_id integer, "
                    + "patente varchar(20) NOT NULL, marca varchar(60), modelo varchar(60), anio varchar(10), "
                    + "color varchar(30), notas text, activo boolean DEFAULT true)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS orden_trabajo (id serial PRIMARY KEY, numero integer NOT NULL, "
                    + "fecha timestamp DEFAULT now(), area varchar(10) NOT NULL, cliente_id integer, vehiculo_id integer, "
                    + "km integer, problema text, diagnostico text, empleado_id integer, "
                    + "estado varchar(12) NOT NULL DEFAULT 'ABIERTA', total bigint DEFAULT 0, venta_cod varchar(40), "
                    + "fecha_cobro timestamp, usuario_id integer)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS orden_trabajo_item (id serial PRIMARY KEY, orden_id integer NOT NULL, "
                    + "tipo varchar(10) NOT NULL, codprodu varchar(40) NOT NULL, descripcion varchar(200), "
                    + "cantidad numeric(12,2) NOT NULL DEFAULT 1, costo bigint DEFAULT 0, precio bigint NOT NULL DEFAULT 0, "
                    + "empleado_id integer, comision_pct numeric(5,2))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS comision_ot (id serial PRIMARY KEY, orden_id integer NOT NULL, "
                    + "empleado_id integer NOT NULL, base bigint NOT NULL, pct numeric(5,2) NOT NULL, monto bigint NOT NULL, "
                    + "venta_cod varchar(40), fecha timestamp DEFAULT now(), pagada boolean DEFAULT false, "
                    + "fecha_pago timestamp)");
            crearIndice(cn, "orden_trabajo_estado_idx", "orden_trabajo (estado, area)");
            crearIndice(cn, "orden_trabajo_item_orden_idx", "orden_trabajo_item (orden_id)");
            st.close();
            esquemaListo = true;
        } finally {
            cerrar(cn);
        }
    }

    /** Agrega la columna si falta (sin "IF NOT EXISTS", que las versiones viejas de PostgreSQL no entienden). */
    private static void agregarColumna(Connection cn, String tabla, String definicion) throws SQLException {
        String columna = definicion.substring(0, definicion.indexOf(' '));
        PreparedStatement ps = cn.prepareStatement("SELECT 1 FROM information_schema.columns WHERE table_schema = current_schema() "
                + "AND table_name = ? AND column_name = ?");
        ps.setString(1, tabla);
        ps.setString(2, columna);
        ResultSet rs = ps.executeQuery();
        boolean existe = rs.next();
        rs.close();
        ps.close();
        if (!existe) {
            Statement st = cn.createStatement();
            st.executeUpdate("ALTER TABLE " + tabla + " ADD COLUMN " + definicion);
            st.close();
        }
    }

    private static void crearIndice(Connection cn, String nombre, String sobre) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("SELECT 1 FROM pg_indexes WHERE schemaname = current_schema() AND indexname = ?");
        ps.setString(1, nombre);
        ResultSet rs = ps.executeQuery();
        boolean existe = rs.next();
        rs.close();
        ps.close();
        if (!existe) {
            Statement st = cn.createStatement();
            st.executeUpdate("CREATE INDEX " + nombre + " ON " + sobre);
            st.close();
        }
    }

    /** El administrador decide en Parámetros si se pagan comisiones a los mecánicos y gomeros. */
    static boolean comisionesActivas() {
        String v = Parametros.get(PARAM_COMISIONES);
        return "SI".equalsIgnoreCase(v.trim()) || "SÍ".equalsIgnoreCase(v.trim());
    }

    // ------------------------------------------------------------------ empleados

    static List<Empleado> empleados(boolean soloActivos, String area) throws SQLException {
        asegurarEsquema();
        List<Empleado> r = new ArrayList<Empleado>();
        Connection cn = new conectar().conexion();
        try {
            String sql = "SELECT id, nombre, coalesce(ci,'') ci, coalesce(telefono,'') telefono, coalesce(cargo,'') cargo, "
                    + "coalesce(area,'AMBOS') area, coalesce(salario,0) salario, coalesce(comision_pct,0) comision_pct, "
                    + "coalesce(activo,true) activo FROM empleado WHERE 1=1";
            if (soloActivos) {
                sql += " AND coalesce(activo,true)";
            }
            if (area != null) {
                sql += " AND coalesce(area,'AMBOS') IN ('AMBOS', ?)";
            }
            sql += " ORDER BY nombre";
            PreparedStatement ps = cn.prepareStatement(sql);
            if (area != null) {
                ps.setString(1, area);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Empleado e = new Empleado();
                e.id = rs.getInt("id");
                e.nombre = rs.getString("nombre");
                e.ci = rs.getString("ci");
                e.telefono = rs.getString("telefono");
                e.cargo = rs.getString("cargo");
                e.area = rs.getString("area");
                e.salario = rs.getLong("salario");
                e.comisionPct = rs.getDouble("comision_pct");
                e.activo = rs.getBoolean("activo");
                r.add(e);
            }
            rs.close();
            ps.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    static void guardarEmpleado(Empleado e) throws SQLException {
        asegurarEsquema();
        Connection cn = new conectar().conexion();
        try {
            PreparedStatement ps;
            if (e.id == 0) {
                ps = cn.prepareStatement("INSERT INTO empleado (nombre, ci, telefono, cargo, area, salario, comision_pct, activo) "
                        + "VALUES (?,?,?,?,?,?,?,?)");
            } else {
                ps = cn.prepareStatement("UPDATE empleado SET nombre=?, ci=?, telefono=?, cargo=?, area=?, salario=?, "
                        + "comision_pct=?, activo=? WHERE id=?");
                ps.setInt(9, e.id);
            }
            ps.setString(1, e.nombre.trim());
            ps.setString(2, e.ci.trim());
            ps.setString(3, e.telefono.trim());
            ps.setString(4, e.cargo.trim());
            ps.setString(5, e.area);
            ps.setLong(6, e.salario);
            ps.setDouble(7, e.comisionPct);
            ps.setBoolean(8, e.activo);
            ps.executeUpdate();
            ps.close();
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ vehículos

    static List<Vehiculo> vehiculos(int clienteId) throws SQLException {
        asegurarEsquema();
        List<Vehiculo> r = new ArrayList<Vehiculo>();
        Connection cn = new conectar().conexion();
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT id, cliente_id, patente, coalesce(marca,'') marca, "
                    + "coalesce(modelo,'') modelo, coalesce(anio,'') anio, coalesce(color,'') color, coalesce(notas,'') notas "
                    + "FROM vehiculo WHERE cliente_id=? AND coalesce(activo,true) ORDER BY patente");
            ps.setInt(1, clienteId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                r.add(leerVehiculo(rs));
            }
            rs.close();
            ps.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    private static Vehiculo leerVehiculo(ResultSet rs) throws SQLException {
        Vehiculo v = new Vehiculo();
        v.id = rs.getInt("id");
        v.clienteId = rs.getInt("cliente_id");
        v.patente = rs.getString("patente");
        v.marca = rs.getString("marca");
        v.modelo = rs.getString("modelo");
        v.anio = rs.getString("anio");
        v.color = rs.getString("color");
        v.notas = rs.getString("notas");
        return v;
    }

    /** Guarda el vehículo (alta o cambio) y devuelve su id. */
    static int guardarVehiculo(Vehiculo v) throws SQLException {
        asegurarEsquema();
        Connection cn = new conectar().conexion();
        try {
            int id = v.id;
            PreparedStatement ps;
            if (id == 0) {
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery("SELECT nextval(pg_get_serial_sequence('vehiculo','id'))");
                rs.next();
                id = rs.getInt(1);
                rs.close();
                st.close();
                ps = cn.prepareStatement("INSERT INTO vehiculo (cliente_id, patente, marca, modelo, anio, color, notas, id) "
                        + "VALUES (?,?,?,?,?,?,?,?)");
            } else {
                ps = cn.prepareStatement("UPDATE vehiculo SET cliente_id=?, patente=?, marca=?, modelo=?, anio=?, color=?, "
                        + "notas=? WHERE id=?");
            }
            ps.setInt(1, v.clienteId);
            ps.setString(2, v.patente.trim().toUpperCase());
            ps.setString(3, v.marca.trim().toUpperCase());
            ps.setString(4, v.modelo.trim().toUpperCase());
            ps.setString(5, v.anio.trim());
            ps.setString(6, v.color.trim().toUpperCase());
            ps.setString(7, v.notas.trim());
            ps.setInt(8, id);
            ps.executeUpdate();
            ps.close();
            return id;
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ órdenes

    private static final String SELECT_ORDEN = "SELECT o.*, trim(coalesce(c.nombre,'') || ' ' || coalesce(c.apellido,'')) AS cliente_nombre, "
            + "coalesce(v.patente,'') || CASE WHEN v.id IS NULL THEN '' ELSE ' ' || coalesce(v.marca,'') || ' ' || "
            + "coalesce(v.modelo,'') END AS vehiculo_txt, coalesce(e.nombre,'') AS empleado_nombre "
            + "FROM orden_trabajo o LEFT JOIN cliente c ON c.id::text=o.cliente_id::text LEFT JOIN vehiculo v ON v.id=o.vehiculo_id "
            + "LEFT JOIN empleado e ON e.id=o.empleado_id ";

    private static Orden leerOrden(ResultSet rs) throws SQLException {
        Orden o = new Orden();
        o.id = rs.getInt("id");
        o.numero = rs.getInt("numero");
        o.fecha = rs.getTimestamp("fecha");
        o.area = rs.getString("area");
        o.clienteId = rs.getInt("cliente_id");
        o.vehiculoId = rs.getInt("vehiculo_id");
        o.km = rs.getInt("km");
        o.problema = nz(rs.getString("problema"));
        o.diagnostico = nz(rs.getString("diagnostico"));
        o.empleadoId = rs.getInt("empleado_id");
        o.estado = rs.getString("estado");
        o.total = rs.getLong("total");
        o.ventaCod = rs.getString("venta_cod");
        o.usuarioId = rs.getInt("usuario_id");
        o.clienteNombre = nz(rs.getString("cliente_nombre"));
        o.vehiculoTxt = nz(rs.getString("vehiculo_txt")).trim();
        o.empleadoNombre = nz(rs.getString("empleado_nombre"));
        return o;
    }

    /** Órdenes para la lista; {@code estado} y {@code area} en null significan "todas". */
    static List<Orden> ordenes(String estado, String area, boolean soloPendientes) throws SQLException {
        asegurarEsquema();
        List<Orden> r = new ArrayList<Orden>();
        Connection cn = new conectar().conexion();
        try {
            String sql = SELECT_ORDEN + "WHERE 1=1";
            if (soloPendientes) {
                sql += " AND o.estado IN ('ABIERTA','EN PROCESO','TERMINADA')";
            } else if (estado != null) {
                sql += " AND o.estado=?";
            }
            if (area != null) {
                sql += " AND o.area=?";
            }
            sql += " ORDER BY o.numero DESC";
            PreparedStatement ps = cn.prepareStatement(sql);
            int i = 1;
            if (!soloPendientes && estado != null) {
                ps.setString(i++, estado);
            }
            if (area != null) {
                ps.setString(i++, area);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                r.add(leerOrden(rs));
            }
            rs.close();
            ps.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    static Orden orden(int id) throws SQLException {
        asegurarEsquema();
        Connection cn = new conectar().conexion();
        try {
            PreparedStatement ps = cn.prepareStatement(SELECT_ORDEN + "WHERE o.id=?");
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                rs.close();
                ps.close();
                return null;
            }
            Orden o = leerOrden(rs);
            rs.close();
            ps.close();
            PreparedStatement pi = cn.prepareStatement("SELECT * FROM orden_trabajo_item WHERE orden_id=? ORDER BY id");
            pi.setInt(1, id);
            ResultSet ri = pi.executeQuery();
            while (ri.next()) {
                Item it = new Item();
                it.id = ri.getInt("id");
                it.tipo = ri.getString("tipo");
                it.codprodu = ri.getString("codprodu");
                it.descripcion = nz(ri.getString("descripcion"));
                it.cantidad = ri.getDouble("cantidad");
                it.costo = ri.getLong("costo");
                it.precio = ri.getLong("precio");
                it.empleadoId = ri.getInt("empleado_id");
                double pct = ri.getDouble("comision_pct");
                it.comisionPct = ri.wasNull() ? null : Double.valueOf(pct);
                o.items.add(it);
            }
            ri.close();
            pi.close();
            return o;
        } finally {
            cerrar(cn);
        }
    }

    /** Guarda la orden con sus ítems en una sola transacción. Devuelve el id. */
    static int guardarOrden(Orden o) throws SQLException {
        asegurarEsquema();
        if (!o.editable() && o.id != 0) {
            throw new SQLException("La orden está " + o.estado.toLowerCase() + " y ya no se puede modificar.");
        }
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            int id = o.id;
            o.total = o.calcularTotal();
            if (id == 0) {
                Statement st = cn.createStatement();
                st.execute("LOCK TABLE orden_trabajo IN SHARE ROW EXCLUSIVE MODE");
                ResultSet rs = st.executeQuery("SELECT coalesce(max(numero),0)+1, nextval(pg_get_serial_sequence('orden_trabajo','id')) FROM orden_trabajo");
                rs.next();
                o.numero = rs.getInt(1);
                id = rs.getInt(2);
                rs.close();
                st.close();
                PreparedStatement ps = cn.prepareStatement("INSERT INTO orden_trabajo (numero, area, cliente_id, vehiculo_id, km, "
                        + "problema, diagnostico, empleado_id, estado, total, usuario_id, id) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)");
                llenarCabecera(ps, o, id);
                ps.executeUpdate();
                ps.close();
            } else {
                PreparedStatement ps = cn.prepareStatement("UPDATE orden_trabajo SET numero=?, area=?, cliente_id=?, vehiculo_id=?, "
                        + "km=?, problema=?, diagnostico=?, empleado_id=?, estado=?, total=?, usuario_id=? WHERE id=?");
                llenarCabecera(ps, o, id);
                ps.executeUpdate();
                ps.close();
                PreparedStatement del = cn.prepareStatement("DELETE FROM orden_trabajo_item WHERE orden_id=?");
                del.setInt(1, id);
                del.executeUpdate();
                del.close();
            }
            for (Item it : o.items) {
                PreparedStatement pi = cn.prepareStatement("INSERT INTO orden_trabajo_item (orden_id, tipo, codprodu, descripcion, "
                        + "cantidad, costo, precio, empleado_id, comision_pct) VALUES (?,?,?,?,?,?,?,?,?)");
                pi.setInt(1, id);
                pi.setString(2, it.tipo);
                pi.setString(3, it.codprodu);
                pi.setString(4, it.descripcion);
                pi.setDouble(5, it.cantidad);
                pi.setLong(6, it.costo);
                pi.setLong(7, it.precio);
                if (it.empleadoId > 0) {
                    pi.setInt(8, it.empleadoId);
                } else {
                    pi.setNull(8, java.sql.Types.INTEGER);
                }
                if (it.comisionPct != null) {
                    pi.setDouble(9, it.comisionPct.doubleValue());
                } else {
                    pi.setNull(9, java.sql.Types.NUMERIC);
                }
                pi.executeUpdate();
                pi.close();
            }
            cn.commit();
            o.id = id;
            return id;
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorada) {
                // nada
            }
            throw e;
        } finally {
            cerrar(cn);
        }
    }

    private static void llenarCabecera(PreparedStatement ps, Orden o, int id) throws SQLException {
        ps.setInt(1, o.numero);
        ps.setString(2, o.area);
        ps.setInt(3, o.clienteId);
        if (o.vehiculoId > 0) {
            ps.setInt(4, o.vehiculoId);
        } else {
            ps.setNull(4, java.sql.Types.INTEGER);
        }
        ps.setInt(5, o.km);
        ps.setString(6, o.problema);
        ps.setString(7, o.diagnostico);
        if (o.empleadoId > 0) {
            ps.setInt(8, o.empleadoId);
        } else {
            ps.setNull(8, java.sql.Types.INTEGER);
        }
        ps.setString(9, o.estado);
        ps.setLong(10, o.total);
        ps.setInt(11, o.usuarioId);
        ps.setInt(12, id);
    }

    static void cambiarEstado(int id, String estado) throws SQLException {
        asegurarEsquema();
        Connection cn = new conectar().conexion();
        try {
            PreparedStatement ps = cn.prepareStatement("UPDATE orden_trabajo SET estado=? WHERE id=? AND estado NOT IN ('COBRADA')");
            ps.setString(1, estado);
            ps.setInt(2, id);
            ps.executeUpdate();
            ps.close();
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ cobro y comisiones

    /**
     * La venta de caja ya se guardó: marca la orden como cobrada y, si el administrador activó las comisiones, genera la
     * comisión de cada empleado por la mano de obra que hizo. Es idempotente: una orden ya cobrada no se vuelve a procesar.
     */
    static void marcarCobrada(int ordenId, String ventaCod) throws SQLException {
        Orden o = orden(ordenId);
        if (o == null || COBRADA.equals(o.estado)) {
            return;
        }
        boolean comisiones = comisionesActivas();
        List<Empleado> emps = comisiones ? empleados(false, null) : new ArrayList<Empleado>();
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            PreparedStatement ps = cn.prepareStatement("UPDATE orden_trabajo SET estado='COBRADA', venta_cod=?, fecha_cobro=now() "
                    + "WHERE id=? AND estado<>'COBRADA'");
            ps.setString(1, ventaCod);
            ps.setInt(2, ordenId);
            int n = ps.executeUpdate();
            ps.close();
            if (n > 0 && comisiones) {
                for (Item it : o.items) {
                    if (!SERVICIO.equals(it.tipo)) {
                        continue;
                    }
                    int empId = it.empleadoId > 0 ? it.empleadoId : o.empleadoId;
                    if (empId <= 0) {
                        continue;
                    }
                    double pct = it.comisionPct != null ? it.comisionPct.doubleValue() : 0;
                    if (it.comisionPct == null) {
                        for (Empleado e : emps) {
                            if (e.id == empId) {
                                pct = e.comisionPct;
                            }
                        }
                    }
                    long base = it.subtotal();
                    long monto = Math.round(base * pct / 100.0);
                    if (monto <= 0) {
                        continue;
                    }
                    PreparedStatement pc = cn.prepareStatement("INSERT INTO comision_ot (orden_id, empleado_id, base, pct, monto, venta_cod) "
                            + "VALUES (?,?,?,?,?,?)");
                    pc.setInt(1, ordenId);
                    pc.setInt(2, empId);
                    pc.setLong(3, base);
                    pc.setDouble(4, pct);
                    pc.setLong(5, monto);
                    pc.setString(6, ventaCod);
                    pc.executeUpdate();
                    pc.close();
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
            cerrar(cn);
        }
    }

    /** Comisiones generadas; {@code soloPendientes} deja fuera las ya pagadas. */
    static List<Comision> comisiones(boolean soloPendientes, int empleadoId) throws SQLException {
        asegurarEsquema();
        List<Comision> r = new ArrayList<Comision>();
        Connection cn = new conectar().conexion();
        try {
            String sql = "SELECT c.*, o.numero, e.nombre FROM comision_ot c JOIN orden_trabajo o ON o.id=c.orden_id "
                    + "JOIN empleado e ON e.id=c.empleado_id WHERE 1=1";
            if (soloPendientes) {
                sql += " AND NOT coalesce(c.pagada,false)";
            }
            if (empleadoId > 0) {
                sql += " AND c.empleado_id=?";
            }
            sql += " ORDER BY c.fecha DESC, c.id DESC";
            PreparedStatement ps = cn.prepareStatement(sql);
            if (empleadoId > 0) {
                ps.setInt(1, empleadoId);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Comision c = new Comision();
                c.id = rs.getInt("id");
                c.ordenId = rs.getInt("orden_id");
                c.ordenNumero = rs.getInt("numero");
                c.empleadoId = rs.getInt("empleado_id");
                c.empleado = rs.getString("nombre");
                c.base = rs.getLong("base");
                c.pct = rs.getDouble("pct");
                c.monto = rs.getLong("monto");
                c.ventaCod = rs.getString("venta_cod");
                c.fecha = rs.getTimestamp("fecha");
                c.pagada = rs.getBoolean("pagada");
                c.fechaPago = rs.getTimestamp("fecha_pago");
                r.add(c);
            }
            rs.close();
            ps.close();
        } finally {
            cerrar(cn);
        }
        return r;
    }

    static void pagarComisiones(List<Integer> ids) throws SQLException {
        if (ids.isEmpty()) {
            return;
        }
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            for (Integer id : ids) {
                PreparedStatement ps = cn.prepareStatement("UPDATE comision_ot SET pagada=true, fecha_pago=now() WHERE id=? AND NOT coalesce(pagada,false)");
                ps.setInt(1, id.intValue());
                ps.executeUpdate();
                ps.close();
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
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ utilidades

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static void cerrar(Connection cn) {
        try {
            cn.close();
        } catch (SQLException ignorada) {
            // nada
        }
    }
}
