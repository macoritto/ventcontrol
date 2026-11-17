package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;

/** Administración de sucursales: datos de cada una (salen en tickets e informes) y qué usuarios trabajan en cada una. */
final class SucursalesAdmin extends JDialog {

    private List<Sucursales.Suc> lista = new ArrayList<Sucursales.Suc>();
    private final JTable tabla = new JTable();
    private final JTable tablaUsuarios = new JTable();
    private final JLabel lblUsuarios = new JLabel("Usuarios de la sucursal");
    private final JButton btnActivar = new JButton("Desactivar");
    private final JButton btnEditar = new JButton("Modificar");
    private final JButton btnGuardarUsuarios = new JButton("Guardar usuarios");
    private boolean cargando;

    static void mostrar(Window padre) {
        if (!Sesion.esAdmin() && !Sesion.puede("sucursales.admin")) {
            JOptionPane.showMessageDialog(padre, "No tiene permiso para administrar sucursales.", "Sucursales", JOptionPane.WARNING_MESSAGE);
            return;
        }
        new SucursalesAdmin(padre).setVisible(true);
    }

    private SucursalesAdmin(Window dueno) {
        super(dueno, "Sucursales", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout());
        getContentPane().setBackground(EstiloUI.FONDO);
        add(UiCaja.cabecera("Sucursales", "Datos de cada sucursal y los usuarios que trabajan en ella"), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new java.awt.GridLayout(1, 2, 16, 0));
        cuerpo.setOpaque(false);
        cuerpo.setBorder(BorderFactory.createEmptyBorder(16, 22, 8, 22));

        JPanel izq = new JPanel(new BorderLayout(0, 10));
        izq.setOpaque(false);
        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        JPanel botones = new JPanel(new java.awt.GridLayout(1, 3, 8, 0));
        botones.setOpaque(false);
        JButton nueva = new JButton("Nueva sucursal");
        EstiloUI.botonAccion(nueva);
        EstiloUI.botonSecundario(btnEditar);
        EstiloUI.botonSecundario(btnActivar);
        botones.add(nueva);
        botones.add(btnEditar);
        botones.add(btnActivar);
        izq.add(titulo("Sucursales"), BorderLayout.NORTH);
        izq.add(sp, BorderLayout.CENTER);
        izq.add(botones, BorderLayout.SOUTH);

        JPanel der = new JPanel(new BorderLayout(0, 10));
        der.setOpaque(false);
        JScrollPane spU = new JScrollPane(tablaUsuarios);
        EstiloUI.tabla(tablaUsuarios, spU);
        lblUsuarios.setFont(EstiloUI.fuente(Font.BOLD, 15));
        lblUsuarios.setForeground(EstiloUI.TEXTO);
        JLabel nota = new JLabel("<html>Marque quiénes trabajan en esta sucursal. Un usuario sin ninguna sucursal marcada puede entrar a todas.</html>");
        nota.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        nota.setForeground(EstiloUI.MUTED);
        EstiloUI.botonAccion(btnGuardarUsuarios);
        JPanel sur = new JPanel(new BorderLayout(0, 8));
        sur.setOpaque(false);
        sur.add(nota, BorderLayout.CENTER);
        sur.add(btnGuardarUsuarios, BorderLayout.SOUTH);
        der.add(lblUsuarios, BorderLayout.NORTH);
        der.add(spU, BorderLayout.CENTER);
        der.add(sur, BorderLayout.SOUTH);

        cuerpo.add(izq);
        cuerpo.add(der);
        add(cuerpo, BorderLayout.CENTER);

        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(120, 40));
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(6, 18, 16, 22));
        pie.add(cerrar);
        add(pie, BorderLayout.SOUTH);

        nueva.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                editar(null);
            }
        });
        btnEditar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                editar(seleccion());
            }
        });
        btnActivar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                activarDesactivar();
            }
        });
        btnGuardarUsuarios.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                guardarUsuarios();
            }
        });
        tabla.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    cargarUsuarios();
                }
            }
        });
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        setPreferredSize(new Dimension(920, 540));
        recargar(-1);
        pack();
        setLocationRelativeTo(dueno);
    }

    private static JLabel titulo(String t) {
        JLabel l = new JLabel(t);
        l.setFont(EstiloUI.fuente(Font.BOLD, 15));
        l.setForeground(EstiloUI.TEXTO);
        return l;
    }

    private Sucursales.Suc seleccion() {
        int f = tabla.getSelectedRow();
        return f >= 0 && f < lista.size() ? lista.get(f) : null;
    }

    private void recargar(int idSeleccionar) {
        lista = Sucursales.listar(false);
        DefaultTableModel m = new DefaultTableModel(new Object[]{"Sucursal", "Ciudad", "Estado"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        int fila = 0, i = 0;
        for (Sucursales.Suc s : lista) {
            m.addRow(new Object[]{s.nombre + (s.principal ? "  (principal)" : ""), s.ciudad, s.activa ? "Activa" : "Inactiva"});
            if (s.id == idSeleccionar) {
                fila = i;
            }
            i++;
        }
        tabla.setModel(m);
        if (!lista.isEmpty()) {
            tabla.setRowSelectionInterval(fila, fila);
        }
        cargarUsuarios();
    }

    private void cargarUsuarios() {
        Sucursales.Suc s = seleccion();
        btnEditar.setEnabled(s != null);
        btnActivar.setEnabled(s != null && !s.principal);
        btnGuardarUsuarios.setEnabled(s != null);
        if (s != null) {
            btnActivar.setText(s.activa ? "Desactivar" : "Activar");
        }
        lblUsuarios.setText(s == null ? "Usuarios de la sucursal" : "Usuarios de " + s.nombre);
        cargando = true;
        DefaultTableModel m = new DefaultTableModel(new Object[]{"Trabaja aquí", "Usuario"}, 0) {
            @Override
            public Class<?> getColumnClass(int c) {
                return c == 0 ? Boolean.class : String.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c == 0;
            }
        };
        ids = new ArrayList<Integer>();
        if (s != null) {
            for (Object[] u : Sucursales.usuarios(s.id)) {
                ids.add((Integer) u[0]);
                m.addRow(new Object[]{u[2], u[1]});
            }
        }
        tablaUsuarios.setModel(m);
        tablaUsuarios.getColumnModel().getColumn(0).setMaxWidth(110);
        cargando = false;
    }

    private List<Integer> ids = new ArrayList<Integer>();

    private void guardarUsuarios() {
        Sucursales.Suc s = seleccion();
        if (s == null || cargando) {
            return;
        }
        List<Integer> marcados = new ArrayList<Integer>();
        for (int i = 0; i < ids.size(); i++) {
            if (Boolean.TRUE.equals(tablaUsuarios.getValueAt(i, 0))) {
                marcados.add(ids.get(i));
            }
        }
        try {
            Sucursales.asignar(s.id, marcados);
            JOptionPane.showMessageDialog(this, "Se guardaron los usuarios de " + s.nombre + ".", "Sucursales", JOptionPane.INFORMATION_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar: " + ex.getMessage(), "Sucursales", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void activarDesactivar() {
        Sucursales.Suc s = seleccion();
        if (s == null || s.principal) {
            return;
        }
        s.activa = !s.activa;
        try {
            Sucursales.guardar(s);
            recargar(s.id);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar: " + ex.getMessage(), "Sucursales", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static JTextField campo(String valor) {
        JTextField f = new JTextField(valor == null ? "" : valor);
        EstiloUI.campo(f);
        f.setPreferredSize(new Dimension(300, 34));
        return f;
    }

    private void editar(Sucursales.Suc s) {
        final boolean nueva = s == null;
        Sucursales.Suc x = nueva ? new Sucursales.Suc() : s;
        JTextField nombre = campo(x.nombre), dir = campo(x.direccion), ciudad = campo(x.ciudad), tel = campo(x.telefono);
        JTextField est = campo(nueva ? "001" : x.establecimiento), punto = campo(nueva ? "001" : x.punto);
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 8);
        c.anchor = GridBagConstraints.WEST;
        String[] et = {"Nombre", "Dirección", "Ciudad", "Teléfono", "Establecimiento (3 dígitos)", "Punto de expedición (3 dígitos)"};
        JTextField[] cs = {nombre, dir, ciudad, tel, est, punto};
        for (int i = 0; i < et.length; i++) {
            c.gridy = i;
            c.gridx = 0;
            JLabel l = new JLabel(et[i]);
            l.setFont(EstiloUI.fuente(Font.BOLD, 12));
            p.add(l, c);
            c.gridx = 1;
            p.add(cs[i], c);
        }
        c.gridy = et.length;
        c.gridx = 0;
        c.gridwidth = 2;
        JLabel n = new JLabel("<html><div style='width:420px'>La dirección, la ciudad, el teléfono y la numeración (establecimiento y punto) "
                + "salen en los tickets y facturas de esta sucursal. Si deja un dato vacío se usa el de la empresa.</div></html>");
        n.setFont(EstiloUI.fuente(Font.PLAIN, 11));
        n.setForeground(EstiloUI.MUTED);
        p.add(n, c);
        while (true) {
            int r = JOptionPane.showConfirmDialog(this, p, nueva ? "Nueva sucursal" : "Modificar sucursal", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);
            if (r != JOptionPane.OK_OPTION) {
                return;
            }
            if (nombre.getText().trim().length() == 0) {
                JOptionPane.showMessageDialog(this, "Escriba el nombre de la sucursal.");
                continue;
            }
            if (!est.getText().trim().matches("\\d{1,3}") || !punto.getText().trim().matches("\\d{1,3}")) {
                JOptionPane.showMessageDialog(this, "El establecimiento y el punto de expedición son números de hasta 3 dígitos.");
                continue;
            }
            break;
        }
        x.nombre = nombre.getText();
        x.direccion = dir.getText();
        x.ciudad = ciudad.getText();
        x.telefono = tel.getText();
        x.establecimiento = est.getText();
        x.punto = punto.getText();
        try {
            int id = Sucursales.guardar(x);
            if (id == Sucursales.actual()) {
                Sucursales.fijarActual(id);
            }
            recargar(id);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar: " + ex.getMessage(), "Sucursales", JOptionPane.ERROR_MESSAGE);
        }
    }
}
