package ventcontrol;

import claseConectar.conectar;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;

/**
 * Formulario de una orden de trabajo: cliente y vehículo, qué hay que hacer y el detalle de servicios (mano de obra) y
 * repuestos. El cobro no se hace acá: "Guardar y cobrar" deja la orden lista y la caja la cobra como una venta normal.
 */
final class OrdenTrabajoForm extends JDialog {

    private static final String[] ESTADOS_EDITABLES = {OrdenesDb.ABIERTA, OrdenesDb.EN_PROCESO, OrdenesDb.TERMINADA};

    private final menu duenio;
    private final OrdenesDb.Orden orden;
    private final boolean soloLectura;
    private final boolean comisiones = OrdenesDb.comisionesActivas();
    private final List<OrdenesDb.Empleado> empleados = new ArrayList<OrdenesDb.Empleado>();
    private final List<OrdenesDb.Vehiculo> vehiculos = new ArrayList<OrdenesDb.Vehiculo>();
    private static final OrdenesDb.Empleado SIN_ASIGNAR = new OrdenesDb.Empleado();

    static {
        SIN_ASIGNAR.nombre = "— sin asignar —";
    }

    private final JComboBox area = new JComboBox(OrdenesDb.AREAS);
    private final JComboBox estado = new JComboBox(ESTADOS_EDITABLES);
    private final JComboBox responsable = new JComboBox();
    private final JComboBox vehiculo = new JComboBox();
    private final JTextField ruc = new JTextField();
    private final JLabel clienteNombre = new JLabel(" ");
    private final JTextField km = new JTextField();
    private final JTextArea problema = new JTextArea(4, 20);
    private final JTextArea diagnostico = new JTextArea(4, 20);
    private final JLabel total = new JLabel("0");
    private final JTable tabla = new JTable();
    private final ModeloItems modelo = new ModeloItems();
    private String rucActual = "";
    private boolean buscandoRuc, cargando;

    /** Id de la orden guardada (0 si el usuario cerró sin guardar) y si pidió cobrarla enseguida. */
    int guardadaId;
    boolean cobrarAhora;

    static OrdenTrabajoForm abrir(menu duenio, OrdenesDb.Orden orden) {
        OrdenTrabajoForm f = new OrdenTrabajoForm(duenio, orden);
        f.setVisible(true);
        return f;
    }

