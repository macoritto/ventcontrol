package ventcontrol;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JButton;

/** Campanita del encabezado: muestra cuántas alertas hay sin ver (rojo si alguna es de prioridad alta). */
final class AlertasBell extends JButton {

    private int total, altas;

    AlertasBell() {
        setFocusable(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setCursor(new Cursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(44, 40));
        actualizar(0, 0);
    }

    void actualizar(int total, int altas) {
        this.total = total;
        this.altas = altas;
        setToolTipText(total == 0 ? "Alertas: no hay avisos sin ver"
                : "Alertas: " + total + (total == 1 ? " aviso sin ver" : " avisos sin ver") + (altas > 0 ? " (" + altas + " de prioridad alta)" : ""));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        if (getModel().isRollover() || getModel().isArmed()) {
            g.setColor(new Color(0, 102, 153, 24));
            g.fill(new RoundRectangle2D.Double(2, 2, w - 4, h - 4, 12, 12));
        }
        Color tinta = total > 0 ? EstiloUI.AZUL : EstiloUI.MUTED;
        g.setColor(tinta);
        // campana: cuerpo, borde inferior y badajo
        double cx = w / 2.0 - 2, top = h / 2.0 - 11;
        Path2D cuerpo = new Path2D.Double();
        cuerpo.moveTo(cx - 9, top + 18);
        cuerpo.curveTo(cx - 6, top + 14, cx - 7, top + 8, cx - 7, top + 8);
        cuerpo.curveTo(cx - 7, top + 3, cx - 4, top + 1, cx, top + 1);
        cuerpo.curveTo(cx + 4, top + 1, cx + 7, top + 3, cx + 7, top + 8);
        cuerpo.curveTo(cx + 7, top + 8, cx + 6, top + 14, cx + 9, top + 18);
        cuerpo.closePath();
        g.fill(cuerpo);
        g.fill(new RoundRectangle2D.Double(cx - 10, top + 17, 20, 3, 3, 3));
        g.fill(new Ellipse2D.Double(cx - 3, top + 20, 6, 4));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine((int) cx, (int) top - 1, (int) cx, (int) top + 1);
        if (total > 0) {
            String s = total > 99 ? "99+" : String.valueOf(total);
            g.setFont(EstiloUI.fuente(Font.BOLD, 10));
            FontMetrics fm = g.getFontMetrics();
            int bw = Math.max(16, fm.stringWidth(s) + 8), bh = 16;
            int bx = w - bw - 1, by = 3;
            Color rojo = altas > 0 ? EstiloUI.ROJO : UiCaja.NARANJA;
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Double(bx - 2, by - 2, bw + 4, bh + 4, bh + 4, bh + 4));
            g.setColor(rojo);
            g.fill(new RoundRectangle2D.Double(bx, by, bw, bh, bh, bh));
            g.setColor(Color.WHITE);
            g.drawString(s, bx + (bw - fm.stringWidth(s)) / 2, by + (bh + fm.getAscent() - fm.getDescent()) / 2);
        }
        g.dispose();
    }
}
