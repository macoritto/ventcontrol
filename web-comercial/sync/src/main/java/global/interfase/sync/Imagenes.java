package global.interfase.sync;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Arma la miniatura de una foto (la foto grande ya viene reducida desde el sistema). */
final class Imagenes {

    static final int LADO_MINI = 400;

    private Imagenes() {
    }

    static byte[] miniatura(byte[] jpeg) throws IOException {
        BufferedImage src = ImageIO.read(new ByteArrayInputStream(jpeg));
        if (src == null) {
            throw new IOException("la foto no se puede leer");
        }
        int w = src.getWidth(), h = src.getHeight();
        double k = Math.min(1.0, (double) LADO_MINI / Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * k)), nh = Math.max(1, (int) Math.round(h * k));
        BufferedImage cur = copiar(src, w, h);
        while (cur.getWidth() / 2 >= nw && cur.getHeight() / 2 >= nh) {
            cur = copiar(cur, cur.getWidth() / 2, cur.getHeight() / 2);
        }
        if (cur.getWidth() != nw || cur.getHeight() != nh) {
            cur = copiar(cur, nw, nh);
        }
        ImageWriter wr = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            ImageWriteParam p = wr.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(0.8f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ImageOutputStream ios = ImageIO.createImageOutputStream(bos);
            wr.setOutput(ios);
            wr.write(null, new IIOImage(cur, null, null), p);
            ios.close();
            return bos.toByteArray();
        } finally {
            wr.dispose();
        }
    }

    private static BufferedImage copiar(BufferedImage src, int w, int h) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = dst.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }
}
