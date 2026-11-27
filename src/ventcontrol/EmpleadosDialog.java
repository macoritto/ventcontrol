package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;

/** Empleados del taller y la gomería: datos, salario y porcentaje de comisión sobre la mano de obra. */
final class EmpleadosDialog extends JDialog {

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Nombre", "Cargo", "Área", "Salario", "Comisión %", "Activo"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final List<OrdenesDb.Empleado> lista = new ArrayList<OrdenesDb.Empleado>();
    private final JTextField nombre = new JTextField(), ci = new JTextField(), telefono = new JTextField(),
            cargo = new JTextField(), comision = new JTextField();
    private final JTextField salario = UiCaja.campoMonto();
    private final JComboBox area = new JComboBox(new Object[]{"AMBOS", "TALLER", "GOMERIA"});
    private final JCheckBox activo = new JCheckBox("Activo");
    private OrdenesDb.Empleado actual = new OrdenesDb.Empleado();
    private boolean cargando;

    static void mostrar(Component padre) {
        new EmpleadosDialog(UiCaja.ventana(padre)).setVisible(true);
    }

    private EmpleadosDialog(Window padre) {
        super(padre, "Empleados del taller y gomería", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera("Empleados", "Mecánicos y gomeros: salario y comisión por mano de obra"), BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        TallerUi.tablaGrande(tabla);
        EstiloUI.derecha(tabla, 3, 4);
        tabla.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting() && !cargando) {
                    int f = tabla.getSelectedRow();
                    if (f >= 0 && f < lista.size()) {
                        mostrarEmpleado(lista.get(f));
                    }
                }
            }
        });
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(12, 18, 8, 18));
        centro.add(sp, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setBorder(BorderFactory.createEmptyBorder(0, 18, 4, 18));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 4, 3, 10);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        EstiloUI.campo(nombre);
        EstiloUI.campo(ci);
        EstiloUI.campo(telefono);
        EstiloUI.campo(cargo);
        EstiloUI.campo(comision);
        EstiloUI.combo(area);
        salario.setFont(EstiloUI.fuente(java.awt.Font.PLAIN, 14));
        activo.setOpaque(false);
        activo.setSelected(true);
        fila(form, c, 0, "NOMBRE Y APELLIDO", nombre, "C.I.", ci);
        fila(form, c, 1, "CARGO", cargo, "TELÉFONO", telefono);
        fila(form, c, 2, "ÁREA", area, "SALARIO MENSUAL (Gs.)", salario);
        fila(form, c, 3, "COMISIÓN SOBRE MANO DE OBRA (%)", comision, "", activo);
        JLabel nota = new JLabel(OrdenesDb.comisionesActivas() ? " "
                : "Las comisiones están desactivadas: el administrador las activa en Parámetros > Taller y gomería.");
        nota.setFont(EstiloUI.fuente(java.awt.Font.PLAIN, 12));
        nota.setForeground(EstiloUI.MUTED);
        c.gridx = 0;
        c.gridy = 4;
        c.gridwidth = 4;
        form.add(nota, c);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        botones.setOpaque(false);
        JButton nuevo = new JButton("Nuevo");
        JButton guardar = new JButton("Guardar");
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(nuevo);
        EstiloUI.botonAccion(guardar);
        EstiloUI.botonSecundario(cerrar);
        TallerUi.grande(nuevo);
        TallerUi.grande(guardar);
        TallerUi.grande(cerrar);
        nuevo.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                tabla.clearSelection();
                mostrarEmpleado(new OrdenesDb.Empleado());
                nombre.requestFocus();
            }
        });
        guardar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                guardar();
            }
        });
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        botones.add(nuevo);
        botones.add(guardar);
        botones.add(cerrar);
        JPanel sur = new JPanel(new BorderLayout());
        sur.setOpaque(false);
        sur.add(form, BorderLayout.CENTER);
        sur.add(botones, BorderLayout.SOUTH);
        add(sur, BorderLayout.SOUTH);

        recargar(0);
        TallerUi.tamano(this, 0.7, 0.88, 960, 700);
        setLocationRelativeTo(padre);
    }

    private void fila(JPanel p, GridBagConstraints c, int y, String t1, Component f1, String t2, Component f2) {
        c.gridy = y * 2 + 0;
        c.gridwidth = 1;
        c.weightx = 0;
        c.gridx = 0;
        c.gridy = y;
        JPanel a = new JPanel(new BorderLayout(0, 2));
        a.setOpaque(false);
        a.add(UiCaja.caption(t1), BorderLayout.NORTH);
        a.add(f1, BorderLayout.CENTER);
        c.gridx = 0;
        c.weightx = 1;
        p.add(a, c);
        JPanel b = new JPanel(new BorderLayout(0, 2));
        b.setOpaque(false);
        b.add(UiCaja.caption(t2.isEmpty() ? " " : t2), BorderLayout.NORTH);
        b.add(f2, BorderLayout.CENTER);
        c.gridx = 1;
        p.add(b, c);
    }

    private void recargar(int seleccionarId) {
        cargando = true;
        try {
            lista.clear();
            lista.addAll(OrdenesDb.empleados(false, null));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron leer los empleados:\n" + ex.getMessage());
        }
        modelo.setRowCount(0);
        int sel = -1;
        for (int i = 0; i < lista.size(); i++) {
            OrdenesDb.Empleado e = lista.get(i);
            modelo.addRow(new Object[]{e.nombre, e.cargo, e.area, UiCaja.monto(e.salario),
                String.valueOf(e.comisionPct).replace(".0", ""), e.activo ? "Sí" : "No"});
            if (e.id == seleccionarId) {
                sel = i;
            }
        }
        cargando = false;
        if (sel >= 0) {
            tabla.setRowSelectionInterval(sel, sel);
            mostrarEmpleado(lista.get(sel));
        } else {
            mostrarEmpleado(new OrdenesDb.Empleado());
        }
    }

    private void mostrarEmpleado(OrdenesDb.Empleado e) {
        actual = e;
        nombre.setText(e.nombre);
        ci.setText(e.ci);
        telefono.setText(e.telefono);
        cargo.setText(e.cargo);
        area.setSelectedItem(e.area);
        salario.setText(e.salario > 0 ? UiCaja.monto(e.salario) : "");
        comision.setText(e.comisionPct == 0 ? "" : String.valueOf(e.comisionPct).replace(".0", ""));
        activo.setSelected(e.activo);
    }

    private void guardar() {
        if (nombre.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Escriba el nombre del empleado.");
            nombre.requestFocus();
            return;
        }
        double pct = 0;
        String t = comision.getText().trim().replace(",", ".");
        if (!t.isEmpty()) {
            try {
                pct = Double.parseDouble(t);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "La comisión debe ser un número, por ejemplo 10 o 7.5.");
                comision.requestFocus();
                return;
            }
            if (pct < 0 || pct > 100) {
                JOptionPane.showMessageDialog(this, "La comisión debe estar entre 0 y 100.");
                return;
            }
        }
        actual.nombre = nombre.getText().trim().toUpperCase();
        actual.ci = ci.getText();
        actual.telefono = telefono.getText();
        actual.cargo = cargo.getText().trim().toUpperCase();
        actual.area = String.valueOf(area.getSelectedItem());
        actual.salario = UiCaja.valor(salario);
        actual.comisionPct = pct;
        actual.activo = activo.isSelected();
        try {
            OrdenesDb.guardarEmpleado(actual);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar el empleado:\n" + ex.getMessage());
            return;
        }
        int id = actual.id;
        if (id == 0) {
            // recién creado: se vuelve a leer la lista y se deja el formulario limpio para cargar otro
            recargar(0);
        } else {
            recargar(id);
        }
    }
}
