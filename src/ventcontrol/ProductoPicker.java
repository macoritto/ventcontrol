package ventcontrol;

import claseConectar.conectar;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/** Buscador de productos (por nombre, descripción o código) para elegir uno. Devuelve null si se cancela. */
final class ProductoPicker extends JDialog {

    /** Producto elegido. */
    static final class Elegido {

        String cod = "";
        String nombre = "";
        long precio;
        double stock;
    }

    private final JTextField buscar = new JTextField();
    private final DefaultTableModel modelo = new DefaultTableModel(null, new String[]{"Código", "Producto", "Precio venta", "Stock"}) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final JLabel estado = new JLabel(" ");
    private final java.util.List<Elegido> filas = new java.util.ArrayList<Elegido>();
    private Elegido resultado;
    private final Timer retardo;
    /** Modo "varios": se van agregando productos a una lista hasta presionar Listo. */
    private final boolean multiple;
    private final java.util.List<Elegido> acumulados = new java.util.ArrayList<Elegido>();
    private final java.util.Set<String> excluidos = new java.util.HashSet<String>();

    static Elegido elegir(Component padre, String titulo) {
        ProductoPicker d = new ProductoPicker(UiCaja.ventana(padre), titulo, false, null);
        d.setVisible(true);
        return d.resultado;
    }

    /**
     * Elegir varios productos: se seleccionan una o más filas (Ctrl o Mayús), se presiona "Agregar" y se puede seguir buscando.
     * Devuelve los productos agregados (lista vacía si se cancela). {@code excluir} son códigos que ya están en la lista.
     */
    static java.util.List<Elegido> elegirVarios(Component padre, String titulo, java.util.Collection<String> excluir) {
        ProductoPicker d = new ProductoPicker(UiCaja.ventana(padre), titulo, true, excluir);
        d.setVisible(true);
        return d.acumulados;
    }

