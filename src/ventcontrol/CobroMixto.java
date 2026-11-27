package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Cobro con varios medios: una lista de líneas (medio, cuenta bancaria si no es efectivo y monto) que tiene que sumar el
 * total. Se usa para una venta al contado y para la entrega de una venta a crédito.
 */
final class CobroMixto extends JDialog {

    private final long total;
    private final DecimalFormat fmt = new DecimalFormat("###,###");
    private final JPanel filas = new JPanel();
    private final List<Fila> lista = new ArrayList<Fila>();
    private final Map<String, List<BancoDb.Cuenta>> cuentasPorMedio = new HashMap<String, List<BancoDb.Cuenta>>();
    private final JLabel lblCargado = new JLabel(" ");
    private final JLabel lblFalta = new JLabel(" ");
    private final JLabel lblAviso = new JLabel(" ");
    private JButton btnConfirmar;
    private List<MediosCobro.Parte> resultado;

    /** Devuelve las partes del cobro, o null si el cajero cancela. */
    static List<MediosCobro.Parte> pedir(Window dueno, long total, String titulo, String subtitulo) {
        CobroMixto d = new CobroMixto(dueno, total, titulo, subtitulo);
        d.setVisible(true);
        return d.resultado;
    }

    /** Una línea de la lista. */
    private final class Fila {
        final JPanel panel = new JPanel(new GridBagLayout());
        final JComboBox medio = new JComboBox(TurnoCaja.MEDIOS);
        final JComboBox cuenta = new JComboBox();
        final JTextField monto = UiCaja.campoMonto();
        final JButton resto = new JButton("Resto");
        final JButton quitar = new JButton("✕");

        Fila() {
            panel.setOpaque(false);
            EstiloUI.combo(medio);
            EstiloUI.combo(cuenta);
            monto.setFont(EstiloUI.fuente(Font.BOLD, 16));
            monto.setPreferredSize(new Dimension(150, 40));
            medio.setPreferredSize(new Dimension(140, 40));
            cuenta.setPreferredSize(new Dimension(230, 40));
            EstiloUI.botonSecundario(resto);
            EstiloUI.botonSecundario(quitar);
            resto.setPreferredSize(new Dimension(70, 40));
            resto.setFocusable(false);
            resto.setToolTipText("Completa esta línea con lo que falta para llegar al total");
            quitar.setPreferredSize(new Dimension(44, 40));
            quitar.setFocusable(false);
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(0, 0, 0, 8);
            c.gridy = 0;
            c.gridx = 0;
            panel.add(medio, c);
            c.gridx = 1;
            panel.add(cuenta, c);
            c.gridx = 2;
            panel.add(monto, c);
            c.gridx = 3;
            panel.add(resto, c);
            c.gridx = 4;
            c.insets = new Insets(0, 0, 0, 0);
            panel.add(quitar, c);
            panel.setAlignmentX(0f);
            panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        }

        String medioElegido() {
            return (String) medio.getSelectedItem();
        }

        boolean esEfectivo() {
            return TurnoCaja.EFECTIVO.equals(medioElegido());
        }

        long importe() {
            return UiCaja.valor(monto);
        }
    }

