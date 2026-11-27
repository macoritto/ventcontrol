package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

/**
 * Ventana emergente que avisa de un pedido web nuevo (ya pagado) con todo lo necesario para enviarlo. No bloquea el
 * sistema: queda por encima, suena un aviso y, si llegan varios pedidos, se pasa de uno a otro con «Siguiente».
 */
final class PedidoAlertaDialog extends JDialog {

    private static PedidoAlertaDialog abierta;

    private final List<PedidosWeb.Pedido> cola = new ArrayList<PedidosWeb.Pedido>();
    private final Runnable abrirGestor;
    private int actual;
    private final JPanel cuerpo = new PanelAncho();
    private final JPanel banda = new JPanel(new BorderLayout());
    private final JLabel titulo = new JLabel();
    private final JLabel subtitulo = new JLabel();
    private final JLabel total = new JLabel();
    private final JButton siguiente = new JButton("Siguiente ›");
    private final JButton copiar = new JButton("Copiar datos de envío");

    /** Muestra la alerta (si ya hay una abierta, le suma los pedidos nuevos). */
    static void mostrar(Window padre, List<PedidosWeb.Pedido> pedidos, Runnable abrirGestor) {
        if (pedidos.isEmpty()) {
            return;
        }
        if (abierta != null && abierta.isShowing()) {
            abierta.agregar(pedidos);
            return;
        }
        abierta = new PedidoAlertaDialog(padre, pedidos, abrirGestor);
        abierta.setVisible(true);
    }

    private PedidoAlertaDialog(Window padre, List<PedidosWeb.Pedido> pedidos, Runnable abrirGestor) {
        super(padre, "Nuevo pedido web", ModalityType.MODELESS);
        this.abrirGestor = abrirGestor;
        cola.addAll(pedidos);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setAlwaysOnTop(true);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());

        banda.setBackground(UiCaja.VERDE);
        banda.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        titulo.setFont(EstiloUI.fuente(Font.BOLD, 20));
        titulo.setForeground(Color.WHITE);
        subtitulo.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        subtitulo.setForeground(new Color(214, 240, 226));
        JPanel izq = new JPanel();
        izq.setOpaque(false);
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.add(titulo);
        izq.add(subtitulo);
        total.setFont(EstiloUI.fuente(Font.BOLD, 24));
        total.setForeground(Color.WHITE);
        banda.add(izq, BorderLayout.CENTER);
        banda.add(total, BorderLayout.EAST);
        add(banda, BorderLayout.NORTH);

