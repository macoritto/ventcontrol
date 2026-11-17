package ventcontrol;

import claseConectar.conectar;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Lectura para los informes de productos: por cada producto, su stock, costo, precio de venta y lo vendido en un período
 * (cantidad e importe), más la fecha de su última venta. Las columnas pueden ser texto o numéricas (según la base), por eso se
 * convierten con tolerancia (lo que no es un número cuenta como 0).
 */
final class InformesProductosDatos {

    /** Un producto con su movimiento. */
    static final class Fila {

        String cod = "";
        String nombre = "";
        double stock;
        long costo;
        long venta;
        /** Unidades vendidas en el período. */
        double vendidas;
        /** Importe vendido en el período (Gs.). */
        long importe;
        /** Última venta de toda la historia (null = nunca se vendió). */
        Date ultima;

        long capital() {
            return Math.round(Math.max(0, stock) * costo);
        }

        long valorVenta() {
            return Math.round(Math.max(0, stock) * venta);
        }
    }

    private InformesProductosDatos() {
    }

    /** Número tolerante desde una columna de texto. */
    private static String num(String col) {
        String t = "trim(replace(CAST(" + col + " AS text), ',', '.'))";
        return "(CASE WHEN " + t + " ~ '^-?[0-9]+(\\.[0-9]+)?([eE][+-]?[0-9]+)?$' THEN " + t + "::numeric ELSE 0 END)";
    }

    static List<Fila> leer(int dias) throws SQLException {
        List<Fila> lista = new ArrayList<Fila>();
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            String venta = "FROM detventa dv JOIN venta v ON v.codventa::text = dv.venta_codventa::text";
            PreparedStatement ps = cn.prepareStatement("SELECT p.codprodu::text, p.nomprodu, " + num("p.stock") + ", " + num("p.costo") + ", " + num("p.venta")
                    + ", COALESCE(m.cant, 0), COALESCE(m.imp, 0), u.ultima FROM producto p"
                    + " LEFT JOIN (SELECT dv.producto_codprodu::text AS cod, SUM(" + num("dv.cantidad") + ") AS cant, SUM(" + num("dv.total") + ") AS imp "
                    + venta + " WHERE v.fecha >= ? GROUP BY 1) m ON m.cod = p.codprodu::text"
                    + " LEFT JOIN (SELECT dv.producto_codprodu::text AS cod, MAX(v.fecha) AS ultima " + venta + " GROUP BY 1) u ON u.cod = p.codprodu::text"
                    + " ORDER BY p.nomprodu");
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.add(java.util.Calendar.DAY_OF_YEAR, -Math.max(1, dias));
            ps.setDate(1, new Date(c.getTimeInMillis()));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Fila f = new Fila();
                f.cod = rs.getString(1);
                f.nombre = rs.getString(2) == null ? "" : rs.getString(2).trim();
                f.stock = rs.getDouble(3);
                f.costo = Math.round(rs.getDouble(4));
                f.venta = Math.round(rs.getDouble(5));
                f.vendidas = rs.getDouble(6);
                f.importe = Math.round(rs.getDouble(7));
                f.ultima = rs.getDate(8);
                lista.add(f);
            }
            rs.close();
            ps.close();
        } finally {
            if (cn != null) {
                try {
                    cn.close();
                } catch (SQLException ignorada) {
                    // nada
                }
            }
        }
        return lista;
    }
}
