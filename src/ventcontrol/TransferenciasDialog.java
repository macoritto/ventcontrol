package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.table.DefaultTableModel;

/** Transferencias de mercadería entre sucursales, existencias de cada producto por sucursal e historial de transferencias. */
final class TransferenciasDialog extends JDialog {

    private final int usuarioId;
    private final boolean puedeTransferir;
    private List<Sucursales.Suc> sucursales;

    // nueva transferencia
    private final JComboBox cmbOrigen = new JComboBox();
    private final JComboBox cmbDestino = new JComboBox();
    private final JTextField txtBuscar = new JTextField();
    private final JTable tablaProductos = new JTable();
    private final JTextField txtCantidad = new JTextField("1");
    private final JTable tablaItems = new JTable();
    private final JTextField txtObs = new JTextField();
    private final DefaultTableModel modeloItems = new DefaultTableModel(new Object[]{"Código", "Producto", "Cantidad"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JLabel lblEstado = new JLabel(" ");

    // existencias
    private final JTextField txtBuscarExist = new JTextField();
    private final JTable tablaExist = new JTable();

    // historial
    private final JTable tablaHist = new JTable();
    private final List<Integer> idsHist = new ArrayList<Integer>();

    static void mostrar(Window padre, int usuarioId) {
        if (!Sucursales.maneja()) {
            JOptionPane.showMessageDialog(padre, "El sistema no está configurado para manejar varias sucursales.", "Sucursales", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        new TransferenciasDialog(padre, usuarioId).setVisible(true);
    }

    private TransferenciasDialog(Window dueno, int usuarioId) {
        super(dueno, "Transferencias entre sucursales", ModalityType.APPLICATION_MODAL);
        this.usuarioId = usuarioId;
        this.puedeTransferir = Sesion.esAdmin() || Sesion.puede("sucursales.transferir");
        sucursales = Sucursales.listar(true);
        setLayout(new BorderLayout());
        getContentPane().setBackground(EstiloUI.FONDO);
        add(UiCaja.cabecera("Transferencias entre sucursales", "Pase mercadería de una sucursal a otra y consulte las existencias de cada una"),
                BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Nueva transferencia", armarNueva());
        tabs.addTab("Existencias por sucursal", armarExistencias());
        tabs.addTab("Historial", armarHistorial());
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(12, 20, 0, 20));
        centro.add(tabs, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);
        tabs.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                int i = ((JTabbedPane) e.getSource()).getSelectedIndex();
                if (i == 1) {
                    cargarExistencias();
                } else if (i == 2) {
                    cargarHistorial();
                }
            }
        });

        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(120, 40));
        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(8, 20, 16, 20));
        lblEstado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        lblEstado.setForeground(EstiloUI.MUTED);
        pie.add(lblEstado, BorderLayout.CENTER);
        pie.add(cerrar, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        setPreferredSize(new Dimension(980, 640));
        pack();
        setLocationRelativeTo(dueno);
        buscarProductos();
    }

    // ------------------------------------------------------------------ nueva transferencia