        cuerpo.setOpaque(false);
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBorder(BorderFactory.createEmptyBorder(14, 20, 6, 20));
        JScrollPane sp = new JScrollPane(cuerpo);
        sp.setBorder(null);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getViewport().setBackground(EstiloUI.FONDO);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 20, 16, 20));
        JPanel pizq = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pizq.setOpaque(false);
        JButton gestor = new JButton("Abrir gestor de pedidos");
        EstiloUI.botonAccion(gestor);
        gestor.setPreferredSize(new Dimension(200, 40));
        EstiloUI.botonSecundario(copiar);
        copiar.setPreferredSize(new Dimension(190, 40));
        pizq.add(gestor);
        pizq.add(copiar);
        JPanel pder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pder.setOpaque(false);
        EstiloUI.botonSecundario(siguiente);
        siguiente.setPreferredSize(new Dimension(110, 40));
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(100, 40));
        pder.add(siguiente);
        pder.add(cerrar);
        pie.add(pizq, BorderLayout.WEST);
        pie.add(pder, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        gestor.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
                PedidoAlertaDialog.this.abrirGestor.run();
            }
        });
        copiar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(PedidosWeb.textoEnvio(cola.get(actual))), null);
                copiar.setText("✓ Copiado");
            }
        });
        siguiente.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                actual = (actual + 1) % cola.size();
                dibujar();
            }
        });
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (abierta == PedidoAlertaDialog.this) {
                    abierta = null;
                }
            }
        });
        dibujar();
        setSize(680, 720);
        setLocationRelativeTo(padre);
        Toolkit.getDefaultToolkit().beep();
    }

    private void agregar(List<PedidosWeb.Pedido> mas) {
        cola.addAll(mas);
        Toolkit.getDefaultToolkit().beep();
        dibujar();
        toFront();
    }

    private void dibujar() {
        PedidosWeb.Pedido p = cola.get(actual);
        copiar.setText("Copiar datos de envío");
        siguiente.setVisible(cola.size() > 1);
        titulo.setText("NUEVO PEDIDO WEB N.º " + p.numeroWeb);
        subtitulo.setText("PAGADO  ·  " + UiCaja.fechaHora(p.pagado)
                + (cola.size() > 1 ? "  ·  pedido " + (actual + 1) + " de " + cola.size() : ""));
        total.setText(PedidosWeb.gs(p.total));
        cuerpo.removeAll();

        StringBuilder items = new StringBuilder();
        for (PedidosWeb.Linea l : p.lineas) {
            items.append("<tr><td width='46' style='color:#0066aa;font-size:15px'><b>").append(l.cantidad).append(" ×</b></td><td><b>")
                    .append(h(l.nombre)).append("</b><br><span style='color:#78808a;font-size:10px'>cód. ").append(h(l.codigo))
                    .append("</span></td></tr>");
        }
        cuerpo.add(tarjeta("QUÉ ENVIAR", "<table cellpadding='3'>" + items + "</table>"));
        cuerpo.add(javax.swing.Box.createVerticalStrut(10));
        cuerpo.add(tarjeta("CLIENTE", fila("Nombre", p.nombre) + fila("CI / RUC", p.documento) + fila("Teléfono", p.telefono)
                + fila("Correo", p.email)));
        cuerpo.add(javax.swing.Box.createVerticalStrut(10));
        String etiqueta = p.esEnvio() ? "<span style='color:#cc7016'><b>ENVÍO A DOMICILIO</b></span>"
                : "<span style='color:#1e8454'><b>RETIRA EN EL LOCAL</b></span>";
        String ent = "<div style='font-size:13px'>" + etiqueta + "</div>";
        if (p.esEnvio()) {
            ent += fila("Ciudad", p.ciudad) + fila("Dirección", p.direccion) + fila("Referencia", p.referencia);
        }
        ent += fila("Notas", p.notas);
        ent += "<div style='margin-top:6px;color:#78808a'>Productos " + PedidosWeb.gs(p.subtotal) + (p.esEnvio() ? "  ·  Envío "
                + PedidosWeb.gs(p.envio) : "") + "</div>";
        cuerpo.add(tarjeta("ENTREGA", ent));
        cuerpo.add(javax.swing.Box.createVerticalGlue());
        cuerpo.revalidate();
        cuerpo.repaint();
    }

    private static String h(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String fila(String k, String v) {
        if (v == null || v.trim().isEmpty()) {
            return "";
        }
        return "<div style='margin-top:3px'><span style='color:#78808a'>" + k + ":</span> <b>" + h(v) + "</b></div>";
    }

    private static JPanel tarjeta(String rotulo, String html) {
        JPanel t = new JPanel(new BorderLayout(0, 6));
        t.setBackground(Color.WHITE);
        t.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EstiloUI.BORDE),
                BorderFactory.createEmptyBorder(10, 14, 12, 14)));
        t.setAlignmentX(0f);
        JLabel r = UiCaja.caption(rotulo);
        JLabel c = new JLabel("<html><body style='width:520px;font-family:sans-serif;font-size:12px;color:#212b38'>" + html + "</body></html>");
        t.add(r, BorderLayout.NORTH);
        t.add(c, BorderLayout.CENTER);
        t.setMaximumSize(new Dimension(Integer.MAX_VALUE, t.getPreferredSize().height + 400));
        return t;
    }

    /** Panel que se ajusta al ancho de la ventana (sin barra horizontal). */
    private static final class PanelAncho extends JPanel implements javax.swing.Scrollable {

        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) {
            return 16;
        }

        public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) {
            return 100;
        }

        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
