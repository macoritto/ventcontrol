package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Informes de productos: los que más se mueven, los que hay que reponer (sin stock o con poco) y el capital parado
 * (productos con stock que no se venden), con la posibilidad de crear una promoción para sacarlos. Cada informe se exporta
 * a Excel o PDF.
 */
final class InformesProductos extends JDialog {

    private static final Color VERDE = new Color(30, 132, 84);
    private static final Color ROJO = new Color(200, 62, 52);
    private static final Color AMBAR = new Color(204, 112, 22);
    private static final DecimalFormat MILES = new DecimalFormat("###,###");
    private static final long SIN_DATO = -1L;
    private static final long NUNCA = 99999L;

    private static final int[] DIAS = {7, 15, 30, 60, 90, 180, 365};
    private static final String[] DIAS_TXT = {"Últimos 7 días", "Últimos 15 días", "Últimos 30 días", "Últimos 60 días", "Últimos 90 días",
        "Últimos 180 días", "Último año"};

    private final String usuario;
    private List<InformesProductosDatos.Fila> datos = new ArrayList<InformesProductosDatos.Fila>();
    private int diasCargados = 90;

    private final JComboBox periodo = new JComboBox(DIAS_TXT);
    private final JSpinner umbral = new JSpinner(new SpinnerNumberModel(Parametros.stockMinimo(), 0, 100000, 1));
    private final JSpinner paradoHasta = new JSpinner(new SpinnerNumberModel(0, 0, 100000, 1));
    private final JSpinner cubrir = new JSpinner(new SpinnerNumberModel(30, 1, 365, 1));
    private final JButton btnActualizar = new JButton("Actualizar");
    private final JButton btnExcel = new JButton("Excel");
    private final JButton btnPdf = new JButton("PDF");
    private final JLabel estado = new JLabel(" ");
    private final JTabbedPane tabs = new JTabbedPane();

    /** Una pestaña: su tabla, sus indicadores y cómo se llama al exportar. */
    private static final class Vista {

        final String nombre;
        final String archivo;
        final DefaultTableModel modelo;
        final JTable tabla;
        final Kpi[] kpis;
        String descripcion = "";

        Vista(String nombre, String archivo, String[] cols, Class[] clases, Kpi[] kpis) {
            this.nombre = nombre;
            this.archivo = archivo;
            final Class[] cl = clases;
            this.modelo = new DefaultTableModel(null, cols) {
                @Override
                public boolean isCellEditable(int r, int c) {
                    return false;
                }

                @Override
                public Class getColumnClass(int c) {
                    return cl[c];
                }
            };
            this.tabla = new JTable(modelo);
            this.kpis = kpis;
        }
    }

    private final Vista vMas = new Vista("Más vendidos", "Productos_mas_vendidos",
            new String[]{"#", "Producto", "Vendidas", "Importe (Gs.)", "Stock", "Cobertura (días)", "Estado"},
            new Class[]{Long.class, String.class, Double.class, Long.class, Double.class, Long.class, String.class},
            new Kpi[]{new Kpi("UNIDADES VENDIDAS", AZUL()), new Kpi("IMPORTE VENDIDO", VERDE), new Kpi("PRODUCTOS CON VENTAS", AZUL()),
                new Kpi("VENDIÉNDOSE SIN STOCK", ROJO)});
    private final Vista vRep = new Vista("A reponer", "Productos_a_reponer",
            new String[]{"Producto", "Vendidas", "Venta diaria", "Stock", "Cobertura (días)", "Estado", "Sugerido comprar", "Inversión (Gs.)"},
            new Class[]{String.class, Double.class, Double.class, Double.class, Long.class, String.class, Long.class, Long.class},
            new Kpi[]{new Kpi("SIN STOCK", ROJO), new Kpi("CON POCO STOCK", AMBAR), new Kpi("SE AGOTAN EN 7 DÍAS O MENOS", AMBAR),
                new Kpi("INVERSIÓN SUGERIDA", AZUL())});
    private final Vista vPar = new Vista("Capital parado", "Capital_parado",
            new String[]{"Producto", "Stock", "Costo unit. (Gs.)", "Capital parado (Gs.)", "Valor a precio de venta (Gs.)", "Vendidas", "Días sin vender"},
            new Class[]{String.class, Double.class, Long.class, Long.class, Long.class, Double.class, Long.class},
            new Kpi[]{new Kpi("CAPITAL PARADO (A COSTO)", ROJO), new Kpi("VALE A PRECIO DE VENTA", AZUL()), new Kpi("PRODUCTOS PARADOS", AMBAR),
                new Kpi("% DEL CAPITAL EN STOCK", AMBAR)});
    private final JButton btnPromo = new JButton("Crear promoción para el producto elegido");
    private final java.util.Map<JTable, List<InformesProductosDatos.Fila>> filasDeTabla = new java.util.HashMap<JTable, List<InformesProductosDatos.Fila>>();

