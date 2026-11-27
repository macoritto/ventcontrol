package ventcontrol;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

/**
 * Navegación de la barra lateral del dashboard: secciones (Ventas, Inventario, Taller, Finanzas) con filas de ícono
 * vectorial y texto, resaltado al pasar el mouse y una barra de acento. Cada fila decide si se muestra (permisos) y qué
 * hace al hacer clic; las secciones sin filas visibles no se dibujan.
 */
final class NavLateral extends JPanel {

    /** Cuándo se muestra una fila (por permisos del usuario). */
    interface Condicion {

        boolean visible();
    }

    static final int PRODUCTOS = 0, PROVEEDORES = 1, CLIENTES = 2, PRESUPUESTOS = 3, VENTAS = 4, COMPRAS = 5, ORDEN = 6,
            EMPLEADOS = 7, COMISION = 8, CAJA = 9, EXTRACTOS = 10, BANCO = 11;

    private static final Color TEXTO = new Color(226, 236, 245);
    private static final Color TEXTO_HOVER = Color.WHITE;
    private static final Color ICONO = new Color(150, 188, 220);
    private static final Color SECCION = new Color(104, 140, 175);
    private static final Color FONDO_HOVER = new Color(255, 255, 255, 30);
    private static final Color ACENTO = new Color(0, 160, 225);

    private static final int ALTO_ITEM = 42, ALTO_SECCION = 36, MARGEN = 12;

    private static final class Fila {

        final String texto;
        final int icono;
        final Runnable accion;
        final Condicion cond;
        final boolean seccion;
        int y, h;

        Fila(String texto, int icono, Runnable accion, Condicion cond, boolean seccion) {
            this.texto = texto;
            this.icono = icono;
            this.accion = accion;
            this.cond = cond;
            this.seccion = seccion;
        }
    }

    private final List<Fila> filas = new ArrayList<Fila>();
    private final List<Fila> dibujadas = new ArrayList<Fila>();
    private Fila bajoMouse;

