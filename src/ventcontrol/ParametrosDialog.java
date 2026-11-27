package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

/**
 * Pantalla de parámetros del sistema: datos de la empresa y logo, formato de moneda, impuestos, timbrado.
 * Lo que se guarda aquí lo usan el menú, los tickets y los reportes de todas las computadoras.
 */
final class ParametrosDialog extends JDialog {

    private static final int LOGO_MAX_PX = 500;
    private static final int LOGO_MAX_BYTES = 1500000;

    private final String usuario;
    private final Map<String, JTextField> campos = new LinkedHashMap<String, JTextField>();
    private final JComboBox comboDecimales = new JComboBox(new Object[]{"0", "1", "2", "3", "4"});
    private final JComboBox comboSucursales = new JComboBox(new Object[]{"NO", "SÍ"});
    private final JComboBox comboComisiones = new JComboBox(new Object[]{"NO", "SÍ"});
    private final JLabel vistaLogo = new JLabel("Sin logo", SwingConstants.CENTER);
    private final JLabel lblEstado = new JLabel(" ");
    private final JButton btnQuitarLogo = new JButton("Quitar logo");
    private byte[] logoNuevo;
    private boolean logoCambiado;
    private boolean guardado;

    /** Abre la pantalla; devuelve true si se guardaron cambios. */
    static boolean mostrar(Component padre, String usuario) {
        ParametrosDialog d = new ParametrosDialog(UiCaja.ventana(padre), usuario);
        d.setVisible(true);
        return d.guardado;
    }

