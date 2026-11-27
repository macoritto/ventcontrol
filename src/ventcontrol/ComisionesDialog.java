package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** Comisiones de mano de obra generadas al cobrar las órdenes: pendientes de pago por empleado y su liquidación. */
final class ComisionesDialog extends JDialog {

    private static final java.text.SimpleDateFormat FECHA = new java.text.SimpleDateFormat("dd/MM/yyyy");

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Fecha", "Orden", "Empleado", "Base", "%", "Comisión", "Estado"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final JComboBox filtroEmp = new JComboBox();
    private final JComboBox filtroEstado = new JComboBox(new Object[]{"Pendientes de pago", "Todas"});
    private final JLabel resumen = new JLabel(" ");
    private final List<OrdenesDb.Comision> visibles = new ArrayList<OrdenesDb.Comision>();
    private final List<OrdenesDb.Empleado> empleados = new ArrayList<OrdenesDb.Empleado>();
    private boolean cargando;

    static void mostrar(Component padre) {
        new ComisionesDialog(UiCaja.ventana(padre)).setVisible(true);
    }

    private ComisionesDialog(Window padre) {
        super(padre, "Comisiones", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());

        try {
            empleados.addAll(OrdenesDb.empleados(false, null));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron leer los empleados:\n" + ex.getMessage());
        }
        filtroEmp.addItem("Todos los empleados");
        for (OrdenesDb.Empleado e : empleados) {
            filtroEmp.addItem(e);
        }
        EstiloUI.combo(filtroEmp);
        EstiloUI.combo(filtroEstado);
        filtroEmp.setPreferredSize(new Dimension(300, 42));
        filtroEstado.setPreferredSize(new Dimension(230, 42));
        ActionListener recarga = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (!cargando) {
                    recargar();
                }
            }
        };
        filtroEmp.addActionListener(recarga);
        filtroEstado.addActionListener(recarga);

        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);
        barra.setBorder(BorderFactory.createEmptyBorder(12, 18, 6, 18));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        izq.setOpaque(false);
        izq.add(UiCaja.caption("EMPLEADO"));
        izq.add(filtroEmp);
        izq.add(UiCaja.caption("MOSTRAR"));
        izq.add(filtroEstado);
        resumen.setFont(EstiloUI.fuente(Font.BOLD, 13));
        resumen.setForeground(EstiloUI.NAVY);
        resumen.setHorizontalAlignment(JLabel.RIGHT);
        barra.add(izq, BorderLayout.WEST);
        barra.add(resumen, BorderLayout.CENTER);
        JPanel norte = new JPanel(new BorderLayout());
        norte.setOpaque(false);
        norte.add(UiCaja.cabecera("Comisiones", "Mano de obra de las órdenes cobradas, por empleado"), BorderLayout.NORTH);
        norte.add(barra, BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);

        tabla.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        TallerUi.tablaGrande(tabla);
        EstiloUI.derecha(tabla, 1, 3, 4, 5);
        int[] anchos = {110, 70, 240, 130, 60, 120, 160};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(4, 18, 4, 18));
        centro.add(sp, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        pie.setOpaque(false);
        JButton pagar = new JButton("Marcar seleccionadas como pagadas");
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonAccion(pagar);
        EstiloUI.botonSecundario(cerrar);
        TallerUi.grande(pagar);
        TallerUi.grande(cerrar);
        pagar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                pagarSeleccionadas();
            }
        });
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        pie.add(pagar);
        pie.add(cerrar);
        add(pie, BorderLayout.SOUTH);

        recargar();
        TallerUi.tamano(this, 0.75, 0.85, 1000, 640);
        setLocationRelativeTo(padre);
    }

    private void recargar() {
        cargando = true;
        visibles.clear();
        Object e = filtroEmp.getSelectedItem();
        int empId = e instanceof OrdenesDb.Empleado ? ((OrdenesDb.Empleado) e).id : 0;
        try {
            visibles.addAll(OrdenesDb.comisiones(filtroEstado.getSelectedIndex() == 0, empId));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron leer las comisiones:\n" + ex.getMessage());
        }
        modelo.setRowCount(0);
        Map<String, Long> pendientePorEmp = new LinkedHashMap<String, Long>();
        long pendiente = 0;
        for (OrdenesDb.Comision c : visibles) {
            modelo.addRow(new Object[]{c.fecha == null ? "" : FECHA.format(c.fecha), c.ordenNumero, c.empleado,
                UiCaja.monto(c.base), String.valueOf(c.pct).replace(".0", ""), UiCaja.monto(c.monto),
                c.pagada ? "Pagada" + (c.fechaPago == null ? "" : " " + FECHA.format(c.fechaPago)) : "Pendiente"});
            if (!c.pagada) {
                pendiente += c.monto;
                Long prev = pendientePorEmp.get(c.empleado);
                pendientePorEmp.put(c.empleado, (prev == null ? 0 : prev.longValue()) + c.monto);
            }
        }
        StringBuilder sb = new StringBuilder("Pendiente de pago: Gs. " + UiCaja.monto(pendiente));
        if (pendientePorEmp.size() > 1) {
            for (Map.Entry<String, Long> en : pendientePorEmp.entrySet()) {
                sb.append("   ·   ").append(en.getKey()).append(": ").append(UiCaja.monto(en.getValue()));
            }
        }
        resumen.setText(sb.toString());
        cargando = false;
    }

    private void pagarSeleccionadas() {
        int[] filas = tabla.getSelectedRows();
        List<Integer> ids = new ArrayList<Integer>();
        long suma = 0;
        for (int f : filas) {
            if (f >= 0 && f < visibles.size() && !visibles.get(f).pagada) {
                ids.add(Integer.valueOf(visibles.get(f).id));
                suma += visibles.get(f).monto;
            }
        }
        if (ids.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Seleccione una o más comisiones pendientes.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "¿Marcar " + ids.size() + " comisión(es) por Gs. " + UiCaja.monto(suma)
                + " como pagadas?\nEl pago en sí (efectivo o transferencia) se registra aparte, en gastos o en caja.",
                "Pagar comisiones", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            OrdenesDb.pagarComisiones(ids);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo registrar el pago:\n" + ex.getMessage());
        }
        recargar();
    }
}
