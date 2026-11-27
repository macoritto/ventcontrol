package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Lista de órdenes de trabajo del taller y la gomería, con acceso a empleados, comisiones y al cobro en caja. */
final class OrdenesTrabajoDialog extends JDialog {

    private static final String PENDIENTES = "Pendientes (abiertas, en proceso, terminadas)", TODAS = "Todas";
    private static final java.text.SimpleDateFormat FECHA = new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm");

    private final menu duenio;
    private final JComboBox filtroEstado = new JComboBox();
    private final JComboBox filtroArea = new JComboBox(new Object[]{TODAS, "TALLER", "GOMERIA"});
    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"N.º", "Fecha", "Área", "Cliente", "Vehículo", "Responsable", "Total", "Estado"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final List<OrdenesDb.Orden> visibles = new ArrayList<OrdenesDb.Orden>();
    private final JLabel resumen = new JLabel(" ");

    static void mostrar(menu duenio) {
        new OrdenesTrabajoDialog(duenio).setVisible(true);
    }

    private OrdenesTrabajoDialog(menu duenio) {
        super(duenio, "Órdenes de trabajo", ModalityType.APPLICATION_MODAL);
        this.duenio = duenio;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());

        filtroEstado.addItem(PENDIENTES);
        filtroEstado.addItem(TODAS);
        for (String e : OrdenesDb.ESTADOS) {
            filtroEstado.addItem(e);
        }
        EstiloUI.combo(filtroEstado);
        EstiloUI.combo(filtroArea);
        filtroEstado.setPreferredSize(new Dimension(360, 42));
        filtroArea.setPreferredSize(new Dimension(160, 42));
        ActionListener recarga = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                recargar();
            }
        };
        filtroEstado.addActionListener(recarga);
        filtroArea.addActionListener(recarga);

        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);
        barra.setBorder(BorderFactory.createEmptyBorder(12, 18, 6, 18));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        izq.setOpaque(false);
        izq.add(UiCaja.caption("ESTADO"));
        izq.add(filtroEstado);
        izq.add(UiCaja.caption("ÁREA"));
        izq.add(filtroArea);
        resumen.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        resumen.setForeground(EstiloUI.MUTED);
        resumen.setHorizontalAlignment(JLabel.RIGHT);
        barra.add(izq, BorderLayout.WEST);
        barra.add(resumen, BorderLayout.CENTER);
        JPanel norte = new JPanel(new BorderLayout());
        norte.setOpaque(false);
        norte.add(UiCaja.cabecera("Órdenes de trabajo", "Taller y gomería: abra la orden, cargue servicios y repuestos y cóbrela en caja"), BorderLayout.NORTH);
        norte.add(barra, BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        TallerUi.tablaGrande(tabla);
        EstiloUI.derecha(tabla, 0, 6);
        int[] anchos = {70, 150, 100, 260, 240, 190, 130, 140};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        tabla.getColumnModel().getColumn(7).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, false, fila, col);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 8));
                setFont(EstiloUI.fuente(Font.BOLD, 13));
                setForeground(colorEstado(String.valueOf(v)));
                if (!sel) {
                    setBackground(fila % 2 == 0 ? Color.WHITE : new Color(249, 250, 252));
                }
                return this;
            }
        });
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    abrirSeleccionada();
                }
            }
        });
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(4, 18, 4, 18));
        centro.add(sp, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 18, 16, 18));
        JPanel izqB = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        izqB.setOpaque(false);
        JPanel derB = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        derB.setOpaque(false);
        JButton nueva = boton("Nueva orden", true, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                nuevaOrden();
            }
        });
        JButton abrir = boton("Abrir / modificar", false, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                abrirSeleccionada();
            }
        });
        JButton cobrar = boton("Cobrar en caja", true, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cobrarSeleccionada();
            }
        });
        JButton cancelar = boton("Cancelar orden", false, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cancelarSeleccionada();
            }
        });
        izqB.add(nueva);
        izqB.add(abrir);
        izqB.add(cobrar);
        izqB.add(cancelar);
        if (Sesion.esAdmin() || Sesion.puede("taller.empleados")) {
            derB.add(boton("Empleados", false, new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    EmpleadosDialog.mostrar(OrdenesTrabajoDialog.this);
                }
            }));
        }
        if (OrdenesDb.comisionesActivas() && (Sesion.esAdmin() || Sesion.puede("taller.comisiones"))) {
            derB.add(boton("Comisiones", false, new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    ComisionesDialog.mostrar(OrdenesTrabajoDialog.this);
                }
            }));
        }
        derB.add(boton("Cerrar", false, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        }));
        pie.add(izqB, BorderLayout.WEST);
        pie.add(derB, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        recargar();
        TallerUi.tamano(this, 0.92, 0.88, 1180, 700);
        setLocationRelativeTo(duenio);
    }

    private static JButton boton(String texto, boolean accion, ActionListener al) {
        JButton b = new JButton(texto);
        if (accion) {
            EstiloUI.botonAccion(b);
        } else {
            EstiloUI.botonSecundario(b);
        }
        b.addActionListener(al);
        return TallerUi.grande(b);
    }

    static Color colorEstado(String estado) {
        if (OrdenesDb.ABIERTA.equals(estado)) {
            return EstiloUI.AZUL;
        }
        if (OrdenesDb.EN_PROCESO.equals(estado)) {
            return new Color(190, 120, 0);
        }
        if (OrdenesDb.TERMINADA.equals(estado)) {
            return new Color(0, 130, 90);
        }
        if (OrdenesDb.COBRADA.equals(estado)) {
            return EstiloUI.MUTED;
        }
        return EstiloUI.ROJO;
    }

    private void recargar() {
        String est = String.valueOf(filtroEstado.getSelectedItem());
        String ar = String.valueOf(filtroArea.getSelectedItem());
        boolean pend = PENDIENTES.equals(est);
        visibles.clear();
        try {
            visibles.addAll(OrdenesDb.ordenes(pend || TODAS.equals(est) ? null : est, TODAS.equals(ar) ? null : ar, pend));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron leer las órdenes:\n" + ex.getMessage());
        }
        modelo.setRowCount(0);
        long suma = 0;
        for (OrdenesDb.Orden o : visibles) {
            modelo.addRow(new Object[]{o.numero, o.fecha == null ? "" : FECHA.format(o.fecha), o.area, o.clienteNombre,
                o.vehiculoTxt, o.empleadoNombre, UiCaja.monto(o.total), o.estado});
            suma += o.total;
        }
        resumen.setText(visibles.size() + " orden(es) · total Gs. " + UiCaja.monto(suma));
    }

    private OrdenesDb.Orden seleccionada() {
        int f = tabla.getSelectedRow();
        if (f < 0 || f >= visibles.size()) {
            JOptionPane.showMessageDialog(this, "Seleccione una orden de la lista.");
            return null;
        }
        return visibles.get(f);
    }

    private void nuevaOrden() {
        OrdenesDb.Orden o = new OrdenesDb.Orden();
        OrdenTrabajoForm f = OrdenTrabajoForm.abrir(duenio, o);
        recargar();
        if (f.cobrarAhora && f.guardadaId > 0) {
            cobrar(f.guardadaId);
        }
    }

    private void abrirSeleccionada() {
        OrdenesDb.Orden sel = seleccionada();
        if (sel == null) {
            return;
        }
        try {
            OrdenesDb.Orden o = OrdenesDb.orden(sel.id);
            if (o == null) {
                return;
            }
            OrdenTrabajoForm f = OrdenTrabajoForm.abrir(duenio, o);
            recargar();
            if (f.cobrarAhora && f.guardadaId > 0) {
                cobrar(f.guardadaId);
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo abrir la orden:\n" + ex.getMessage());
        }
    }

    private void cobrarSeleccionada() {
        OrdenesDb.Orden sel = seleccionada();
        if (sel != null) {
            cobrar(sel.id);
        }
    }

    private void cobrar(int ordenId) {
        if (!(Sesion.esAdmin() || Sesion.puede("ventas.realizar"))) {
            JOptionPane.showMessageDialog(this, "No tiene permiso para cobrar ventas.");
            return;
        }
        try {
            OrdenesDb.Orden o = OrdenesDb.orden(ordenId);
            if (o == null) {
                return;
            }
            if (!o.editable()) {
                JOptionPane.showMessageDialog(this, "La orden N.º " + o.numero + " está " + o.estado.toLowerCase() + ".");
                return;
            }
            if (o.items.isEmpty()) {
                JOptionPane.showMessageDialog(this, "La orden no tiene servicios ni repuestos cargados.");
                return;
            }
            venta v = new venta(duenio, true, duenio.usuarioactu);
            v.cargarDesdeOrden(o);
            v.setVisible(true);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo preparar el cobro:\n" + ex.getMessage());
        }
        recargar();
    }

    private void cancelarSeleccionada() {
        OrdenesDb.Orden sel = seleccionada();
        if (sel == null) {
            return;
        }
        if (!sel.editable()) {
            JOptionPane.showMessageDialog(this, "La orden N.º " + sel.numero + " ya está " + sel.estado.toLowerCase() + ".");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "¿Cancelar la orden N.º " + sel.numero + "?\nNo se registra ninguna venta ni se toca el stock.",
                "Cancelar orden", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            OrdenesDb.cambiarEstado(sel.id, OrdenesDb.CANCELADA);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo cancelar:\n" + ex.getMessage());
        }
        recargar();
    }
}
