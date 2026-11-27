package ventcontrol;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;

/** Botón fijo "Pedidos web" del encabezado, con un globito rojo que cuenta los pedidos nuevos sin atender. */
final class PedidosWebBoton extends JButton {

    private int nuevos;

    PedidosWebBoton() {
        super("");
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setCursor(new Cursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(150, 34));
        setToolTipText("Pedidos de la tienda online");
    }

    void actualizar(int nuevos) {
        this.nuevos = nuevos;
        setToolTipText(nuevos > 0 ? nuevos + (nuevos == 1 ? " pedido nuevo por preparar" : " pedidos nuevos por preparar")
                : "Pedidos de la tienda online");
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        boolean urgente = nuevos > 0;
        Color base = urgente ? UiCaja.VERDE : EstiloUI.NAVY_BTN;
        Color fondo = getModel().isPressed() ? base.darker() : getModel().isRollover() ? base.brighter() : base;
        g.setColor(fondo);
        g.fillRoundRect(0, 4, w - 8, h - 8, 16, 16);
        // iconito de bolsa de compras
        g.setColor(Color.WHITE);
        int ix = 12, iy = 11;
        g.drawRoundRect(ix, iy + 4, 14, 11, 3, 3);
        g.drawArc(ix + 3, iy, 8, 9, 0, 180);
        g.setFont(EstiloUI.fuente(java.awt.Font.BOLD, 13));
        FontMetrics fm = g.getFontMetrics();
        g.drawString("Pedidos web", ix + 22, (h - fm.getHeight()) / 2 + fm.getAscent());
        if (urgente) {
            String t = nuevos > 99 ? "99+" : String.valueOf(nuevos);
            g.setFont(EstiloUI.fuente(java.awt.Font.BOLD, 11));
            fm = g.getFontMetrics();
            int bw = Math.max(20, fm.stringWidth(t) + 10);
            int bx = w - bw, by = 0;
            g.setColor(Color.WHITE);
            g.fillOval(bx - 2, by - 2, bw + 4, 24);
            g.setColor(UiCaja.ROJO);
            g.fillRoundRect(bx, by, bw, 20, 20, 20);
            g.setColor(Color.WHITE);
            g.drawString(t, bx + (bw - fm.stringWidth(t)) / 2, by + 14);
        }
        g.dispose();
    }
}
