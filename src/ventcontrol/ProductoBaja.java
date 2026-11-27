package ventcontrol;

import claseConectar.conectar;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Baja lógica de productos: un producto dado de baja no se borra (conserva su historial de ventas, compras y
 * movimientos) pero deja de ofrecerse en ventas, presupuestos, compras y búsquedas, y no sale en la web.
 *
 * Columnas de producto (se crean solas al iniciar): activo, publicar_web, baja_fecha, baja_motivo.
 * Para la futura página web queda la vista public.producto_web (solo activos y publicados, sin costos).
 */
final class ProductoBaja {

    /** Filtros del listado de productos. */
    static final int ACTIVOS = 0, BAJAS = 1, TODOS = 2;

    /** Condición SQL de un producto vendible; se concatena en las consultas de venta, presupuesto y compra. */
    static final String ACTIVO = "coalesce(activo,true)";

    private static boolean listo;

    private ProductoBaja() {
    }

    /** Condición SQL para el listado de productos según el filtro elegido. */
    static String filtroLista(int modo) {
        if (modo == BAJAS) {
            return "NOT coalesce(activo,true)";
        }
        if (modo == TODOS) {
            return "TRUE";
        }
        return ACTIVO;
    }

    /** Crea las columnas y la vista web (idempotente). Debe correr al iniciar, antes de armar las vistas por sucursal. */
    static synchronized void asegurarEsquema() throws SQLException {
        if (listo) {
            return;
        }
        // tabla de fotos: la vista web publica un hash para que el sincronizador sepa si cambio la foto
        boolean conFotos = false;
        try {
            ImagenProductoUtil.asegurarEsquema();
            conFotos = true;
        } catch (SQLException e) {
            System.err.println("Imagenes: no se pudo preparar la tabla de fotos: " + e.getMessage());
        }
        // ofertas: la vista web publica el % de la promoción de descuento vigente de cada producto
        boolean conOfertas = Promociones.asegurarEsquema() == null;
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            Statement st = cn.createStatement();
            agregar(cn, st, "activo", "boolean NOT NULL DEFAULT true");
            agregar(cn, st, "publicar_web", "boolean NOT NULL DEFAULT true");
            agregar(cn, st, "baja_fecha", "timestamp");
            agregar(cn, st, "baja_motivo", "text");
            st.execute("CREATE OR REPLACE VIEW public.producto_web AS "
                    + "SELECT p.codprodu AS codigo, p.nomprodu AS nombre, p.descrip AS descripcion, p.venta AS precio, "
                    + "p.stock AS stock, p.unidad_medida AS unidad, p.estante AS codigo_barras, p.imagen AS imagen, "
                    + "m.nombre AS marca, t.nombre AS tipo"
                    + (conFotos ? ", pi.hash AS imagen_hash" : "")
                    + (conOfertas ? ", po.pct AS oferta_pct, po.hasta AS oferta_hasta " : " ")
                    + "FROM public.producto p "
                    + "LEFT JOIN public.marca m ON m.id_marca = p.marca "
                    + "LEFT JOIN public.tipo t ON t.id = p.tipo_id "
                    + (conFotos ? "LEFT JOIN public.producto_imagen pi ON pi.nombre = p.imagen " : "")
                    + (conOfertas ? "LEFT JOIN (SELECT producto_cod, max(porcentaje) AS pct, "
                    + "(array_agg(hasta ORDER BY porcentaje DESC, hasta DESC NULLS FIRST))[1] AS hasta "
                    + "FROM public.promocion WHERE activa AND tipo = 'PORC' AND porcentaje > 0 AND porcentaje < 100 "
                    + "AND (desde IS NULL OR desde <= CURRENT_DATE) AND (hasta IS NULL OR hasta >= CURRENT_DATE) "
                    + "GROUP BY producto_cod) po ON po.producto_cod = CAST(p.codprodu AS TEXT) " : "")
                    + "WHERE p.activo AND p.publicar_web");
            st.close();
            cn.commit();
            listo = true;
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorar) {
                // sin acción
            }
            throw e;
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorar) {
                // sin acción
            }
        }
    }

    private static void agregar(Connection cn, Statement st, String col, String def) throws SQLException {
        PreparedStatement ps = cn.prepareStatement("SELECT 1 FROM information_schema.columns "
                + "WHERE table_schema = 'public' AND table_name = 'producto' AND column_name = ?");
        ps.setString(1, col);
        ResultSet rs = ps.executeQuery();
        boolean existe = rs.next();
        rs.close();
        ps.close();
        if (!existe) {
            st.execute("ALTER TABLE public.producto ADD COLUMN " + col + " " + def);
        }
    }

    /** Da de baja (activo = false) o reactiva (true) los productos indicados. Devuelve cuántos cambió. */
    static int cambiarEstado(List<String> codigos, boolean activo, String motivo) throws SQLException {
        if (codigos.isEmpty()) {
            return 0;
        }
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            PreparedStatement ps = cn.prepareStatement("UPDATE producto SET activo = ?, "
                    + "baja_fecha = CASE WHEN ? THEN NULL ELSE now() END, "
                    + "baja_motivo = CASE WHEN ? THEN NULL ELSE ? END "
                    + "WHERE CAST(codprodu AS TEXT) = ?");
            int n = 0;
            for (String c : codigos) {
                ps.setBoolean(1, activo);
                ps.setBoolean(2, activo);
                ps.setBoolean(3, activo);
                ps.setString(4, motivo == null ? "" : motivo);
                ps.setString(5, c);
                n += ps.executeUpdate();
            }
            ps.close();
            cn.commit();
            return n;
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorar) {
                // sin acción
            }
            throw e;
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorar) {
                // sin acción
            }
        }
    }

    /** Publica u oculta en la web los productos indicados (no afecta a las ventas del local). */
    static int cambiarPublicacion(List<String> codigos, boolean publicar) throws SQLException {
        if (codigos.isEmpty()) {
            return 0;
        }
        Connection cn = new conectar().conexion();
        try {
            cn.setAutoCommit(false);
            PreparedStatement ps = cn.prepareStatement("UPDATE producto SET publicar_web = ? WHERE CAST(codprodu AS TEXT) = ?");
            int n = 0;
            for (String c : codigos) {
                ps.setBoolean(1, publicar);
                ps.setString(2, c);
                n += ps.executeUpdate();
            }
            ps.close();
            cn.commit();
            return n;
        } catch (SQLException e) {
            try {
                cn.rollback();
            } catch (SQLException ignorar) {
                // sin acción
            }
            throw e;
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorar) {
                // sin acción
            }
        }
    }
}
