package global.interfase.catalogo;

import global.interfase.catalogo.Modelos.EstadoSync;
import global.interfase.catalogo.Modelos.Faceta;
import global.interfase.catalogo.Modelos.Filtros;
import global.interfase.catalogo.Modelos.ItemMapa;
import global.interfase.catalogo.Modelos.Pagina;
import global.interfase.catalogo.Modelos.ProductoDetalle;
import global.interfase.catalogo.Modelos.ProductoResumen;
import global.interfase.catalogo.Modelos.ProductoSync;
import global.interfase.catalogo.Modelos.ResultadoSync;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.sql.DataSource;

/**
 * Todo el acceso a la base de la web. Usa JDBC directo (sin framework) para que se pueda probar solo y las consultas
 * se lean tal cual se ejecutan.
 */
public class CatalogoDao {

    static final int TAM_MAX = 60;

    private final DataSource ds;

    public CatalogoDao(DataSource ds) {
        this.ds = ds;
    }

    // ------------------------------------------------------------------ lectura pública

    public Pagina buscar(String q, String tipo, String marca, boolean soloDisponibles, String orden, int pagina, int tam) {
        int t = Math.max(1, Math.min(TAM_MAX, tam));
        int p = Math.max(1, pagina);
        List<String> palabras = Texto.palabras(q);

        StringBuilder where = new StringBuilder("WHERE visible");
        List<Object> params = new ArrayList<>();
        if (tipo != null && !tipo.isBlank()) {
            where.append(" AND tipo = ?");
            params.add(tipo);
        }
        if (marca != null && !marca.isBlank()) {
            where.append(" AND marca = ?");
            params.add(marca);
        }
        if (soloDisponibles) {
            where.append(" AND disponible");
        }
        for (String w : palabras) {
            where.append(" AND busqueda LIKE ? ESCAPE '\\'");
            params.add("%" + Texto.paraLike(w) + "%");
        }

        String order;
        List<Object> orderParams = new ArrayList<>();
        String o = orden == null ? "" : orden;
        switch (o) {
            case "precio_asc":
                order = "precio ASC, nombre ASC, codigo ASC";
                break;
            case "precio_desc":
                order = "precio DESC, nombre ASC, codigo ASC";
                break;
            case "nombre":
                order = "nombre ASC, codigo ASC";
                break;
            case "nuevos":
                order = "actualizado DESC, nombre ASC, codigo ASC";
                break;
            default:
                if (palabras.isEmpty()) {
                    order = "disponible DESC, nombre ASC, codigo ASC";
                } else {
                    // lo que tiene la palabra al principio del nombre va primero
                    order = "position(? in busqueda) ASC, disponible DESC, nombre ASC, codigo ASC";
                    orderParams.add(palabras.get(0));
                }
        }

        try (Connection cn = ds.getConnection()) {
            long total;
            try (PreparedStatement ps = cn.prepareStatement("SELECT count(*) FROM catalogo_producto " + where)) {
                enlazar(ps, params, 1);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    total = rs.getLong(1);
                }
            }
            int paginas = (int) Math.max(1, (total + t - 1) / t);
            List<ProductoResumen> items = new ArrayList<>();
            String sql = "SELECT codigo, nombre, precio, disponible, marca, tipo, imagen_hash FROM catalogo_producto "
                    + where + " ORDER BY " + order + " LIMIT ? OFFSET ?";
            try (PreparedStatement ps = cn.prepareStatement(sql)) {
                int i = enlazar(ps, params, 1);
                i = enlazar(ps, orderParams, i);
                ps.setInt(i++, t);
                ps.setLong(i, (long) (p - 1) * t);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        items.add(new ProductoResumen(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getBoolean(4),
                                rs.getString(5), rs.getString(6), rs.getString(7)));
                    }
                }
            }
            return new Pagina(items, total, p, t, paginas);
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo consultar el catálogo: " + e.getMessage(), e);
        }
    }

    public Optional<ProductoDetalle> producto(String codigo) {
        try (Connection cn = ds.getConnection();
             PreparedStatement ps = cn.prepareStatement("SELECT codigo, nombre, descripcion, precio, disponible, unidad, "
                     + "codigo_barras, marca, tipo, imagen_hash FROM catalogo_producto WHERE visible AND codigo = ?")) {
            ps.setString(1, codigo);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ProductoDetalle(rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4),
                        rs.getBoolean(5), rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9), rs.getString(10)));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el producto: " + e.getMessage(), e);
        }
    }

    public Filtros filtros() {
        return new Filtros(facetas("tipo"), facetas("marca"));
    }

    private List<Faceta> facetas(String columna) {
        if (!columna.equals("tipo") && !columna.equals("marca")) {
            throw new IllegalArgumentException(columna);
        }
        List<Faceta> r = new ArrayList<>();
        try (Connection cn = ds.getConnection();
             PreparedStatement ps = cn.prepareStatement("SELECT " + columna + ", count(*) FROM catalogo_producto "
                     + "WHERE visible AND " + columna + " IS NOT NULL AND " + columna + " <> '' GROUP BY " + columna
                     + " ORDER BY " + columna);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                r.add(new Faceta(rs.getString(1), rs.getLong(2)));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer los filtros: " + e.getMessage(), e);
        }
        return r;
    }

    /** Bytes de una imagen (tam = "grande" o "mini"), o vacío si no existe. */
    public Optional<byte[]> imagen(String hash, String tam) {
        try (Connection cn = ds.getConnection();
             PreparedStatement ps = cn.prepareStatement("SELECT datos FROM catalogo_imagen WHERE hash = ? AND tam = ?")) {
            ps.setString(1, hash);
            ps.setString(2, tam);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getBytes(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer la imagen: " + e.getMessage(), e);
        }
    }

    public List<ItemMapa> mapa() {
        List<ItemMapa> r = new ArrayList<>();
        try (Connection cn = ds.getConnection();
             PreparedStatement ps = cn.prepareStatement("SELECT codigo, to_char(actualizado AT TIME ZONE 'UTC', "
                     + "'YYYY-MM-DD\"T\"HH24:MI:SS\"Z\"') FROM catalogo_producto WHERE visible ORDER BY codigo");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                r.add(new ItemMapa(rs.getString(1), rs.getString(2)));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo armar el mapa del sitio: " + e.getMessage(), e);
        }
        return r;
    }

    // ------------------------------------------------------------------ sincronización (la usa el local)

    /** Lo que ya está publicado: huella de cada producto visible y las imágenes guardadas. */
    public EstadoSync estado() {
        Map<String, String> huellas = new LinkedHashMap<>();
        List<String> imagenes = new ArrayList<>();
        try (Connection cn = ds.getConnection()) {
            try (PreparedStatement ps = cn.prepareStatement("SELECT codigo, huella FROM catalogo_producto WHERE visible");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    huellas.put(rs.getString(1), rs.getString(2));
                }
            }
            try (PreparedStatement ps = cn.prepareStatement("SELECT hash, tam FROM catalogo_imagen");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    imagenes.add(rs.getString(1) + "/" + rs.getString(2));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el estado: " + e.getMessage(), e);
        }
        return new EstadoSync(huellas, imagenes);
    }

    public void guardarImagen(String hash, String tam, byte[] datos) {
        try (Connection cn = ds.getConnection();
             PreparedStatement ps = cn.prepareStatement("INSERT INTO catalogo_imagen (hash, tam, datos) VALUES (?, ?, ?) "
                     + "ON CONFLICT (hash, tam) DO NOTHING")) {
            ps.setString(1, hash);
            ps.setString(2, tam);
            ps.setBytes(3, datos);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo guardar la imagen: " + e.getMessage(), e);
        }
    }

    /** Alta o cambio de un lote de productos (todo o nada). Devuelve cuántos procesó. */
    public int guardarProductos(List<ProductoSync> lote) {
        if (lote.isEmpty()) {
            return 0;
        }
        String sql = "INSERT INTO catalogo_producto (codigo, nombre, descripcion, precio, disponible, unidad, codigo_barras, "
                + "marca, tipo, imagen_hash, huella, busqueda, visible, actualizado) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, true, now()) "
                + "ON CONFLICT (codigo) DO UPDATE SET nombre = EXCLUDED.nombre, descripcion = EXCLUDED.descripcion, "
                + "precio = EXCLUDED.precio, disponible = EXCLUDED.disponible, unidad = EXCLUDED.unidad, "
                + "codigo_barras = EXCLUDED.codigo_barras, marca = EXCLUDED.marca, tipo = EXCLUDED.tipo, "
                + "imagen_hash = EXCLUDED.imagen_hash, huella = EXCLUDED.huella, busqueda = EXCLUDED.busqueda, "
                + "visible = true, actualizado = now()";
        try (Connection cn = ds.getConnection()) {
            cn.setAutoCommit(false);
            try (PreparedStatement ps = cn.prepareStatement(sql)) {
                for (ProductoSync p : lote) {
                    if (p.codigo() == null || p.codigo().isBlank() || p.nombre() == null || p.huella() == null) {
                        throw new IllegalArgumentException("Producto sin código, nombre o huella");
                    }
                    ps.setString(1, p.codigo());
                    ps.setString(2, p.nombre());
                    ps.setString(3, vacioANull(p.descripcion()));
                    ps.setLong(4, Math.max(0, p.precio()));
                    ps.setBoolean(5, p.disponible());
                    ps.setString(6, vacioANull(p.unidad()));
                    ps.setString(7, vacioANull(p.codigoBarras()));
                    ps.setString(8, vacioANull(p.marca()));
                    ps.setString(9, vacioANull(p.tipo()));
                    ps.setString(10, vacioANull(p.imagenHash()));
                    ps.setString(11, p.huella());
                    ps.setString(12, Texto.normalizar(String.join(" ", nvl(p.nombre()), nvl(p.descripcion()), nvl(p.marca()),
                            nvl(p.tipo()), nvl(p.codigo()), nvl(p.codigoBarras()))));
                    ps.addBatch();
                }
                ps.executeBatch();
                cn.commit();
                return lote.size();
            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron guardar los productos: " + e.getMessage(), e);
        }
    }

    /**
     * Oculta los productos que ya no están publicados en el local (no estaban en la lista de vigentes) y borra las
     * imágenes que quedaron sin uso.
     */
    public ResultadoSync cerrar(Set<String> vigentes) {
        try (Connection cn = ds.getConnection()) {
            cn.setAutoCommit(false);
            try {
                int ocultados;
                Array arr = cn.createArrayOf("text", vigentes.toArray());
                try (PreparedStatement ps = cn.prepareStatement("UPDATE catalogo_producto SET visible = false, "
                        + "actualizado = now() WHERE visible AND codigo <> ALL (?)")) {
                    ps.setArray(1, arr);
                    ocultados = ps.executeUpdate();
                }
                int borradas;
                try (PreparedStatement ps = cn.prepareStatement("DELETE FROM catalogo_imagen i WHERE NOT EXISTS "
                        + "(SELECT 1 FROM catalogo_producto p WHERE p.visible AND p.imagen_hash = i.hash)")) {
                    borradas = ps.executeUpdate();
                }
                try (PreparedStatement ps = cn.prepareStatement("INSERT INTO catalogo_sync (id, ultima, productos) "
                        + "VALUES (1, now(), ?) ON CONFLICT (id) DO UPDATE SET ultima = now(), productos = EXCLUDED.productos")) {
                    ps.setInt(1, vigentes.size());
                    ps.executeUpdate();
                }
                cn.commit();
                return new ResultadoSync(ocultados, borradas);
            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo cerrar la sincronización: " + e.getMessage(), e);
        }
    }

    /** Cuándo fue la última sincronización completa (texto ISO) o null. */
    public String ultimaSync() {
        try (Connection cn = ds.getConnection();
             PreparedStatement ps = cn.prepareStatement("SELECT to_char(ultima AT TIME ZONE 'UTC', "
                     + "'YYYY-MM-DD\"T\"HH24:MI:SS\"Z\"') FROM catalogo_sync WHERE id = 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : null;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer la última sincronización: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------ utilidades

    private static int enlazar(PreparedStatement ps, List<Object> params, int desde) throws SQLException {
        int i = desde;
        for (Object o : params) {
            if (o instanceof String) {
                ps.setString(i++, (String) o);
            } else {
                ps.setObject(i++, o);
            }
        }
        return i;
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
