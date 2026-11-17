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
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Lista de alertas por secciones (stock y vencimientos, cuentas a cobrar, cuentas a pagar). Cada aviso se muestra hasta
 * que se ve: al cerrar la pantalla, lo que estaba en la lista como "sin ver" pasa a "visto" y sale de ella.
 */
final class AlertasDialog extends JDialog {

    private static final String[] SECCIONES = {Alertas.SEC_STOCK, Alertas.SEC_COBRAR, Alertas.SEC_PAGAR};
    private static final String[] TITULOS = {"Stock y vencimientos", "Cuentas a cobrar", "Cuentas a pagar"};
    private static final String[] PERSONA = {"Producto", "Cliente", "Proveedor"};

    private final JTabbedPane pestanas = new JTabbedPane();
    private final JTable[] tablas = new JTable[3];
    private final List<List<Alertas.Aviso>> porSeccion = new ArrayList<List<Alertas.Aviso>>();
    private final JComboBox filtro = new JComboBox(new String[]{"Sin ver", "Ya vistas", "Resueltas (últimos 30 días)"});
    private final JLabel estado = new JLabel(" ");
    private final JButton btnVistas = new JButton("Marcar como vistas");
    private final JButton btnAhora = new JButton("Revisar ahora");
    private final JButton btnConfig = new JButton("Configurar…");
    /** Avisos que estuvieron en la lista "sin ver" mientras la pantalla estuvo abierta: pasan a vistos al cerrarla. */
    private final Set<Long> mostrados = new HashSet<Long>();
    private final boolean[] visible = new boolean[3];
    private final Runnable alCambiar;
    private boolean cerrado;

    static void mostrar(Window padre, Runnable alCambiar) {
        new AlertasDialog(padre, alCambiar).setVisible(true);
    }

    private static int modoDe(int indiceFiltro) {
        return indiceFiltro == 1 ? Alertas.VISTAS : indiceFiltro == 2 ? Alertas.RESUELTAS : Alertas.PENDIENTES;
    }

