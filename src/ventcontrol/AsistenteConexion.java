package ventcontrol;

import claseConectar.ConfigConexion;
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
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.ButtonGroup;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/**
 * Asistente de conexión: pide los datos del servidor PostgreSQL, los prueba, crea la base y las tablas si faltan y guarda la
 * configuración. Se abre solo la primera vez (o cuando la base no responde) y con el acceso directo "Configurar conexión".
 */
final class AsistenteConexion extends JDialog {

    private final JTextField host = new JTextField();
    private final JTextField puerto = new JTextField();
    private final JTextField base = new JTextField();
    private final JTextField usuario = new JTextField();
    private final JPasswordField clave = new JPasswordField();
    private final JTextField adminUsuario = new JTextField("admin");
    private final JPasswordField adminClave = new JPasswordField();
    private final JCheckBox crear = new JCheckBox("Crear la base de datos y las tablas si no existen", true);
    private final JTextArea registro = new JTextArea();
    private final JButton btnProbar = new JButton("Probar conexión");
    private final JButton btnGuardar = new JButton("Guardar y continuar");
    private final JButton btnCancelar = new JButton("Cancelar");
    private final JRadioButton rbServidor = new JRadioButton("Esta PC es el servidor (la base de datos está en esta PC)");
    private final JRadioButton rbCliente = new JRadioButton("Esta PC se conecta a un servidor de la red (la base está en otra PC)");
    private final JLabel infoModo = new JLabel();
    private final JLabel adminTitulo = new JLabel("Administrador inicial (solo se usa si la base todavía no tiene usuarios)");
    private final JLabel adminUsuarioEt = new JLabel("Usuario administrador");
    private final JLabel adminClaveEt = new JLabel("Contraseña (mín. 4)");
    private boolean aceptado;
    private boolean ocupado;
    private volatile boolean modoCliente;

    private static boolean esLocal(String h) {
        String x = h == null ? "" : h.trim().toLowerCase();
        return x.length() == 0 || x.equals("localhost") || x.equals("127.0.0.1") || x.equals("::1");
    }

