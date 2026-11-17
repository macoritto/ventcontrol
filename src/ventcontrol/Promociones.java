package ventcontrol;

import claseConectar.conectar;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Promociones y combos: definición (tablas {@code promocion} y {@code promocion_item}) y motor de cálculo.
 *
 * Tipos:
 * <ul>
 * <li>NXM: llevando N unidades del producto se pagan M (2x1, 3x2...).</li>
 * <li>PORC: porcentaje de descuento sobre el producto.</li>
 * <li>PRECIO: precio especial llevando una cantidad (ej.: 3 unidades por Gs. 120.000).</li>
 * <li>COMBO: varios productos (cada uno con su cantidad) a un precio fijo.</li>
 * </ul>
 *
 * El motor ({@link #aplicar}) no toca la base: recibe las líneas de la venta y las promociones vigentes y calcula, por línea, el
 * descuento y una etiqueta corta para el ticket. Si la base falla, las ventas siguen funcionando sin promociones.
 */
final class Promociones {

    static final String NXM = "NXM";
    static final String PORC = "PORC";
    static final String PRECIO = "PRECIO";
    static final String COMBO = "COMBO";

    private static final DecimalFormat MILES = new DecimalFormat("###,###");

    /** Producto (con su cantidad) que forma parte de un combo. */
    static final class Item {

        String cod = "";
        String nombre = "";
        double cantidad = 1;

        Item() {
        }

        Item(String cod, String nombre, double cantidad) {
            this.cod = cod;
            this.nombre = nombre;
            this.cantidad = cantidad;
        }
    }

    /** Una promoción o combo. */
    static final class Promo {

        int id;
        String nombre = "";
        String tipo = NXM;
        /** Producto de las promociones NXM, PORC y PRECIO. */
        String cod = "";
        String codNombre = "";
        int lleva = 2;
        int paga = 1;
        double porcentaje = 10;
        /** PRECIO: cantidad del paquete. */
        int cantMin = 3;
        /** PRECIO: precio del paquete completo. COMBO: precio del combo. */
        long precio;
        Date desde;
        Date hasta;
        boolean activa = true;
        final List<Item> items = new ArrayList<Item>();

        boolean vigente(java.util.Date hoy) {
            if (!activa) {
                return false;
            }
            long h = dia(hoy);
            if (desde != null && dia(desde) > h) {
                return false;
            }
            return hasta == null || dia(hasta) >= h;
        }

        /** Estado para mostrar: Vigente, Programada, Vencida o Inactiva. */
        String estado(java.util.Date hoy) {
            if (!activa) {
                return "Inactiva";
            }
            long h = dia(hoy);
            if (desde != null && dia(desde) > h) {
                return "Programada";
            }
            if (hasta != null && dia(hasta) < h) {
                return "Vencida";
            }
            return "Vigente";
        }

        /** Regla en palabras: "2x1", "20% de descuento", "3 por Gs. 120.000", "Combo por Gs. 150.000". */
        String regla() {
            if (NXM.equals(tipo)) {
                return "Lleve " + lleva + ", pague " + paga + "  (" + lleva + "x" + paga + ")";
            }
            if (PORC.equals(tipo)) {
                return quitarCero(porcentaje) + "% de descuento";
            }
            if (PRECIO.equals(tipo)) {
                return cantMin + " unidades por Gs. " + MILES.format(precio);
            }
            return "Combo de " + items.size() + " productos por Gs. " + MILES.format(precio);
        }

        /** Etiqueta corta para el ticket. */
        String etiqueta() {
            if (NXM.equals(tipo)) {
                return lleva + "x" + paga;
            }
            if (PORC.equals(tipo)) {
                return "-" + quitarCero(porcentaje) + "%";
            }
            if (PRECIO.equals(tipo)) {
                return "x" + cantMin + " PROMO";
            }
            return "COMBO";
        }

        String productos() {
            if (COMBO.equals(tipo)) {
                StringBuilder sb = new StringBuilder();
                for (Item i : items) {
                    if (sb.length() > 0) {
                        sb.append(" + ");
                    }
                    sb.append(quitarCero(i.cantidad)).append(" x ").append(i.nombre.length() > 0 ? i.nombre : i.cod);
                }
                return sb.toString();
            }
            return codNombre.length() > 0 ? codNombre : cod;
        }
    }

    /** Línea de una venta: lo que entra y lo que sale del cálculo. */
    static final class Linea {

        String cod = "";
        double cant;
        /** Precio unitario de la línea (el que se está cobrando). */
        long precio;
        // resultado
        long bruto;
        long descuento;
        /** Etiquetas cortas de las promociones aplicadas (para el nombre en el ticket). */
        final Set<String> etiquetas = new LinkedHashSet<String>();
        /** Promociones aplicadas, por nombre completo. */
        final Set<String> nombres = new LinkedHashSet<String>();

        Linea(String cod, double cant, long precio) {
            this.cod = cod;
            this.cant = cant;
            this.precio = precio;
        }

        long neto() {
            return bruto - descuento;
        }
    }

    private Promociones() {
    }

    // ------------------------------------------------------------------ utilidades

    private static long dia(java.util.Date d) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTime(d);
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static String quitarCero(double v) {
        if (v == Math.rint(v)) {
            return String.valueOf((long) v);
        }
        return new DecimalFormat("0.##").format(v).replace(',', '.');
    }

    private static int enteros(double u) {
        return (int) Math.floor(u + 1e-9);
    }

    // ------------------------------------------------------------------ motor

    /**
     * Calcula el descuento de cada línea. Primero los combos (el que más ahorra por juego va primero; consumen unidades),
     * después, sobre las unidades que quedan de cada línea, la mejor promoción de un solo producto.
     */
    static void aplicar(List<Linea> lineas, List<Promo> promos) {
        double[] resto = new double[lineas.size()];
        for (int i = 0; i < lineas.size(); i++) {
            Linea l = lineas.get(i);
            l.bruto = Math.round(l.cant * l.precio);
            l.descuento = 0;
            l.etiquetas.clear();
            l.nombres.clear();
            resto[i] = l.cant;
        }
        if (promos == null || promos.isEmpty()) {
            return;
        }
        List<Promo> combos = new ArrayList<Promo>();
        for (Promo p : promos) {
            if (COMBO.equals(p.tipo) && !p.items.isEmpty()) {
                combos.add(p);
            }
        }
        final Map<Promo, Long> ahorroPorJuego = new HashMap<Promo, Long>();
        for (Promo c : combos) {
            ahorroPorJuego.put(c, Long.valueOf(ahorroPorJuego(c, lineas)));
        }
        Collections.sort(combos, new Comparator<Promo>() {
            public int compare(Promo a, Promo b) {
                return ahorroPorJuego.get(b).compareTo(ahorroPorJuego.get(a));
            }
        });
        for (Promo c : combos) {
            aplicarCombo(c, lineas, resto);
        }
        for (int i = 0; i < lineas.size(); i++) {
            Linea l = lineas.get(i);
            double u = resto[i];
            if (u <= 0 || l.precio <= 0) {
                continue;
            }
            long mejor = 0;
            Promo elegida = null;
            for (Promo p : promos) {
                if (COMBO.equals(p.tipo) || !p.cod.equals(l.cod)) {
                    continue;
                }
                long d = descuentoSimple(p, u, l.precio);
                if (d > mejor) {
                    mejor = d;
                    elegida = p;
                }
            }
            if (elegida != null) {
                l.descuento += mejor;
                l.etiquetas.add(elegida.etiqueta());
                l.nombres.add(elegida.nombre);
            }
        }
        for (Linea l : lineas) {
            if (l.descuento > l.bruto) {
                l.descuento = l.bruto;
            }
        }
    }

    /** Descuento de una promoción de un solo producto sobre {@code u} unidades a {@code precio}. */
    static long descuentoSimple(Promo p, double u, long precio) {
        if (NXM.equals(p.tipo)) {
            if (p.lleva <= p.paga || p.lleva < 2) {
                return 0;
            }
            int grupos = enteros(u / p.lleva);
            return grupos * (long) (p.lleva - p.paga) * precio;
        }
        if (PORC.equals(p.tipo)) {
            return Math.round(u * precio * p.porcentaje / 100.0);
        }
        if (PRECIO.equals(p.tipo)) {
            if (p.cantMin < 2) {
                return 0;
            }
            int grupos = enteros(u / p.cantMin);
            long d = (long) p.cantMin * precio - p.precio;
            return d > 0 ? grupos * d : 0;
        }
        return 0;
    }

    private static int buscar(List<Linea> lineas, String cod) {
        for (int i = 0; i < lineas.size(); i++) {
            if (lineas.get(i).cod.equals(cod)) {
                return i;
            }
        }
        return -1;
    }

    private static long ahorroPorJuego(Promo c, List<Linea> lineas) {
        long normal = 0;
        for (Item it : c.items) {
            int i = buscar(lineas, it.cod);
            if (i < 0) {
                return 0;
            }
            normal += Math.round(it.cantidad * lineas.get(i).precio);
        }
        return Math.max(0, normal - c.precio);
    }

    private static void aplicarCombo(Promo c, List<Linea> lineas, double[] resto) {
        int juegos = Integer.MAX_VALUE;
        int[] idx = new int[c.items.size()];
        for (int k = 0; k < c.items.size(); k++) {
            Item it = c.items.get(k);
            int i = buscar(lineas, it.cod);
            if (i < 0 || it.cantidad <= 0) {
                return;
            }
            idx[k] = i;
            juegos = Math.min(juegos, enteros(resto[i] / it.cantidad));
        }
        if (juegos <= 0 || juegos == Integer.MAX_VALUE) {
            return;
        }
        long normal = 0;
        long[] parte = new long[idx.length];
        for (int k = 0; k < idx.length; k++) {
            parte[k] = Math.round(c.items.get(k).cantidad * lineas.get(idx[k]).precio);
            normal += parte[k];
        }
        long ahorro = (normal - c.precio) * juegos;
        if (ahorro <= 0 || normal <= 0) {
            return;
        }
        long repartido = 0;
        for (int k = 0; k < idx.length; k++) {
            long d = k == idx.length - 1 ? ahorro - repartido : Math.round((double) ahorro * parte[k] / normal);
            repartido += d;
            Linea l = lineas.get(idx[k]);
            l.descuento += d;
            l.etiquetas.add("COMBO");
            l.nombres.add(c.nombre);
            resto[idx[k]] -= juegos * c.items.get(k).cantidad;
        }
    }

    /** Descuento total de la venta. */
    static long ahorroTotal(List<Linea> lineas) {
        long t = 0;
        for (Linea l : lineas) {
            t += l.descuento;
        }
        return t;
    }

    /** Nombres de las promociones aplicadas en la venta (sin repetir). */
    static List<String> nombresAplicados(List<Linea> lineas) {
        Set<String> s = new LinkedHashSet<String>();
        for (Linea l : lineas) {
            s.addAll(l.nombres);
        }
        return new ArrayList<String>(s);
    }

    // ------------------------------------------------------------------ base de datos

    private static boolean esquemaListo;
    private static List<Promo> cache = new ArrayList<Promo>();
    private static long cacheHora;

    /** Crea las tablas si no existen. Devuelve null si está todo bien o el mensaje del error. */
    static synchronized String asegurarEsquema() {
        if (esquemaListo) {
            return null;
        }
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            Statement st = cn.createStatement();
            st.execute("CREATE TABLE IF NOT EXISTS promocion ("
                    + " id SERIAL PRIMARY KEY,"
                    + " nombre VARCHAR(120) NOT NULL,"
                    + " tipo VARCHAR(10) NOT NULL,"
                    + " producto_cod VARCHAR(30),"
                    + " lleva INTEGER, paga INTEGER,"
                    + " porcentaje NUMERIC(6,2),"
                    + " cant_min INTEGER,"
                    + " precio BIGINT,"
                    + " desde DATE, hasta DATE,"
                    + " activa BOOLEAN NOT NULL DEFAULT TRUE,"
                    + " creado TIMESTAMP DEFAULT now(),"
                    + " usuario VARCHAR(60))");
            st.execute("CREATE TABLE IF NOT EXISTS promocion_item ("
                    + " promocion_id INTEGER NOT NULL REFERENCES promocion(id) ON DELETE CASCADE,"
                    + " producto_cod VARCHAR(30) NOT NULL,"
                    + " cantidad NUMERIC(12,3) NOT NULL DEFAULT 1)");
            st.close();
            esquemaListo = true;
            return null;
        } catch (Exception ex) {
            return ex.getMessage();
        } finally {
            cerrar(cn);
        }
    }

    private static void cerrar(Connection cn) {
        if (cn != null) {
            try {
                cn.close();
            } catch (SQLException ignorada) {
                // nada
            }
        }
    }

    /** Fuerza releer las promociones la próxima vez (después de guardar o borrar). */
    static synchronized void recargar() {
        cacheHora = 0;
    }

    /** Todas las promociones (vigentes o no), con el nombre de los productos. */
    static List<Promo> todas() throws SQLException {
        String err = asegurarEsquema();
        if (err != null) {
            throw new SQLException(err);
        }
        List<Promo> lista = new ArrayList<Promo>();
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT p.id, p.nombre, p.tipo, p.producto_cod, p.lleva, p.paga, p.porcentaje, p.cant_min,"
                    + " p.precio, p.desde, p.hasta, p.activa, (SELECT pr.nomprodu FROM producto pr WHERE pr.codprodu::text = p.producto_cod) AS pn"
                    + " FROM promocion p ORDER BY p.activa DESC, p.id DESC");
            Map<Integer, Promo> porId = new HashMap<Integer, Promo>();
            while (rs.next()) {
                Promo p = new Promo();
                p.id = rs.getInt("id");
                p.nombre = nz(rs.getString("nombre"));
                p.tipo = nz(rs.getString("tipo"));
                p.cod = nz(rs.getString("producto_cod"));
                p.codNombre = nz(rs.getString("pn"));
                p.lleva = rs.getInt("lleva");
                p.paga = rs.getInt("paga");
                p.porcentaje = rs.getDouble("porcentaje");
                p.cantMin = rs.getInt("cant_min");
                p.precio = rs.getLong("precio");
                p.desde = rs.getDate("desde");
                p.hasta = rs.getDate("hasta");
                p.activa = rs.getBoolean("activa");
                lista.add(p);
                porId.put(Integer.valueOf(p.id), p);
            }
            rs.close();
            rs = st.executeQuery("SELECT i.promocion_id, i.producto_cod, i.cantidad,"
                    + " (SELECT pr.nomprodu FROM producto pr WHERE pr.codprodu::text = i.producto_cod) AS pn"
                    + " FROM promocion_item i ORDER BY i.promocion_id");
            while (rs.next()) {
                Promo p = porId.get(Integer.valueOf(rs.getInt(1)));
                if (p != null) {
                    p.items.add(new Item(nz(rs.getString(2)), nz(rs.getString("pn")), rs.getDouble(3)));
                }
            }
            rs.close();
            st.close();
        } finally {
            cerrar(cn);
        }
        return lista;
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    /**
     * Promociones vigentes hoy. Usa una copia que se renueva cada 30 segundos; si la base falla devuelve lo último que había
     * (o nada) para que las ventas no se frenen.
     */
    static synchronized List<Promo> vigentes() {
        long ahora = System.currentTimeMillis();
        if (ahora - cacheHora > 30000L) {
            try {
                cache = todas();
            } catch (Exception ex) {
                // se sigue con lo que había
            }
            cacheHora = ahora;
        }
        List<Promo> v = new ArrayList<Promo>();
        java.util.Date hoy = new java.util.Date();
        for (Promo p : cache) {
            if (p.vigente(hoy)) {
                v.add(p);
            }
        }
        return v;
    }

    /** Guarda (alta o cambio) una promoción con sus productos. */
    static void guardar(Promo p, String usuario) throws SQLException {
        String err = asegurarEsquema();
        if (err != null) {
            throw new SQLException(err);
        }
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            cn.setAutoCommit(false);
            try {
                if (p.id <= 0) {
                    PreparedStatement ps = cn.prepareStatement("INSERT INTO promocion (nombre, tipo, producto_cod, lleva, paga, porcentaje,"
                            + " cant_min, precio, desde, hasta, activa, usuario) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                            Statement.RETURN_GENERATED_KEYS);
                    poner(ps, p, usuario);
                    ps.executeUpdate();
                    ResultSet k = ps.getGeneratedKeys();
                    if (k.next()) {
                        p.id = k.getInt(1);
                    }
                    k.close();
                    ps.close();
                } else {
                    PreparedStatement ps = cn.prepareStatement("UPDATE promocion SET nombre=?, tipo=?, producto_cod=?, lleva=?, paga=?, porcentaje=?,"
                            + " cant_min=?, precio=?, desde=?, hasta=?, activa=?, usuario=? WHERE id=" + p.id);
                    poner(ps, p, usuario);
                    ps.executeUpdate();
                    ps.close();
                    Statement st = cn.createStatement();
                    st.executeUpdate("DELETE FROM promocion_item WHERE promocion_id=" + p.id);
                    st.close();
                }
                if (COMBO.equals(p.tipo)) {
                    PreparedStatement pi = cn.prepareStatement("INSERT INTO promocion_item (promocion_id, producto_cod, cantidad) VALUES (?,?,?)");
                    for (Item it : p.items) {
                        pi.setInt(1, p.id);
                        pi.setString(2, it.cod);
                        pi.setDouble(3, it.cantidad);
                        pi.addBatch();
                    }
                    pi.executeBatch();
                    pi.close();
                }
                cn.commit();
            } catch (SQLException ex) {
                cn.rollback();
                throw ex;
            }
        } finally {
            cerrar(cn);
            recargar();
        }
    }

    private static void poner(PreparedStatement ps, Promo p, String usuario) throws SQLException {
        boolean combo = COMBO.equals(p.tipo);
        ps.setString(1, p.nombre);
        ps.setString(2, p.tipo);
        ps.setString(3, combo || p.cod.length() == 0 ? null : p.cod);
        ps.setInt(4, p.lleva);
        ps.setInt(5, p.paga);
        ps.setBigDecimal(6, new java.math.BigDecimal(p.porcentaje).setScale(2, java.math.RoundingMode.HALF_UP));
        ps.setInt(7, p.cantMin);
        ps.setLong(8, p.precio);
        ps.setDate(9, p.desde);
        ps.setDate(10, p.hasta);
        ps.setBoolean(11, p.activa);
        ps.setString(12, usuario == null ? "" : usuario);
    }

    static void activar(int id, boolean activa) throws SQLException {
        ejecutar("UPDATE promocion SET activa=" + (activa ? "TRUE" : "FALSE") + " WHERE id=" + id);
    }

    static void eliminar(int id) throws SQLException {
        ejecutar("DELETE FROM promocion_item WHERE promocion_id=" + id);
        ejecutar("DELETE FROM promocion WHERE id=" + id);
    }

    private static void ejecutar(String sql) throws SQLException {
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            Statement st = cn.createStatement();
            st.executeUpdate(sql);
            st.close();
        } finally {
            cerrar(cn);
            recargar();
        }
    }

    /** Tasa de IVA (0.1, 0.05 o 0) de cada producto indicado. */
    static Map<String, Double> tasasIva(Set<String> codigos) {
        Map<String, Double> m = new HashMap<String, Double>();
        if (codigos.isEmpty()) {
            return m;
        }
        StringBuilder in = new StringBuilder();
        for (String c : codigos) {
            if (in.length() > 0) {
                in.append(',');
            }
            in.append('\'').append(c.replace("'", "''")).append('\'');
        }
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT codprodu, iva FROM producto WHERE codprodu::text IN (" + in + ")");
            while (rs.next()) {
                double t = 0;
                try {
                    t = Double.parseDouble(nz(rs.getString(2)).replace(',', '.'));
                } catch (NumberFormatException ignorada) {
                    t = 0;
                }
                m.put(rs.getString(1), Double.valueOf(t));
            }
            rs.close();
            st.close();
        } catch (Exception ex) {
            // sin tasas: se tratan como exentas
        } finally {
            cerrar(cn);
        }
        return m;
    }
}