    private AlertasDialog(Window dueno, Runnable alCambiar) {
        super(dueno, "Alertas", ModalityType.APPLICATION_MODAL);
        this.alCambiar = alCambiar;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(EstiloUI.FONDO);
        add(UiCaja.cabecera("Alertas", "Cada aviso se muestra hasta que lo ve: al cerrar esta pantalla pasa a «vistas»"), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout(0, 10));
        cuerpo.setOpaque(false);
        cuerpo.setBorder(BorderFactory.createEmptyBorder(14, 22, 6, 22));

        JPanel arriba = new JPanel(new BorderLayout(10, 0));
        arriba.setOpaque(false);
        EstiloUI.combo(filtro);
        filtro.setPreferredSize(new Dimension(240, 36));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        izq.setOpaque(false);
        izq.add(UiCaja.caption("MOSTRAR"));
        izq.add(filtro);
        estado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        estado.setForeground(EstiloUI.MUTED);
        estado.setHorizontalAlignment(JLabel.RIGHT);
        arriba.add(izq, BorderLayout.WEST);
        arriba.add(estado, BorderLayout.CENTER);
        cuerpo.add(arriba, BorderLayout.NORTH);

        pestanas.setFont(EstiloUI.fuente(Font.BOLD, 13));
        for (int i = 0; i < 3; i++) {
            porSeccion.add(new ArrayList<Alertas.Aviso>());
            visible[i] = Alertas.puedeVerSeccion(SECCIONES[i]);
            if (!visible[i]) {
                continue;
            }
            tablas[i] = new JTable();
            JScrollPane sp = new JScrollPane(tablas[i]);
            EstiloUI.tabla(tablas[i], sp);
            pestanas.addTab(TITULOS[i], sp);
        }
        cuerpo.add(pestanas, BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 22, 16, 22));
        JPanel pizq = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pizq.setOpaque(false);
        EstiloUI.botonAccion(btnVistas);
        EstiloUI.botonSecundario(btnAhora);
        EstiloUI.botonSecundario(btnConfig);
        btnVistas.setPreferredSize(new Dimension(190, 40));
        btnAhora.setPreferredSize(new Dimension(140, 40));
        pizq.add(btnVistas);
        pizq.add(btnAhora);
        JPanel pder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pder.setOpaque(false);
        btnConfig.setPreferredSize(new Dimension(140, 40));
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(110, 40));
        if (Sesion.esAdmin() || Sesion.puede("alertas.configurar")) {
            pder.add(btnConfig);
        }
        pder.add(cerrar);
        pie.add(pizq, BorderLayout.WEST);
        pie.add(pder, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        filtro.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cargar();
            }
        });
        btnVistas.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                marcarVistasAhora();
            }
        });
        btnAhora.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                revisarAhora();
            }
        });
        btnConfig.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                AlertasConfig.mostrar(AlertasDialog.this);
                cargar();
            }
        });
        // Lo que se mostró como "sin ver" se da por visto al cerrar la pantalla (por la X, por Cerrar o por Esc).
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                cerrarYMarcar();
            }
        });

        setSize(1020, 580);
        setMinimumSize(new Dimension(760, 440));
        setLocationRelativeTo(dueno);
        cargar();
    }

    private synchronized void cerrarYMarcar() {
        if (cerrado) {
            return;
        }
        cerrado = true;
        if (!mostrados.isEmpty()) {
            try {
                Alertas.marcarVistas(Sesion.usuarioId(), new ArrayList<Long>(mostrados));
            } catch (SQLException ex) {
                System.err.println("Alertas: no se pudieron marcar como vistas: " + ex.getMessage());
            }
        }
        if (alCambiar != null) {
            alCambiar.run();
        }
    }

    private void cargar() {
        final int modo = modoDe(filtro.getSelectedIndex());
        estado.setText("Cargando…");
        new SwingWorker<List<Alertas.Aviso>, Void>() {
            @Override
            protected List<Alertas.Aviso> doInBackground() throws Exception {
                return Alertas.listar(Sesion.usuarioId(), modo);
            }

            @Override
            protected void done() {
                try {
                    List<Alertas.Aviso> todos = get();
                    for (List<Alertas.Aviso> l : porSeccion) {
                        l.clear();
                    }
                    for (Alertas.Aviso a : todos) {
                        porSeccion.get(indiceSeccion(a.seccion)).add(a);
                        if (modo == Alertas.PENDIENTES) {
                            mostrados.add(a.id);
                        }
                    }
                    for (int i = 0; i < 3; i++) {
                        if (visible[i]) {
                            llenar(i);
                        }
                    }
                    actualizarTitulos();
                    int n = todos.size();
                    estado.setText(n == 0 ? (modo == Alertas.PENDIENTES ? "No hay avisos sin ver" : "No hay avisos en esta lista")
                            : n + (n == 1 ? " aviso" : " avisos"));
                } catch (Exception ex) {
                    estado.setText("No se pudieron leer las alertas: " + causa(ex));
                }
                botones();
            }
        }.execute();
    }

    private static int indiceSeccion(String sec) {
        for (int i = 0; i < SECCIONES.length; i++) {
            if (SECCIONES[i].equals(sec)) {
                return i;
            }
        }
        return 0;
    }

    private void actualizarTitulos() {
        int pos = 0;
        for (int i = 0; i < 3; i++) {
            if (!visible[i]) {
                continue;
            }
            int n = porSeccion.get(i).size();
            pestanas.setTitleAt(pos, TITULOS[i] + (n > 0 ? "  (" + n + ")" : ""));
            pos++;
        }
    }

    private void botones() {
        boolean pendientes = modoDe(filtro.getSelectedIndex()) == Alertas.PENDIENTES;
        int total = 0;
        for (List<Alertas.Aviso> l : porSeccion) {
            total += l.size();
        }
        btnVistas.setEnabled(pendientes && total > 0);
        btnVistas.setVisible(pendientes);
    }

    private static String causa(Exception ex) {
        Throwable t = ex.getCause() != null ? ex.getCause() : ex;
        return t.getMessage() == null ? t.toString() : t.getMessage().replace('\n', ' ');
    }

    private void llenar(final int sec) {
        final List<Alertas.Aviso> lista = porSeccion.get(sec);
        final String[] cols = {"Prioridad", "Tipo", PERSONA[sec], "Detalle", "Desde"};
        Object[][] filas = new Object[lista.size()][];
        for (int i = 0; i < lista.size(); i++) {
            Alertas.Aviso a = lista.get(i);
            filas[i] = new Object[]{Alertas.ALTA.equals(a.severidad) ? "Alta" : "Media", a.tipo, a.titulo, a.detalle, UiCaja.fechaHora(a.desde)};
        }
        JTable tabla = tablas[sec];
        tabla.setModel(new DefaultTableModel(filas, cols) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        });
        int[] anchos = {80, 215, 220, 370, 130};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        DefaultTableCellRenderer r = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, foco, row, col);
                Alertas.Aviso a = row < lista.size() ? lista.get(row) : null;
                boolean alta = a != null && Alertas.ALTA.equals(a.severidad);
                c.setFont(EstiloUI.fuente(col == 0 || col == 2 ? Font.BOLD : Font.PLAIN, 13));
                if (col == 0 && !sel) {
                    c.setForeground(alta ? UiCaja.ROJO : UiCaja.NARANJA);
                } else {
                    c.setForeground(EstiloUI.TEXTO);
                }
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                return c;
            }
        };
        for (int i = 0; i < tabla.getColumnCount(); i++) {
            tabla.getColumnModel().getColumn(i).setCellRenderer(r);
        }
    }

    /** Pasa a "vistas" todo lo que se está mostrando sin ver y lo saca de la lista en el acto. */
    private void marcarVistasAhora() {
        List<Long> ids = new ArrayList<Long>();
        for (List<Alertas.Aviso> l : porSeccion) {
            for (Alertas.Aviso a : l) {
                ids.add(a.id);
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        try {
            Alertas.marcarVistas(Sesion.usuarioId(), ids);
            mostrados.removeAll(ids);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo marcar como vistas: " + ex.getMessage(), "Alertas", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (alCambiar != null) {
            alCambiar.run();
        }
        cargar();
    }

    private void revisarAhora() {
        btnAhora.setEnabled(false);
        estado.setText("Revisando…");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return Alertas.ejecutar(true);
            }

            @Override
            protected void done() {
                btnAhora.setEnabled(true);
                try {
                    if (get() < 0) {
                        JOptionPane.showMessageDialog(AlertasDialog.this, "Otra computadora está revisando en este momento. Probá de nuevo en unos segundos.",
                                "Alertas", JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(AlertasDialog.this, "No se pudo revisar: " + causa(ex), "Alertas", JOptionPane.WARNING_MESSAGE);
                }
                cargar();
            }
        }.execute();
    }

    /** Resumen de lo que hay sin ver, para el aviso al iniciar sesión. Devuelve null si no hay nada. */
    static String resumenInicial() {
        Map<String, Integer> r = Alertas.resumenSinVer(Sesion.usuarioId());
        if (r.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder("Hay avisos sin ver:\n\n");
        int total = 0;
        for (Map.Entry<String, Integer> e : r.entrySet()) {
            sb.append("•  ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');
            total += e.getValue();
        }
        return total == 0 ? null : sb.toString();
    }

    /** Pregunta al iniciar sesión si quiere ver las alertas. Se llama en el hilo de pantalla. */
    static void avisoInicial(Window padre, Runnable alCambiar) {
        String txt = resumenInicial();
        if (txt == null) {
            return;
        }
        Object[] op = {"Ver alertas", "Más tarde"};
        int r = JOptionPane.showOptionDialog(padre, txt, "Alertas", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, op, op[0]);
        if (r == 0) {
            mostrar(padre, alCambiar);
        }
    }
}