    /** Direcciones IP de esta PC en la red, para anotarlas y escribirlas en las demás PC. */
    static String direccionesDeEstaPc() {
        StringBuilder sb = new StringBuilder();
        try {
            java.util.Enumeration<java.net.NetworkInterface> ifs = java.net.NetworkInterface.getNetworkInterfaces();
            while (ifs != null && ifs.hasMoreElements()) {
                java.net.NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }
                java.util.Enumeration<java.net.InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    java.net.InetAddress a = as.nextElement();
                    if (a instanceof java.net.Inet4Address && !a.isLinkLocalAddress()) {
                        if (sb.length() > 0) {
                            sb.append(", ");
                        }
                        sb.append(a.getHostAddress());
                    }
                }
            }
        } catch (Exception e) {
            // sin red: se devuelve vacío
        }
        return sb.toString();
    }

    /** Ajusta los campos al modo elegido: servidor (esta PC) o cliente (otra PC). */
    private void aplicarModo(boolean alUsuario) {
        boolean servidor = rbServidor.isSelected();
        modoCliente = !servidor;
        if (servidor) {
            if (alUsuario || !esLocal(host.getText())) {
                host.setText("localhost");
            }
            host.setEditable(false);
            crear.setEnabled(true);
            String ips = direccionesDeEstaPc();
            infoModo.setText("<html>Aquí se guarda la base de datos. Para conectar las demás PC use como servidor: <b>"
                    + (ips.length() == 0 ? "(la IP de esta PC)" : ips) + "</b> y el puerto " + (puerto.getText().trim().length() == 0 ? "5432" : puerto.getText().trim())
                    + ".<br>PostgreSQL debe aceptar conexiones de la red y el puerto estar abierto en el Firewall.</html>");
        } else {
            if (alUsuario && esLocal(host.getText())) {
                host.setText("");
            }
            host.setEditable(true);
            crear.setSelected(false);
            crear.setEnabled(false);
            infoModo.setText("<html>Escriba la IP o el nombre de la PC servidora (por ejemplo 192.168.1.10). Las tablas y el administrador se crean "
                    + "en el servidor: abra VentControl primero allí.</html>");
        }
        adminTitulo.setVisible(servidor);
        adminUsuarioEt.setVisible(servidor);
        adminClaveEt.setVisible(servidor);
        adminUsuario.setVisible(servidor);
        adminClave.setVisible(servidor);
        if (alUsuario) {
            host.requestFocusInWindow();
        }
    }

    /**
     * Garantiza que haya una conexión válida antes de abrir el programa.
     *
     * @param forzar abre el asistente aunque la conexión actual funcione
     * @return false si el usuario cancela
     */
    static boolean asegurar(boolean forzar) {
        ConfigConexion c = ConfigConexion.actual();
        if (!forzar && ConfigConexion.existe()) {
            EsquemaBase.Estado e = EsquemaBase.diagnosticar(c);
            if (e.servidor && e.baseExiste && e.tablasBase) {
                return true;
            }
        }
        AsistenteConexion a = new AsistenteConexion(null, c);
        a.setVisible(true);
        return a.aceptado;
    }

    private AsistenteConexion(Window dueno, ConfigConexion c) {
        super(dueno, "Conexión a la base de datos", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().putClientProperty(EstiloForm.OMITIR, Boolean.TRUE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        add(UiCaja.cabecera("Conexión a la base de datos", "Indique el servidor PostgreSQL donde se guardan los datos del sistema"), BorderLayout.NORTH);

        host.setText(c.host);
        puerto.setText("" + c.puerto);
        base.setText(c.base);
        usuario.setText(c.usuario);
        clave.setText(c.clave);

        JPanel f = new JPanel(new GridBagLayout());
        f.setOpaque(false);
        f.setBorder(BorderFactory.createEmptyBorder(16, 22, 6, 22));
        int fila = 0;
        ButtonGroup grupo = new ButtonGroup();
        grupo.add(rbServidor);
        grupo.add(rbCliente);
        rbServidor.setSelected(esLocal(c.host));
        rbCliente.setSelected(!esLocal(c.host));
        GridBagConstraints gm = new GridBagConstraints();
        gm.gridx = 0;
        gm.gridwidth = 2;
        gm.anchor = GridBagConstraints.WEST;
        gm.fill = GridBagConstraints.HORIZONTAL;
        gm.weightx = 1;
        gm.insets = new Insets(2, 0, 2, 0);
        for (JRadioButton rb : new JRadioButton[]{rbServidor, rbCliente}) {
            rb.setOpaque(false);
            rb.setFont(EstiloUI.fuente(Font.BOLD, 12));
            rb.setForeground(EstiloUI.TEXTO);
            gm.gridy = fila++;
            f.add(rb, gm);
            rb.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    aplicarModo(true);
                }
            });
        }
        infoModo.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        infoModo.setForeground(EstiloUI.TEXTO);
        gm.gridy = fila++;
        gm.insets = new Insets(4, 4, 10, 0);
        f.add(infoModo, gm);
        fila = campo(f, fila, "Servidor (nombre o IP)", host, "Si el servidor es esta misma PC, use localhost; en las demás PC, la IP del servidor");
        fila = campo(f, fila, "Puerto", puerto, "PostgreSQL usa 5432 por defecto");
        fila = campo(f, fila, "Base de datos", base, null);
        fila = campo(f, fila, "Usuario", usuario, null);
        fila = campo(f, fila, "Contraseña", clave, null);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = fila++;
        g.gridwidth = 2;
        g.anchor = GridBagConstraints.WEST;
        g.insets = new Insets(10, 0, 4, 0);
        crear.setOpaque(false);
        crear.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        f.add(crear, g);
        adminTitulo.setFont(EstiloUI.fuente(Font.BOLD, 12));
        adminTitulo.setForeground(EstiloUI.TEXTO);
        g.gridy = fila++;
        g.insets = new Insets(12, 0, 2, 0);
        f.add(adminTitulo, g);
        fila = campo(f, fila, adminUsuarioEt, adminUsuario, null);
        fila = campo(f, fila, adminClaveEt, adminClave, null);

        registro.setEditable(false);
        registro.setLineWrap(true);
        registro.setWrapStyleWord(true);
        registro.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        registro.setForeground(EstiloUI.TEXTO);
        registro.setBackground(Color.WHITE);
        registro.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        JScrollPane sp = new JScrollPane(registro);
        sp.setBorder(BorderFactory.createLineBorder(EstiloUI.BORDE));
        sp.setPreferredSize(new Dimension(520, 120));
        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.setOpaque(false);
        centro.add(f, BorderLayout.NORTH);
        JPanel abajoLog = new JPanel(new BorderLayout());
        abajoLog.setOpaque(false);
        abajoLog.setBorder(BorderFactory.createEmptyBorder(0, 22, 0, 22));
        abajoLog.add(sp, BorderLayout.CENTER);
        centro.add(abajoLog, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(10, 22, 16, 22));
        EstiloUI.botonSecundario(btnProbar);
        btnProbar.setPreferredSize(new Dimension(150, 40));
        EstiloUI.botonAccion(btnGuardar);
        btnGuardar.setPreferredSize(new Dimension(180, 40));
        EstiloUI.botonSecundario(btnCancelar);
        btnCancelar.setPreferredSize(new Dimension(110, 40));
        pie.add(btnProbar);
        pie.add(btnGuardar);
        pie.add(btnCancelar);
        add(pie, BorderLayout.SOUTH);

        btnProbar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ejecutar(false);
            }
        });
        btnGuardar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ejecutar(true);
            }
        });
        btnCancelar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        aplicarModo(false);
        getRootPane().setDefaultButton(btnGuardar);
        setPreferredSize(new Dimension(640, 780));
        pack();
        setLocationRelativeTo(dueno);
        setResizable(false);
    }

    private int campo(JPanel p, int fila, String etiqueta, JTextField campo, String ayuda) {
        return campo(p, fila, new JLabel(etiqueta), campo, ayuda);
    }

    private int campo(JPanel p, int fila, JLabel l, JTextField campo, String ayuda) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = fila;
        g.anchor = GridBagConstraints.WEST;
        g.insets = new Insets(5, 0, 5, 12);
        l.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        l.setForeground(EstiloUI.TEXTO);
        l.setPreferredSize(new Dimension(150, 20));
        p.add(l, g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(5, 0, 5, 0);
        EstiloUI.campo(campo);
        campo.setPreferredSize(new Dimension(300, 34));
        if (ayuda != null) {
            campo.setToolTipText(ayuda);
        }
        p.add(campo, g);
        return fila + 1;
    }

    private void anotar(String texto) {
        registro.append(texto + "\n");
        registro.setCaretPosition(registro.getDocument().getLength());
    }

    private ConfigConexion leerCampos() {
        ConfigConexion c = new ConfigConexion();
        c.host = host.getText().trim();
        c.base = base.getText().trim();
        c.usuario = usuario.getText().trim();
        c.clave = new String(clave.getPassword());
        try {
            c.puerto = Integer.parseInt(puerto.getText().trim());
        } catch (NumberFormatException e) {
            c.puerto = -1;
        }
        return c;
    }

    private void ocupar(boolean si) {
        ocupado = si;
        btnProbar.setEnabled(!si);
        btnGuardar.setEnabled(!si);
        btnCancelar.setEnabled(!si);
        setCursor(si ? java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR) : java.awt.Cursor.getDefaultCursor());
    }

    private void ejecutar(final boolean guardar) {
        if (ocupado) {
            return;
        }
        final ConfigConexion c = leerCampos();
        String falta = c.host.length() == 0 ? "Escriba el servidor." : c.puerto <= 0 || c.puerto > 65535 ? "El puerto debe ser un número entre 1 y 65535."
                : c.base.length() == 0 ? "Escriba el nombre de la base de datos." : c.usuario.length() == 0 ? "Escriba el usuario." : null;
        if (falta != null) {
            registro.setText("");
            anotar("✖ " + falta);
            return;
        }
        final boolean crearBase = crear.isSelected();
        final String adminU = adminUsuario.getText().trim();
        final String adminC = new String(adminClave.getPassword());
        registro.setText("");
        ocupar(true);
        new Trabajo(c, guardar, crearBase, adminU, adminC).execute();
    }

    /** Lo que hace el botón, fuera del hilo de pantalla. {@code w} recibe los mensajes de avance. */
    private boolean proceso(ConfigConexion c, boolean guardar, boolean crearBase, String adminU, String adminC, Trabajo av) {
        av.decir("Conectando con " + c.host + ":" + c.puerto + " …");
        EsquemaBase.Estado e = EsquemaBase.diagnosticar(c);
        if (!e.servidor) {
            av.decir("✖ No se pudo conectar: " + e.error);
            av.decir("Revise el servidor, el puerto, el usuario y la contraseña, y que PostgreSQL esté encendido y acepte conexiones de esta PC.");
            if (!esLocal(c.host)) {
                av.decir("Si el servidor es otra PC: compruebe que esté encendida y en la misma red, que PostgreSQL tenga habilitada la red "
                        + "(listen_addresses y pg_hba.conf) y que el Firewall de Windows del servidor permita el puerto " + c.puerto + ".");
            } else {
                av.decir("Si el servidor está en otra PC, elija arriba \"Esta PC se conecta a un servidor de la red\" y escriba su IP.");
            }
            return false;
        }
        av.decir("✔ El servidor responde.");
        if (e.baseExiste) {
            av.decir("✔ La base \"" + c.base + "\" existe.");
            av.decir(e.tablasBase ? "✔ Las tablas del sistema están creadas." : "• Faltan las tablas del sistema.");
        } else {
            av.decir("• La base \"" + c.base + "\" todavía no existe.");
        }
        if (!guardar) {
            if ((!e.baseExiste || !e.tablasBase) && crearBase) {
                av.decir("Al pulsar \"Guardar y continuar\" se " + (e.baseExiste ? "crearán las tablas." : "creará la base y sus tablas."));
            } else if (!e.baseExiste || !e.tablasBase) {
                av.decir(modoCliente ? "✖ El servidor no tiene la base \"" + c.base + "\" lista con sus tablas. Abra VentControl primero en la PC servidora (modo servidor) para crearla." : "✖ Marque \"Crear la base de datos y las tablas\" para que el asistente las cree.");
                return false;
            }
            return true;
        }
        try {
            if (!e.baseExiste) {
                if (!crearBase) {
                    av.decir(modoCliente ? "✖ El servidor no tiene la base \"" + c.base + "\" lista con sus tablas. Abra VentControl primero en la PC servidora (modo servidor) para crearla." : "✖ La base no existe. Marque \"Crear la base de datos y las tablas\" o cree la base a mano.");
                    return false;
                }
                av.decir("Creando la base \"" + c.base + "\" …");
                EsquemaBase.crearBase(c);
                av.decir("✔ Base creada.");
            }
            ConfigConexion.fijar(c);
            c.guardar();
            av.decir("✔ Datos de conexión guardados.");
            if (!e.tablasBase) {
                if (!crearBase) {
                    av.decir(modoCliente ? "✖ El servidor no tiene la base \"" + c.base + "\" lista con sus tablas. Abra VentControl primero en la PC servidora (modo servidor) para crearla." : "✖ Faltan tablas. Marque \"Crear la base de datos y las tablas\".");
                    return false;
                }
                av.decir("Creando las tablas …");
                List<String> avisos = new ArrayList<String>();
                Connection cn = c.abrir();
                int[] r;
                try {
                    r = EsquemaBase.instalarEstructura(cn, avisos);
                } finally {
                    cn.close();
                }
                if (r == null) {
                    av.decir("✖ No se encontró el archivo de estructura (sql\\esquema_base.sql). Sin él no se pueden crear las tablas base.");
                    return false;
                }
                av.decir("✔ Estructura base: " + r[0] + " sentencias aplicadas" + (r[1] > 0 ? ", " + r[1] + " ya existían" : "")
                        + (r[2] > 0 ? ", " + r[2] + " con error" : "") + ".");
                for (String s : avisos) {
                    av.decir("   ! " + s);
                }
            }
            av.decir("Preparando módulos …");
            String err = EsquemaBase.prepararModulos();
            if (err.length() > 0) {
                av.decir("   ! " + err);
            }
            EsquemaBase.Estado fin = EsquemaBase.diagnosticar(c);
            if (!fin.tablasBase) {
                av.decir("✖ Siguen faltando tablas base (venta, detventa, producto, usuario). Revise el archivo de estructura.");
                return false;
            }
            if (!fin.hayUsuarios) {
                if (adminU.length() == 0 || adminC.length() < 4) {
                    av.decir("✖ La base no tiene usuarios: escriba un usuario y una contraseña (mínimo 4 caracteres) para el administrador.");
                    return false;
                }
                SeguridadDb.crearUsuario(adminU, adminC, "", SeguridadDb.ROL_ADMIN, "Activo", "asistente");
                av.decir("✔ Administrador \"" + adminU + "\" creado.");
            }
            av.decir("✔ Todo listo.");
            return true;
        } catch (Exception ex) {
            av.decir("✖ " + EsquemaBase.mensaje(ex));
            return false;
        }
    }

    /** Trabajo en segundo plano: los mensajes de avance llegan al registro desde el hilo de pantalla. */
    private final class Trabajo extends SwingWorker<Boolean, String> {

        private final ConfigConexion c;
        private final boolean guardar;
        private final boolean crearBase;
        private final String adminU;
        private final String adminC;

        Trabajo(ConfigConexion c, boolean guardar, boolean crearBase, String adminU, String adminC) {
            this.c = c;
            this.guardar = guardar;
            this.crearBase = crearBase;
            this.adminU = adminU;
            this.adminC = adminC;
        }

        void decir(String s) {
            publish(s);
        }

        @Override
        protected Boolean doInBackground() {
            return Boolean.valueOf(proceso(c, guardar, crearBase, adminU, adminC, this));
        }

        @Override
        protected void process(List<String> trozos) {
            for (String s : trozos) {
                anotar(s);
            }
        }

        @Override
        protected void done() {
            ocupar(false);
            try {
                if (get().booleanValue() && guardar) {
                    aceptado = true;
                    dispose();
                }
            } catch (Exception e) {
                anotar("✖ " + EsquemaBase.mensaje(e));
            }
        }
    }
}