    private OrdenTrabajoForm(menu duenio, OrdenesDb.Orden o) {
        super(duenio, o.id == 0 ? "Nueva orden de trabajo" : "Orden de trabajo N.º " + o.numero, ModalityType.APPLICATION_MODAL);
        this.duenio = duenio;
        this.orden = o;
        this.soloLectura = !o.editable();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(EstiloUI.FONDO);
        setLayout(new BorderLayout());
        String sub = o.id == 0 ? "Datos del trabajo, servicios y repuestos"
                : "N.º " + o.numero + " · " + o.estado + (o.ventaCod != null ? " · cobrada en la venta " + o.ventaCod : "");
        add(UiCaja.cabecera("Orden de trabajo", sub), BorderLayout.NORTH);

        try {
            empleados.addAll(OrdenesDb.empleados(false, null));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron leer los empleados:\n" + ex.getMessage());
        }

        EstiloUI.combo(area);
        EstiloUI.combo(estado);
        EstiloUI.combo(responsable);
        EstiloUI.combo(vehiculo);
        EstiloUI.campo(ruc);
        EstiloUI.campo(km);
        for (JTextArea t : new JTextArea[]{problema, diagnostico}) {
            t.setLineWrap(true);
            t.setWrapStyleWord(true);
            t.setFont(EstiloUI.fuente(Font.PLAIN, 13));
        }
        clienteNombre.setFont(EstiloUI.fuente(Font.BOLD, 14));
        clienteNombre.setForeground(EstiloUI.TEXTO);

        // ---- cabecera del formulario
        JPanel cab = new JPanel(new GridBagLayout());
        cab.setOpaque(false);
        cab.setBorder(BorderFactory.createEmptyBorder(10, 18, 4, 18));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 4, 3, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;

        JButton buscarCli = new JButton("Buscar cliente…");
        EstiloUI.botonSecundario(buscarCli);
        buscarCli.setPreferredSize(new Dimension(170, 38));
        buscarCli.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                elegirCliente();
            }
        });
        JButton nuevoVeh = new JButton("Nuevo");
        JButton editarVeh = new JButton("Editar");
        EstiloUI.botonSecundario(nuevoVeh);
        EstiloUI.botonSecundario(editarVeh);
        nuevoVeh.setPreferredSize(new Dimension(80, 38));
        editarVeh.setPreferredSize(new Dimension(80, 38));
        nuevoVeh.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                editarVehiculo(null);
            }
        });
        editarVeh.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                int i = vehiculo.getSelectedIndex();
                if (i > 0 && i - 1 < vehiculos.size()) {
                    editarVehiculo(vehiculos.get(i - 1));
                }
            }
        });
        JPanel vehPanel = new JPanel(new BorderLayout(6, 0));
        vehPanel.setOpaque(false);
        vehPanel.add(vehiculo, BorderLayout.CENTER);
        JPanel vehBot = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        vehBot.setOpaque(false);
        vehBot.add(nuevoVeh);
        vehBot.add(editarVeh);
        vehPanel.add(vehBot, BorderLayout.EAST);
        JPanel cliPanel = new JPanel(new BorderLayout(6, 0));
        cliPanel.setOpaque(false);
        cliPanel.add(ruc, BorderLayout.CENTER);
        cliPanel.add(buscarCli, BorderLayout.EAST);

        campo(cab, c, 0, 0, 1, "ÁREA", area);
        campo(cab, c, 1, 0, 1, "ESTADO", estado);
        campo(cab, c, 2, 0, 2, "RESPONSABLE (MECÁNICO / GOMERO)", responsable);
        campo(cab, c, 0, 1, 1, "RUC DEL CLIENTE (ENTER PARA BUSCAR)", cliPanel);
        campo(cab, c, 1, 1, 3, "CLIENTE", clienteNombre);
        campo(cab, c, 0, 2, 2, "VEHÍCULO", vehPanel);
        campo(cab, c, 2, 2, 1, "KILOMETRAJE", km);
        JPanel textos = new JPanel(new GridBagLayout());
        textos.setOpaque(false);
        GridBagConstraints t = new GridBagConstraints();
        t.fill = GridBagConstraints.BOTH;
        t.weightx = 1;
        t.insets = new Insets(0, 0, 0, 10);
        t.gridx = 0;
        textos.add(conTitulo("PROBLEMA QUE DICE EL CLIENTE", new JScrollPane(problema)), t);
        t.gridx = 1;
        t.insets = new Insets(0, 0, 0, 0);
        textos.add(conTitulo("DIAGNÓSTICO / TRABAJO REALIZADO", new JScrollPane(diagnostico)), t);
        c.gridx = 0;
        c.gridy = 3;
        c.gridwidth = 4;
        c.weightx = 1;
        cab.add(textos, c);

        // ---- detalle
        tabla.setModel(modelo);
        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        TallerUi.tablaGrande(tabla);
        EstiloUI.derecha(tabla, 3, 4, 5, 7);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(80);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(70);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(300);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(60);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(5).setPreferredWidth(110);
        tabla.getColumnModel().getColumn(6).setPreferredWidth(160);
        if (comisiones) {
            tabla.getColumnModel().getColumn(7).setPreferredWidth(70);
        } else {
            tabla.removeColumn(tabla.getColumnModel().getColumn(7));
        }
        JComboBox editorEmp = new JComboBox();
        editorEmp.addItem(SIN_ASIGNAR);
        for (OrdenesDb.Empleado e : empleados) {
            if (e.activo) {
                editorEmp.addItem(e);
            }
        }
        EstiloUI.combo(editorEmp);
        tabla.getColumnModel().getColumn(6).setCellEditor(new DefaultCellEditor(editorEmp));

        JPanel barraItems = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 6));
        barraItems.setOpaque(false);
        JButton addServ = new JButton("+ Servicio (mano de obra)");
        JButton addRep = new JButton("+ Repuesto");
        JButton quitar = new JButton("Quitar línea");
        EstiloUI.botonAccion(addServ);
        EstiloUI.botonAccion(addRep);
        EstiloUI.botonSecundario(quitar);
        TallerUi.grande(addServ);
        TallerUi.grande(addRep);
        TallerUi.grande(quitar);
        addServ.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                agregarItem(OrdenesDb.SERVICIO);
            }
        });
        addRep.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                agregarItem(OrdenesDb.REPUESTO);
            }
        });
        quitar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                int f = tabla.getSelectedRow();
                if (f >= 0) {
                    if (tabla.isEditing()) {
                        tabla.getCellEditor().cancelCellEditing();
                    }
                    orden.items.remove(f);
                    modelo.fireTableDataChanged();
                    recalcular();
                }
            }
        });
        barraItems.add(addServ);
        barraItems.add(addRep);
        barraItems.add(quitar);
        barraItems.setVisible(!soloLectura);
        JLabel ayuda = new JLabel("Los servicios y repuestos salen del catálogo de productos (cree un producto para cada servicio, por ejemplo «MANO DE OBRA TALLER» o «CAMBIO DE CUBIERTA»).");
        ayuda.setFont(EstiloUI.fuente(Font.PLAIN, 11));
        ayuda.setForeground(EstiloUI.MUTED);
        barraItems.add(ayuda);

        JPanel centro = new JPanel(new BorderLayout(0, 4));
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(4, 18, 4, 18));
        centro.add(barraItems, BorderLayout.NORTH);
        centro.add(sp, BorderLayout.CENTER);
        JPanel medio = new JPanel(new BorderLayout());
        medio.setOpaque(false);
        medio.add(cab, BorderLayout.NORTH);
        medio.add(centro, BorderLayout.CENTER);
        add(medio, BorderLayout.CENTER);

        // ---- pie
        total.setFont(EstiloUI.fuente(Font.BOLD, 26));
        total.setForeground(EstiloUI.NAVY);
        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 18, 16, 18));
        JPanel tot = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tot.setOpaque(false);
        tot.add(UiCaja.caption("TOTAL"));
        tot.add(total);
        pie.add(tot, BorderLayout.WEST);
        JPanel bots = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        bots.setOpaque(false);
        JButton guardar = new JButton("Guardar");
        JButton cobrar = new JButton("Guardar y cobrar en caja");
        JButton cerrar = new JButton(soloLectura ? "Cerrar" : "Cancelar");
        EstiloUI.botonAccion(guardar);
        EstiloUI.botonPrimario(cobrar);
        EstiloUI.botonSecundario(cerrar);
        TallerUi.grande(guardar);
        TallerUi.grande(cobrar);
        TallerUi.grande(cerrar);
        guardar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                guardar(false);
            }
        });
        cobrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                guardar(true);
            }
        });
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        if (!soloLectura) {
            bots.add(guardar);
            if (Sesion.esAdmin() || Sesion.puede("ventas.realizar")) {
                bots.add(cobrar);
            }
        }
        bots.add(cerrar);
        pie.add(bots, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        // ---- eventos
        area.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (!cargando) {
                    cargarResponsables();
                }
            }
        });
        ruc.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                buscarPorRuc();
            }
        });
        ruc.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (!e.isTemporary()) {
                    buscarPorRuc();
                }
            }
        });

        cargarDatos();
        if (soloLectura) {
            area.setEnabled(false);
            estado.setEnabled(false);
            responsable.setEnabled(false);
            vehiculo.setEnabled(false);
            ruc.setEditable(false);
            km.setEditable(false);
            problema.setEditable(false);
            diagnostico.setEditable(false);
            buscarCli.setEnabled(false);
            nuevoVeh.setEnabled(false);
            editarVeh.setEnabled(false);
        }
        TallerUi.tamano(this, 0.9, 0.92, 1100, 760);
        setLocationRelativeTo(duenio);
    }

    private void campo(JPanel p, GridBagConstraints c, int x, int y, int ancho, String titulo, java.awt.Component comp) {
        JPanel w = new JPanel(new BorderLayout(0, 2));
        w.setOpaque(false);
        w.add(UiCaja.caption(titulo), BorderLayout.NORTH);
        w.add(comp, BorderLayout.CENTER);
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = ancho;
        c.weightx = ancho;
        p.add(w, c);
    }

    private JPanel conTitulo(String titulo, java.awt.Component comp) {
        JPanel w = new JPanel(new BorderLayout(0, 2));
        w.setOpaque(false);
        w.add(UiCaja.caption(titulo), BorderLayout.NORTH);
        w.add(comp, BorderLayout.CENTER);
        return w;
    }

    // ------------------------------------------------------------------ datos

    private void cargarDatos() {
        cargando = true;
        area.setSelectedItem(orden.area);
        if (orden.id != 0 && !orden.editable()) {
            estado.addItem(orden.estado);
        }
        estado.setSelectedItem(orden.estado);
        km.setText(orden.km > 0 ? String.valueOf(orden.km) : "");
        problema.setText(orden.problema);
        diagnostico.setText(orden.diagnostico);
        cargarResponsables();
        if (orden.clienteId <= 0) {
            orden.clienteId = 1;
        }
        cargarCliente(String.valueOf(orden.clienteId));
        cargarVehiculos(orden.vehiculoId);
        modelo.fireTableDataChanged();
        recalcular();
        cargando = false;
    }

    private void cargarResponsables() {
        String a = String.valueOf(area.getSelectedItem());
        Object previo = responsable.getSelectedItem();
        responsable.removeAllItems();
        responsable.addItem(SIN_ASIGNAR);
        OrdenesDb.Empleado elegir = null;
        for (OrdenesDb.Empleado e : empleados) {
            boolean sirve = e.activo && ("AMBOS".equals(e.area) || a.equals(e.area));
            if (sirve || e.id == orden.empleadoId) {
                responsable.addItem(e);
                if (e.id == orden.empleadoId) {
                    elegir = e;
                }
            }
        }
        if (elegir != null) {
            responsable.setSelectedItem(elegir);
        } else if (previo != null) {
            responsable.setSelectedItem(previo);
        }
    }

    private void cargarCliente(String id) {
        Connection cn = new conectar().conexion();
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT id, ruc, nombre, apellido FROM cliente WHERE id::text=?");
            ps.setString(1, id.trim());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                orden.clienteId = Integer.parseInt(rs.getString("id").trim());
                String r = rs.getString("ruc") == null ? "" : rs.getString("ruc").trim();
                ruc.setText(r);
                rucActual = r;
                clienteNombre.setText((nz(rs.getString("nombre")) + " " + nz(rs.getString("apellido"))).trim());
            } else {
                clienteNombre.setText("(cliente no encontrado)");
            }
            rs.close();
            ps.close();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo leer el cliente:\n" + ex.getMessage());
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorada) {
                // nada
            }
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private void elegirCliente() {
        buscarcli2 p = new buscarcli2(duenio, true);
        p.setVisible(true);
        if (p.codid != null) {
            cambiarCliente(p.codid);
        }
    }

    private void buscarPorRuc() {
        if (buscandoRuc || soloLectura) {
            return;
        }
        String t = ruc.getText().trim();
        if (t.equals(rucActual)) {
            return;
        }
        if (t.isEmpty()) {
            ruc.setText(rucActual);
            return;
        }
        buscandoRuc = true;
        try {
            ClienteRuc.Cliente cl = ClienteRuc.resolver(this, t);
            if (cl == null) {
                ruc.setText(rucActual);
                return;
            }
            cambiarCliente(cl.id);
        } finally {
            buscandoRuc = false;
        }
    }

    private void cambiarCliente(String id) {
        int antes = orden.clienteId;
        cargarCliente(id);
        if (orden.clienteId != antes) {
            orden.vehiculoId = 0;
            cargarVehiculos(0);
        }
    }

    private void cargarVehiculos(int elegirId) {
        vehiculos.clear();
        vehiculo.removeAllItems();
        vehiculo.addItem("— sin vehículo —");
        try {
            vehiculos.addAll(OrdenesDb.vehiculos(orden.clienteId));
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron leer los vehículos:\n" + ex.getMessage());
        }
        int sel = 0;
        for (int i = 0; i < vehiculos.size(); i++) {
            vehiculo.addItem(vehiculos.get(i));
            if (vehiculos.get(i).id == elegirId) {
                sel = i + 1;
            }
        }
        vehiculo.setSelectedIndex(sel);
    }

    private void editarVehiculo(OrdenesDb.Vehiculo existente) {
        OrdenesDb.Vehiculo v = existente != null ? existente : new OrdenesDb.Vehiculo();
        JTextField patente = new JTextField(v.patente, 14), marca = new JTextField(v.marca, 14),
                modeloV = new JTextField(v.modelo, 14), anio = new JTextField(v.anio, 14),
                color = new JTextField(v.color, 14), notas = new JTextField(v.notas, 14);
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 3, 3, 6);
        g.anchor = GridBagConstraints.WEST;
        String[] et = {"Patente *", "Marca", "Modelo", "Año", "Color", "Notas"};
        JTextField[] cs = {patente, marca, modeloV, anio, color, notas};
        for (int i = 0; i < et.length; i++) {
            g.gridx = 0;
            g.gridy = i;
            p.add(new JLabel(et[i]), g);
            g.gridx = 1;
            p.add(cs[i], g);
        }
        if (JOptionPane.showConfirmDialog(this, p, existente == null ? "Nuevo vehículo de " + clienteNombre.getText() : "Vehículo",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        if (patente.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "La patente es obligatoria.");
            return;
        }
        v.clienteId = orden.clienteId;
        v.patente = patente.getText();
        v.marca = marca.getText();
        v.modelo = modeloV.getText();
        v.anio = anio.getText();
        v.color = color.getText();
        v.notas = notas.getText();
        try {
            int id = OrdenesDb.guardarVehiculo(v);
            cargarVehiculos(id);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar el vehículo:\n" + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ ítems

    private void agregarItem(String tipo) {
        buscarprodu p = new buscarprodu(duenio, true);
        p.setVisible(true);
        if (p.codid == null) {
            return;
        }
        Connection cn = new conectar().conexion();
        try {
            PreparedStatement ps = cn.prepareStatement("SELECT codprodu, nomprodu, costo, venta, stock FROM producto "
                    + "WHERE coalesce(activo,true) AND codprodu::text=?");
            ps.setString(1, p.codid);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                JOptionPane.showMessageDialog(this, "El producto ya no está disponible.");
                return;
            }
            String cod = rs.getString("codprodu");
            OrdenesDb.Item it = null;
            for (OrdenesDb.Item x : orden.items) {
                if (x.codprodu.equals(cod)) {
                    it = x;
                }
            }
            if (it != null) {
                it.cantidad += 1;
            } else {
                it = new OrdenesDb.Item();
                it.tipo = tipo;
                it.codprodu = cod;
                it.descripcion = rs.getString("nomprodu");
                it.cantidad = 1;
                it.costo = parseLong(rs.getString("costo"));
                it.precio = parseLong(rs.getString("venta"));
                Object r = responsable.getSelectedItem();
                if (OrdenesDb.SERVICIO.equals(tipo) && r instanceof OrdenesDb.Empleado) {
                    it.empleadoId = ((OrdenesDb.Empleado) r).id;
                }
                orden.items.add(it);
                if (OrdenesDb.REPUESTO.equals(tipo) && parseDouble(rs.getString("stock")) <= 0) {
                    JOptionPane.showMessageDialog(this, "Atención: el producto «" + it.descripcion + "» no tiene stock registrado.");
                }
            }
            rs.close();
            ps.close();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo leer el producto:\n" + ex.getMessage());
        } finally {
            try {
                cn.close();
            } catch (SQLException ignorada) {
                // nada
            }
        }
        modelo.fireTableDataChanged();
        recalcular();
    }

    private static long parseLong(String s) {
        try {
            return Math.round(Double.parseDouble(s.trim().replace(",", ".")));
        } catch (Exception ex) {
            return 0;
        }
    }

    private static double parseDouble(String s) {
        try {
            return Double.parseDouble(s.trim().replace(",", "."));
        } catch (Exception ex) {
            return 0;
        }
    }

    private void recalcular() {
        total.setText("Gs. " + UiCaja.monto(orden.calcularTotal()));
    }

    private OrdenesDb.Empleado empleadoPorId(int id) {
        for (OrdenesDb.Empleado e : empleados) {
            if (e.id == id) {
                return e;
            }
        }
        return SIN_ASIGNAR;
    }

    private final class ModeloItems extends AbstractTableModel {

        private final String[] cols = {"Tipo", "Código", "Descripción", "Cant.", "Precio", "Subtotal", "Empleado", "Com. %"};

        public int getRowCount() {
            return orden.items.size();
        }

        public int getColumnCount() {
            return cols.length;
        }

        @Override
        public String getColumnName(int c) {
            return cols[c];
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            if (soloLectura) {
                return false;
            }
            OrdenesDb.Item it = orden.items.get(r);
            if (c == 3 || c == 4) {
                return true;
            }
            return OrdenesDb.SERVICIO.equals(it.tipo) && (c == 6 || (c == 7 && comisiones));
        }

        public Object getValueAt(int r, int c) {
            OrdenesDb.Item it = orden.items.get(r);
            switch (c) {
                case 0:
                    return OrdenesDb.SERVICIO.equals(it.tipo) ? "Servicio" : "Repuesto";
                case 1:
                    return it.codprodu;
                case 2:
                    return it.descripcion;
                case 3:
                    return it.cantidad == Math.rint(it.cantidad) ? String.valueOf((long) it.cantidad) : String.valueOf(it.cantidad);
                case 4:
                    return UiCaja.monto(it.precio);
                case 5:
                    return UiCaja.monto(it.subtotal());
                case 6:
                    return OrdenesDb.SERVICIO.equals(it.tipo) ? empleadoPorId(it.empleadoId) : "";
                default:
                    return it.comisionPct == null ? "" : String.valueOf(it.comisionPct).replace(".0", "");
            }
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            OrdenesDb.Item it = orden.items.get(r);
            String s = v == null ? "" : v.toString().trim();
            if (c == 3) {
                double d = parseDouble(s);
                if (d <= 0) {
                    JOptionPane.showMessageDialog(OrdenTrabajoForm.this, "La cantidad debe ser mayor que cero.");
                    return;
                }
                it.cantidad = d;
            } else if (c == 4) {
                if (OrdenesDb.REPUESTO.equals(it.tipo) && !(Sesion.esAdmin() || Sesion.puede("ventas.precio"))) {
                    JOptionPane.showMessageDialog(OrdenTrabajoForm.this, "No tiene permiso para cambiar el precio de los repuestos.");
                    return;
                }
                long precio = Long.parseLong("0" + s.replaceAll("[^0-9]", ""));
                it.precio = precio;
            } else if (c == 6) {
                it.empleadoId = v instanceof OrdenesDb.Empleado ? ((OrdenesDb.Empleado) v).id : 0;
            } else if (c == 7) {
                if (s.isEmpty()) {
                    it.comisionPct = null;
                } else {
                    double d = parseDouble(s);
                    if (d < 0 || d > 100) {
                        JOptionPane.showMessageDialog(OrdenTrabajoForm.this, "La comisión debe estar entre 0 y 100.");
                        return;
                    }
                    it.comisionPct = Double.valueOf(d);
                }
            }
            fireTableRowsUpdated(r, r);
            recalcular();
        }
    }

    // ------------------------------------------------------------------ guardar

    private void guardar(boolean cobrar) {
        if (tabla.isEditing()) {
            tabla.getCellEditor().stopCellEditing();
        }
        if (orden.clienteId <= 0) {
            JOptionPane.showMessageDialog(this, "Elija el cliente.");
            return;
        }
        if (cobrar && orden.items.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Cargue al menos un servicio o repuesto para poder cobrar.");
            return;
        }
        int kmv = 0;
        String kt = km.getText().replaceAll("[^0-9]", "");
        if (!kt.isEmpty()) {
            try {
                kmv = Integer.parseInt(kt);
            } catch (NumberFormatException ex) {
                kmv = 0;
            }
        }
        orden.area = String.valueOf(area.getSelectedItem());
        orden.estado = String.valueOf(estado.getSelectedItem());
        if (cobrar) {
            orden.estado = OrdenesDb.TERMINADA;
        }
        int vi = vehiculo.getSelectedIndex();
        orden.vehiculoId = vi > 0 && vi - 1 < vehiculos.size() ? vehiculos.get(vi - 1).id : 0;
        orden.km = kmv;
        orden.problema = problema.getText().trim();
        orden.diagnostico = diagnostico.getText().trim();
        Object r = responsable.getSelectedItem();
        orden.empleadoId = r instanceof OrdenesDb.Empleado ? ((OrdenesDb.Empleado) r).id : 0;
        if (orden.id == 0) {
            orden.usuarioId = Sesion.usuarioId();
        }
        try {
            guardadaId = OrdenesDb.guardarOrden(orden);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar la orden:\n" + ex.getMessage());
            return;
        }
        cobrarAhora = cobrar;
        if (!cobrar) {
            JOptionPane.showMessageDialog(this, "Orden N.º " + orden.numero + " guardada.");
        }
        dispose();
    }
}