    private ProductoPicker(Window dueno, String titulo, boolean multiple, java.util.Collection<String> excluir) {
        super(dueno, titulo, ModalityType.APPLICATION_MODAL);
        this.multiple = multiple;
        if (excluir != null) {
            excluidos.addAll(excluir);
        }
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().putClientProperty(EstiloForm.OMITIR, Boolean.TRUE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera(titulo, multiple
                ? "Marque uno o varios (Ctrl o Mayús), presione Agregar y siga buscando; al terminar, presione Listo"
                : "Escriba parte del nombre o el código y presione Enter para elegir"), BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(16, 20, 4, 20));
        EstiloUI.campo(buscar);
        buscar.setPreferredSize(new Dimension(100, 38));
        JPanel fila = new JPanel(new BorderLayout(0, 4));
        fila.setOpaque(false);
        fila.add(UiCaja.caption("BUSCAR PRODUCTO"), BorderLayout.NORTH);
        fila.add(buscar, BorderLayout.CENTER);
        centro.add(fila, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        EstiloUI.derecha(tabla, 2, 3);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(80);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(360);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(110);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(70);
        if (multiple) {
            tabla.setSelectionMode(javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        }
        centro.add(sp, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 20, 16, 20));
        estado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        estado.setForeground(EstiloUI.MUTED);
        pie.add(estado, BorderLayout.CENTER);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        botones.setOpaque(false);
        JButton cancelar = new JButton("Cancelar");
        EstiloUI.botonSecundario(cancelar);
        cancelar.setPreferredSize(new Dimension(110, 40));
        cancelar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                acumulados.clear();
                dispose();
            }
        });
        JButton ok = new JButton(multiple ? "Agregar" : "Elegir");
        EstiloUI.botonAccion(ok);
        ok.setPreferredSize(new Dimension(120, 40));
        ok.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                aceptar();
            }
        });
        botones.add(cancelar);
        botones.add(ok);
        if (multiple) {
            JButton listo = new JButton("Listo");
            EstiloUI.botonAccion(listo);
            listo.setPreferredSize(new Dimension(120, 40));
            listo.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    if (acumulados.isEmpty()) {
                        agregarSeleccion();
                    }
                    dispose();
                }
            });
            botones.add(listo);
        }
        pie.add(botones, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        retardo = new Timer(220, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cargar();
            }
        });
        retardo.setRepeats(false);
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                retardo.restart();
            }

            public void removeUpdate(DocumentEvent e) {
                retardo.restart();
            }

            public void changedUpdate(DocumentEvent e) {
                retardo.restart();
            }
        });
        buscar.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DOWN && tabla.getRowCount() > 0) {
                    tabla.requestFocusInWindow();
                    tabla.setRowSelectionInterval(0, 0);
                } else if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    retardo.stop();
                    cargar();
                    if (tabla.getRowCount() == 1) {
                        tabla.setRowSelectionInterval(0, 0);
                        aceptar();
                    } else if (tabla.getRowCount() > 0) {
                        tabla.requestFocusInWindow();
                        tabla.setRowSelectionInterval(0, 0);
                    }
                }
            }
        });
        tabla.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    e.consume();
                    aceptar();
                }
            }
        });
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    aceptar();
                }
            }
        });
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                acumulados.clear();
                dispose();
            }
        });

        setPreferredSize(new Dimension(700, 560));
        pack();
        setLocationRelativeTo(dueno);
        cargar();
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                buscar.requestFocusInWindow();
            }
        });
    }

    private static long entero(String s) {
        if (s == null) {
            return 0;
        }
        try {
            return Math.round(Double.parseDouble(s.trim().replace(',', '.')));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private void cargar() {
        String q = buscar.getText().trim();
        modelo.setRowCount(0);
        filas.clear();
        Connection cn = null;
        try {
            cn = new conectar().conexion();
            PreparedStatement ps = cn.prepareStatement("SELECT codprodu, nomprodu, venta, stock FROM producto"
                    + " WHERE coalesce(activo,true) AND (? = '' OR nomprodu ILIKE ? OR codprodu::text ILIKE ? OR descrip ILIKE ?)"
                    + " ORDER BY nomprodu LIMIT 200");
            String like = "%" + q + "%";
            ps.setString(1, q);
            ps.setString(2, like);
            ps.setString(3, like);
            ps.setString(4, like);
            ResultSet rs = ps.executeQuery();
            java.text.DecimalFormat f = new java.text.DecimalFormat("###,###");
            while (rs.next()) {
                Elegido e = new Elegido();
                e.cod = rs.getString(1);
                e.nombre = rs.getString(2) == null ? "" : rs.getString(2);
                e.precio = entero(rs.getString(3));
                try {
                    e.stock = Double.parseDouble(rs.getString(4).trim().replace(',', '.'));
                } catch (Exception ex) {
                    e.stock = 0;
                }
                filas.add(e);
                modelo.addRow(new Object[]{e.cod, e.nombre, f.format(e.precio), Promociones.quitarCero(e.stock)});
            }
            rs.close();
            ps.close();
            estado.setText(filas.isEmpty() ? "No se encontraron productos." : (filas.size() >= 200 ? "Mostrando los primeros 200: afine la búsqueda." : filas.size() + " producto(s)."));
        } catch (Exception ex) {
            estado.setText("No se pudo buscar: " + ex.getMessage());
        } finally {
            if (cn != null) {
                try {
                    cn.close();
                } catch (Exception ignorada) {
                    // nada
                }
            }
        }
    }

    /** Modo varios: pasa las filas marcadas a la lista (sin repetir) y deja abierto el buscador. */
    private void agregarSeleccion() {
        int[] sel = tabla.getSelectedRows();
        int nuevos = 0;
        for (int r : sel) {
            if (r < 0 || r >= filas.size()) {
                continue;
            }
            Elegido e = filas.get(r);
            boolean ya = excluidos.contains(e.cod);
            for (Elegido a : acumulados) {
                if (a.cod.equals(e.cod)) {
                    ya = true;
                }
            }
            if (!ya) {
                acumulados.add(e);
                nuevos++;
            }
        }
        tabla.clearSelection();
        if (sel.length == 0) {
            estado.setText("Marque uno o más productos de la lista.");
        } else {
            estado.setText(acumulados.size() + " producto(s) en la lista" + (nuevos < sel.length ? " (los repetidos no se agregan)" : "")
                    + ". Siga buscando o presione Listo.");
        }
        buscar.requestFocusInWindow();
        buscar.selectAll();
    }

    private void aceptar() {
        if (multiple) {
            agregarSeleccion();
            return;
        }
        int r = tabla.getSelectedRow();
        if (r < 0 || r >= filas.size()) {
            estado.setText("Seleccione un producto de la lista.");
            return;
        }
        resultado = filas.get(r);
        dispose();
    }
}
