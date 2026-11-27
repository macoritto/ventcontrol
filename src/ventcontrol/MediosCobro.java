package ventcontrol;

import claseConectar.conectar;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Cobro de una venta repartido en varios medios (por ejemplo parte en efectivo y parte por transferencia).
 *
 * La venta al contado se guarda con medio_pago = «Mixto» y cada parte queda en la tabla venta_cobro_medio (medio, cuenta
 * bancaria y monto). En la entrega de una venta a crédito no hace falta: cada parte se guarda como un cobro (pago) más.
 */
final class MediosCobro {

    static final String MIXTO = "Mixto";

    private static boolean esquemaIntentado;

    private MediosCobro() {
    }

    /** Una parte del cobro. */
    static final class Parte {
        final String medio;
        /** Cuenta bancaria donde entró (null si fue efectivo). */
        final Integer cuentaId;
        final long monto;

        Parte(String medio, Integer cuentaId, long monto) {
            this.medio = medio;
            this.cuentaId = cuentaId;
            this.monto = monto;
        }
    }

    /** Crea la tabla de partes la primera vez (se puede llamar muchas veces). */
    static synchronized void asegurarEsquema() {
        if (esquemaIntentado) {
            return;
        }
        esquemaIntentado = true;
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            Statement st = cn.createStatement();
            st.execute("CREATE TABLE IF NOT EXISTS venta_cobro_medio (id serial PRIMARY KEY, codventa varchar(30) NOT NULL, "
                    + "medio varchar(20) NOT NULL, cuenta_id integer, monto bigint NOT NULL)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_venta_cobro_medio_venta ON venta_cobro_medio (codventa)");
            st.close();
        } catch (Exception e) {
            esquemaIntentado = false;
            System.err.println("Cobro mixto: no se pudo preparar la tabla: " + e.getMessage());
        } finally {
            if (cn != null) {
                try {
                    cn.close();
                } catch (SQLException ignorada) {
                    // nada que hacer
                }
            }
        }
    }

    /** Guarda las partes de una venta (con la conexión del que llama). */
    static void guardar(Connection cn, String codventa, List<Parte> partes) throws SQLException {
        asegurarEsquema();
        PreparedStatement ps = cn.prepareStatement("INSERT INTO venta_cobro_medio (codventa, medio, cuenta_id, monto) VALUES (?, ?, ?, ?)");
        try {
            for (Parte p : partes) {
                ps.setString(1, codventa);
                ps.setString(2, p.medio);
                if (p.cuentaId == null) {
                    ps.setNull(3, java.sql.Types.INTEGER);
                } else {
                    ps.setInt(3, p.cuentaId.intValue());
                }
                ps.setLong(4, p.monto);
                ps.addBatch();
            }
            ps.executeBatch();
        } finally {
            ps.close();
        }
    }

    /** Borra las partes de una venta que se elimina (si la tabla no existe, no pasa nada). */
    static void borrar(Connection cn, String codventa) {
        try {
            PreparedStatement ps = cn.prepareStatement("DELETE FROM venta_cobro_medio WHERE codventa = ?");
            ps.setString(1, codventa);
            ps.executeUpdate();
            ps.close();
        } catch (SQLException ignorada) {
            // sin tabla = nunca hubo cobros mixtos
        }
    }

    /** Las partes con las que se cobró una venta (vacío si no hay). */
    static List<Parte> deVenta(Connection cn, String codventa) throws SQLException {
        List<Parte> l = new ArrayList<Parte>();
        asegurarEsquema();
        PreparedStatement ps = cn.prepareStatement("SELECT medio, cuenta_id, monto FROM venta_cobro_medio WHERE codventa = ? ORDER BY id");
        try {
            ps.setString(1, codventa);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int c = rs.getInt(2);
                Integer cuenta = rs.wasNull() ? null : Integer.valueOf(c);
                l.add(new Parte(rs.getString(1), cuenta, rs.getLong(3)));
            }
            rs.close();
        } finally {
            ps.close();
        }
        return l;
    }

    /** «Efectivo + Transferencia» (medios distintos, en el orden en que se cargaron). */
    static String etiqueta(List<Parte> partes) {
        List<String> medios = new ArrayList<String>();
        for (Parte p : partes) {
            if (!medios.contains(p.medio)) {
                medios.add(p.medio);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String m : medios) {
            if (sb.length() > 0) {
                sb.append(" + ");
            }
            sb.append(m);
        }
        return sb.length() == 0 ? MIXTO : sb.toString();
    }

    /** Resumen con montos para mostrar en pantalla: «Efectivo 100.000 + Transferencia 50.000». */
    static String detalle(List<Parte> partes) {
        java.text.DecimalFormat f = new java.text.DecimalFormat("###,###");
        StringBuilder sb = new StringBuilder();
        for (Parte p : partes) {
            if (sb.length() > 0) {
                sb.append(" + ");
            }
            sb.append(p.medio).append(' ').append(f.format(p.monto));
        }
        return sb.toString();
    }
}