    private JPanel armarNueva() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 14, 10, 14));

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        arriba.setOpaque(false);
        for (Sucursales.Suc s : sucursales) {
            cmbOrigen.addItem(s);
            cmbDestino.addItem(s);
            if (s.id == Sucursales.actual()) {
                cmbOrigen.setSelectedItem(s);
            }
        }
        if (cmbDestino.getItemCount() > 1) {
            cmbDestino.setSelectedIndex(cmbOrigen.getSelectedIndex() == 0 ? 1 : 0);
        }
        EstiloUI.combo(cmbOrigen);
        EstiloUI.combo(cmbDestino);
        cmbOrigen.setPreferredSize(new Dimension(210, 36));
        cmbDestino.setPreferredSize(new Dimension(210, 36));
        arriba.add(UiCaja.caption("DESDE"));
        arriba.add(cmbOrigen);
        arriba.add(UiCaja.caption("HACIA"));
        arriba.add(cmbDestino);
        cmbOrigen.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                modeloItems.setRowCount(0);
                buscarProductos();
            }
        });
        p.add(arriba, BorderLayout.NORTH);

        JPanel centro = new JPanel(new java.awt.GridLayout(1, 2, 14, 0));
        centro.setOpaque(false);

        JPanel izq = new JPanel(new BorderLayout(0, 8));
        izq.setOpaque(false);
        EstiloUI.campo(txtBuscar);
        txtBuscar.setPreferredSize(new Dimension(200, 36));
        txtBuscar.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                buscarProductos();
            }
        });
        JPanel busc = new JPanel(new BorderLayout(8, 0));
        busc.setOpaque(false);
        busc.add(UiCaja.caption("BUSCAR PRODUCTO"), BorderLayout.WEST);
        busc.add(txtBuscar, BorderLayout.CENTER);
        izq.add(busc, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(tablaProductos);
        EstiloUI.tabla(tablaProductos, sp);
        izq.add(sp, BorderLayout.CENTER);
        JPanel agr = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        agr.setOpaque(false);
        EstiloUI.campo(txtCantidad);
        txtCantidad.setPreferredSize(new Dimension(80, 36));
        JButton agregar = new JButton("Agregar");
        EstiloUI.botonAccion(agregar);
        agregar.setPreferredSize(new Dimension(110, 36));
        agr.add(UiCaja.caption("CANTIDAD"));
        agr.add(txtCantidad);
        agr.add(agregar);
        izq.add(agr, BorderLayout.SOUTH);
        agregar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                agregarItem();
            }
        });
        tablaProductos.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    agregarItem();
                }
            }
        });

        JPanel der = new JPanel(new BorderLayout(0, 8));
        der.setOpaque(false);
        der.add(UiCaja.caption("PRODUCTOS A TRANSFERIR"), BorderLayout.NORTH);
        tablaItems.setModel(modeloItems);
        JScrollPane spi = new JScrollPane(tablaItems);
        EstiloUI.tabla(tablaItems, spi);
        der.add(spi, BorderLayout.CENTER);
        JPanel abajo = new JPanel(new BorderLayout(0, 8));
        abajo.setOpaque(false);
        JPanel fObs = new JPanel(new BorderLayout(8, 0));
        fObs.setOpaque(false);
        EstiloUI.campo(txtObs);
        txtObs.setPreferredSize(new Dimension(200, 36));
        fObs.add(UiCaja.caption("OBSERVACIÓN"), BorderLayout.WEST);
        fObs.add(txtObs, BorderLayout.CENTER);
        JPanel bots = new JPanel(new java.awt.GridLayout(1, 2, 8, 0));
        bots.setOpaque(false);
        JButton quitar = new JButton("Quitar");
        EstiloUI.botonSecundario(quitar);
        JButton transferir = new JButton("Transferir");
        EstiloUI.botonAccion(transferir);
        transferir.setPreferredSize(new Dimension(120, 40));
        bots.add(quitar);
        bots.add(transferir);
        abajo.add(fObs, BorderLayout.NORTH);
        abajo.add(bots, BorderLayout.SOUTH);
        der.add(abajo, BorderLayout.SOUTH);
        quitar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                int f = tablaItems.getSelectedRow();
                if (f >= 0) {
                    modeloItems.removeRow(f);
                }
            }
        });
        transferir.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                transferir();
            }
        });
        transferir.setEnabled(puedeTransferir);
        agregar.setEnabled(puedeTransferir);
        if (!puedeTransferir) {
            lblEstado.setText("Su usuario puede consultar pero no registrar transferencias.");
        }

        centro.add(izq);
        centro.add(der);
        p.add(centro, BorderLayout.CENTER);
        return p;
    }

    private Sucursales.Suc origen() {
        return (Sucursales.Suc) cmbOrigen.getSelectedItem();
    }

    private Sucursales.Suc destino() {
        return (Sucursales.Suc) cmbDestino.getSelectedItem();
    }

    private void buscarProductos() {
        Sucursales.Suc o = origen();
        DefaultTableModel m = new DefaultTableModel(new Object[]{"Código", "Producto", "Stock en origen"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        if (o != null) {
            Connection cn = null;
            try {
                cn = Sucursales.conexion();
                PreparedStatement ps = cn.prepareStatement("SELECT p.codprodu, p.nomprodu, coalesce(s.stock, 0) FROM public.producto p "
                        + "LEFT JOIN public.stock_sucursal s ON s.codprodu = p.codprodu AND s.sucursal_id = ? "
                        + "WHERE (? = '' OR p.nomprodu ILIKE ? OR p.codprodu::text = ?) ORDER BY p.nomprodu LIMIT 300");
                String t = txtBuscar.getText().trim();
                ps.setInt(1, o.id);
                ps.setString(2, t);
                ps.setString(3, "%" + t + "%");
                ps.setString(4, t);
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    m.addRow(new Object[]{rs.getString(1), rs.getString(2), formato(rs.getBigDecimal(3))});
                }
                ps.close();
            } catch (Exception e) {
                lblEstado.setText("No se pudo leer los productos: " + e.getMessage());
            } finally {
                cerrar(cn);
            }
        }
        tablaProductos.setModel(m);
        tablaProductos.getColumnModel().getColumn(0).setMaxWidth(80);
        tablaProductos.getColumnModel().getColumn(2).setMaxWidth(130);
        EstiloUI.derecha(tablaProductos, 2);
    }

    private static String formato(BigDecimal b) {
        if (b == null) {
            return "0";
        }
        BigDecimal s = b.stripTrailingZeros();
        return (s.scale() < 0 ? s.setScale(0) : s).toPlainString();
    }

    private static void cerrar(Connection cn) {
        if (cn != null) {
            try {
                cn.close();
            } catch (SQLException e) {
                // nada
            }
        }
    }

    private void agregarItem() {
        int f = tablaProductos.getSelectedRow();
        if (f < 0) {
            lblEstado.setText("Elija un producto de la lista.");
            return;
        }
        BigDecimal cant;
        try {
            cant = new BigDecimal(txtCantidad.getText().trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            lblEstado.setText("Escriba una cantidad válida.");
            return;
        }
        if (cant.signum() <= 0) {
            lblEstado.setText("La cantidad debe ser mayor que cero.");
            return;
        }
        String cod = String.valueOf(tablaProductos.getValueAt(f, 0));
        for (int i = 0; i < modeloItems.getRowCount(); i++) {
            if (cod.equals(String.valueOf(modeloItems.getValueAt(i, 0)))) {
                BigDecimal ya = new BigDecimal(String.valueOf(modeloItems.getValueAt(i, 2)));
                modeloItems.setValueAt(formato(ya.add(cant)), i, 2);
                lblEstado.setText(" ");
                return;
            }
        }
        modeloItems.addRow(new Object[]{cod, tablaProductos.getValueAt(f, 1), formato(cant)});
        lblEstado.setText(" ");
    }

    private void transferir() {
        Sucursales.Suc o = origen(), d = destino();
        if (o == null || d == null || o.id == d.id) {
            lblEstado.setText("Elija sucursales de origen y destino distintas.");
            return;
        }
        if (modeloItems.getRowCount() == 0) {
            lblEstado.setText("Agregue al menos un producto.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "¿Transferir " + modeloItems.getRowCount() + " producto(s) de " + o.nombre + " a " + d.nombre + "?",
                "Transferencia", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        List<Object[]> items = new ArrayList<Object[]>();
        for (int i = 0; i < modeloItems.getRowCount(); i++) {
            items.add(new Object[]{Integer.valueOf(String.valueOf(modeloItems.getValueAt(i, 0))), new BigDecimal(String.valueOf(modeloItems.getValueAt(i, 2)))});
        }
        try {
            int id = Sucursales.transferir(o.id, d.id, items, txtObs.getText().trim(), usuarioId);
            modeloItems.setRowCount(0);
            txtObs.setText("");
            buscarProductos();
            lblEstado.setText("Transferencia N° " + id + " registrada.");
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "No se pudo transferir", JOptionPane.WARNING_MESSAGE);
        }
    }

    // ------------------------------------------------------------------ existencias

    private JPanel armarExistencias() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 14, 10, 14));
        EstiloUI.campo(txtBuscarExist);
        txtBuscarExist.setPreferredSize(new Dimension(200, 36));
        txtBuscarExist.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                cargarExistencias();
            }
        });
        JPanel busc = new JPanel(new BorderLayout(8, 0));
        busc.setOpaque(false);
        busc.add(UiCaja.caption("BUSCAR PRODUCTO"), BorderLayout.WEST);
        busc.add(txtBuscarExist, BorderLayout.CENTER);
        p.add(busc, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(tablaExist);
        EstiloUI.tabla(tablaExist, sp);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private void cargarExistencias() {
        Connection cn = null;
        try {
            cn = Sucursales.conexion();
            List<Sucursales.Suc> activas = Sucursales.listar(true);
            Map<Integer, Map<Integer, BigDecimal>> stock = new HashMap<Integer, Map<Integer, BigDecimal>>();
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT codprodu, sucursal_id, stock FROM public.stock_sucursal");
            while (rs.next()) {
                Map<Integer, BigDecimal> m = stock.get(rs.getInt(1));
                if (m == null) {
                    m = new HashMap<Integer, BigDecimal>();
                    stock.put(rs.getInt(1), m);
                }
                m.put(rs.getInt(2), rs.getBigDecimal(3));
            }
            st.close();
            List<Object> cols = new ArrayList<Object>();
            cols.add("Código");
            cols.add("Producto");
            for (Sucursales.Suc s : activas) {
                cols.add(s.nombre);
            }
            cols.add("Total");
            DefaultTableModel m = new DefaultTableModel(cols.toArray(), 0) {
                @Override
                public boolean isCellEditable(int r, int c) {
                    return false;
                }
            };
            String t = txtBuscarExist.getText().trim();
            PreparedStatement ps = cn.prepareStatement("SELECT codprodu, nomprodu FROM public.producto WHERE (? = '' OR nomprodu ILIKE ? OR codprodu::text = ?) "
                    + "ORDER BY nomprodu LIMIT 500");
            ps.setString(1, t);
            ps.setString(2, "%" + t + "%");
            ps.setString(3, t);
            ResultSet rp = ps.executeQuery();
            while (rp.next()) {
                List<Object> fila = new ArrayList<Object>();
                fila.add(rp.getString(1));
                fila.add(rp.getString(2));
                BigDecimal total = BigDecimal.ZERO;
                Map<Integer, BigDecimal> ms = stock.get(rp.getInt(1));
                for (Sucursales.Suc s : activas) {
                    BigDecimal v = ms == null ? null : ms.get(s.id);
                    fila.add(formato(v));
                    total = total.add(v == null ? BigDecimal.ZERO : v);
                }
                fila.add(formato(total));
                m.addRow(fila.toArray());
            }
            ps.close();
            tablaExist.setModel(m);
            tablaExist.getColumnModel().getColumn(0).setMaxWidth(80);
            int[] der = new int[m.getColumnCount() - 2];
            for (int i = 0; i < der.length; i++) {
                der[i] = i + 2;
            }
            EstiloUI.derecha(tablaExist, der);
        } catch (Exception e) {
            lblEstado.setText("No se pudo leer las existencias: " + e.getMessage());
        } finally {
            cerrar(cn);
        }
    }

    // ------------------------------------------------------------------ historial

    private JPanel armarHistorial() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 14, 10, 14));
        JScrollPane sp = new JScrollPane(tablaHist);
        EstiloUI.tabla(tablaHist, sp);
        p.add(sp, BorderLayout.CENTER);
        JLabel n = new JLabel("Haga doble clic en una transferencia para ver los productos.");
        n.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        n.setForeground(EstiloUI.MUTED);
        p.add(n, BorderLayout.SOUTH);
        tablaHist.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    verDetalle();
                }
            }
        });
        return p;
    }

    private void cargarHistorial() {
        DefaultTableModel m = new DefaultTableModel(new Object[]{"N°", "Fecha", "Desde", "Hacia", "Productos", "Usuario", "Observación"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        idsHist.clear();
        Connection cn = null;
        try {
            cn = Sucursales.conexion();
            Statement st = cn.createStatement();
            ResultSet rs = st.executeQuery("SELECT t.id, to_char(t.fecha, 'DD/MM/YYYY HH24:MI'), so.nombre, sd.nombre, "
                    + "(SELECT count(*) FROM public.transferencia_item i WHERE i.transferencia_id = t.id), coalesce(u.usuario, ''), coalesce(t.observacion, '') "
                    + "FROM public.transferencia t LEFT JOIN public.sucursal so ON so.id = t.origen LEFT JOIN public.sucursal sd ON sd.id = t.destino "
                    + "LEFT JOIN public.usuario u ON u.id = t.usuario_id ORDER BY t.id DESC LIMIT 300");
            while (rs.next()) {
                idsHist.add(rs.getInt(1));
                m.addRow(new Object[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7)});
            }
            st.close();
        } catch (Exception e) {
            lblEstado.setText("No se pudo leer el historial: " + e.getMessage());
        } finally {
            cerrar(cn);
        }
        tablaHist.setModel(m);
        tablaHist.getColumnModel().getColumn(0).setMaxWidth(60);
    }

    private void verDetalle() {
        int f = tablaHist.getSelectedRow();
        if (f < 0 || f >= idsHist.size()) {
            return;
        }
        Connection cn = null;
        try {
            cn = Sucursales.conexion();
            PreparedStatement ps = cn.prepareStatement("SELECT p.nomprodu, i.cantidad FROM public.transferencia_item i "
                    + "LEFT JOIN public.producto p ON p.codprodu = i.codprodu WHERE i.transferencia_id = ? ORDER BY p.nomprodu");
            ps.setInt(1, idsHist.get(f));
            ResultSet rs = ps.executeQuery();
            StringBuilder sb = new StringBuilder("Transferencia N° " + idsHist.get(f) + "\n\n");
            while (rs.next()) {
                sb.append(formato(rs.getBigDecimal(2))).append("  x  ").append(rs.getString(1)).append('\n');
            }
            ps.close();
            JOptionPane.showMessageDialog(this, sb.toString(), "Detalle de la transferencia", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception e) {
            lblEstado.setText("No se pudo leer el detalle: " + e.getMessage());
        } finally {
            cerrar(cn);
        }
    }
}
