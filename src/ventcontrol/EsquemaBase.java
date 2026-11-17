package ventcontrol;

import claseConectar.ConfigConexion;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Preparación de una base nueva: crea la base de datos, instala la estructura base (archivo esquema_base.sql, sacado con
 * pg_dump --schema-only) y deja listas las tablas que los módulos nuevos crean solos. Todo es repetible: lo que ya existe se respeta.
 */
final class EsquemaBase {

    /** Tablas sin las cuales el programa no puede arrancar. */
    private static final String[] TABLAS_BASE = {"venta", "detventa", "producto", "usuario"};

    /** Resultado de mirar el servidor. */
    static final class Estado {

        boolean servidor;
        boolean baseExiste;
        boolean tablasBase;
        boolean hayUsuarios;
        String error = "";
    }

    private EsquemaBase() {
    }

    // ------------------------------------------------------------------ diagnóstico

    static Estado diagnosticar(ConfigConexion c) {
        Estado e = new Estado();
        Connection cn = null;
        try {
            cn = c.abrir();
            e.servidor = true;
            e.baseExiste = true;
            e.tablasBase = hayTablas(cn);
            e.hayUsuarios = e.tablasBase && hayUsuarios(cn);
            return e;
        } catch (Exception ex) {
            String estado = ex instanceof SQLException ? ((SQLException) ex).getSQLState() : null;
            if (!"3D000".equals(estado)) {
                e.error = mensaje(ex);
                return e;
            }
        } finally {
            cerrar(cn);
        }
        // la base no existe: ¿el servidor responde con estos datos?
        try {
            cn = c.abrirServidor();
            e.servidor = true;
        } catch (Exception ex) {
            e.error = mensaje(ex);
        } finally {
            cerrar(cn);
        }
        return e;
    }

    private static boolean hayTablas(Connection cn) throws SQLException {
        for (int i = 0; i < TABLAS_BASE.length; i++) {
            PreparedStatement ps = cn.prepareStatement("SELECT 1 FROM information_schema.tables WHERE table_name = ? AND table_schema = current_schema()");
            ps.setString(1, TABLAS_BASE[i]);
            ResultSet rs = ps.executeQuery();
            boolean hay = rs.next();
            rs.close();
            ps.close();
            if (!hay) {
                return false;
            }
        }
        return true;
    }

    private static boolean hayUsuarios(Connection cn) throws SQLException {
        Statement st = cn.createStatement();
        try {
            ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM usuario");
            rs.next();
            boolean hay = rs.getInt(1) > 0;
            rs.close();
            return hay;
        } finally {
            st.close();
        }
    }

    static String mensaje(Exception ex) {
        String m = ex.getMessage() == null ? ex.toString() : ex.getMessage();
        int i = m.indexOf('\n');
        return (i > 0 ? m.substring(0, i) : m).trim();
    }

    // ------------------------------------------------------------------ crear la base

