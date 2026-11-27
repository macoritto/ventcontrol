package ventcontrol;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.Window;
import javax.swing.JButton;
import javax.swing.JTable;

/** Tamaños cómodos para las ventanas del taller: botones grandes, filas altas y ventanas que aprovechan la pantalla. */
final class TallerUi {

    private TallerUi() {
    }

    /** Botón grande y legible (alto 46, letra 14); el estilo de colores lo pone EstiloUI antes. */
    static JButton grande(JButton b) {
        b.setFont(EstiloUI.fuente(Font.BOLD, 14));
        int ancho = Math.max(130, b.getPreferredSize().width + 40);
        b.setPreferredSize(new Dimension(ancho, 46));
        b.setFocusPainted(false);
        return b;
    }

    /** Filas altas y letra de 14 para que la lista se lea sin esfuerzo. */
    static void tablaGrande(JTable t) {
        t.setRowHeight(40);
        t.setFont(EstiloUI.fuente(Font.PLAIN, 14));
    }

    /** Ocupa la fracción indicada de la pantalla (con mínimo y máximo) y no se sale de ella. */
    static void tamano(Window w, double fracAncho, double fracAlto, int minAncho, int minAlto) {
        Dimension p = Toolkit.getDefaultToolkit().getScreenSize();
        int a = (int) Math.min(p.width - 20, Math.max(minAncho, p.width * fracAncho));
        int h = (int) Math.min(p.height - 60, Math.max(minAlto, p.height * fracAlto));
        w.setSize(a, h);
        w.setMinimumSize(new Dimension(Math.min(minAncho, a), Math.min(minAlto, h)));
    }
}
