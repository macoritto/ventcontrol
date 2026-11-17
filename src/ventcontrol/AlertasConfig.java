package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Component;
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
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Configuración de las alertas: cada cuánto se revisa, qué controles están activos y con qué plazos. */
final class AlertasConfig extends JDialog {

    private final JCheckBox chkActivas = new JCheckBox("Activar las alertas");
    private final JCheckBox chkInicio = new JCheckBox("Avisar al iniciar sesión si hay alertas sin ver");
    private final JSpinner spInterv = new JSpinner(new SpinnerNumberModel(15, 1, 1440, 1));
    private final JTable tabla = new JTable();
    private final JLabel nota = new JLabel(" ");
    private final JButton btnAhora = new JButton("Revisar ahora");
    private List<Alertas.Tarea> tareas = new ArrayList<Alertas.Tarea>();
    private DefaultTableModel modelo;

    static void mostrar(Window padre) {
        if (!Sesion.esAdmin() && !Sesion.puede("alertas.configurar")) {
            JOptionPane.showMessageDialog(padre, "No tiene permiso para configurar las alertas.", "Alertas", JOptionPane.WARNING_MESSAGE);
            return;
        }
        new AlertasConfig(padre).setVisible(true);
    }

    private AlertasConfig(Window dueno) {
        super(dueno, "Configurar alertas", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout());
        getContentPane().setBackground(EstiloUI.FONDO);
        add(UiCaja.cabecera("Alertas y tareas programadas", "El sistema revisa solo y deja avisos; acá se elige qué revisar y con qué plazos"), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout(0, 12));
        cuerpo.setOpaque(false);
        cuerpo.setBorder(BorderFactory.createEmptyBorder(14, 22, 6, 22));

        JPanel general = new JPanel(new GridBagLayout());
        general.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 0, 3, 14);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        chkActivas.setOpaque(false);
        chkActivas.setFont(EstiloUI.fuente(Font.BOLD, 13));
        general.add(chkActivas, c);
        c.gridx = 1;
        JLabel l1 = new JLabel("Revisar cada");
        l1.setFont(EstiloUI.fuente(Font.PLAIN, 13));
        general.add(l1, c);
        c.gridx = 2;
        spInterv.setPreferredSize(new Dimension(80, 30));
        general.add(spInterv, c);
        c.gridx = 3;
        JLabel l2 = new JLabel("minutos");
        l2.setFont(EstiloUI.fuente(Font.PLAIN, 13));
        general.add(l2, c);
        c.gridx = 0;
        c.gridy = 1;
        c.gridwidth = 4;
        chkInicio.setOpaque(false);
        chkInicio.setFont(EstiloUI.fuente(Font.PLAIN, 13));
        general.add(chkInicio, c);
        cuerpo.add(general, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        cuerpo.add(sp, BorderLayout.CENTER);

        nota.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        nota.setForeground(EstiloUI.MUTED);
        cuerpo.add(nota, BorderLayout.SOUTH);
        add(cuerpo, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 22, 16, 22));
        EstiloUI.botonSecundario(btnAhora);
        btnAhora.setPreferredSize(new Dimension(150, 40));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        izq.setOpaque(false);
        izq.add(btnAhora);
        JButton guardar = new JButton("Guardar");
        EstiloUI.botonAccion(guardar);
        guardar.setPreferredSize(new Dimension(130, 40));
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(110, 40));
        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        der.add(guardar);
        der.add(cerrar);
        pie.add(izq, BorderLayout.WEST);
        pie.add(der, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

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
        btnAhora.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                revisarAhora();
            }
        });

        setSize(1060, 560);
        setMinimumSize(new Dimension(820, 460));
        setLocationRelativeTo(dueno);
        cargar();
    }

    private void cargar() {
        chkActivas.setSelected(Alertas.activas());
        chkInicio.setSelected(Alertas.avisoAlIniciar());
        spInterv.setValue(Alertas.intervaloMin());
        try {
            tareas = Alertas.tareas();
        } catch (SQLException ex) {
            nota.setText("No se pudo leer la configuración: " + ex.getMessage());
            return;
        }
        String[] cols = {"Activo", "Control", "Qué avisa", "Valor", "", "Última revisión", "Resultado"};
        Object[][] filas = new Object[tareas.size()][];
        for (int i = 0; i < tareas.size(); i++) {
            Alertas.Tarea t = tareas.get(i);
            filas[i] = new Object[]{Boolean.valueOf(t.activa), t.control.nombre, t.control.descripcion, Integer.valueOf(t.valor), t.control.unidad,
                t.ultima == null ? "nunca" : UiCaja.fechaHora(t.ultima), t.resultado};
        }
        modelo = new DefaultTableModel(filas, cols) {
            @Override
            public Class<?> getColumnClass(int c) {
                return c == 0 ? Boolean.class : c == 3 ? Integer.class : String.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c == 0 || c == 3;
            }
        };
        tabla.setModel(modelo);
        tabla.setRowHeight(46);
        int[] anchos = {60, 190, 330, 70, 100, 130, 170};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        DefaultTableCellRenderer tx = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, foco, row, col);
                String s = v == null ? "" : v.toString();
                setText("<html>" + s.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
                setToolTipText(s);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                c.setForeground(col == 6 && s.startsWith("Error") ? UiCaja.ROJO : EstiloUI.TEXTO);
                return c;
            }
        };
        for (int i : new int[]{1, 2, 4, 5, 6}) {
            tabla.getColumnModel().getColumn(i).setCellRenderer(tx);
        }
        nota.setText("<html>Cuando una situación se resuelve, su aviso se cierra solo. Un control corre una vez por período aunque haya varias computadoras abiertas. "
                + "Las alertas de stock se revisan en la sucursal en la que se está trabajando.</html>");
    }

    /** Pasa lo que está en pantalla a la lista de tareas. */
    private List<Alertas.Tarea> leerTabla() {
        if (tabla.isEditing()) {
            tabla.getCellEditor().stopCellEditing();
        }
        for (int i = 0; i < tareas.size(); i++) {
            Alertas.Tarea t = tareas.get(i);
            t.activa = Boolean.TRUE.equals(modelo.getValueAt(i, 0));
            Object v = modelo.getValueAt(i, 3);
            t.valor = v instanceof Number ? Math.max(0, ((Number) v).intValue()) : t.valor;
        }
        return tareas;
    }

    private boolean guardar() {
        try {
            Alertas.guardarConfig(chkActivas.isSelected(), ((Number) spInterv.getValue()).intValue(), chkInicio.isSelected(), leerTabla());
            nota.setText("Configuración guardada.");
            return true;
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar: " + ex.getMessage(), "Alertas", JOptionPane.WARNING_MESSAGE);
            return false;
        }
    }

    private void revisarAhora() {
        if (!guardar()) {
            return;
        }
        btnAhora.setEnabled(false);
        nota.setText("Revisando…");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return Alertas.ejecutar(true);
            }

            @Override
            protected void done() {
                btnAhora.setEnabled(true);
                try {
                    int n = get();
                    cargar();
                    nota.setText(n < 0 ? "Otra computadora está revisando en este momento; probá de nuevo en unos segundos."
                            : "Listo: se revisaron " + n + (n == 1 ? " control." : " controles."));
                } catch (Exception ex) {
                    Throwable t = ex.getCause() != null ? ex.getCause() : ex;
                    nota.setText("No se pudo revisar: " + t.getMessage());
                }
            }
        }.execute();
    }
}
