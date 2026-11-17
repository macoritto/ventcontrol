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
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Elección de la sucursal de trabajo: al iniciar sesión (si el usuario puede usar más de una) y desde "Cambiar de sucursal".
 * Los administradores y los usuarios sin sucursal asignada también pueden elegir "Todas las sucursales" (solo consulta).
 */
final class SucursalSelector extends JDialog {

    private static final class Opcion {

        final int id;
        final String texto;

        Opcion(int id, String texto) {
            this.id = id;
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    private final JComboBox combo = new JComboBox();
    private boolean aceptado;

    private SucursalSelector(Window dueno, List<Opcion> opciones, int preseleccion, boolean alIniciar) {
        super(dueno, "Sucursal", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(EstiloUI.FONDO);
        add(UiCaja.cabecera(alIniciar ? "¿En qué sucursal va a trabajar?" : "Cambiar de sucursal",
                "Ventas, compras, caja y stock se registran en la sucursal elegida"), BorderLayout.NORTH);

        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(20, 26, 8, 26));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 0, 4, 0);
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        JLabel l = UiCaja.caption("SUCURSAL");
        p.add(l, c);
        c.gridy = 1;
        for (Opcion o : opciones) {
            combo.addItem(o);
            if (o.id == preseleccion) {
                combo.setSelectedItem(o);
            }
        }
        EstiloUI.combo(combo);
        combo.setPreferredSize(new Dimension(380, 38));
        p.add(combo, c);
        c.gridy = 2;
        JLabel nota = new JLabel("<html><div style='width:360px'>\"Todas las sucursales\" muestra los datos reunidos de todas y es solo de consulta: "
                + "para registrar ventas, compras o movimientos de caja elija una sucursal.</div></html>");
        nota.setFont(EstiloUI.fuente(Font.PLAIN, 11));
        nota.setForeground(EstiloUI.MUTED);
        boolean hayTodas = false;
        for (Opcion o : opciones) {
            hayTodas |= o.id == 0;
        }
        if (hayTodas) {
            p.add(nota, c);
        }
        add(p, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(10, 20, 16, 20));
        if (!alIniciar) {
            JButton cancelar = new JButton("Cancelar");
            EstiloUI.botonSecundario(cancelar);
            cancelar.setPreferredSize(new Dimension(110, 40));
            cancelar.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    dispose();
                }
            });
            pie.add(cancelar);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        }
        JButton ok = new JButton(alIniciar ? "Entrar" : "Cambiar");
        EstiloUI.botonAccion(ok);
        ok.setPreferredSize(new Dimension(120, 40));
        ok.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                aceptado = true;
                dispose();
            }
        });
        pie.add(ok);
        add(pie, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);
        pack();
        setLocationRelativeTo(dueno);
    }

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(SucursalSelector.class);
    }

    private static String clavePref(int usuarioId) {
        return "sucursal." + usuarioId + "@" + claseConectar.ConfigConexion.actual().host + "/" + claseConectar.ConfigConexion.actual().base;
    }

    /**
     * Pide la sucursal y la deja activa. Al iniciar sesión, si solo hay una opción la usa sin preguntar.
     * Devuelve false si el usuario canceló (solo ocurre con alIniciar = false).
     */
    static boolean elegir(Window dueno, int usuarioId, boolean alIniciar) {
        List<Opcion> opciones = new ArrayList<Opcion>();
        for (Sucursales.Suc s : Sucursales.permitidas(usuarioId)) {
            opciones.add(new Opcion(s.id, s.nombre));
        }
        if (Sucursales.puedeConsolidar(usuarioId)) {
            opciones.add(new Opcion(0, "Todas las sucursales (solo consulta)"));
        }
        if (opciones.isEmpty()) {
            Sucursales.fijarActual(1);
            return true;
        }
        int ultima = alIniciar ? prefs().getInt(clavePref(usuarioId), -1) : Sucursales.actual();
        int pre = opciones.get(0).id;
        for (Opcion o : opciones) {
            if (o.id == ultima) {
                pre = o.id;
            }
        }
        if (alIniciar && opciones.size() == 1) {
            Sucursales.fijarActual(opciones.get(0).id);
            return true;
        }
        SucursalSelector d = new SucursalSelector(dueno, opciones, pre, alIniciar);
        d.setVisible(true);
        Opcion o = (Opcion) d.combo.getSelectedItem();
        if (!d.aceptado || o == null) {
            if (alIniciar) {
                Sucursales.fijarActual(pre);
                return true;
            }
            return false;
        }
        Sucursales.fijarActual(o.id);
        try {
            prefs().putInt(clavePref(usuarioId), o.id);
        } catch (Exception e) {
            // no se pudo recordar la elección
        }
        return true;
    }
}
