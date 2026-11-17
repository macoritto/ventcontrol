package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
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
import javax.swing.KeyStroke;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Administración de promociones y combos: lista, alta, modificación, activar/desactivar y eliminar. */
final class PromocionesAdmin extends JDialog {

    private static final Color VERDE = new Color(30, 132, 84);
    private static final Color AZUL = new Color(0, 102, 153);

    private final String usuario;
    private final DefaultTableModel modelo = new DefaultTableModel(null,
            new String[]{"Estado", "Promoción", "Regla", "Productos", "Vigencia"}) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final List<Promociones.Promo> lista = new ArrayList<Promociones.Promo>();
    private final JLabel estado = new JLabel(" ");
    private final JButton btnEditar = new JButton("Modificar");
    private final JButton btnActivar = new JButton("Desactivar");
    private final JButton btnEliminar = new JButton("Eliminar");

    static void mostrar(Component padre, String usuario) {
        new PromocionesAdmin(UiCaja.ventana(padre), usuario).setVisible(true);
    }

    private PromocionesAdmin(Window dueno, String usuario) {
        super(dueno, "Promociones y combos", ModalityType.APPLICATION_MODAL);
        this.usuario = usuario == null ? "" : usuario;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().putClientProperty(EstiloForm.OMITIR, Boolean.TRUE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera("Promociones y combos", "2x1, descuentos, precios por cantidad y combos: se aplican solos al vender mientras estén vigentes"),
                BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(16, 20, 4, 20));
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barra.setOpaque(false);
        JButton nueva = new JButton("+  Nueva promoción");
        EstiloUI.botonAccion(nueva);
        nueva.setPreferredSize(new Dimension(190, 38));
        nueva.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (PromocionForm.mostrar(PromocionesAdmin.this, null, PromocionesAdmin.this.usuario)) {
                    cargar();
                }
            }
        });
        EstiloUI.botonSecundario(btnEditar);
        btnEditar.setPreferredSize(new Dimension(120, 38));
        btnEditar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                editar();
            }
        });
        EstiloUI.botonSecundario(btnActivar);
        btnActivar.setPreferredSize(new Dimension(130, 38));
        btnActivar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                alternar();
            }
        });
        EstiloUI.botonSecundario(btnEliminar);
        btnEliminar.setPreferredSize(new Dimension(120, 38));
        btnEliminar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                eliminar();
            }
        });
        barra.add(nueva);
        barra.add(btnEditar);
        barra.add(btnActivar);
        barra.add(btnEliminar);
        centro.add(barra, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        tabla.setRowHeight(34);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(180);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(260);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(320);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(160);
        tabla.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, false, row, col);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                setFont(EstiloUI.fuente(Font.BOLD, 12));
                String s = String.valueOf(v);
                setForeground("Vigente".equals(s) ? VERDE : ("Programada".equals(s) ? AZUL : EstiloUI.MUTED));
                if (!sel) {
                    setBackground(row % 2 == 0 ? Color.WHITE : new Color(249, 250, 252));
                }
                return this;
            }
        });
        tabla.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            public void valueChanged(ListSelectionEvent e) {
                botones();
            }
        });
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    editar();
                }
            }
        });
        centro.add(sp, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 20, 16, 20));
        estado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        estado.setForeground(EstiloUI.MUTED);
        pie.add(estado, BorderLayout.CENTER);
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(110, 40));
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        pie.add(cerrar, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });

        setPreferredSize(new Dimension(1120, 620));
        pack();
        setLocationRelativeTo(dueno);
        cargar();
    }

    private void cargar() {
        modelo.setRowCount(0);
        lista.clear();
        SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy");
        try {
            lista.addAll(Promociones.todas());
            Date hoy = new Date();
            int vigentes = 0;
            for (Promociones.Promo p : lista) {
                String vig = p.desde == null && p.hasta == null ? "Sin límite"
                        : (p.desde == null ? "Hasta " + f.format(p.hasta)
                        : (p.hasta == null ? "Desde " + f.format(p.desde) : f.format(p.desde) + "  →  " + f.format(p.hasta)));
                String est = p.estado(hoy);
                if ("Vigente".equals(est)) {
                    vigentes++;
                }
                modelo.addRow(new Object[]{est, p.nombre, p.regla(), p.productos(), vig});
            }
            estado.setForeground(EstiloUI.MUTED);
            estado.setText(lista.isEmpty() ? "Todavía no hay promociones: cree la primera con \"Nueva promoción\"."
                    : lista.size() + " promoción(es), " + vigentes + " vigente(s) hoy.");
        } catch (Exception ex) {
            estado.setForeground(EstiloUI.ROJO);
            estado.setText("No se pudieron leer las promociones: " + ex.getMessage());
        }
        botones();
    }

    private Promociones.Promo seleccionada() {
        int r = tabla.getSelectedRow();
        return r < 0 || r >= lista.size() ? null : lista.get(r);
    }

    private void botones() {
        Promociones.Promo p = seleccionada();
        btnEditar.setEnabled(p != null);
        btnEliminar.setEnabled(p != null);
        btnActivar.setEnabled(p != null);
        btnActivar.setText(p != null && !p.activa ? "Activar" : "Desactivar");
    }

    private void editar() {
        Promociones.Promo p = seleccionada();
        if (p != null && PromocionForm.mostrar(this, p, usuario)) {
            cargar();
        }
    }

    private void alternar() {
        Promociones.Promo p = seleccionada();
        if (p == null) {
            return;
        }
        try {
            Promociones.activar(p.id, !p.activa);
            cargar();
        } catch (Exception ex) {
            estado.setForeground(EstiloUI.ROJO);
            estado.setText("No se pudo cambiar: " + ex.getMessage());
        }
    }

    private void eliminar() {
        Promociones.Promo p = seleccionada();
        if (p == null) {
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "¿Eliminar la promoción \"" + p.nombre + "\"?\nLas ventas ya hechas no se modifican.",
                "Eliminar promoción", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            Promociones.eliminar(p.id);
            cargar();
        } catch (Exception ex) {
            estado.setForeground(EstiloUI.ROJO);
            estado.setText("No se pudo eliminar: " + ex.getMessage());
        }
    }
}
