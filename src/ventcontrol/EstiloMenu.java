package ventcontrol;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JSeparator;
import javax.swing.plaf.basic.BasicMenuBarUI;
import javax.swing.plaf.basic.BasicMenuItemUI;
import javax.swing.plaf.basic.BasicMenuUI;
import javax.swing.plaf.basic.BasicPopupMenuSeparatorUI;
import javax.swing.plaf.basic.BasicPopupMenuUI;

/**
 * Aspecto moderno para la barra de menú superior y sus desplegables: fondo blanco, resaltado redondeado y suave
 * (azul claro con texto azul) en lugar del bloque azul sólido, más aire entre ítems, flecha fina para los
 * submenús y separadores que no llegan a los bordes.
 */
final class EstiloMenu {

    static final Color BG = Color.WHITE;
    static final Color LINEA = new Color(224, 228, 233);
    static final Color TEXTO = new Color(40, 48, 60);
    static final Color APAGADO = new Color(140, 148, 160);
    static final Color AZUL = new Color(0, 102, 153);
    static final Color HOVER = new Color(232, 242, 248);
    static final Color HOVER_BORDE = new Color(205, 226, 238);

    private EstiloMenu() {
    }

    /** Fondo del resaltado: rectángulo redondeado con margen (el menú superior es una "píldora"). */
    private static void pintarFondo(Graphics g, JMenuItem mi) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(BG);
            g2.fillRect(0, 0, mi.getWidth(), mi.getHeight());
            ButtonModel m = mi.getModel();
            boolean activo = mi.isEnabled() && (m.isArmed() || m.isSelected() || (mi instanceof JMenu && m.isSelected()));
            if (activo) {
                boolean superior = mi instanceof JMenu && ((JMenu) mi).isTopLevelMenu();
                int mx = superior ? 3 : 6;
                int my = superior ? 5 : 2;
                g2.setColor(HOVER);
                g2.fillRoundRect(mx, my, mi.getWidth() - 2 * mx, mi.getHeight() - 2 * my, 10, 10);
            }
        } finally {
            g2.dispose();
        }
    }

    /** Flecha fina (chevron) de los submenús. */
    private static final class Flecha implements Icon {

        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                boolean activo = c instanceof JMenuItem && ((JMenuItem) c).getModel().isArmed()
                        || c instanceof JMenuItem && ((JMenuItem) c).getModel().isSelected();
                g2.setColor(activo ? AZUL : APAGADO);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cy = y + getIconHeight() / 2;
                g2.drawLine(x + 2, cy - 4, x + 6, cy);
                g2.drawLine(x + 6, cy, x + 2, cy + 4);
            } finally {
                g2.dispose();
            }
        }

        public int getIconWidth() {
            return 10;
        }

        public int getIconHeight() {
            return 14;
        }
    }

    /** UI de los menús (JMenu): barra superior y submenús. */
    static class MenuUI extends BasicMenuUI {

        @Override
        protected void installDefaults() {
            super.installDefaults();
            selectionBackground = HOVER;
            selectionForeground = AZUL;
            acceleratorForeground = APAGADO;
            acceleratorSelectionForeground = AZUL;
            disabledForeground = APAGADO;
            arrowIcon = new Flecha();
        }

        @Override
        protected void paintBackground(Graphics g, JMenuItem menuItem, Color bgColor) {
            pintarFondo(g, menuItem);
        }

        @Override
        public Dimension getPreferredSize(JComponent c) {
            Dimension d = super.getPreferredSize(c);
            if (!((JMenu) c).isTopLevelMenu()) {
                d.width += 20;
                d.height = Math.max(d.height, 34);
            }
            return d;
        }
    }

    /** UI de los ítems (JMenuItem) de los desplegables. */
    static class ItemUI extends BasicMenuItemUI {

        @Override
        protected void installDefaults() {
            super.installDefaults();
            selectionBackground = HOVER;
            selectionForeground = AZUL;
            acceleratorForeground = APAGADO;
            acceleratorSelectionForeground = AZUL;
            disabledForeground = APAGADO;
        }

        @Override
        protected void paintBackground(Graphics g, JMenuItem menuItem, Color bgColor) {
            pintarFondo(g, menuItem);
        }

        @Override
        public Dimension getPreferredSize(JComponent c) {
            Dimension d = super.getPreferredSize(c);
            d.width += 20;
            d.height = Math.max(d.height, 34);
            return d;
        }
    }

    /** Separador fino que no toca los bordes del desplegable. */
    static class SeparadorUI extends BasicPopupMenuSeparatorUI {

        @Override
        public void paint(Graphics g, JComponent c) {
            g.setColor(new Color(232, 236, 241));
            g.fillRect(14, c.getHeight() / 2, Math.max(0, c.getWidth() - 28), 1);
        }

        @Override
        public Dimension getPreferredSize(JComponent c) {
            return new Dimension(0, 9);
        }
    }

    /** Estiliza la barra y, de forma recursiva, todos sus menús y submenús. */
    static void aplicar(JMenuBar barra) {
        barra.setUI(new BasicMenuBarUI());
        barra.setOpaque(true);
        barra.setBackground(BG);
        barra.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINEA));
        barra.setPreferredSize(new Dimension(232, 42));
        for (Component c : barra.getComponents()) {
            if (c instanceof JMenu) {
                menu((JMenu) c, true);
            }
        }
    }

    static void menu(JMenu m, boolean superior) {
        m.setUI(new MenuUI());
        m.setIcon(null);
        if (m.getText() != null) {
            m.setText(m.getText().trim());
        }
        m.setOpaque(true);
        m.setBackground(BG);
        m.setForeground(TEXTO);
        m.setFont(new Font("Segoe UI", superior ? Font.BOLD : Font.PLAIN, superior ? 13 : 13));
        m.setBorder(superior ? BorderFactory.createEmptyBorder(9, 16, 9, 16) : BorderFactory.createEmptyBorder(8, 18, 8, 14));
        m.setCursor(new Cursor(Cursor.HAND_CURSOR));

        JPopupMenu popup = m.getPopupMenu();
        popup.setUI(new BasicPopupMenuUI());
        popup.setOpaque(true);
        popup.setBackground(BG);
        popup.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(214, 220, 228)),
                BorderFactory.createEmptyBorder(6, 0, 6, 0)));

        for (Component c : m.getMenuComponents()) {
            if (c instanceof JMenu) {
                menu((JMenu) c, false);
            } else if (c instanceof JMenuItem) {
                item((JMenuItem) c);
            } else if (c instanceof JSeparator) {
                JSeparator s = (JSeparator) c;
                s.setUI(new SeparadorUI());
                s.setForeground(LINEA);
                s.setBackground(BG);
            }
        }
    }

    /**
     * Deja una línea separadora entre cada par de ítems seguidos de todos los desplegables (y submenús), para que los
     * ítems agregados después de armar el menú tengan el mismo espaciado que el resto.
     */
    static void separarItems(JMenuBar barra) {
        for (Component c : barra.getComponents()) {
            if (c instanceof JMenu) {
                separarItems((JMenu) c);
            }
        }
    }

    static void separarItems(JMenu m) {
        Component[] cs = m.getMenuComponents();
        for (int i = cs.length - 1; i >= 1; i--) {
            if (cs[i] instanceof JMenuItem && cs[i - 1] instanceof JMenuItem) {
                m.insertSeparator(i);
                Component nuevo = m.getMenuComponent(i);
                if (nuevo instanceof JSeparator) {
                    JSeparator s = (JSeparator) nuevo;
                    s.setUI(new SeparadorUI());
                    s.setForeground(LINEA);
                    s.setBackground(BG);
                }
            }
        }
        for (Component c : m.getMenuComponents()) {
            if (c instanceof JMenu) {
                separarItems((JMenu) c);
            }
        }
    }

    /** Estilo de un ítem suelto (también para los que se agregan después de armar el menú). */
    static void item(JMenuItem it) {
        it.setUI(new ItemUI());
        it.setIcon(null);
        if (it.getText() != null) {
            it.setText(it.getText().trim());
        }
        it.setOpaque(true);
        it.setBackground(BG);
        it.setForeground(TEXTO);
        it.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        it.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 14));
        it.setCursor(new Cursor(Cursor.HAND_CURSOR));
    }
}
