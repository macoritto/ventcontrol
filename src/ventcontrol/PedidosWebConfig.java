package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/** Datos para conectar con la tienda online: dirección de la web y clave del sincronizador. */
final class PedidosWebConfig extends JDialog {

    private final JTextField url = new JTextField();
    private final JPasswordField clave = new JPasswordField();
    private final JLabel resultado = new JLabel(" ");

    static void mostrar(Window padre) {
        new PedidosWebConfig(padre).setVisible(true);
    }

    private PedidosWebConfig(Window padre) {
        super(padre, "Conexión con la tienda online", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera("Tienda online", "Conexión para recibir los pedidos pagados"), BorderLayout.NORTH);

        JPanel f = new JPanel(new GridBagLayout());
        f.setOpaque(false);
        f.setBorder(BorderFactory.createEmptyBorder(18, 24, 8, 24));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 4, 0);
        EstiloUI.campo(url);
        EstiloUI.campo(clave);
        url.setPreferredSize(new Dimension(440, 38));
        clave.setPreferredSize(new Dimension(440, 38));
        url.setText(PedidosWeb.urlApi());
        clave.setText(PedidosWeb.claveApi());
        f.add(UiCaja.caption("DIRECCIÓN DE LA WEB (por ejemplo https://www.macocar.com.py)"), c);
        c.insets = new Insets(0, 0, 14, 0);
        f.add(url, c);
        c.insets = new Insets(0, 0, 4, 0);
        f.add(UiCaja.caption("CLAVE DEL SINCRONIZADOR (SYNC_API_KEY del servidor)"), c);
        c.insets = new Insets(0, 0, 10, 0);
        f.add(clave, c);
        resultado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        resultado.setForeground(EstiloUI.MUTED);
        f.add(resultado, c);
        add(f, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(6, 24, 16, 24));
        JButton probar = new JButton("Probar conexión");
        JButton guardar = new JButton("Guardar");
        JButton cerrar = new JButton("Cancelar");
        EstiloUI.botonSecundario(probar);
        EstiloUI.botonAccion(guardar);
        EstiloUI.botonSecundario(cerrar);
        probar.setPreferredSize(new Dimension(150, 40));
        guardar.setPreferredSize(new Dimension(110, 40));
        cerrar.setPreferredSize(new Dimension(110, 40));
        pie.add(probar);
        pie.add(cerrar);
        pie.add(guardar);
        add(pie, BorderLayout.SOUTH);

        probar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                probar();
            }
        });
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        guardar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                try {
                    PedidosWeb.guardarConexion(url.getText(), new String(clave.getPassword()));
                    PedidosWeb.sincronizarYa();
                    dispose();
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(PedidosWebConfig.this, "No se pudo guardar: " + ex.getMessage(), "Tienda online",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        });
        pack();
        setLocationRelativeTo(padre);
    }

    private void probar() {
        resultado.setForeground(EstiloUI.MUTED);
        resultado.setText("Probando…");
        final String u = url.getText(), k = new String(clave.getPassword());
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return PedidosWeb.probar(u, k);
            }

            @Override
            protected void done() {
                try {
                    String m = get();
                    resultado.setForeground(m.startsWith("OK") ? UiCaja.VERDE : UiCaja.ROJO);
                    resultado.setText("<html>" + m.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
                } catch (Exception e) {
                    resultado.setForeground(UiCaja.ROJO);
                    resultado.setText("No se pudo probar.");
                }
            }
        }.execute();
    }
}
