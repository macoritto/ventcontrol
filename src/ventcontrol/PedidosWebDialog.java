package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Gestor de pedidos de la tienda online: lista con filtros por estado y, de cada pedido, lo que hay que enviar, los datos
 * del cliente y los botones para ir marcando Preparado, Enviado y Entregado. Cada cambio se informa a la web para que el
 * cliente lo vea en su pedido.
 */
final class PedidosWebDialog extends JDialog {

    private static PedidosWebDialog abierto;
    private static final java.text.SimpleDateFormat FECHA = new java.text.SimpleDateFormat("dd/MM HH:mm");

    private static final String[] FILTROS = {"Por atender (nuevos y preparados)", "Enviados", "Entregados", "Cancelados", "Todos"};

    private final JComboBox filtro = new JComboBox(FILTROS);
    private final JTable tabla = new JTable();
    private final DefaultTableModel modelo = new DefaultTableModel(new Object[]{"N.º", "Fecha", "Cliente", "Entrega", "Total", "Estado"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final List<PedidosWeb.Pedido> visibles = new ArrayList<PedidosWeb.Pedido>();
    private final JLabel resumen = new JLabel(" ");
    private final JLabel aviso = new JLabel(" ");
    private final Pasos pasos = new Pasos();
    private final JEditorPane detalle = new JEditorPane("text/html", "");
    private final JTextField guia = new JTextField();
    private final JButton btnAvanzar = new JButton("");
    private final JButton btnAtras = new JButton("Volver un paso");
    private final JButton btnCancelar = new JButton("Cancelar pedido");
    private final JButton btnCopiar = new JButton("Copiar datos de envío");
    private final JLabel lblGuia = UiCaja.caption("N.º DE GUÍA / SEGUIMIENTO DEL ENVÍO");
    private final Runnable alCambiar;
    private long seleccionado = -1;
    private boolean cargando;

    static void mostrar(Window padre, Runnable alCambiar) {
        if (abierto != null && abierto.isShowing()) {
            abierto.toFront();
            abierto.recargar();
            return;
        }
        abierto = new PedidosWebDialog(padre, alCambiar);
        abierto.setVisible(true);
    }

    /** Si el gestor está abierto, lo refresca (lo llama la revisión automática). */
    static void refrescarSiAbierto() {
        if (abierto != null && abierto.isShowing()) {
            abierto.recargar();
        }
    }

    private PedidosWebDialog(Window padre, Runnable alCambiar) {
        super(padre, "Pedidos web", ModalityType.MODELESS);
        this.alCambiar = alCambiar;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera("Pedidos web", "Pedidos pagados en la tienda online: prepare, envíe y marque cómo va cada uno"), BorderLayout.NORTH);

        // ---- izquierda: filtro + lista
        JPanel izq = new JPanel(new BorderLayout(0, 8));
        izq.setOpaque(false);
        izq.setBorder(BorderFactory.createEmptyBorder(12, 18, 8, 8));
        JPanel arriba = new JPanel(new BorderLayout(10, 0));
        arriba.setOpaque(false);
        EstiloUI.combo(filtro);
        filtro.setPreferredSize(new Dimension(280, 36));
        JPanel f = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        f.setOpaque(false);
        f.add(UiCaja.caption("MOSTRAR"));
        f.add(filtro);
        resumen.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        resumen.setForeground(EstiloUI.MUTED);
        resumen.setHorizontalAlignment(JLabel.RIGHT);
        arriba.add(f, BorderLayout.WEST);
        arriba.add(resumen, BorderLayout.CENTER);
        izq.add(arriba, BorderLayout.NORTH);
        tabla.setModel(modelo);
        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        EstiloUI.derecha(tabla, 0, 4);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(56);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(105);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(140);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(140);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(115);
        tabla.getColumnModel().getColumn(5).setPreferredWidth(110);
        tabla.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, false, fila, col);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 8));
                setFont(EstiloUI.fuente(Font.BOLD, 12));
                String est = fila < visibles.size() ? visibles.get(fila).estado : "";
                setForeground(colorEstado(est));
                if (!sel) {
                    setBackground(fila % 2 == 0 ? Color.WHITE : new Color(249, 250, 252));
                }
                return this;
            }
        });
        izq.add(sp, BorderLayout.CENTER);
        aviso.setFont(EstiloUI.fuente(Font.PLAIN, 11));
        aviso.setForeground(EstiloUI.MUTED);
        izq.add(aviso, BorderLayout.SOUTH);

        // ---- derecha: detalle
        JPanel der = new JPanel(new BorderLayout(0, 8));
        der.setOpaque(false);
        der.setBorder(BorderFactory.createEmptyBorder(12, 8, 8, 18));
        pasos.setPreferredSize(new Dimension(300, 74));
        der.add(pasos, BorderLayout.NORTH);
        detalle.setEditable(false);
        detalle.setOpaque(true);
        detalle.setBackground(Color.WHITE);
        detalle.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        JScrollPane sd = new JScrollPane(detalle);
        sd.setBorder(BorderFactory.createLineBorder(EstiloUI.BORDE));
        der.add(sd, BorderLayout.CENTER);

        JPanel acc = new JPanel();
        acc.setOpaque(false);
        acc.setLayout(new BoxLayout(acc, BoxLayout.Y_AXIS));
        lblGuia.setAlignmentX(0f);
        EstiloUI.campo(guia);
        guia.setPreferredSize(new Dimension(300, 36));
        guia.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        guia.setAlignmentX(0f);
        acc.add(lblGuia);
        acc.add(javax.swing.Box.createVerticalStrut(4));
        acc.add(guia);
        acc.add(javax.swing.Box.createVerticalStrut(10));
        JPanel b1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        b1.setOpaque(false);
        b1.setAlignmentX(0f);
        EstiloUI.botonAccion(btnAvanzar);
        EstiloUI.botonSecundario(btnAtras);
        EstiloUI.botonSecundario(btnCancelar);
        EstiloUI.botonSecundario(btnCopiar);
        btnAvanzar.setPreferredSize(new Dimension(210, 42));
        btnAtras.setPreferredSize(new Dimension(130, 42));
        btnCancelar.setPreferredSize(new Dimension(150, 42));
        btnCopiar.setPreferredSize(new Dimension(190, 38));
        b1.add(btnAvanzar);
        b1.add(btnAtras);
        b1.add(btnCancelar);
        JPanel b2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        b2.setOpaque(false);
        b2.setAlignmentX(0f);
        b2.add(btnCopiar);
        acc.add(b1);
        acc.add(javax.swing.Box.createVerticalStrut(8));
        acc.add(b2);
        der.add(acc, BorderLayout.SOUTH);

        JSplitPane div = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, izq, der);
        div.setBorder(null);
        div.setResizeWeight(0.58);
        div.setDividerLocation(700);
        div.setDividerSize(6);
        div.setOpaque(false);
        add(div, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(4, 18, 14, 18));
        JButton act = new JButton("Actualizar");
        JButton cfg = new JButton("Conexión…");
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(act);
        EstiloUI.botonSecundario(cfg);
        EstiloUI.botonSecundario(cerrar);
        act.setPreferredSize(new Dimension(120, 38));
        cfg.setPreferredSize(new Dimension(130, 38));
        cerrar.setPreferredSize(new Dimension(100, 38));
        JPanel pl = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pl.setOpaque(false);
        pl.add(act);
        if (Sesion.esAdmin() || Sesion.puede("pedidos_web.configurar")) {
            pl.add(cfg);
        }
        JPanel pr = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pr.setOpaque(false);
        pr.add(cerrar);
        pie.add(pl, BorderLayout.WEST);
        pie.add(pr, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        filtro.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                recargar();
            }
        });
        tabla.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting() && !cargando) {
                    mostrarSeleccion();
                }
            }
        });
        act.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                aviso.setText("Buscando pedidos nuevos…");
                new SwingWorker<Void, Void>() {
                    @Override
                    protected Void doInBackground() {
                        try {
                            PedidosWeb.descargar();
                        } catch (Exception ex) {
                            // el error queda en PedidosWeb.ultimoError()
                        }
                        return null;
                    }

                    @Override
                    protected void done() {
                        recargar();
                        PedidosWeb.sincronizarYa();
                    }
                }.execute();
            }
        });
        cfg.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                PedidosWebConfig.mostrar(PedidosWebDialog.this);
                recargar();
            }
        });
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        btnAvanzar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                PedidosWeb.Pedido p = actual();
                if (p != null) {
                    cambiar(p, siguiente(p.estado));
                }
            }
        });
        btnAtras.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                PedidosWeb.Pedido p = actual();
                if (p != null) {
                    cambiar(p, anterior(p.estado));
                }
            }
        });
        btnCancelar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                PedidosWeb.Pedido p = actual();
                if (p == null) {
                    return;
                }
                if (JOptionPane.showConfirmDialog(PedidosWebDialog.this, "¿Cancelar el pedido N.º " + p.numeroWeb + " de " + p.nombre
                        + "?\n\nEl cliente verá que fue cancelado. Si ya pagó, la devolución se hace aparte con la pasarela de pago.",
                        "Cancelar pedido", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) {
                    cambiar(p, PedidosWeb.CANCELADO);
                }
            }
        });
        btnCopiar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                PedidosWeb.Pedido p = actual();
                if (p != null) {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(PedidosWeb.textoEnvio(p)), null);
                    btnCopiar.setText("✓ Copiado");
                }
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (abierto == PedidosWebDialog.this) {
                    abierto = null;
                }
            }
        });
        setSize(1220, 700);
        setLocationRelativeTo(padre);
        recargar();
    }

    // ------------------------------------------------------------------ lógica de estados

    private static String siguiente(String estado) {
        if (PedidosWeb.NUEVO.equals(estado)) {
            return PedidosWeb.PREPARADO;
        }
        if (PedidosWeb.PREPARADO.equals(estado)) {
            return PedidosWeb.ENVIADO;
        }
        if (PedidosWeb.ENVIADO.equals(estado)) {
            return PedidosWeb.ENTREGADO;
        }
        return null;
    }

    private static String anterior(String estado) {
        if (PedidosWeb.PREPARADO.equals(estado) || PedidosWeb.CANCELADO.equals(estado)) {
            return PedidosWeb.NUEVO;
        }
        if (PedidosWeb.ENVIADO.equals(estado)) {
            return PedidosWeb.PREPARADO;
        }
        if (PedidosWeb.ENTREGADO.equals(estado)) {
            return PedidosWeb.ENVIADO;
        }
        return null;
    }

    static Color colorEstado(String estado) {
        if (PedidosWeb.NUEVO.equals(estado)) {
            return UiCaja.ROJO;
        }
        if (PedidosWeb.PREPARADO.equals(estado)) {
            return UiCaja.NARANJA;
        }
        if (PedidosWeb.ENVIADO.equals(estado)) {
            return EstiloUI.AZUL;
        }
        if (PedidosWeb.ENTREGADO.equals(estado)) {
            return UiCaja.VERDE;
        }
        return EstiloUI.MUTED;
    }

    private PedidosWeb.Pedido actual() {
        int r = tabla.getSelectedRow();
        return r >= 0 && r < visibles.size() ? visibles.get(r) : null;
    }

    private void cambiar(final PedidosWeb.Pedido p, final String estado) {
        if (estado == null) {
            return;
        }
        try {
            PedidosWeb.cambiarEstado(p.id, estado, guia.getText(), Sesion.usuarioId());
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar el cambio: " + ex.getMessage(), "Pedidos web", JOptionPane.ERROR_MESSAGE);
            return;
        }
        seleccionado = p.id;
        recargar();
        if (alCambiar != null) {
            alCambiar.run();
        }
    }

    // ------------------------------------------------------------------ carga y dibujo

    void recargar() {
        final int filtroIdx = filtro.getSelectedIndex();
        new SwingWorker<Object[], Void>() {
            @Override
            protected Object[] doInBackground() throws Exception {
                return new Object[]{PedidosWeb.listar(null), PedidosWeb.contar()};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                try {
                    Object[] r = get();
                    pintar((List<PedidosWeb.Pedido>) r[0], (Map<String, Integer>) r[1], filtroIdx);
                } catch (Exception e) {
                    aviso.setText("No se pudo leer los pedidos: " + (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()));
                }
            }
        }.execute();
    }

    private static boolean entra(int filtroIdx, String estado) {
        switch (filtroIdx) {
            case 0:
                return PedidosWeb.NUEVO.equals(estado) || PedidosWeb.PREPARADO.equals(estado);
            case 1:
                return PedidosWeb.ENVIADO.equals(estado);
            case 2:
                return PedidosWeb.ENTREGADO.equals(estado);
            case 3:
                return PedidosWeb.CANCELADO.equals(estado);
            default:
                return true;
        }
    }

    private void pintar(List<PedidosWeb.Pedido> todos, Map<String, Integer> cuentas, int filtroIdx) {
        cargando = true;
        try {
            long previo = seleccionado;
            PedidosWeb.Pedido actual = actual();
            if (previo < 0 && actual != null) {
                previo = actual.id;
            }
            visibles.clear();
            modelo.setRowCount(0);
            int fila = -1;
            for (PedidosWeb.Pedido p : todos) {
                if (!entra(filtroIdx, p.estado)) {
                    continue;
                }
                if (p.id == previo) {
                    fila = visibles.size();
                }
                visibles.add(p);
                modelo.addRow(new Object[]{p.numeroWeb, FECHA.format(p.pagado), p.nombre,
                    p.esEnvio() ? "Envío · " + p.ciudad : "Retiro", PedidosWeb.gs(p.total), PedidosWeb.etiqueta(p.estado, p.esEnvio())});
            }
            Integer n = cuentas.get(PedidosWeb.NUEVO), pr = cuentas.get(PedidosWeb.PREPARADO);
            resumen.setText((n == null ? 0 : n) + " nuevos · " + (pr == null ? 0 : pr) + " preparados");
            String err = PedidosWeb.ultimoError();
            aviso.setText(err.isEmpty() ? (PedidosWeb.configurado() ? "Se revisa la tienda automáticamente cada 30 segundos."
                    : "Falta configurar la conexión con la tienda (botón «Conexión…»).") : "Problema con la tienda: " + err);
            aviso.setForeground(err.isEmpty() ? EstiloUI.MUTED : UiCaja.ROJO);
            if (fila >= 0) {
                tabla.setRowSelectionInterval(fila, fila);
            } else if (!visibles.isEmpty()) {
                tabla.setRowSelectionInterval(0, 0);
            } else {
                tabla.clearSelection();
            }
        } finally {
            cargando = false;
        }
        seleccionado = -1;
        mostrarSeleccion();
    }

    private static String h(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String fila(String k, String v) {
        if (v == null || v.trim().isEmpty()) {
            return "";
        }
        return "<tr><td style='color:#78808a' width='80'>" + k + "</td><td><b>" + h(v) + "</b></td></tr>";
    }

    private void mostrarSeleccion() {
        PedidosWeb.Pedido p = actual();
        btnCopiar.setText("Copiar datos de envío");
        boolean hay = p != null;
        pasos.fijar(p);
        guia.setEnabled(hay);
        btnCopiar.setEnabled(hay);
        if (!hay) {
            detalle.setText("<html><body style='font-family:sans-serif;color:#78808a;padding:20px'>No hay pedidos en esta lista.</body></html>");
            btnAvanzar.setVisible(false);
            btnAtras.setVisible(false);
            btnCancelar.setVisible(false);
            lblGuia.setVisible(false);
            guia.setVisible(false);
            return;
        }
        guia.setText(p.guia == null ? "" : p.guia);
        boolean cerrado = PedidosWeb.CANCELADO.equals(p.estado);
        String sig = siguiente(p.estado);
        btnAvanzar.setVisible(sig != null);
        if (sig != null) {
            btnAvanzar.setText("Marcar " + PedidosWeb.etiqueta(sig, p.esEnvio()));
        }
        btnAtras.setVisible(anterior(p.estado) != null);
        btnAtras.setText(cerrado ? "Reabrir pedido" : "Volver un paso");
        btnCancelar.setVisible(!cerrado && !PedidosWeb.ENTREGADO.equals(p.estado));
        lblGuia.setVisible(p.esEnvio());
        guia.setVisible(p.esEnvio());

        StringBuilder sb = new StringBuilder("<html><body style='font-family:sans-serif;font-size:12px;color:#212b38'>");
        sb.append("<div style='font-size:15px'><b>Pedido N.º ").append(p.numeroWeb).append("</b> &nbsp;<span style='color:")
                .append(hex(colorEstado(p.estado))).append("'>").append(PedidosWeb.etiqueta(p.estado, p.esEnvio())).append("</span></div>");
        sb.append("<div style='color:#78808a'>Pagado el ").append(UiCaja.fechaHora(p.pagado)).append("</div><br>");
        sb.append("<b style='color:#78808a;font-size:10px'>QUÉ ENVIAR</b><table cellpadding='2'>");
        for (PedidosWeb.Linea l : p.lineas) {
            sb.append("<tr><td width='40' style='color:#0066aa'><b>").append(l.cantidad).append(" ×</b></td><td><b>").append(h(l.nombre))
                    .append("</b><br><span style='color:#78808a;font-size:10px'>cód. ").append(h(l.codigo)).append("</span></td><td align='right'>")
                    .append(UiCaja.monto(l.subtotal)).append("</td></tr>");
        }
        sb.append("</table><br><b style='color:#78808a;font-size:10px'>CLIENTE</b><table cellpadding='2'>")
                .append(fila("Nombre", p.nombre)).append(fila("CI / RUC", p.documento)).append(fila("Teléfono", p.telefono))
                .append(fila("Correo", p.email)).append("</table><br><b style='color:#78808a;font-size:10px'>")
                .append(p.esEnvio() ? "ENVÍO A DOMICILIO" : "RETIRA EN EL LOCAL").append("</b><table cellpadding='2'>");
        if (p.esEnvio()) {
            sb.append(fila("Ciudad", p.ciudad)).append(fila("Dirección", p.direccion)).append(fila("Referencia", p.referencia));
        }
        sb.append(fila("Notas", p.notas)).append("</table><br><div style='color:#78808a'>Productos ").append(PedidosWeb.gs(p.subtotal));
        if (p.esEnvio()) {
            sb.append(" · Envío ").append(PedidosWeb.gs(p.envio));
        }
        sb.append("</div><div style='font-size:14px'><b>Total pagado: ").append(PedidosWeb.gs(p.total)).append("</b></div></body></html>");
        detalle.setText(sb.toString());
        detalle.setCaretPosition(0);
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    // ------------------------------------------------------------------ indicador de pasos

    /** Línea de cuatro pasos: Recibido, Preparado, Enviado y Entregado (o Listo para retirar y Retirado). */
    private static final class Pasos extends JComponent {

        private PedidosWeb.Pedido p;

        void fijar(PedidosWeb.Pedido p) {
            this.p = p;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, getHeight());
            g.setColor(EstiloUI.BORDE);
            g.drawRect(0, 0, w - 1, getHeight() - 1);
            if (p == null) {
                g.dispose();
                return;
            }
            boolean envio = p.esEnvio();
            String[] nombres = {"Recibido", "Preparado", envio ? "Enviado" : "Listo para retirar", envio ? "Entregado" : "Retirado"};
            boolean cancelado = PedidosWeb.CANCELADO.equals(p.estado);
            int idx = PedidosWeb.NUEVO.equals(p.estado) ? 0 : PedidosWeb.PREPARADO.equals(p.estado) ? 1
                    : PedidosWeb.ENVIADO.equals(p.estado) ? 2 : PedidosWeb.ENTREGADO.equals(p.estado) ? 3 : -1;
            int margen = 54, y = 24;
            int paso = (w - margen * 2) / 3;
            for (int i = 0; i < 4; i++) {
                int x = margen + paso * i;
                boolean hecho = !cancelado && i <= idx;
                if (i < 3) {
                    g.setColor(!cancelado && i < idx ? UiCaja.VERDE : EstiloUI.BORDE);
                    g.fillRect(x, y - 1, paso, 3);
                }
                g.setColor(cancelado ? EstiloUI.BORDE : hecho ? UiCaja.VERDE : Color.WHITE);
                g.fillOval(x - 11, y - 11, 22, 22);
                g.setColor(cancelado ? EstiloUI.BORDE : hecho ? UiCaja.VERDE : EstiloUI.BORDE);
                g.drawOval(x - 11, y - 11, 22, 22);
                if (hecho) {
                    g.setColor(Color.WHITE);
                    g.setStroke(new java.awt.BasicStroke(2f));
                    g.drawLine(x - 5, y, x - 1, y + 4);
                    g.drawLine(x - 1, y + 4, x + 6, y - 4);
                    g.setStroke(new java.awt.BasicStroke(1f));
                }
                g.setFont(EstiloUI.fuente(i == idx ? Font.BOLD : Font.PLAIN, 11));
                g.setColor(i == idx ? EstiloUI.TEXTO : EstiloUI.MUTED);
                int tw = g.getFontMetrics().stringWidth(nombres[i]);
                g.drawString(nombres[i], x - tw / 2, y + 30);
            }
            if (cancelado) {
                g.setFont(EstiloUI.fuente(Font.BOLD, 12));
                g.setColor(UiCaja.ROJO);
                g.drawString("PEDIDO CANCELADO", 10, 14);
            }
            g.dispose();
        }
    }
}