    private static Color AZUL() {
        return EstiloUI.AZUL_VIVO;
    }

    static void mostrar(Component padre, String usuario) {
        new InformesProductos(UiCaja.ventana(padre), usuario).setVisible(true);
    }

    private InformesProductos(Window dueno, String usuario) {
        super(dueno, "Informes de productos", ModalityType.APPLICATION_MODAL);
        this.usuario = usuario == null ? "" : usuario;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().putClientProperty(EstiloForm.OMITIR, Boolean.TRUE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());

        JPanel norte = new JPanel(new BorderLayout());
        norte.setOpaque(false);
        norte.add(UiCaja.cabecera("Informes de productos", "Qué se mueve, qué hay que reponer y dónde está parado el capital"), BorderLayout.NORTH);
        norte.add(controles(), BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);

        tabs.setFont(EstiloUI.fuente(Font.BOLD, 13));
        tabs.addTab("Más vendidos", armar(vMas, null));
        tabs.addTab("A reponer", armar(vRep, null));
        tabs.addTab("Capital parado", armar(vPar, botonPromo()));
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(6, 20, 0, 20));
        centro.add(tabs, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 20, 14, 20));
        estado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        estado.setForeground(EstiloUI.MUTED);
        pie.add(estado, BorderLayout.CENTER);
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(110, 38));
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

        setPreferredSize(new Dimension(1180, 760));
        pack();
        setLocationRelativeTo(dueno);
        periodo.setSelectedIndex(4);
        cargar();
    }

    // ------------------------------------------------------------------ controles

    private JPanel controles() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 20, 6, 20));
        EstiloUI.combo(periodo);
        periodo.setPreferredSize(new Dimension(170, 36));
        p.add(campo("PERÍODO", periodo));
        sp(umbral, 80);
        p.add(campo("POCO STOCK: HASTA (UNID.)", umbral));
        sp(paradoHasta, 80);
        p.add(campo("PARADO: VENDIÓ HASTA (UNID.)", paradoHasta));
        sp(cubrir, 80);
        p.add(campo("REPOSICIÓN PARA (DÍAS)", cubrir));

        EstiloUI.botonAccion(btnActualizar);
        btnActualizar.setPreferredSize(new Dimension(120, 36));
        btnActualizar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cargar();
            }
        });
        EstiloUI.botonSecundario(btnExcel);
        btnExcel.setPreferredSize(new Dimension(90, 36));
        btnExcel.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                TablaExport.Tabla t = tablaActual();
                TablaExport.exportarExcel(InformesProductos.this, t, vistaActual().archivo);
            }
        });
        EstiloUI.botonSecundario(btnPdf);
        btnPdf.setPreferredSize(new Dimension(90, 36));
        btnPdf.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                TablaExport.exportarPdf(InformesProductos.this, tablaActual(), vistaActual().archivo);
            }
        });
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        acciones.setOpaque(false);
        acciones.add(btnActualizar);
        acciones.add(btnExcel);
        acciones.add(btnPdf);
        JPanel envuelto = new JPanel(new BorderLayout());
        envuelto.setOpaque(false);
        envuelto.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        envuelto.add(acciones, BorderLayout.CENTER);
        p.add(envuelto);

        periodo.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (DIAS[Math.max(0, periodo.getSelectedIndex())] != diasCargados) {
                    cargar();
                }
            }
        });
        ChangeListener recalcular = new ChangeListener() {
            public void stateChanged(ChangeEvent e) {
                rearmar();
            }
        };
        umbral.addChangeListener(recalcular);
        paradoHasta.addChangeListener(recalcular);
        cubrir.addChangeListener(recalcular);
        return p;
    }

    private static void sp(JSpinner s, int ancho) {
        s.setPreferredSize(new Dimension(ancho, 36));
        s.setFont(EstiloUI.fuente(Font.BOLD, 13));
    }

    private static JPanel campo(String titulo, JComponent c) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setOpaque(false);
        p.add(UiCaja.caption(titulo), BorderLayout.NORTH);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    // ------------------------------------------------------------------ indicadores

    /** Tarjeta con un número grande. */
    private static final class Kpi extends JPanel {

        private final JLabel valor = new JLabel("—");
        private final JLabel sub = new JLabel(" ");
        private final Color acento;

        Kpi(String titulo, Color acento) {
            this.acento = acento;
            setLayout(new BorderLayout(0, 2));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 12));
            JLabel t = UiCaja.caption(titulo);
            valor.setFont(EstiloUI.fuente(Font.BOLD, 22));
            valor.setForeground(EstiloUI.TEXTO);
            sub.setFont(EstiloUI.fuente(Font.PLAIN, 11));
            sub.setForeground(EstiloUI.MUTED);
            add(t, BorderLayout.NORTH);
            add(valor, BorderLayout.CENTER);
            add(sub, BorderLayout.SOUTH);
        }

        void poner(String v, String s) {
            valor.setText(v);
            sub.setText(s == null || s.length() == 0 ? " " : s);
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(EstiloUI.BORDE);
            g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            g.setColor(acento);
            g.fillRect(0, 0, 4, getHeight());
            super.paintComponent(g);
        }
    }

    private JPanel armar(final Vista v, JComponent pieExtra) {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(12, 0, 8, 0));
        JPanel k = new JPanel(new GridLayout(1, v.kpis.length, 10, 0));
        k.setOpaque(false);
        for (Kpi x : v.kpis) {
            k.add(x);
        }
        JPanel arriba = new JPanel(new BorderLayout(0, 6));
        arriba.setOpaque(false);
        arriba.add(k, BorderLayout.CENTER);
        p.add(arriba, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(v.tabla);
        EstiloUI.tabla(v.tabla, sp);
        v.tabla.setAutoCreateRowSorter(true);
        formatos(v);
        p.add(sp, BorderLayout.CENTER);
        if (pieExtra != null) {
            p.add(pieExtra, BorderLayout.SOUTH);
        }
        return p;
    }

    private JComponent botonPromo() {
        JPanel f = new JPanel(new BorderLayout(10, 0));
        f.setOpaque(false);
        JLabel nota = new JLabel("<html>Son productos con stock que no se venden en el período. Elija uno y cree una promoción (2x1, descuento, combo...) para moverlo.</html>");
        nota.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        nota.setForeground(EstiloUI.MUTED);
        f.add(nota, BorderLayout.CENTER);
        EstiloUI.botonAccion(btnPromo);
        btnPromo.setPreferredSize(new Dimension(330, 40));
        btnPromo.setEnabled(false);
        btnPromo.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                crearPromocion();
            }
        });
        f.add(btnPromo, BorderLayout.EAST);
        vPar.tabla.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            public void valueChanged(ListSelectionEvent e) {
                btnPromo.setEnabled(vPar.tabla.getSelectedRow() >= 0);
            }
        });
        return f;
    }

    // ------------------------------------------------------------------ formato de celdas

    private static void formatos(final Vista v) {
        final JTable t = v.tabla;
        DefaultTableCellRenderer num = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean sel, boolean foco, int row, int col) {
                super.getTableCellRendererComponent(table, value, sel, false, row, col);
                String h = String.valueOf(table.getColumnName(col));
                String s;
                if (value instanceof Number) {
                    double d = ((Number) value).doubleValue();
                    if (h.startsWith("Cobertura") && d == SIN_DATO) {
                        s = "—";
                    } else if (h.startsWith("Días sin") && d >= NUNCA) {
                        s = "Nunca";
                    } else if (d == Math.rint(d)) {
                        s = MILES.format(d);
                    } else {
                        s = new DecimalFormat("#,##0.##").format(d);
                    }
                } else {
                    s = String.valueOf(value);
                }
                setText(s);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                setForeground(EstiloUI.TEXTO);
                setFont(EstiloUI.fuente(Font.PLAIN, 13));
                if (value instanceof Number && h.startsWith("Cobertura") && ((Number) value).doubleValue() >= 0 && ((Number) value).doubleValue() <= 7) {
                    setForeground(ROJO);
                    setFont(EstiloUI.fuente(Font.BOLD, 13));
                }
                if (!sel) {
                    setBackground(row % 2 == 0 ? Color.WHITE : new Color(249, 250, 252));
                }
                return this;
            }
        };
        t.setDefaultRenderer(Double.class, num);
        t.setDefaultRenderer(Long.class, num);
        for (int i = 0; i < t.getColumnCount(); i++) {
            if ("Estado".equals(t.getColumnName(i))) {
                t.getColumnModel().getColumn(i).setCellRenderer(new DefaultTableCellRenderer() {
                    @Override
                    public Component getTableCellRendererComponent(JTable table, Object value, boolean sel, boolean foco, int row, int col) {
                        super.getTableCellRendererComponent(table, value, sel, false, row, col);
                        String s = String.valueOf(value);
                        setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                        setFont(EstiloUI.fuente(Font.BOLD, 12));
                        boolean sin = s.startsWith("SIN");
                        boolean poco = s.startsWith("POCO");
                        setForeground(sin ? ROJO : (poco ? AMBAR : VERDE));
                        if (!sel) {
                            setBackground(sin ? new Color(253, 236, 234) : (poco ? new Color(255, 247, 226) : (row % 2 == 0 ? Color.WHITE : new Color(249, 250, 252))));
                        }
                        return this;
                    }
                });
            }
        }
    }

    private static void anchos(JTable t, int... a) {
        for (int i = 0; i < a.length && i < t.getColumnModel().getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setPreferredWidth(a[i]);
        }
    }

    // ------------------------------------------------------------------ carga y cálculo

    private void cargar() {
        final int dias = DIAS[Math.max(0, periodo.getSelectedIndex())];
        btnActualizar.setEnabled(false);
        estado.setForeground(EstiloUI.MUTED);
        estado.setText("Calculando...");
        new SwingWorker<List<InformesProductosDatos.Fila>, Void>() {
            @Override
            protected List<InformesProductosDatos.Fila> doInBackground() throws Exception {
                return InformesProductosDatos.leer(dias);
            }

            @Override
            protected void done() {
                btnActualizar.setEnabled(true);
                try {
                    datos = get();
                    diasCargados = dias;
                    rearmar();
                } catch (Exception e) {
                    Throwable t = e.getCause() == null ? e : e.getCause();
                    estado.setForeground(ROJO);
                    estado.setText("No se pudo calcular: " + String.valueOf(t.getMessage()).replace('\n', ' '));
                }
            }
        }.execute();
    }

    private static long cobertura(double stock, double ventaDia) {
        if (ventaDia <= 0) {
            return SIN_DATO;
        }
        if (stock <= 0) {
            return 0;
        }
        return (long) Math.floor(stock / ventaDia);
    }

    private static String estadoStock(double stock, int umbral) {
        if (stock <= 0) {
            return "SIN STOCK";
        }
        return stock <= umbral ? "POCO STOCK" : "OK";
    }

    private static String num(double d) {
        return d == Math.rint(d) ? MILES.format(d) : new DecimalFormat("#,##0.##").format(d);
    }

    private static String gs(long v) {
        return "Gs. " + MILES.format(v);
    }

    /** Rehace las tres tablas con los datos cargados y los límites elegidos. */
    private void rearmar() {
        final int dias = diasCargados;
        final int umb = ((Number) umbral.getValue()).intValue();
        final int parado = ((Number) paradoHasta.getValue()).intValue();
        final int cubre = ((Number) cubrir.getValue()).intValue();
        final Date hoy = new Date();

        // ---- más vendidos
        List<InformesProductosDatos.Fila> con = new ArrayList<InformesProductosDatos.Fila>();
        double unidades = 0;
        long importe = 0;
        int sinStockVendiendo = 0;
        for (InformesProductosDatos.Fila f : datos) {
            if (f.vendidas > 0) {
                con.add(f);
                unidades += f.vendidas;
                importe += f.importe;
                if (f.stock <= 0) {
                    sinStockVendiendo++;
                }
            }
        }
        Collections.sort(con, new Comparator<InformesProductosDatos.Fila>() {
            public int compare(InformesProductosDatos.Fila a, InformesProductosDatos.Fila b) {
                return Double.compare(b.vendidas, a.vendidas);
            }
        });
        vMas.modelo.setRowCount(0);
        List<InformesProductosDatos.Fila> mostradas = new ArrayList<InformesProductosDatos.Fila>();
        int rank = 1;
        for (InformesProductosDatos.Fila f : con) {
            if (rank > 300) {
                break;
            }
            double dia = f.vendidas / dias;
            vMas.modelo.addRow(new Object[]{Long.valueOf(rank), f.nombre, Double.valueOf(f.vendidas), Long.valueOf(f.importe), Double.valueOf(f.stock),
                Long.valueOf(cobertura(f.stock, dia)), estadoStock(f.stock, umb)});
            mostradas.add(f);
            rank++;
        }
        filasDeTabla.put(vMas.tabla, mostradas);
        vMas.kpis[0].poner(num(unidades), "en " + dias + " días");
        vMas.kpis[1].poner(gs(importe), "ventas de productos");
        vMas.kpis[2].poner(String.valueOf(con.size()), "de " + datos.size() + " productos");
        vMas.kpis[3].poner(String.valueOf(sinStockVendiendo), sinStockVendiendo > 0 ? "revise \"A reponer\"" : "todo cubierto");

        // ---- a reponer
        List<InformesProductosDatos.Fila> rep = new ArrayList<InformesProductosDatos.Fila>();
        int sin = 0;
        int poco = 0;
        int pronto = 0;
        long inversion = 0;
        for (InformesProductosDatos.Fila f : con) {
            double dia = f.vendidas / dias;
            long cob = cobertura(f.stock, dia);
            boolean urgente = f.stock <= 0 || f.stock <= umb || (cob != SIN_DATO && cob <= 7);
            if (urgente) {
                rep.add(f);
                if (f.stock <= 0) {
                    sin++;
                } else if (f.stock <= umb) {
                    poco++;
                }
                if (cob != SIN_DATO && cob <= 7 && f.stock > 0) {
                    pronto++;
                }
            }
        }
        vRep.modelo.setRowCount(0);
        for (InformesProductosDatos.Fila f : rep) {
            double dia = f.vendidas / dias;
            long sugerido = Math.max(0, (long) Math.ceil(dia * cubre - Math.max(0, f.stock)));
            long inv = sugerido * f.costo;
            inversion += inv;
            vRep.modelo.addRow(new Object[]{f.nombre, Double.valueOf(f.vendidas), Double.valueOf(Math.round(dia * 100) / 100.0), Double.valueOf(f.stock),
                Long.valueOf(cobertura(f.stock, dia)), estadoStock(f.stock, umb), Long.valueOf(sugerido), Long.valueOf(inv)});
        }
        filasDeTabla.put(vRep.tabla, rep);
        vRep.kpis[0].poner(String.valueOf(sin), "se vendían y ya no hay");
        vRep.kpis[1].poner(String.valueOf(poco), "hasta " + umb + " unidades");
        vRep.kpis[2].poner(String.valueOf(pronto), "según su ritmo de venta");
        vRep.kpis[3].poner(gs(inversion), "para cubrir " + cubre + " días");

        // ---- capital parado
        List<InformesProductosDatos.Fila> par = new ArrayList<InformesProductosDatos.Fila>();
        long capitalTotal = 0;
        long capitalParado = 0;
        long valorParado = 0;
        for (InformesProductosDatos.Fila f : datos) {
            capitalTotal += f.capital();
            if (f.stock > 0 && f.vendidas <= parado) {
                par.add(f);
                capitalParado += f.capital();
                valorParado += f.valorVenta();
            }
        }
        Collections.sort(par, new Comparator<InformesProductosDatos.Fila>() {
            public int compare(InformesProductosDatos.Fila a, InformesProductosDatos.Fila b) {
                return a.capital() == b.capital() ? 0 : (a.capital() < b.capital() ? 1 : -1);
            }
        });
        vPar.modelo.setRowCount(0);
        for (InformesProductosDatos.Fila f : par) {
            long sinVender = f.ultima == null ? NUNCA : Math.max(0, (hoy.getTime() - f.ultima.getTime()) / 86400000L);
            vPar.modelo.addRow(new Object[]{f.nombre, Double.valueOf(f.stock), Long.valueOf(f.costo), Long.valueOf(f.capital()), Long.valueOf(f.valorVenta()),
                Double.valueOf(f.vendidas), Long.valueOf(sinVender)});
        }
        filasDeTabla.put(vPar.tabla, par);
        vPar.kpis[0].poner(gs(capitalParado), "sin ventas en " + dias + " días" + (parado > 0 ? " (hasta " + parado + " unid.)" : ""));
        vPar.kpis[1].poner(gs(valorParado), "si se vendiera todo");
        vPar.kpis[2].poner(String.valueOf(par.size()), "de " + datos.size() + " productos");
        vPar.kpis[3].poner(capitalTotal > 0 ? Math.round(100.0 * capitalParado / capitalTotal) + " %" : "0 %", "de " + gs(capitalTotal) + " en stock");

        anchos(vMas.tabla, 45, 340, 90, 130, 90, 130, 110);
        anchos(vRep.tabla, 300, 90, 100, 80, 120, 110, 130, 140);
        anchos(vPar.tabla, 320, 80, 130, 160, 200, 90, 120);
        estado.setForeground(EstiloUI.MUTED);
        estado.setText("Datos al " + new SimpleDateFormat("dd/MM/yyyy HH:mm").format(hoy) + "  ·  " + datos.size() + " productos  ·  período: " + dias + " días");
    }

    // ------------------------------------------------------------------ acciones

    private Vista vistaActual() {
        int i = tabs.getSelectedIndex();
        return i == 1 ? vRep : (i == 2 ? vPar : vMas);
    }

    /** Arma lo que se ve en la pestaña (en el orden en que está ordenada) para exportar. */
    private TablaExport.Tabla tablaActual() {
        Vista v = vistaActual();
        TablaExport.Tabla t = new TablaExport.Tabla();
        t.titulo = "Productos: " + v.nombre.toLowerCase();
        t.hoja = v.nombre;
        t.subtitulo = "Últimos " + diasCargados + " días  ·  poco stock hasta " + ((Number) umbral.getValue()).intValue() + " unid."
                + (v == vPar ? "  ·  parado: vendió hasta " + ((Number) paradoHasta.getValue()).intValue() + " unid." : "")
                + (v == vRep ? "  ·  reposición para " + ((Number) cubrir.getValue()).intValue() + " días" : "");
        int n = v.modelo.getColumnCount();
        t.cabecera = new String[n];
        for (int i = 0; i < n; i++) {
            t.cabecera[i] = v.modelo.getColumnName(i);
        }
        double[] a = new double[n];
        for (int i = 0; i < n; i++) {
            a[i] = i == 1 && v == vMas || i == 0 && v != vMas ? 6 : 2;
        }
        t.anchos = a;
        Object[] tot = new Object[n];
        double[] suma = new double[n];
        boolean[] sumable = new boolean[n];
        for (int r = 0; r < v.tabla.getRowCount(); r++) {
            int m = v.tabla.convertRowIndexToModel(r);
            Object[] f = new Object[n];
            for (int c = 0; c < n; c++) {
                Object val = v.modelo.getValueAt(m, c);
                String h = t.cabecera[c];
                if (val instanceof Number) {
                    double d = ((Number) val).doubleValue();
                    if (h.startsWith("Cobertura") && d == SIN_DATO) {
                        val = "—";
                    } else if (h.startsWith("Días sin") && d >= NUNCA) {
                        val = "Nunca";
                    } else if (h.contains("Gs.") || h.startsWith("Vendidas") || h.equals("Stock") || h.startsWith("Sugerido")) {
                        sumable[c] = !h.startsWith("Costo unit");
                        suma[c] += d;
                    }
                }
                f[c] = val;
            }
            t.filas.add(f);
        }
        if (!t.filas.isEmpty()) {
            tot[v == vMas ? 1 : 0] = "TOTAL";
            for (int c = 0; c < n; c++) {
                if (sumable[c]) {
                    tot[c] = Double.valueOf(suma[c]);
                }
            }
            t.totales = tot;
        }
        return t;
    }

    private void crearPromocion() {
        int r = vPar.tabla.getSelectedRow();
        if (r < 0) {
            return;
        }
        InformesProductosDatos.Fila f = filasDeTabla.get(vPar.tabla).get(vPar.tabla.convertRowIndexToModel(r));
        ProductoPicker.Elegido e = new ProductoPicker.Elegido();
        e.cod = f.cod;
        e.nombre = f.nombre;
        e.precio = f.venta;
        e.stock = f.stock;
        if (PromocionForm.nuevaParaProducto(this, e, usuario)) {
            estado.setForeground(VERDE);
            estado.setText("Promoción creada para " + f.nombre + ". Ya se aplica sola en Ventas mientras esté vigente.");
        }
    }
}