    static void crearBase(ConfigConexion c) throws Exception {
        if (!c.base.matches("[A-Za-z0-9_]+")) {
            throw new SQLException("El nombre de la base solo puede tener letras, números y guion bajo.");
        }
        Connection cn = c.abrirServidor();
        try {
            Statement st = cn.createStatement();
            try {
                st.execute("CREATE DATABASE \"" + c.base + "\" TEMPLATE template0 ENCODING 'UTF8'");
            } catch (SQLException e) {
                // servidores con otra configuración regional: se deja la codificación por defecto
                st.execute("CREATE DATABASE \"" + c.base + "\"");
            }
            st.close();
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ estructura base

    /** El script de estructura: primero junto al programa (sql/esquema_base.sql), si no, el que va dentro del .jar. */
    static String leerScript() {
        List<File> candidatos = new ArrayList<File>();
        try {
            File jar = new File(EsquemaBase.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dir = jar.isFile() ? jar.getParentFile() : jar;
            for (int i = 0; i < 3 && dir != null; i++) {
                candidatos.add(new File(dir, "sql" + File.separator + "esquema_base.sql"));
                dir = dir.getParentFile();
            }
        } catch (Exception ignorada) {
            // se prueba con el resto
        }
        candidatos.add(new File(System.getProperty("user.dir"), "sql" + File.separator + "esquema_base.sql"));
        for (File f : candidatos) {
            if (f.isFile()) {
                try {
                    return leer(new FileInputStream(f));
                } catch (Exception ignorada) {
                    // se prueba el siguiente
                }
            }
        }
        InputStream in = EsquemaBase.class.getResourceAsStream("/ventcontrol/esquema_base.sql");
        if (in != null) {
            try {
                return leer(in);
            } catch (Exception ignorada) {
                // sin script
            }
        }
        return null;
    }

    private static String leer(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) {
                out.write(b, 0, n);
            }
            String s = new String(out.toByteArray(), "UTF-8");
            return s.length() > 0 && s.charAt(0) == '﻿' ? s.substring(1) : s;
        } finally {
            in.close();
        }
    }

    /**
     * Ejecuta el script de estructura sentencia por sentencia. Lo que ya existe se salta; cualquier otro error se anota y se sigue.
     *
     * @return {ejecutadas, saltadas, con error}, o null si no hay script
     */
    static int[] instalarEstructura(Connection cn, List<String> aviso) throws SQLException {
        String script = leerScript();
        if (script == null) {
            return null;
        }
        int ok = 0, saltadas = 0, fallas = 0;
        cn.setAutoCommit(true);
        for (String sql : dividir(script)) {
            Statement st = cn.createStatement();
            try {
                st.execute(sql);
                ok++;
            } catch (SQLException e) {
                String m = e.getMessage() == null ? "" : e.getMessage();
                if (m.contains("already exists") || m.contains("ya existe") || "42P07".equals(e.getSQLState()) || "42710".equals(e.getSQLState())
                        || "42P16".equals(e.getSQLState()) || "42723".equals(e.getSQLState())) {
                    saltadas++;
                } else {
                    fallas++;
                    if (aviso != null && aviso.size() < 8) {
                        String cab = sql.replaceAll("\\s+", " ");
                        aviso.add((cab.length() > 70 ? cab.substring(0, 70) + "…" : cab) + "  →  " + mensaje(e));
                    }
                }
            } finally {
                st.close();
            }
        }
        return new int[]{ok, saltadas, fallas};
    }

    /** Parte un script SQL en sentencias respetando comillas, $$ y comentarios; ignora las líneas \meta de psql. */
    static List<String> dividir(String s) {
        List<String> res = new ArrayList<String>();
        StringBuilder sb = new StringBuilder();
        int n = s.length();
        int i = 0;
        boolean inicioLinea = true;
        while (i < n) {
            char ch = s.charAt(i);
            if (inicioLinea && ch == '\\') {
                while (i < n && s.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            if (ch == '-' && i + 1 < n && s.charAt(i + 1) == '-') {
                while (i < n && s.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            if (ch == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
                int f = s.indexOf("*/", i + 2);
                i = f < 0 ? n : f + 2;
                continue;
            }
            if (ch == '\'' || ch == '"') {
                int j = i + 1;
                while (j < n) {
                    if (s.charAt(j) == ch) {
                        if (j + 1 < n && s.charAt(j + 1) == ch) {
                            j += 2;
                            continue;
                        }
                        break;
                    }
                    j++;
                }
                sb.append(s, i, Math.min(n, j + 1));
                i = j + 1;
                inicioLinea = false;
                continue;
            }
            if (ch == '$') {
                int j = i + 1;
                while (j < n && (Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_')) {
                    j++;
                }
                if (j < n && s.charAt(j) == '$') {
                    String marca = s.substring(i, j + 1);
                    int f = s.indexOf(marca, j + 1);
                    int fin = f < 0 ? n : f + marca.length();
                    sb.append(s, i, fin);
                    i = fin;
                    inicioLinea = false;
                    continue;
                }
            }
            if (ch == ';') {
                String sql = sb.toString().trim();
                if (sql.length() > 0) {
                    res.add(sql);
                }
                sb.setLength(0);
                i++;
                inicioLinea = false;
                continue;
            }
            sb.append(ch);
            inicioLinea = ch == '\n';
            i++;
        }
        String resto = sb.toString().trim();
        if (resto.length() > 0) {
            res.add(resto);
        }
        return res;
    }

    // ------------------------------------------------------------------ tablas de los módulos

    /** Deja creadas las tablas propias de los módulos (seguridad, banco, cuotas, cuentas por pagar, turnos, inventario, promociones). */
    static String prepararModulos() {
        StringBuilder err = new StringBuilder();
        try {
            SeguridadDb.asegurarEsquema();
        } catch (Exception e) {
            err.append("seguridad: ").append(mensaje(e)).append("; ");
        }
        try {
            BancoDb.asegurarEsquema();
            CuotasDb.asegurarEsquema();
            CuentaProvDb.asegurarEsquema();
            TurnoCaja.asegurarEsquema();
            InventarioDb.asegurarEsquema();
        } catch (Exception e) {
            err.append(mensaje(e)).append("; ");
        }
        try {
            Parametros.asegurarEsquema();
            RucPadron.asegurarTablas();
        } catch (Exception e) {
            err.append("parámetros: ").append(mensaje(e)).append("; ");
        }
        try {
            Alertas.asegurarEsquema();
        } catch (Exception e) {
            err.append("alertas: ").append(mensaje(e)).append("; ");
        }
        try {
            ProductoBaja.asegurarEsquema();
        } catch (Exception e) {
            err.append("baja de productos: ").append(mensaje(e)).append("; ");
        }
        String p = Promociones.asegurarEsquema();
        if (p != null && p.length() > 0) {
            err.append("promociones: ").append(p);
        }
        return err.toString();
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
}
