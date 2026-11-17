package ventcontrol;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/**
 * Arma el logo del menú lateral (círculo de size x size) a partir del logo de la empresa:
 * recorta los márgenes transparentes y, si el logo ya es redondo, lo deja ocupar todo el círculo;
 * si no, lo centra completo sobre un círculo claro.
 */
final class LogoMenu {

    private LogoMenu() {
    }

    static BufferedImage circular(Image origen, int size) {
        BufferedImage src = aBuffered(origen);
        BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        BufferedImage recortado = recortar(src);
        if (esRedondo(recortado)) {
            // el logo ya es un círculo: ocupa todo el espacio
            BufferedImage esc = Parametros.escalar(recortado, size, size);
            g.setClip(new Ellipse2D.Float(0, 0, size, size));
            g.drawImage(esc, (size - esc.getWidth()) / 2, (size - esc.getHeight()) / 2, null);
            g.setClip(null);
        } else {
            int margen = Math.max(6, size / 9);
            g.setColor(new Color(255, 255, 255, 240));
            g.fill(new Ellipse2D.Float(0, 0, size, size));
            BufferedImage esc = Parametros.escalar(recortado, size - 2 * margen, size - 2 * margen);
            g.drawImage(esc, (size - esc.getWidth()) / 2, (size - esc.getHeight()) / 2, null);
        }
        g.setColor(new Color(255, 255, 255, 60));
        g.setStroke(new java.awt.BasicStroke(2f));
        g.draw(new Ellipse2D.Float(1, 1, size - 3, size - 3));
        g.dispose();
        return dst;
    }

    private static BufferedImage aBuffered(Image i) {
        if (i instanceof BufferedImage) {
            return (BufferedImage) i;
        }
        int w = Math.max(1, i.getWidth(null));
        int h = Math.max(1, i.getHeight(null));
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.drawImage(i, 0, 0, null);
        g.dispose();
        return b;
    }

    private static int alfa(BufferedImage b, int x, int y) {
        return (b.getRGB(x, y) >>> 24) & 0xFF;
    }

    /** Quita los bordes transparentes. */
    private static BufferedImage recortar(BufferedImage b) {
        int w = b.getWidth();
        int h = b.getHeight();
        int x0 = w;
        int y0 = h;
        int x1 = -1;
        int y1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (alfa(b, x, y) > 24) {
                    if (x < x0) {
                        x0 = x;
                    }
                    if (x > x1) {
                        x1 = x;
                    }
                    if (y < y0) {
                        y0 = y;
                    }
                    if (y > y1) {
                        y1 = y;
                    }
                }
            }
        }
        if (x1 < x0 || y1 < y0 || (x0 == 0 && y0 == 0 && x1 == w - 1 && y1 == h - 1)) {
            return b;
        }
        return b.getSubimage(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
    }

    /** ¿Es (casi) un círculo? Cuadrado, esquinas transparentes y centro y bordes de los ejes opacos. */
    private static boolean esRedondo(BufferedImage b) {
        int w = b.getWidth();
        int h = b.getHeight();
        if (w < 8 || h < 8) {
            return false;
        }
        double r = (double) w / h;
        if (r < 0.9 || r > 1.1) {
            return false;
        }
        int dx = Math.max(1, w / 20);
        int dy = Math.max(1, h / 20);
        boolean esquinas = alfa(b, dx, dy) < 60 && alfa(b, w - 1 - dx, dy) < 60
                && alfa(b, dx, h - 1 - dy) < 60 && alfa(b, w - 1 - dx, h - 1 - dy) < 60;
        boolean ejes = alfa(b, w / 2, dy) > 150 && alfa(b, w / 2, h - 1 - dy) > 150
                && alfa(b, dx, h / 2) > 150 && alfa(b, w - 1 - dx, h / 2) > 150;
        return esquinas && ejes;
    }
}