    NavLateral() {
        setOpaque(false);
        setCursor(Cursor.getDefaultCursor());
        MouseAdapter ma = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Fila f = filaEn(e.getY());
                if (f != bajoMouse) {
                    bajoMouse = f;
                    setCursor(f != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                bajoMouse = null;
                setCursor(Cursor.getDefaultCursor());
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                Fila f = filaEn(e.getY());
                if (f != null && f.accion != null && e.getButton() == MouseEvent.BUTTON1) {
                    f.accion.run();
                }
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
    }

    /** Agrega un título de sección. */
    void seccion(String titulo) {
        filas.add(new Fila(titulo, -1, null, null, true));
    }

    /** Agrega una fila de navegación. */
    void item(String texto, int icono, Condicion cond, Runnable accion) {
        filas.add(new Fila(texto, icono, accion, cond, false));
    }

    /** Recalcula qué filas se ven (permisos) y el alto total; llamar al terminar de armar o al cambiar permisos. */
    void refrescar() {
        dibujadas.clear();
        int y = 4;
        for (int i = 0; i < filas.size(); i++) {
            Fila f = filas.get(i);
            if (f.seccion) {
                boolean hay = false;
                for (int j = i + 1; j < filas.size() && !filas.get(j).seccion; j++) {
                    Fila g = filas.get(j);
                    if (g.cond == null || g.cond.visible()) {
                        hay = true;
                        break;
                    }
                }
                if (!hay) {
                    continue;
                }
                f.y = y;
                f.h = ALTO_SECCION;
            } else {
                if (f.cond != null && !f.cond.visible()) {
                    continue;
                }
                f.y = y;
                f.h = ALTO_ITEM;
            }
            dibujadas.add(f);
            y += f.h;
        }
        setPreferredSize(new Dimension(240, y + 8));
        revalidate();
        repaint();
    }

    private Fila filaEn(int y) {
        for (Fila f : dibujadas) {
            if (!f.seccion && y >= f.y && y < f.y + f.h) {
                return f;
            }
        }
        return null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        int w = getWidth();
        for (Fila f : dibujadas) {
            if (f.seccion) {
                g2.setFont(EstiloUI.fuente(Font.BOLD, 11));
                g2.setColor(SECCION);
                String t = f.texto.toUpperCase();
                FontMetrics fm = g2.getFontMetrics();
                int tx = MARGEN + 14;
                // letras espaciadas
                int x = tx;
                for (int i = 0; i < t.length(); i++) {
                    String c = String.valueOf(t.charAt(i));
                    g2.drawString(c, x, f.y + f.h - 10);
                    x += fm.stringWidth(c) + 1;
                }
                g2.setColor(new Color(255, 255, 255, 22));
                g2.draw(new Line2D.Float(x + 10, f.y + f.h - 14, w - MARGEN - 6, f.y + f.h - 14));
                continue;
            }
            boolean hover = f == bajoMouse;
            if (hover) {
                g2.setColor(FONDO_HOVER);
                g2.fill(new RoundRectangle2D.Float(MARGEN, f.y + 2, w - 2 * MARGEN, f.h - 4, 12, 12));
                g2.setColor(ACENTO);
                g2.fill(new RoundRectangle2D.Float(MARGEN, f.y + 10, 4, f.h - 20, 4, 4));
            }
            // ícono
            Graphics2D gi = (Graphics2D) g2.create();
            gi.translate(MARGEN + 16, f.y + (f.h - 22) / 2);
            gi.setColor(hover ? TEXTO_HOVER : ICONO);
            dibujarIcono(gi, f.icono, 22);
            gi.dispose();
            // texto
            g2.setFont(EstiloUI.fuente(Font.BOLD, 14));
            g2.setColor(hover ? TEXTO_HOVER : TEXTO);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(f.texto, MARGEN + 52, f.y + (f.h + fm.getAscent() - fm.getDescent()) / 2);
        }
        g2.dispose();
    }

    // ------------------------------------------------------------------ íconos (cuadrícula de 24, trazo lineal)

    private static void dibujarIcono(Graphics2D g, int tipo, int size) {
        float u = size / 24f;
        g.setStroke(new java.awt.BasicStroke(1.9f * u, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        switch (tipo) {
            case PRODUCTOS: {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(12 * u, 3 * u);
                p.lineTo(20 * u, 7.5f * u);
                p.lineTo(20 * u, 16.5f * u);
                p.lineTo(12 * u, 21 * u);
                p.lineTo(4 * u, 16.5f * u);
                p.lineTo(4 * u, 7.5f * u);
                p.closePath();
                g.draw(p);
                Path2D.Float q = new Path2D.Float();
                q.moveTo(4 * u, 7.5f * u);
                q.lineTo(12 * u, 12 * u);
                q.lineTo(20 * u, 7.5f * u);
                g.draw(q);
                g.draw(new Line2D.Float(12 * u, 12 * u, 12 * u, 21 * u));
                break;
            }
            case PROVEEDORES: {
                g.draw(new RoundRectangle2D.Float(2 * u, 6 * u, 11 * u, 9.5f * u, 2 * u, 2 * u));
                Path2D.Float p = new Path2D.Float();
                p.moveTo(13 * u, 9.5f * u);
                p.lineTo(17.5f * u, 9.5f * u);
                p.lineTo(21 * u, 12.8f * u);
                p.lineTo(21 * u, 15.5f * u);
                p.lineTo(13 * u, 15.5f * u);
                g.draw(p);
                g.draw(new Ellipse2D.Float(4.5f * u, 15.5f * u, 4 * u, 4 * u));
                g.draw(new Ellipse2D.Float(15 * u, 15.5f * u, 4 * u, 4 * u));
                break;
            }
            case CLIENTES: {
                g.draw(new Ellipse2D.Float(8.2f * u, 3.5f * u, 7.6f * u, 7.6f * u));
                Path2D.Float p = new Path2D.Float();
                p.moveTo(4 * u, 20.5f * u);
                p.quadTo(4 * u, 14 * u, 12 * u, 14 * u);
                p.quadTo(20 * u, 14 * u, 20 * u, 20.5f * u);
                g.draw(p);
                break;
            }
            case PRESUPUESTOS: {
                g.draw(new RoundRectangle2D.Float(5 * u, 3 * u, 14 * u, 18 * u, 3 * u, 3 * u));
                g.draw(new Line2D.Float(8.5f * u, 9 * u, 15.5f * u, 9 * u));
                g.draw(new Line2D.Float(8.5f * u, 13 * u, 15.5f * u, 13 * u));
                g.draw(new Line2D.Float(8.5f * u, 17 * u, 12.5f * u, 17 * u));
                break;
            }
            case VENTAS: {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(2.5f * u, 4 * u);
                p.lineTo(5.5f * u, 4 * u);
                p.lineTo(8 * u, 15 * u);
                p.lineTo(18 * u, 15 * u);
                p.lineTo(20.5f * u, 7.5f * u);
                p.lineTo(6.3f * u, 7.5f * u);
                g.draw(p);
                g.draw(new Ellipse2D.Float(8 * u, 17.5f * u, 3 * u, 3 * u));
                g.draw(new Ellipse2D.Float(15.5f * u, 17.5f * u, 3 * u, 3 * u));
                break;
            }
            case COMPRAS: {
                g.draw(new RoundRectangle2D.Float(4 * u, 8 * u, 16 * u, 13 * u, 3 * u, 3 * u));
                Path2D.Float p = new Path2D.Float();
                p.moveTo(8.5f * u, 8 * u);
                p.lineTo(8.5f * u, 7 * u);
                p.quadTo(8.5f * u, 3.5f * u, 12 * u, 3.5f * u);
                p.quadTo(15.5f * u, 3.5f * u, 15.5f * u, 7 * u);
                p.lineTo(15.5f * u, 8 * u);
                g.draw(p);
                break;
            }
            case ORDEN: {
                g.draw(new RoundRectangle2D.Float(5 * u, 4.5f * u, 14 * u, 17 * u, 3 * u, 3 * u));
                g.draw(new RoundRectangle2D.Float(9 * u, 2.5f * u, 6 * u, 4 * u, 2 * u, 2 * u));
                Path2D.Float p = new Path2D.Float();
                p.moveTo(8.5f * u, 14 * u);
                p.lineTo(11 * u, 16.5f * u);
                p.lineTo(15.5f * u, 11.5f * u);
                g.draw(p);
                break;
            }
            case EMPLEADOS: {
                g.draw(new Ellipse2D.Float(5.8f * u, 4 * u, 6.4f * u, 6.4f * u));
                Path2D.Float p = new Path2D.Float();
                p.moveTo(2.5f * u, 20 * u);
                p.quadTo(2.5f * u, 14 * u, 9 * u, 14 * u);
                p.quadTo(15.5f * u, 14 * u, 15.5f * u, 20 * u);
                g.draw(p);
                Path2D.Float q = new Path2D.Float();
                q.moveTo(15.5f * u, 4.3f * u);
                q.quadTo(19 * u, 4.8f * u, 18.6f * u, 8.4f * u);
                q.quadTo(18.2f * u, 10.6f * u, 16.2f * u, 10.9f * u);
                g.draw(q);
                Path2D.Float r = new Path2D.Float();
                r.moveTo(17.5f * u, 14.2f * u);
                r.quadTo(21.5f * u, 14.8f * u, 21.5f * u, 19.5f * u);
                g.draw(r);
                break;
            }
            case COMISION: {
                g.draw(new Ellipse2D.Float(4.5f * u, 4.5f * u, 5 * u, 5 * u));
                g.draw(new Ellipse2D.Float(14.5f * u, 14.5f * u, 5 * u, 5 * u));
                g.draw(new Line2D.Float(19 * u, 5 * u, 5 * u, 19 * u));
                break;
            }
            case CAJA: {
                g.draw(new RoundRectangle2D.Float(2.5f * u, 6 * u, 19 * u, 13.5f * u, 3.5f * u, 3.5f * u));
                g.draw(new Line2D.Float(2.5f * u, 10.5f * u, 21.5f * u, 10.5f * u));
                g.fill(new Ellipse2D.Float(15.3f * u, 13.6f * u, 2.6f * u, 2.6f * u));
                break;
            }
            case EXTRACTOS: {
                Path2D.Float p = new Path2D.Float();
                p.moveTo(6 * u, 3 * u);
                p.lineTo(18 * u, 3 * u);
                p.lineTo(18 * u, 21 * u);
                p.lineTo(15 * u, 19 * u);
                p.lineTo(12 * u, 21 * u);
                p.lineTo(9 * u, 19 * u);
                p.lineTo(6 * u, 21 * u);
                p.closePath();
                g.draw(p);
                g.draw(new Line2D.Float(9.5f * u, 8 * u, 14.5f * u, 8 * u));
                g.draw(new Line2D.Float(9.5f * u, 12 * u, 14.5f * u, 12 * u));
                break;
            }
            default: { // BANCO
                Path2D.Float p = new Path2D.Float();
                p.moveTo(3 * u, 9 * u);
                p.lineTo(12 * u, 3.5f * u);
                p.lineTo(21 * u, 9 * u);
                p.closePath();
                g.draw(p);
                g.draw(new Line2D.Float(6.5f * u, 11.5f * u, 6.5f * u, 17 * u));
                g.draw(new Line2D.Float(12 * u, 11.5f * u, 12 * u, 17 * u));
                g.draw(new Line2D.Float(17.5f * u, 11.5f * u, 17.5f * u, 17 * u));
                g.draw(new Line2D.Float(3 * u, 20.5f * u, 21 * u, 20.5f * u));
                break;
            }
        }
    }
}
