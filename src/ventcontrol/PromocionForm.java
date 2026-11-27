package ventcontrol;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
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
import java.awt.event.KeyEvent;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.table.DefaultTableModel;

/** Alta y modificación de una promoción o combo. */
final class PromocionForm extends JDialog {

    private static final String[] TIPOS = {Promociones.NXM, Promociones.PORC, Promociones.PRECIO, Promociones.COMBO};
    private static final String[] NOMBRES = {"Lleve N, pague M  (2x1, 3x2...)", "Porcentaje de descuento",
        "Precio especial por cantidad", "Combo de varios productos"};
    private static final DecimalFormat MILES = new DecimalFormat("###,###");

    private final Promociones.Promo promo;
    private final String usuario;
    private boolean guardada;

    private final JTextField nombre = new JTextField();
    private final JComboBox tipo = new JComboBox(NOMBRES);
    private final JPanel reglas = new JPanel(new CardLayout());
    private final com.toedter.calendar.JDateChooser desde = new com.toedter.calendar.JDateChooser();
    private final com.toedter.calendar.JDateChooser hasta = new com.toedter.calendar.JDateChooser();
    private final JCheckBox activa = new JCheckBox("Promoción activa");
    private final JLabel estado = new JLabel(" ");

    // producto único (NXM, PORC, PRECIO): uno por tarjeta, comparten el mismo dato
    private String prodCod = "", prodNombre = "";
    private long prodPrecio;
    private final JLabel[] lblProd = {new JLabel(), new JLabel(), new JLabel()};
    private final JSpinner lleva = new JSpinner(new SpinnerNumberModel(2, 2, 50, 1));
    private final JSpinner paga = new JSpinner(new SpinnerNumberModel(1, 1, 49, 1));
    private final JSpinner porcentaje = new JSpinner(new SpinnerNumberModel(10.0, 1.0, 99.0, 1.0));
    private final JSpinner cantMin = new JSpinner(new SpinnerNumberModel(3, 2, 999, 1));
    private final JTextField precioPaquete = UiCaja.campoMonto();
    private final JLabel notaNxm = new JLabel(" ");
    private final JLabel notaPorc = new JLabel(" ");
    private final JLabel notaPrecio = new JLabel(" ");

    // porcentaje de descuento: varios productos con el mismo porcentaje y vigencia
    private final DefaultTableModel porcModelo = new DefaultTableModel(null, new String[]{"Producto", "Precio normal", "Con descuento"}) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable porcTabla = new JTable(porcModelo);
    private final java.util.List<ProductoPicker.Elegido> porcItems = new java.util.ArrayList<ProductoPicker.Elegido>();
    /** Id de la promoción ya guardada de cada producto de la lista (0 = producto nuevo). */
    private final java.util.List<Integer> porcIds = new java.util.ArrayList<Integer>();
    /** Promociones de % ya guardadas que se editan juntas (mismo nombre, porcentaje y vigencia). */
    private final java.util.List<Promociones.Promo> grupo;

