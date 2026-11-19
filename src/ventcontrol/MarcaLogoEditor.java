package ventcontrol;

import java.awt.Color;
import java.awt.Font;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.ByteArrayInputStream;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import org.netbeans.lib.awtextra.AbsoluteConstraints;

/**
 * Agrega a la pantalla de una marca (diseño con posiciones absolutas) el logo: vista previa y botones para cargarlo o
 * quitarlo. El logo se guarda al instante y se publica en la web en el próximo ciclo del sincronizador.
 */
final class MarcaLogoEditor {

    private static final int VISTA_ANCHO = 250;
    private static final int VISTA_ALTO = 58;

    private final JDialog dialogo;
    private final JTextField campoCodigo;
    private final JLabel vista = new JLabel("Sin logo", SwingConstants.CENTER);
    private final JButton btnCargar = new JButton("Cargar logo");
    private final JButton btnQuitar = new JButton("Quitar logo");

    private MarcaLogoEditor(JDialog dialogo, JTextField campoCodigo) {
        this.dialogo = dialogo;
        this.campoCodigo = campoCodigo;
    }

    /** Agrega los controles del logo con su esquina superior izquierda en (x, y) del diálogo. */
    static void instalar(JDialog dialogo, JTextField campoCodigo, int x, int y) {
        new MarcaLogoEditor(dialogo, campoCodigo).armar(x, y);
    }

    private void armar(int x, int y) {
        JLabel etiqueta = new JLabel("LOGO:");
        etiqueta.setFont(new Font("Khmer UI", Font.BOLD, 14));
        etiqueta.setForeground(new Color(240, 240, 240));

        vista.setOpaque(true);
        vista.setBackground(Color.WHITE);
        vista.setForeground(new Color(120, 128, 138));
        vista.setBorder(BorderFactory.createLineBorder(new Color(214, 219, 226)));

        for (JButton b : new JButton[] {btnCargar, btnQuitar}) {
            b.setBackground(new Color(0, 102, 153));
            b.setFont(new Font("Khmer UI", Font.BOLD, 12));
            b.setForeground(new Color(240, 240, 240));
        }
        btnCargar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cargar();
            }
        });
        btnQuitar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                quitar();
            }
        });

        boolean permitido = Sesion.esAdmin() || Sesion.puede("productos.logos");
        btnCargar.setEnabled(permitido);
        btnQuitar.setEnabled(false);

        // el fondo del diseño se agregó último; con índice 0 estos quedan por encima
        java.awt.Container cp = dialogo.getContentPane();
        cp.add(etiqueta, new AbsoluteConstraints(x, y + 22, 70, -1), 0);
        cp.add(vista, new AbsoluteConstraints(x + 80, y, VISTA_ANCHO + 10, VISTA_ALTO + 10), 0);
        cp.add(btnCargar, new AbsoluteConstraints(x + 80, y + VISTA_ALTO + 20, 130, 40), 0);
        cp.add(btnQuitar, new AbsoluteConstraints(x + 210, y + VISTA_ALTO + 20, 130, 40), 0);
        refrescar();
    }

    private Integer idMarca() {
        try {
            return Integer.valueOf(campoCodigo.getText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void refrescar() {
        Integer id = idMarca();
        byte[] datos = null;
        if (id != null) {
            try {
                datos = MarcaLogos.obtener(id.intValue());
            } catch (Exception e) {
                datos = null;
            }
        }
        vista.setIcon(null);
        vista.setText("Sin logo");
        if (datos != null) {
            try {
                java.awt.image.BufferedImage img = ImageIO.read(new ByteArrayInputStream(datos));
                if (img != null) {
                    double k = Math.min(1.0, Math.min((double) VISTA_ANCHO / img.getWidth(), (double) VISTA_ALTO / img.getHeight()));
                    int w = Math.max(1, (int) Math.round(img.getWidth() * k));
                    int h = Math.max(1, (int) Math.round(img.getHeight() * k));
                    vista.setIcon(new ImageIcon(img.getScaledInstance(w, h, Image.SCALE_SMOOTH)));
                    vista.setText("");
                }
            } catch (Exception e) {
                // se queda en "Sin logo"
            }
        }
        btnQuitar.setEnabled(datos != null && btnCargar.isEnabled());
    }

    private void cargar() {
        Integer id = idMarca();
        if (id == null) {
            return;
        }
        File f = ImagenProductoUtil.elegirImagen(dialogo);
        if (f == null) {
            return;
        }
        try {
            MarcaLogos.guardar(id.intValue(), MarcaLogos.procesar(f));
        } catch (Exception e) {
            JOptionPane.showMessageDialog(dialogo, "No se pudo guardar el logo:\n" + e.getMessage(), "Logo de la marca", JOptionPane.ERROR_MESSAGE);
            return;
        }
        refrescar();
    }

    private void quitar() {
        Integer id = idMarca();
        if (id == null) {
            return;
        }
        int r = JOptionPane.showConfirmDialog(dialogo, "¿Quitar el logo de esta marca?\nDeja de mostrarse en la web.", "Logo de la marca",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            MarcaLogos.quitar(id.intValue());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(dialogo, "No se pudo quitar el logo:\n" + e.getMessage(), "Logo de la marca", JOptionPane.ERROR_MESSAGE);
            return;
        }
        refrescar();
    }
}
