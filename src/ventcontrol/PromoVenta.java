package ventcontrol;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Aplica las promociones vigentes a la tabla de productos de una venta (columnas: 0 cantidad, 2 código, 3 descripción,
 * 5 precio unitario, 6 subtotal, 7 IVA). Recalcula subtotales, IVA y total a partir de la tabla, así que no depende de los
 * acumuladores del formulario. Si no hay promociones vigentes (y ninguna fila quedó marcada), no toca nada.
 */
final class PromoVenta {

    /** Totales de la venta después de aplicar las promociones. */
    static final class Resultado {

        long total;
        long con10;
        long con5;
        double iva10;
        double iva5;
        long ahorro;
        String texto = "";
        String detalle = "";
    }

    private PromoVenta() {
    }

    private static final DecimalFormat MILES = new DecimalFormat("###,###");

    private static String base(String desc) {
        String d = desc == null ? "" : desc;
        int i = d.lastIndexOf(" [");
        if (i > 0 && d.endsWith("]")) {
            return d.substring(0, i);
        }
        return d;
    }

    private static boolean etiquetada(String desc) {
        return desc != null && desc.lastIndexOf(" [") > 0 && desc.endsWith("]");
    }

    private static double numero(Object o) {
        if (o == null) {
            return Double.NaN;
        }
        String s = o.toString().trim();
        if (s.length() == 0) {
            return Double.NaN;
        }
        try {
            return MILES.parse(s).doubleValue();
        } catch (java.text.ParseException ex) {
            try {
                return Double.parseDouble(s.replace(',', '.'));
            } catch (NumberFormatException ex2) {
                return Double.NaN;
            }
        }
    }

    private static double cantidad(Object o) {
        if (o == null) {
            return Double.NaN;
        }
        try {
            return Double.parseDouble(o.toString().trim().replace(',', '.'));
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
    }

    /**
     * Recalcula la tabla. Devuelve null si no hay nada que hacer (sin promociones vigentes y sin filas marcadas por una
     * promoción anterior); en ese caso la tabla y los totales del formulario quedan como estaban.
     */
    static Resultado recalcular(JTable tabla) {
        DefaultTableModel m = (DefaultTableModel) tabla.getModel();
        int n = m.getRowCount();
        boolean marcadas = false;
        for (int r = 0; r < n; r++) {
            if (etiquetada(String.valueOf(m.getValueAt(r, 3)))) {
                marcadas = true;
                break;
            }
        }
        List<Promociones.Promo> promos = Promociones.vigentes();
        if (promos.isEmpty() && !marcadas) {
            return null;
        }
        Resultado res = new Resultado();
        if (n == 0) {
            return res;
        }
        List<Promociones.Linea> lineas = new ArrayList<Promociones.Linea>();
        int[] fila = new int[n];
        Set<String> codigos = new HashSet<String>();
        for (int r = 0; r < n; r++) {
            String cod = String.valueOf(m.getValueAt(r, 2)).trim();
            double cant = cantidad(m.getValueAt(r, 0));
            double precio = numero(m.getValueAt(r, 5));
            if (Double.isNaN(cant) || Double.isNaN(precio)) {
                fila[r] = -1;
            } else {
                fila[r] = lineas.size();
                lineas.add(new Promociones.Linea(cod, cant, Math.round(precio)));
                codigos.add(cod);
            }
        }
        Promociones.aplicar(lineas, promos);
        Map<String, Double> tasas = Promociones.tasasIva(codigos);
        for (int r = 0; r < n; r++) {
            long subtotal;
            String cod = String.valueOf(m.getValueAt(r, 2)).trim();
            if (fila[r] < 0) {
                double s = numero(m.getValueAt(r, 6));
                subtotal = Double.isNaN(s) ? 0 : Math.round(s);
            } else {
                Promociones.Linea l = lineas.get(fila[r]);
                subtotal = l.neto();
                String desc = base(String.valueOf(m.getValueAt(r, 3)));
                if (!l.etiquetas.isEmpty()) {
                    StringBuilder sb = new StringBuilder(desc).append(" [");
                    boolean primero = true;
                    for (String e : l.etiquetas) {
                        if (!primero) {
                            sb.append('+');
                        }
                        sb.append(e);
                        primero = false;
                    }
                    desc = sb.append(']').toString();
                }
                m.setValueAt(desc, r, 3);
                m.setValueAt(MILES.format(subtotal), r, 6);
            }
            Double t = tasas.get(cod);
            double tasa = t == null ? 0 : t.doubleValue();
            double iva = 0;
            if (Math.abs(tasa - 0.1) < 1e-9) {
                iva = subtotal / 11.0;
                res.iva10 += iva;
                res.con10 += subtotal;
            } else if (Math.abs(tasa - 0.05) < 1e-9) {
                iva = subtotal / 21.0;
                res.iva5 += iva;
                res.con5 += subtotal;
            }
            m.setValueAt(MILES.format(iva), r, 7);
            res.total += subtotal;
        }
        res.ahorro = Promociones.ahorroTotal(lineas);
        if (res.ahorro > 0) {
            res.texto = "PROMO aplicada: ahorro Gs. " + MILES.format(res.ahorro);
            StringBuilder sb = new StringBuilder();
            for (String nombre : Promociones.nombresAplicados(lineas)) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(nombre);
            }
            res.detalle = sb.toString();
        }
        return res;
    }
}