    private ParametrosDialog(Window dueno, String usuario) {
        super(dueno, "Parámetros del sistema", ModalityType.APPLICATION_MODAL);
        this.usuario = usuario == null ? "" : usuario;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(EstiloUI.FONDO);
        add(UiCaja.cabecera("Parámetros del sistema", "Datos de la empresa, logo y configuraciones generales"), BorderLayout.NORTH);

        Parametros.recargar();
        JTabbedPane tabs = new JTabbedPane();
        for (Map.Entry<String, List<Parametros.Def>> g : Parametros.porGrupo().entrySet()) {
            tabs.addTab(g.getKey(), armarPestana(g.getKey(), g.getValue()));
        }
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(14, 20, 0, 20));
        centro.add(tabs, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 20, 16, 20));
        lblEstado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        lblEstado.setForeground(EstiloUI.MUTED);
        pie.add(lblEstado, BorderLayout.CENTER);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        botones.setOpaque(false);
        JButton cancelar = new JButton("Cancelar");
        EstiloUI.botonSecundario(cancelar);
        cancelar.setPreferredSize(new Dimension(110, 40));
        cancelar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        JButton guardar = new JButton("Guardar");
        EstiloUI.botonAccion(guardar);
        guardar.setPreferredSize(new Dimension(120, 40));
        guardar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                guardar();
            }
        });
        botones.add(cancelar);
        botones.add(guardar);
        pie.add(botones, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        getRootPane().setDefaultButton(guardar);

        mostrarLogoActual();
        setPreferredSize(new Dimension(860, 600));
        pack();
        setLocationRelativeTo(dueno);
    }

    private JPanel armarPestana(String grupo, List<Parametros.Def> defs) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(18, 22, 12, 22));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 4, 5, 10);
        c.anchor = GridBagConstraints.WEST;
        int fila = 0;
        for (Parametros.Def d : defs) {
            c.gridy = fila++;
            c.gridx = 0;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            JLabel l = new JLabel(d.etiqueta);
            l.setFont(EstiloUI.fuente(Font.BOLD, 12));
            l.setForeground(EstiloUI.TEXTO);
            l.setPreferredSize(new Dimension(210, 30));
            p.add(l, c);

            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            if (Parametros.MONEDA_DECIMALES.equals(d.clave)) {
                EstiloUI.combo(comboDecimales);
                comboDecimales.setPreferredSize(new Dimension(90, 34));
                comboDecimales.setSelectedItem(String.valueOf(Math.max(0, Math.min(4, Parametros.getInt(d.clave, 0)))));
                JPanel envuelto = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                envuelto.setOpaque(false);
                envuelto.add(comboDecimales);
                p.add(envuelto, c);
            } else if (Parametros.TALLER_COMISIONES.equals(d.clave)) {
                EstiloUI.combo(comboComisiones);
                comboComisiones.setPreferredSize(new Dimension(90, 34));
                comboComisiones.setSelectedItem("SI".equalsIgnoreCase(Parametros.getEmpresa(d.clave).trim())
                        || "SÍ".equalsIgnoreCase(Parametros.getEmpresa(d.clave).trim()) ? "SÍ" : "NO");
                JPanel envuelto = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
                envuelto.setOpaque(false);
                envuelto.add(comboComisiones);
                JLabel nota = new JLabel("Si es SÍ, cada empleado cobra un % de la mano de obra de las órdenes cobradas.");
                nota.setForeground(EstiloUI.MUTED);
                envuelto.add(nota);
                p.add(envuelto, c);
            } else if (Parametros.SUCURSALES_MANEJA.equals(d.clave)) {
                EstiloUI.combo(comboSucursales);
                comboSucursales.setPreferredSize(new Dimension(90, 34));
                comboSucursales.setSelectedItem("SI".equalsIgnoreCase(Parametros.getEmpresa(d.clave).trim())
                        || "SÍ".equalsIgnoreCase(Parametros.getEmpresa(d.clave).trim()) ? "SÍ" : "NO");
                JPanel envuelto = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
                envuelto.setOpaque(false);
                envuelto.add(comboSucursales);
                JButton admin = new JButton("Administrar sucursales…");
                EstiloUI.botonSecundario(admin);
                admin.setPreferredSize(new Dimension(200, 34));
                admin.addActionListener(new ActionListener() {
                    public void actionPerformed(ActionEvent e) {
                        if (!Sucursales.maneja()) {
                            JOptionPane.showMessageDialog(ParametrosDialog.this, "Primero elija SÍ, guarde y vuelva a abrir el sistema:\n"
                                    + "ahí se prepara la base de datos para varias sucursales.", "Sucursales", JOptionPane.INFORMATION_MESSAGE);
                            return;
                        }
                        SucursalesAdmin.mostrar(ParametrosDialog.this);
                    }
                });
                envuelto.add(admin);
                p.add(envuelto, c);
            } else {
                JTextField f = new JTextField(Parametros.getEmpresa(d.clave));
                EstiloUI.campo(f);
                f.setPreferredSize(new Dimension(300, 34));
                campos.put(d.clave, f);
                p.add(f, c);
            }
        }
        // empuja el formulario hacia arriba
        c.gridx = 0;
        c.gridy = fila;
        c.gridwidth = 2;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        JPanel relleno = new JPanel();
        relleno.setOpaque(false);
        p.add(relleno, c);
        if ("Sucursales".equals(grupo)) {
            c.gridx = 0;
            c.gridy = fila + 1;
            c.gridwidth = 2;
            c.weighty = 0;
            c.fill = GridBagConstraints.HORIZONTAL;
            JLabel n = new JLabel("<html><div style='width:560px'>Con <b>SÍ</b> cada sucursal tiene su propio stock, ventas, compras, caja, turnos y gastos; "
                    + "los clientes y proveedores son compartidos y las facturas se numeran por sucursal. Los datos que ya existen quedan en la "
                    + "sucursal \"Casa central\". Con <b>NO</b> el sistema funciona como una sola sucursal, igual que siempre.<br><br>"
                    + "El cambio se aplica al volver a abrir el sistema en todas las computadoras.</div></html>");
            n.setFont(EstiloUI.fuente(Font.PLAIN, 12));
            n.setForeground(EstiloUI.MUTED);
            p.add(n, c);
        }
        if ("Timbrado".equals(grupo)) {
            c.gridx = 0;
            c.gridy = fila + 1;
            c.gridwidth = 2;
            c.weighty = 0;
            c.fill = GridBagConstraints.HORIZONTAL;
            JLabel n = new JLabel("<html>Los datos del timbrado quedan guardados para usarlos en la numeración de las facturas.</html>");
            n.setFont(EstiloUI.fuente(Font.PLAIN, 11));
            n.setForeground(EstiloUI.MUTED);
            p.add(n, c);
        }
        if ("Empresa".equals(grupo)) {
            JPanel lado = new JPanel(new BorderLayout());
            lado.setOpaque(false);
            lado.setBorder(BorderFactory.createEmptyBorder(18, 0, 12, 22));
            lado.add(armarLogo(), BorderLayout.NORTH);
            JPanel fuera = new JPanel(new BorderLayout());
            fuera.setOpaque(false);
            fuera.add(p, BorderLayout.CENTER);
            fuera.add(lado, BorderLayout.EAST);
            return fuera;
        }
        return p;
    }

    private JPanel armarLogo() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EstiloUI.BORDE),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        JLabel t = UiCaja.caption("LOGO DE LA EMPRESA");
        p.add(t, BorderLayout.NORTH);
        vistaLogo.setPreferredSize(new Dimension(220, 150));
        vistaLogo.setHorizontalAlignment(SwingConstants.CENTER);
        vistaLogo.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        vistaLogo.setForeground(EstiloUI.MUTED);
        vistaLogo.setBorder(bordeZona(BORDE_ZONA));
        activarZonaDeSoltar();
        p.add(vistaLogo, BorderLayout.CENTER);

        JPanel b = new JPanel(new java.awt.GridLayout(0, 1, 0, 6));
        b.setOpaque(false);
        JButton elegir = new JButton("Elegir imagen…");
        EstiloUI.botonAccion(elegir);
        elegir.setPreferredSize(new Dimension(180, 36));
        elegir.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                elegirLogo();
            }
        });
        EstiloUI.botonSecundario(btnQuitarLogo);
        btnQuitarLogo.setPreferredSize(new Dimension(180, 36));
        btnQuitarLogo.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                logoNuevo = null;
                logoCambiado = true;
                mostrarLogoActual();
            }
        });
        b.add(elegir);
        b.add(btnQuitarLogo);
        JLabel nota = new JLabel("<html><div style='width:180px'>Se ve en el menú y en los reportes. PNG con fondo transparente queda mejor.</div></html>");
        nota.setFont(EstiloUI.fuente(Font.PLAIN, 11));
        nota.setForeground(EstiloUI.MUTED);
        nota.setPreferredSize(new Dimension(200, 44));
        JPanel sur = new JPanel(new BorderLayout(0, 6));
        sur.setOpaque(false);
        sur.add(b, BorderLayout.NORTH);
        sur.add(nota, BorderLayout.CENTER);
        p.add(sur, BorderLayout.SOUTH);
        p.setPreferredSize(new Dimension(250, 330));
        return p;
    }

    /** Muestra en la vista previa el logo pendiente de guardar o, si no se tocó, el guardado en la base. */
    private void mostrarLogoActual() {
        Image img = null;
        if (logoCambiado) {
            if (logoNuevo != null) {
                try {
                    img = ImageIO.read(new java.io.ByteArrayInputStream(logoNuevo));
                } catch (Exception e) {
                    img = null;
                }
            }
        } else {
            img = Parametros.logo();
        }
        if (img == null) {
            vistaLogo.setIcon(null);
            vistaLogo.setText("<html><div style='text-align:center'>Arrastre una imagen aquí<br>o haga clic para elegirla</div></html>");
            btnQuitarLogo.setEnabled(false);
        } else {
            vistaLogo.setText(null);
            vistaLogo.setIcon(new ImageIcon(Parametros.escalar(img, 200, 130)));
            btnQuitarLogo.setEnabled(true);
        }
    }

    /** Abre el selector de archivos de Windows (el mismo del Explorador) y carga la imagen elegida. */
    private void elegirLogo() {
        FileDialog fd = new FileDialog(this, "Elegir el logo de la empresa", FileDialog.LOAD);
        fd.setFile("*.png;*.jpg;*.jpeg;*.gif");
        fd.setFilenameFilter(new java.io.FilenameFilter() {
            public boolean accept(File dir, String name) {
                String n = name.toLowerCase();
                return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".gif");
            }
        });
        fd.setVisible(true);
        if (fd.getFile() == null) {
            return;
        }
        cargarLogoDesdeArchivo(new File(fd.getDirectory(), fd.getFile()));
    }

    /** Lee una imagen, la reduce y la deja lista para guardar (sirve tanto para el selector como para arrastrar y soltar). */
    private void cargarLogoDesdeArchivo(File f) {
        try {
            BufferedImage img = ImageIO.read(f);
            if (img == null) {
                avisarError("El archivo no es una imagen válida (use PNG, JPG o GIF).");
                return;
            }
            BufferedImage chica = Parametros.escalar(img, LOGO_MAX_PX, LOGO_MAX_PX);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(chica, "png", out);
            if (out.size() > LOGO_MAX_BYTES) {
                avisarError("La imagen es demasiado pesada. Use una más simple o más chica.");
                return;
            }
            logoNuevo = out.toByteArray();
            logoCambiado = true;
            mostrarLogoActual();
            lblEstado.setForeground(EstiloUI.MUTED);
            lblEstado.setText("Logo seleccionado. Se guarda al presionar Guardar.");
        } catch (Exception e) {
            avisarError("No se pudo leer la imagen: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    private static final java.awt.Color BORDE_ZONA = EstiloUI.BORDE;
    private static final java.awt.Color BORDE_ZONA_ACTIVA = EstiloUI.AZUL_VIVO;

    private javax.swing.border.Border bordeZona(java.awt.Color c) {
        return BorderFactory.createDashedBorder(c, 1.5f, 6, 4, true);
    }

    /** La vista previa es una zona para soltar archivos y, al hacer clic, abre el selector. */
    private void activarZonaDeSoltar() {
        vistaLogo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        vistaLogo.setToolTipText("Arrastre una imagen aquí o haga clic para elegirla");
        vistaLogo.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                elegirLogo();
            }
        });
        new java.awt.dnd.DropTarget(vistaLogo, java.awt.dnd.DnDConstants.ACTION_COPY, new java.awt.dnd.DropTargetAdapter() {
            private boolean aceptable(java.awt.dnd.DropTargetDragEvent e) {
                return e.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
            }

            @Override
            public void dragEnter(java.awt.dnd.DropTargetDragEvent e) {
                if (aceptable(e)) {
                    e.acceptDrag(java.awt.dnd.DnDConstants.ACTION_COPY);
                    vistaLogo.setBorder(bordeZona(BORDE_ZONA_ACTIVA));
                } else {
                    e.rejectDrag();
                }
            }

            @Override
            public void dragExit(java.awt.dnd.DropTargetEvent e) {
                vistaLogo.setBorder(bordeZona(BORDE_ZONA));
            }

            public void drop(java.awt.dnd.DropTargetDropEvent e) {
                vistaLogo.setBorder(bordeZona(BORDE_ZONA));
                try {
                    if (!e.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) {
                        e.rejectDrop();
                        return;
                    }
                    e.acceptDrop(java.awt.dnd.DnDConstants.ACTION_COPY);
                    java.util.List<?> archivos = (java.util.List<?>) e.getTransferable()
                            .getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
                    e.dropComplete(true);
                    if (!archivos.isEmpty()) {
                        cargarLogoDesdeArchivo((File) archivos.get(0));
                    }
                } catch (Exception ex) {
                    e.dropComplete(false);
                    avisarError("No se pudo recibir el archivo.");
                }
            }
        });
    }

    private void avisarError(String msg) {
        lblEstado.setForeground(EstiloUI.ROJO);
        lblEstado.setText(msg);
    }

    private String texto(String clave) {
        JTextField f = campos.get(clave);
        return f == null ? "" : f.getText().trim();
    }

    private String validar() {
        if (texto(Parametros.EMPRESA_NOMBRE).length() == 0) {
            return "Escriba el nombre de la empresa.";
        }
        String correo = texto(Parametros.EMPRESA_CORREO);
        if (correo.length() > 0 && correo.indexOf('@') < 1) {
            return "El correo electrónico no parece válido.";
        }
        String[] tasas = {Parametros.IVA_TASA1, Parametros.IVA_TASA2};
        for (int i = 0; i < tasas.length; i++) {
            try {
                double v = Double.parseDouble(texto(tasas[i]).replace(',', '.'));
                if (v < 0 || v > 100) {
                    return "El porcentaje de IVA debe estar entre 0 y 100.";
                }
            } catch (NumberFormatException e) {
                return "Escriba un número en " + Parametros.definicion(tasas[i]).etiqueta + ".";
            }
        }
        String[] enteros = {Parametros.VENTAS_DIAS_CREDITO, Parametros.STOCK_MINIMO};
        for (int i = 0; i < enteros.length; i++) {
            try {
                if (Integer.parseInt(texto(enteros[i])) < 0) {
                    return Parametros.definicion(enteros[i]).etiqueta + " no puede ser negativo.";
                }
            } catch (NumberFormatException e) {
                return "Escriba un número entero en " + Parametros.definicion(enteros[i]).etiqueta + ".";
            }
        }
        String[] fechas = {Parametros.TIMBRADO_DESDE, Parametros.TIMBRADO_HASTA};
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        sdf.setLenient(false);
        for (int i = 0; i < fechas.length; i++) {
            String v = texto(fechas[i]);
            if (v.length() > 0) {
                try {
                    sdf.parse(v);
                } catch (java.text.ParseException e) {
                    return "La fecha de \"" + Parametros.definicion(fechas[i]).etiqueta + "\" debe tener el formato dd/mm/aaaa.";
                }
            }
        }
        return null;
    }

    private void guardar() {
        String err = validar();
        if (err != null) {
            avisarError(err);
            return;
        }
        Map<String, String> valores = new LinkedHashMap<String, String>();
        for (String clave : Parametros.claves()) {
            if (Parametros.MONEDA_DECIMALES.equals(clave)) {
                valores.put(clave, String.valueOf(comboDecimales.getSelectedItem()));
            } else if (Parametros.TALLER_COMISIONES.equals(clave)) {
                valores.put(clave, "SÍ".equals(comboComisiones.getSelectedItem()) ? "SI" : "NO");
            } else if (Parametros.SUCURSALES_MANEJA.equals(clave)) {
                valores.put(clave, "SÍ".equals(comboSucursales.getSelectedItem()) ? "SI" : "NO");
            } else if (campos.containsKey(clave)) {
                valores.put(clave, texto(clave));
            }
        }
        try {
            boolean cambioSuc = !("SI".equals(valores.get(Parametros.SUCURSALES_MANEJA)) == Sucursales.maneja());
            Parametros.guardar(valores, logoCambiado, logoNuevo, usuario);
            guardado = true;
            JOptionPane.showMessageDialog(this, "Se guardaron los parámetros.\n"
                    + "Las otras computadoras los toman en el próximo minuto o al volver a abrir el sistema."
                    + (cambioSuc ? "\n\nCambió el manejo de sucursales: cierre y vuelva a abrir el sistema en todas las computadoras para aplicarlo." : ""),
                    "Parámetros del sistema", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (SQLException ex) {
            avisarError("No se pudo guardar: " + ex.getMessage());
        }
    }
}