    // combo
    private final DefaultTableModel itemsModelo = new DefaultTableModel(null, new String[]{"Producto", "Cantidad", "Precio normal"}) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return c == 1;
        }
    };
    private final JTable itemsTabla = new JTable(itemsModelo);
    private final java.util.List<Promociones.Item> items = new java.util.ArrayList<Promociones.Item>();
    private final java.util.List<Long> itemsPrecio = new java.util.ArrayList<Long>();
    private final JTextField precioCombo = UiCaja.campoMonto();
    private final JLabel notaCombo = new JLabel(" ");

    /** Abre el formulario; devuelve true si se guardó. {@code p} null = promoción nueva. */
    static boolean mostrar(Component padre, Promociones.Promo p, String usuario) {
        PromocionForm f = new PromocionForm(UiCaja.ventana(padre), p, usuario, null,
                p != null && p.id > 0 && Promociones.PORC.equals(p.tipo) ? java.util.Collections.singletonList(p) : null);
        f.setVisible(true);
        return f.guardada;
    }

    /** Modifica juntas varias promociones de % que comparten nombre, porcentaje y vigencia (una por producto). */
    static boolean mostrarGrupo(Component padre, java.util.List<Promociones.Promo> grupo, String usuario) {
        PromocionForm f = new PromocionForm(UiCaja.ventana(padre), grupo.get(0), usuario, null, grupo);
        f.setVisible(true);
        return f.guardada;
    }

    /** Promoción nueva con el producto ya elegido (desde los informes). */
    static boolean nuevaParaProducto(Component padre, ProductoPicker.Elegido prod, String usuario) {
        PromocionForm f = new PromocionForm(UiCaja.ventana(padre), null, usuario, prod, null);
        f.setVisible(true);
        return f.guardada;
    }

    private PromocionForm(Window dueno, Promociones.Promo p, String usuario, ProductoPicker.Elegido prod,
            java.util.List<Promociones.Promo> grupo) {
        super(dueno, p == null ? "Nueva promoción" : "Modificar promoción", ModalityType.APPLICATION_MODAL);
        this.grupo = grupo;
        this.promo = p == null ? new Promociones.Promo() : p;
        this.usuario = usuario;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().putClientProperty(EstiloForm.OMITIR, Boolean.TRUE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera(p == null ? "Nueva promoción o combo" : "Modificar promoción",
                "Se aplica sola en Ventas mientras esté vigente"), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new GridBagLayout());
        cuerpo.setOpaque(false);
        cuerpo.setBorder(BorderFactory.createEmptyBorder(16, 24, 0, 24));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(0, 0, 2, 0);

        c.gridy = 0;
        cuerpo.add(UiCaja.caption("NOMBRE DE LA PROMOCIÓN"), c);
        EstiloUI.campo(nombre);
        nombre.setPreferredSize(new Dimension(100, 38));
        c.gridy = 1;
        c.insets = new Insets(0, 0, 12, 0);
        cuerpo.add(nombre, c);

        c.gridy = 2;
        c.insets = new Insets(0, 0, 2, 0);
        cuerpo.add(UiCaja.caption("TIPO"), c);
        EstiloUI.combo(tipo);
        tipo.setPreferredSize(new Dimension(100, 38));
        c.gridy = 3;
        c.insets = new Insets(0, 0, 12, 0);
        cuerpo.add(tipo, c);

        reglas.setOpaque(false);
        reglas.add(tarjetaNxm(), Promociones.NXM);
        reglas.add(tarjetaPorc(), Promociones.PORC);
        reglas.add(tarjetaPrecio(), Promociones.PRECIO);
        reglas.add(tarjetaCombo(), Promociones.COMBO);
        c.gridy = 4;
        c.insets = new Insets(0, 0, 12, 0);
        cuerpo.add(reglas, c);

        // vigencia
        JPanel vig = new JPanel(new GridBagLayout());
        vig.setOpaque(false);
        GridBagConstraints v = new GridBagConstraints();
        v.gridy = 0;
        v.weightx = 1;
        v.fill = GridBagConstraints.HORIZONTAL;
        v.insets = new Insets(0, 0, 2, 12);
        v.gridx = 0;
        vig.add(UiCaja.caption("DESDE (opcional)"), v);
        v.gridx = 1;
        vig.add(UiCaja.caption("HASTA (opcional)"), v);
        v.gridx = 2;
        v.weightx = 0;
        vig.add(new JLabel(" "), v);
        v.gridy = 1;
        v.gridx = 0;
        v.weightx = 1;
        estilarCalendario(desde);
        vig.add(desde, v);
        v.gridx = 1;
        estilarCalendario(hasta);
        vig.add(hasta, v);
        v.gridx = 2;
        v.weightx = 0;
        v.insets = new Insets(0, 0, 0, 0);
        activa.setOpaque(false);
        activa.setFont(EstiloUI.fuente(Font.BOLD, 12));
        activa.setForeground(EstiloUI.TEXTO);
        vig.add(activa, v);
        c.gridy = 5;
        c.insets = new Insets(0, 0, 0, 0);
        cuerpo.add(vig, c);
        add(cuerpo, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(10, 24, 16, 24));
        estado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        estado.setForeground(EstiloUI.ROJO);
        pie.add(estado, BorderLayout.CENTER);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        botones.setOpaque(false);
        JButton cancelar = new JButton("Cancelar");
        EstiloUI.botonSecundario(cancelar);
        cancelar.setPreferredSize(new Dimension(110, 40));
        cancelar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        JButton guardar = new JButton("Guardar");
        EstiloUI.botonAccion(guardar);
        guardar.setPreferredSize(new Dimension(120, 40));
        guardar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                guardar();
            }
        });
        botones.add(cancelar);
        botones.add(guardar);
        pie.add(botones, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        tipo.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ((CardLayout) reglas.getLayout()).show(reglas, TIPOS[Math.max(0, tipo.getSelectedIndex())]);
                refrescarNotas();
            }
        });
        ChangeListener cl = new ChangeListener() {
            public void stateChanged(ChangeEvent e) {
                refrescarNotas();
            }
        };
        lleva.addChangeListener(cl);
        paga.addChangeListener(cl);
        porcentaje.addChangeListener(cl);
        cantMin.addChangeListener(cl);
        DocumentListener dl = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                refrescarNotas();
            }

            public void removeUpdate(DocumentEvent e) {
                refrescarNotas();
            }

            public void changedUpdate(DocumentEvent e) {
                refrescarNotas();
            }
        };
        precioPaquete.getDocument().addDocumentListener(dl);
        precioCombo.getDocument().addDocumentListener(dl);
        itemsModelo.addTableModelListener(new TableModelListener() {
            public void tableChanged(TableModelEvent e) {
                if (e.getType() == TableModelEvent.UPDATE && e.getColumn() == 1) {
                    leerCantidades();
                }
                refrescarNotas();
            }
        });

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });

        cargar(prod);
        // el tamaño sale del contenido (con letra grande o pantalla escalada necesita más alto); nunca menos que 700 x 780
        pack();
        Dimension natural = getSize();
        setSize(Math.max(natural.width, 700), Math.max(natural.height + 20, 780));
        setMinimumSize(new Dimension(700, 780));
        setLocationRelativeTo(dueno);
    }

    /** Selector de fecha con calendario (el campo también acepta escribir dd/mm/aaaa). */
    private static void estilarCalendario(com.toedter.calendar.JDateChooser c) {
        c.setDateFormatString("dd/MM/yyyy");
        JComponent ed = c.getDateEditor().getUiComponent();
        if (ed instanceof JTextField) {
            EstiloUI.campo((JTextField) ed);
        }
        c.setBorder(null);
        EstiloUI.botonSecundario(c.getCalendarButton());
        c.setPreferredSize(new Dimension(100, 36));
    }

    // ------------------------------------------------------------------ tarjetas

    private static JPanel tarjeta() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EstiloUI.BORDE),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        return p;
    }

    private static void estiloSpinner(JSpinner s, int ancho) {
        s.setPreferredSize(new Dimension(ancho, 36));
        s.setFont(EstiloUI.fuente(Font.BOLD, 14));
    }

    /** Empuja el contenido de la tarjeta hacia arriba (las tarjetas comparten la altura de la más alta). */
    private static void relleno(JPanel p, int fila) {
        GridBagConstraints c = gc(0, fila, 1);
        c.gridwidth = 4;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        JPanel f = new JPanel();
        f.setOpaque(false);
        p.add(f, c);
    }

    private static void nota(JLabel l) {
        l.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        l.setForeground(EstiloUI.MUTED);
    }

    private JPanel filaProducto(int i) {
        JPanel f = new JPanel(new BorderLayout(10, 0));
        f.setOpaque(false);
        lblProd[i].setFont(EstiloUI.fuente(Font.BOLD, 13));
        lblProd[i].setForeground(EstiloUI.TEXTO);
        f.add(lblProd[i], BorderLayout.CENTER);
        JButton b = new JButton("Elegir producto…");
        EstiloUI.botonSecundario(b);
        b.setPreferredSize(new Dimension(160, 36));
        b.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ProductoPicker.Elegido el = ProductoPicker.elegir(PromocionForm.this, "Elegir producto de la promoción");
                if (el != null) {
                    ponerProducto(el.cod, el.nombre, el.precio);
                }
            }
        });
        f.add(b, BorderLayout.EAST);
        return f;
    }

    private void ponerProducto(String cod, String nom, long precio) {
        prodCod = cod;
        prodNombre = nom;
        prodPrecio = precio;
        String t = cod.length() == 0 ? "Sin producto elegido" : nom + "   ·   Gs. " + MILES.format(precio);
        for (JLabel l : lblProd) {
            l.setText(t);
            l.setForeground(cod.length() == 0 ? EstiloUI.MUTED : EstiloUI.TEXTO);
        }
        refrescarNotas();
    }

    private static GridBagConstraints gc(int x, int y, double wx) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.weightx = wx;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(4, 4, 4, 8);
        return c;
    }

    private JPanel tarjetaNxm() {
        JPanel p = tarjeta();
        GridBagConstraints c = gc(0, 0, 1);
        c.gridwidth = 4;
        p.add(UiCaja.caption("PRODUCTO"), c);
        c = gc(0, 1, 1);
        c.gridwidth = 4;
        p.add(filaProducto(0), c);
        p.add(UiCaja.caption("EL CLIENTE LLEVA"), gc(0, 2, 0));
        p.add(UiCaja.caption("Y PAGA"), gc(1, 2, 0));
        estiloSpinner(lleva, 90);
        estiloSpinner(paga, 90);
        p.add(lleva, gc(0, 3, 0));
        p.add(paga, gc(1, 3, 0));
        c = gc(2, 3, 1);
        c.gridwidth = 2;
        nota(notaNxm);
        p.add(notaNxm, c);
        relleno(p, 4);
        return p;
    }

    private JPanel tarjetaPorc() {
        JPanel p = tarjeta();
        GridBagConstraints c = gc(0, 0, 1);
        c.gridwidth = 3;
        p.add(UiCaja.caption("PRODUCTOS DE LA PROMOCIÓN (todos con el mismo descuento)"), c);
        JScrollPane sp = new JScrollPane(porcTabla);
        EstiloUI.tabla(porcTabla, sp);
        EstiloUI.derecha(porcTabla, 1, 2);
        porcTabla.setRowHeight(28);
        porcTabla.getColumnModel().getColumn(0).setPreferredWidth(300);
        porcTabla.getColumnModel().getColumn(1).setPreferredWidth(100);
        porcTabla.getColumnModel().getColumn(2).setPreferredWidth(110);
        sp.setPreferredSize(new Dimension(100, 150));
        sp.setMinimumSize(new Dimension(100, 150));
        c = gc(0, 1, 1);
        c.gridwidth = 3;
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        p.add(sp, c);
        JPanel bot = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bot.setOpaque(false);
        bot.setMinimumSize(new Dimension(100, 40));
        JButton agregar = new JButton("Agregar productos…");
        EstiloUI.botonSecundario(agregar);
        agregar.setPreferredSize(new Dimension(180, 34));
        agregar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                java.util.List<String> ya = new java.util.ArrayList<String>();
                for (ProductoPicker.Elegido x : porcItems) {
                    ya.add(x.cod);
                }
                for (ProductoPicker.Elegido x : ProductoPicker.elegirVarios(PromocionForm.this, "Agregar productos a la promoción", ya)) {
                    agregarPorc(x, 0);
                }
                refrescarNotas();
            }
        });
        JButton quitar = new JButton("Quitar");
        EstiloUI.botonSecundario(quitar);
        quitar.setPreferredSize(new Dimension(90, 34));
        quitar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                int[] sel = porcTabla.getSelectedRows();
                for (int k = sel.length - 1; k >= 0; k--) {
                    porcItems.remove(sel[k]);
                    porcIds.remove(sel[k]);
                    porcModelo.removeRow(sel[k]);
                }
                refrescarNotas();
            }
        });
        bot.add(agregar);
        bot.add(quitar);
        c = gc(0, 2, 1);
        c.gridwidth = 3;
        p.add(bot, c);
        p.add(UiCaja.caption("DESCUENTO (%)"), gc(0, 3, 0));
        estiloSpinner(porcentaje, 110);
        p.add(porcentaje, gc(0, 4, 0));
        c = gc(1, 4, 1);
        c.gridwidth = 2;
        nota(notaPorc);
        p.add(notaPorc, c);
        return p;
    }

    private void agregarPorc(ProductoPicker.Elegido e, int id) {
        for (ProductoPicker.Elegido x : porcItems) {
            if (x.cod.equals(e.cod)) {
                return;
            }
        }
        porcItems.add(e);
        porcIds.add(Integer.valueOf(id));
        porcModelo.addRow(new Object[]{e.nombre, MILES.format(e.precio), ""});
    }

    private JPanel tarjetaPrecio() {
        JPanel p = tarjeta();
        GridBagConstraints c = gc(0, 0, 1);
        c.gridwidth = 3;
        p.add(UiCaja.caption("PRODUCTO"), c);
        c = gc(0, 1, 1);
        c.gridwidth = 3;
        p.add(filaProducto(2), c);
        p.add(UiCaja.caption("CANTIDAD DEL PAQUETE"), gc(0, 2, 0));
        p.add(UiCaja.caption("PRECIO DEL PAQUETE COMPLETO (Gs.)"), gc(1, 2, 1));
        estiloSpinner(cantMin, 110);
        p.add(cantMin, gc(0, 3, 0));
        precioPaquete.setPreferredSize(new Dimension(160, 38));
        p.add(precioPaquete, gc(1, 3, 1));
        c = gc(0, 4, 1);
        c.gridwidth = 3;
        nota(notaPrecio);
        p.add(notaPrecio, c);
        relleno(p, 5);
        return p;
    }

    private JPanel tarjetaCombo() {
        JPanel p = tarjeta();
        GridBagConstraints c = gc(0, 0, 1);
        c.gridwidth = 3;
        p.add(UiCaja.caption("PRODUCTOS DEL COMBO (cantidad editable)"), c);
        JScrollPane sp = new JScrollPane(itemsTabla);
        EstiloUI.tabla(itemsTabla, sp);
        EstiloUI.derecha(itemsTabla, 1, 2);
        itemsTabla.setRowHeight(28);
        itemsTabla.getColumnModel().getColumn(0).setPreferredWidth(300);
        itemsTabla.getColumnModel().getColumn(1).setPreferredWidth(70);
        itemsTabla.getColumnModel().getColumn(2).setPreferredWidth(110);
        sp.setPreferredSize(new Dimension(100, 130));
        sp.setMinimumSize(new Dimension(100, 130));
        c = gc(0, 1, 1);
        c.gridwidth = 3;
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        p.add(sp, c);
        JPanel bot = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bot.setOpaque(false);
        JButton agregar = new JButton("Agregar producto…");
        EstiloUI.botonSecundario(agregar);
        agregar.setPreferredSize(new Dimension(170, 34));
        agregar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ProductoPicker.Elegido el = ProductoPicker.elegir(PromocionForm.this, "Agregar producto al combo");
                if (el != null) {
                    agregarItem(el.cod, el.nombre, 1, el.precio);
                }
            }
        });
        JButton quitar = new JButton("Quitar");
        EstiloUI.botonSecundario(quitar);
        quitar.setPreferredSize(new Dimension(90, 34));
        quitar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                int r = itemsTabla.getSelectedRow();
                if (r >= 0) {
                    items.remove(r);
                    itemsPrecio.remove(r);
                    itemsModelo.removeRow(r);
                }
            }
        });
        bot.add(agregar);
        bot.add(quitar);
        c = gc(0, 2, 1);
        c.gridwidth = 3;
        p.add(bot, c);
        p.add(UiCaja.caption("PRECIO DEL COMBO (Gs.)"), gc(0, 3, 0));
        precioCombo.setPreferredSize(new Dimension(160, 38));
        p.add(precioCombo, gc(0, 4, 0));
        c = gc(1, 4, 1);
        c.gridwidth = 2;
        nota(notaCombo);
        p.add(notaCombo, c);
        return p;
    }

    private void agregarItem(String cod, String nom, double cant, long precio) {
        for (Promociones.Item it : items) {
            if (it.cod.equals(cod)) {
                estado.setText("Ese producto ya está en el combo: cambie su cantidad.");
                return;
            }
        }
        estado.setText(" ");
        items.add(new Promociones.Item(cod, nom, cant));
        itemsPrecio.add(Long.valueOf(precio));
        itemsModelo.addRow(new Object[]{nom, Promociones.quitarCero(cant), MILES.format(precio)});
    }

    /** Pasa a los datos lo que el usuario escribió en la columna de cantidad. */
    private void leerCantidades() {
        for (int r = 0; r < items.size() && r < itemsModelo.getRowCount(); r++) {
            double q = 1;
            try {
                q = Double.parseDouble(String.valueOf(itemsModelo.getValueAt(r, 1)).trim().replace(',', '.'));
            } catch (NumberFormatException ex) {
                q = 1;
            }
            items.get(r).cantidad = q > 0 ? q : 1;
        }
    }

    // ------------------------------------------------------------------ notas y datos

    private void refrescarNotas() {
        int m = ((Number) lleva.getValue()).intValue();
        int n = ((Number) paga.getValue()).intValue();
        if (n >= m) {
            notaNxm.setText("Se paga menos de lo que se lleva: M debe ser menor que N.");
        } else {
            notaNxm.setText("Ej.: llevando " + m + " se descuentan " + (m - n) + " (cliente paga " + n + ").");
        }
        double pc = ((Number) porcentaje.getValue()).doubleValue();
        for (int r = 0; r < porcItems.size() && r < porcModelo.getRowCount(); r++) {
            long pr = porcItems.get(r).precio;
            porcModelo.setValueAt(pr > 0 ? MILES.format(pr - Math.round(pr * pc / 100.0)) : "", r, 2);
        }
        notaPorc.setText(porcItems.isEmpty() ? "Agregue los productos que entran en la promoción."
                : porcItems.size() + " producto(s) con " + Promociones.quitarCero(pc) + "% de descuento.");
        int q = ((Number) cantMin.getValue()).intValue();
        long pp = UiCaja.valor(precioPaquete);
        if (prodPrecio > 0 && pp > 0) {
            long normal = (long) q * prodPrecio;
            notaPrecio.setText("Normal: Gs. " + MILES.format(normal) + (pp < normal ? "  ·  ahorro Gs. " + MILES.format(normal - pp)
                    + " (" + Math.round(100.0 * (normal - pp) / normal) + "%)" : "  ·  el precio del paquete no es menor al normal"));
        } else {
            notaPrecio.setText(prodPrecio > 0 ? "Precio normal de " + q + " unidades: Gs. " + MILES.format((long) q * prodPrecio) : " ");
        }
        long normal = 0;
        for (int i = 0; i < items.size(); i++) {
            normal += Math.round(items.get(i).cantidad * itemsPrecio.get(i).longValue());
        }
        long pcombo = UiCaja.valor(precioCombo);
        if (normal > 0 && pcombo > 0) {
            notaCombo.setText("Suma normal: Gs. " + MILES.format(normal) + (pcombo < normal ? "  ·  ahorro Gs. " + MILES.format(normal - pcombo)
                    + " (" + Math.round(100.0 * (normal - pcombo) / normal) + "%)" : "  ·  el precio no es menor a la suma"));
        } else {
            notaCombo.setText(normal > 0 ? "Suma de precios normales: Gs. " + MILES.format(normal) : " ");
        }
    }

    private static final SimpleDateFormat FECHA = new SimpleDateFormat("dd/MM/yyyy");

    private void cargar(ProductoPicker.Elegido prod) {
        FECHA.setLenient(false);
        Promociones.Promo p = promo;
        nombre.setText(p.nombre);
        activa.setSelected(p.activa);
        int idx = 0;
        for (int i = 0; i < TIPOS.length; i++) {
            if (TIPOS[i].equals(p.tipo)) {
                idx = i;
            }
        }
        tipo.setSelectedIndex(idx);
        ((CardLayout) reglas.getLayout()).show(reglas, TIPOS[idx]);
        if (p.desde != null) {
            desde.setDate(p.desde);
        }
        if (p.hasta != null) {
            hasta.setDate(p.hasta);
        }
        lleva.setValue(Integer.valueOf(Math.max(2, p.lleva)));
        paga.setValue(Integer.valueOf(Math.max(1, p.paga)));
        porcentaje.setValue(Double.valueOf(p.porcentaje > 0 ? p.porcentaje : 10.0));
        cantMin.setValue(Integer.valueOf(Math.max(2, p.cantMin)));
        if (!Promociones.COMBO.equals(p.tipo) && p.precio > 0) {
            precioPaquete.setText(MILES.format(p.precio));
        }
        if (Promociones.COMBO.equals(p.tipo)) {
            if (p.precio > 0) {
                precioCombo.setText(MILES.format(p.precio));
            }
            for (Promociones.Item it : p.items) {
                agregarItem(it.cod, it.nombre.length() > 0 ? it.nombre : it.cod, it.cantidad, precioDe(it.cod));
            }
        }
        if (grupo != null) {
            for (Promociones.Promo g : grupo) {
                ProductoPicker.Elegido e = new ProductoPicker.Elegido();
                e.cod = g.cod;
                e.nombre = g.codNombre.length() > 0 ? g.codNombre : g.cod;
                e.precio = precioDe(g.cod);
                agregarPorc(e, g.id);
            }
        }
        if (p.cod.length() > 0) {
            ponerProducto(p.cod, p.codNombre, precioDe(p.cod));
        } else if (prod != null) {
            ponerProducto(prod.cod, prod.nombre, prod.precio);
            agregarPorc(prod, 0);
            if (p.id <= 0) {
                nombre.setText("Promo " + prod.nombre);
            }
        } else {
            ponerProducto("", "", 0);
        }
        refrescarNotas();
    }

    private static long precioDe(String cod) {
        java.sql.Connection cn = null;
        try {
            cn = new claseConectar.conectar().conexion();
            java.sql.PreparedStatement ps = cn.prepareStatement("SELECT venta FROM producto WHERE codprodu::text = ?");
            ps.setString(1, cod);
            java.sql.ResultSet rs = ps.executeQuery();
            long v = 0;
            if (rs.next() && rs.getString(1) != null) {
                v = Math.round(Double.parseDouble(rs.getString(1).trim().replace(',', '.')));
            }
            rs.close();
            ps.close();
            return v;
        } catch (Exception ex) {
            return 0;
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

    private java.sql.Date fecha(com.toedter.calendar.JDateChooser c, String nom) throws ParseException {
        JComponent ed = c.getDateEditor().getUiComponent();
        String t = ed instanceof JTextField ? ((JTextField) ed).getText().trim() : "";
        if (t.length() == 0) {
            return null;
        }
        java.util.Date d = c.getDate();
        if (d == null) {
            throw new ParseException("La fecha \"" + nom + "\" no es válida (elíjala en el calendario o escriba dd/mm/aaaa).", 0);
        }
        return new java.sql.Date(d.getTime());
    }

    private void guardar() {
        estado.setText(" ");
        String nom = nombre.getText().trim();
        if (nom.length() == 0) {
            estado.setText("Escriba un nombre para la promoción.");
            nombre.requestFocus();
            return;
        }
        int t = Math.max(0, tipo.getSelectedIndex());
        String tp = TIPOS[t];
        Promociones.Promo p = new Promociones.Promo();
        p.id = promo.id;
        p.nombre = nom;
        p.tipo = tp;
        p.activa = activa.isSelected();
        try {
            p.desde = fecha(desde, "Desde");
            p.hasta = fecha(hasta, "Hasta");
        } catch (ParseException ex) {
            estado.setText(ex.getMessage());
            return;
        }
        if (p.desde != null && p.hasta != null && p.hasta.before(p.desde)) {
            estado.setText("La fecha \"Hasta\" no puede ser anterior a \"Desde\".");
            return;
        }
        if (Promociones.COMBO.equals(tp)) {
            leerCantidades();
            if (items.size() < 2) {
                estado.setText("Un combo necesita al menos 2 productos.");
                return;
            }
            long pc = UiCaja.valor(precioCombo);
            if (pc <= 0) {
                estado.setText("Escriba el precio del combo.");
                precioCombo.requestFocus();
                return;
            }
            long normal = 0;
            for (int i = 0; i < items.size(); i++) {
                normal += Math.round(items.get(i).cantidad * itemsPrecio.get(i).longValue());
            }
            if (normal > 0 && pc >= normal && !confirmar("El precio del combo (Gs. " + MILES.format(pc) + ") no es menor a la suma de los precios normales (Gs. "
                    + MILES.format(normal) + "): no habrá descuento. ¿Guardar igual?")) {
                return;
            }
            p.precio = pc;
            p.items.addAll(items);
        } else if (Promociones.PORC.equals(tp)) {
            if (porcItems.isEmpty()) {
                estado.setText("Agregue al menos un producto a la promoción.");
                return;
            }
            p.porcentaje = ((Number) porcentaje.getValue()).doubleValue();
            guardarPorcentaje(p);
            return;
        } else {
            if (grupo != null && grupo.size() > 1) {
                estado.setText("Esta promoción tiene varios productos: para cambiar el tipo cree una promoción nueva.");
                return;
            }
            if (prodCod.length() == 0) {
                estado.setText("Elija el producto de la promoción.");
                return;
            }
            p.cod = prodCod;
            p.codNombre = prodNombre;
            if (Promociones.NXM.equals(tp)) {
                p.lleva = ((Number) lleva.getValue()).intValue();
                p.paga = ((Number) paga.getValue()).intValue();
                if (p.paga >= p.lleva) {
                    estado.setText("\"Y paga\" debe ser menor que \"El cliente lleva\".");
                    return;
                }
            } else {
                p.cantMin = ((Number) cantMin.getValue()).intValue();
                p.precio = UiCaja.valor(precioPaquete);
                if (p.precio <= 0) {
                    estado.setText("Escriba el precio del paquete.");
                    precioPaquete.requestFocus();
                    return;
                }
                if (prodPrecio > 0 && p.precio >= (long) p.cantMin * prodPrecio && !confirmar("El precio del paquete no es menor al precio normal: no habrá descuento. ¿Guardar igual?")) {
                    return;
                }
            }
        }
        try {
            Promociones.guardar(p, usuario);
            guardada = true;
            dispose();
        } catch (SQLException ex) {
            estado.setText("No se pudo guardar: " + ex.getMessage());
        }
    }

    /** Guarda una promoción de % por cada producto de la lista (misma regla y vigencia) y borra las de productos quitados. */
    private void guardarPorcentaje(Promociones.Promo base) {
        try {
            java.util.Set<Integer> conservadas = new java.util.HashSet<Integer>();
            for (int i = 0; i < porcItems.size(); i++) {
                ProductoPicker.Elegido e = porcItems.get(i);
                Promociones.Promo q = new Promociones.Promo();
                q.id = porcIds.get(i).intValue();
                q.nombre = base.nombre;
                q.tipo = Promociones.PORC;
                q.activa = base.activa;
                q.desde = base.desde;
                q.hasta = base.hasta;
                q.porcentaje = base.porcentaje;
                q.cod = e.cod;
                q.codNombre = e.nombre;
                Promociones.guardar(q, usuario);
                conservadas.add(Integer.valueOf(q.id));
            }
            if (grupo != null) {
                for (Promociones.Promo g : grupo) {
                    if (!conservadas.contains(Integer.valueOf(g.id))) {
                        Promociones.eliminar(g.id);
                    }
                }
            }
            guardada = true;
            dispose();
        } catch (SQLException ex) {
            estado.setText("No se pudo guardar: " + ex.getMessage());
        }
    }

    private boolean confirmar(String msg) {
        return JOptionPane.showConfirmDialog(this, msg, "Promoción", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }
}