    private CobroMixto(Window dueno, long total, String titulo, String subtitulo) {
        super(dueno, "Cobro con varios medios", ModalityType.APPLICATION_MODAL);
        this.total = total;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().putClientProperty(EstiloForm.OMITIR, Boolean.TRUE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera(titulo, subtitulo), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel();
        cuerpo.setOpaque(false);
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBorder(BorderFactory.createEmptyBorder(16, 24, 6, 24));

        JPanel grande = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new java.awt.GradientPaint(0, 0, EstiloUI.NAVY, getWidth(), getHeight(), new Color(0, 88, 134)));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.dispose();
            }
        };
        grande.setOpaque(false);
        grande.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));
        grande.setAlignmentX(0f);
        grande.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        JLabel t1 = new JLabel("TOTAL A COBRAR");
        t1.setFont(EstiloUI.fuente(Font.BOLD, 12));
        t1.setForeground(new Color(150, 200, 230));
        JLabel t2 = new JLabel("Gs. " + fmt.format(total));
        t2.setFont(EstiloUI.fuente(Font.BOLD, 30));
        t2.setForeground(Color.WHITE);
        grande.add(t1, BorderLayout.NORTH);
        grande.add(t2, BorderLayout.CENTER);
        cuerpo.add(grande);
        cuerpo.add(Box.createVerticalStrut(14));

        JPanel enc = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        enc.setOpaque(false);
        enc.setAlignmentX(0f);
        enc.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        JLabel c1 = UiCaja.caption("MEDIO");
        c1.setPreferredSize(new Dimension(148, 18));
        enc.add(c1);
        JLabel c2 = UiCaja.caption("CUENTA EN LA QUE ENTRA");
        c2.setPreferredSize(new Dimension(238, 18));
        enc.add(c2);
        enc.add(UiCaja.caption("MONTO (Gs.)"));
        cuerpo.add(enc);
        cuerpo.add(Box.createVerticalStrut(4));

        filas.setOpaque(false);
        filas.setLayout(new BoxLayout(filas, BoxLayout.Y_AXIS));
        filas.setAlignmentX(0f);
        JScrollPane sp = new JScrollPane(filas);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setAlignmentX(0f);
        sp.setPreferredSize(new Dimension(680, 190));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        cuerpo.add(sp);
        cuerpo.add(Box.createVerticalStrut(6));

        JButton agregar = new JButton("+ Agregar otro medio");
        EstiloUI.botonSecundario(agregar);
        agregar.setPreferredSize(new Dimension(190, 36));
        agregar.setAlignmentX(0f);
        agregar.setFocusable(false);
        cuerpo.add(agregar);
        cuerpo.add(Box.createVerticalStrut(12));

        JPanel sumas = new JPanel(new GridBagLayout());
        sumas.setOpaque(false);
        sumas.setAlignmentX(0f);
        sumas.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        lblCargado.setFont(EstiloUI.fuente(Font.BOLD, 15));
        lblFalta.setFont(EstiloUI.fuente(Font.BOLD, 20));
        GridBagConstraints cs = new GridBagConstraints();
        cs.anchor = GridBagConstraints.WEST;
        cs.weightx = 1;
        cs.gridy = 0;
        cs.gridx = 0;
        sumas.add(lblCargado, cs);
        cs.gridx = 1;
        cs.anchor = GridBagConstraints.EAST;
        sumas.add(lblFalta, cs);
        cuerpo.add(sumas);
        lblAviso.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        lblAviso.setForeground(UiCaja.ROJO);
        lblAviso.setAlignmentX(0f);
        cuerpo.add(lblAviso);
        add(cuerpo, BorderLayout.CENTER);

        JButton cancelar = new JButton("Cancelar (Esc)");
        EstiloUI.botonSecundario(cancelar);
        cancelar.setPreferredSize(new Dimension(140, 44));
        btnConfirmar = new JButton("Confirmar cobro (Enter)");
        EstiloUI.botonAccion(btnConfirmar);
        btnConfirmar.setPreferredSize(new Dimension(220, 44));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 20, 18, 24));
        pie.add(cancelar);
        pie.add(btnConfirmar);
        add(pie, BorderLayout.SOUTH);

        cancelar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        btnConfirmar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                confirmar();
            }
        });
        agregar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                nuevaFila(TurnoCaja.EFECTIVO, true);
            }
        });
        getRootPane().setDefaultButton(btnConfirmar);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "cancelar");
        getRootPane().getActionMap().put("cancelar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });

        // arranca con dos líneas: efectivo y transferencia (lo más común); la segunda ya trae lo que falta
        nuevaFila(TurnoCaja.EFECTIVO, false);
        nuevaFila(TurnoCaja.TRANSFERENCIA, false);
        actualizar();
        pack();
        setResizable(false);
        setLocationRelativeTo(dueno);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                SwingUtilities.invokeLater(new Runnable() {
                    public void run() {
                        if (!lista.isEmpty()) {
                            lista.get(0).monto.requestFocusInWindow();
                        }
                    }
                });
            }
        });
    }

    private long cargado() {
        long s = 0;
        for (Fila f : lista) {
            s += f.importe();
        }
        return s;
    }

    private long faltaSin(Fila excluida) {
        long s = 0;
        for (Fila f : lista) {
            if (f != excluida) {
                s += f.importe();
            }
        }
        return total - s;
    }

    private void nuevaFila(String medioInicial, boolean completar) {
        final Fila f = new Fila();
        f.medio.setSelectedItem(medioInicial);
        lista.add(f);
        filas.add(f.panel);
        filas.add(Box.createVerticalStrut(6));
        cargarCuentas(f);
        if (completar) {
            long falta = total - cargado();
            if (falta > 0) {
                f.monto.setText(fmt.format(falta));
            }
        }
        f.medio.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cargarCuentas(f);
                actualizar();
            }
        });
        f.monto.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                actualizar();
            }

            public void removeUpdate(DocumentEvent e) {
                actualizar();
            }

            public void changedUpdate(DocumentEvent e) {
                actualizar();
            }
        });
        f.resto.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                long falta = faltaSin(f);
                f.monto.setText(falta > 0 ? fmt.format(falta) : "");
                f.monto.requestFocusInWindow();
            }
        });
        f.quitar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (lista.size() <= 1) {
                    f.monto.setText("");
                    return;
                }
                int i = lista.indexOf(f);
                lista.remove(f);
                int pos = filas.getComponentZOrder(f.panel);
                filas.remove(f.panel);
                if (pos < filas.getComponentCount()) {
                    filas.remove(pos); // el espacio que seguía a la línea
                }
                filas.revalidate();
                filas.repaint();
                actualizar();
            }
        });
        filas.revalidate();
        filas.repaint();
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                f.monto.requestFocusInWindow();
                f.monto.selectAll();
            }
        });
        actualizar();
    }

    private void cargarCuentas(Fila f) {
        String m = f.medioElegido();
        f.cuenta.removeAllItems();
        if (TurnoCaja.EFECTIVO.equals(m)) {
            f.cuenta.setEnabled(false);
            f.cuenta.addItem("— no aplica —");
            return;
        }
        List<BancoDb.Cuenta> cs = cuentasPorMedio.get(m);
        if (cs == null) {
            cs = BancoDb.cuentasParaCobrar(m);
            if (cs != null) {
                cuentasPorMedio.put(m, cs);
            }
        }
        if (cs == null || cs.isEmpty()) {
            f.cuenta.setEnabled(false);
            f.cuenta.addItem(cs == null ? "(no se pudieron leer las cuentas)" : "(no hay cuentas cargadas)");
            return;
        }
        f.cuenta.setEnabled(true);
        for (BancoDb.Cuenta c : cs) {
            f.cuenta.addItem(c);
        }
    }

    private void actualizar() {
        long c = cargado();
        long falta = total - c;
        lblCargado.setText("Cargado: Gs. " + fmt.format(c));
        if (falta > 0) {
            lblFalta.setText("FALTAN Gs. " + fmt.format(falta));
            lblFalta.setForeground(UiCaja.ROJO);
        } else if (falta < 0) {
            lblFalta.setText("SOBRAN Gs. " + fmt.format(-falta));
            lblFalta.setForeground(UiCaja.NARANJA);
        } else {
            lblFalta.setText("✓ Completo");
            lblFalta.setForeground(UiCaja.VERDE);
        }
        lblAviso.setText(" ");
    }

    private void confirmar() {
        List<MediosCobro.Parte> partes = new ArrayList<MediosCobro.Parte>();
        for (Fila f : lista) {
            long m = f.importe();
            if (m <= 0) {
                continue;
            }
            Integer cuentaId = null;
            if (!f.esEfectivo()) {
                Object sel = f.cuenta.getSelectedItem();
                if (!(sel instanceof BancoDb.Cuenta)) {
                    aviso("Elija la cuenta bancaria de la línea de " + f.medioElegido() + ".\nSi no hay ninguna, el administrador la crea en Arqueo y cierre de caja > Banco.");
                    return;
                }
                cuentaId = Integer.valueOf(((BancoDb.Cuenta) sel).id);
            }
            partes.add(new MediosCobro.Parte(f.medioElegido(), cuentaId, m));
        }
        long suma = 0;
        for (MediosCobro.Parte p : partes) {
            suma += p.monto;
        }
        if (partes.isEmpty()) {
            aviso("Cargue el monto de cada medio de pago.");
            return;
        }
        if (suma != total) {
            long dif = total - suma;
            aviso(dif > 0 ? "Todavía faltan Gs. " + fmt.format(dif) + " para llegar al total." : "Se cargaron Gs. " + fmt.format(-dif) + " de más.");
            return;
        }
        for (MediosCobro.Parte p : partes) {
            if (p.cuentaId != null) {
                BancoDb.recordar(p.medio, p.cuentaId.intValue());
            }
        }
        resultado = partes;
        dispose();
    }

    private void aviso(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Cobro con varios medios", JOptionPane.WARNING_MESSAGE);
    }
}
