package ventcontrol;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Image;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * Logos de las marcas: se cargan acá y se publican solos en la franja "Marcas con las que trabajamos" de la web
 * (el sincronizador los copia junto con el catálogo). Se guardan en la base, así que todas las computadoras los ven.
 */
final class LogosMarcasAdmin extends JDialog {

    private static final int ICONO_ANCHO = 150;
    private static final int ICONO_ALTO = 38;

    private final JTable tabla = new JTable();
    private final JTextField filtro = new JTextField();
    private final JLabel estado = new JLabel(" ");
    private final JButton btnCargar = new JButton("Cargar logo...");
    private final JButton btnQuitar = new JButton("Quitar logo");
    private List<MarcaLogos.Fila> todas = new ArrayList<MarcaLogos.Fila>();
    private final List<MarcaLogos.Fila> visibles = new ArrayList<MarcaLogos.Fila>();

    static void mostrar(Window padre) {
        if (!Sesion.esAdmin() && !Sesion.puede("productos.logos")) {
            JOptionPane.showMessageDialog(padre, "No tiene permiso para cargar logos de marcas.", "Logos de marcas", JOptionPane.WARNING_MESSAGE);
            return;
        }
        LogosMarcasAdmin d = new LogosMarcasAdmin(padre);
        d.recargar();
        d.setVisible(true);
    }

    private LogosMarcasAdmin(Window dueno) {
        super(dueno, "Logos de marcas", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout());
        getContentPane().setBackground(EstiloUI.FONDO);
        add(UiCaja.cabecera("Logos de marcas", "Se muestran en la web, en \"Marcas con las que trabajamos\""), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout(0, 10));
        cuerpo.setOpaque(false);
        cuerpo.setBorder(BorderFactory.createEmptyBorder(14, 22, 6, 22));

        JPanel arriba = new JPanel(new BorderLayout(10, 0));
        arriba.setOpaque(false);
        JLabel lbl = new JLabel("Buscar marca");
        lbl.setFont(EstiloUI.fuente(Font.BOLD, 13));
        lbl.setForeground(EstiloUI.TEXTO);
        EstiloUI.campo(filtro);
        arriba.add(lbl, BorderLayout.WEST);
        arriba.add(filtro, BorderLayout.CENTER);
        cuerpo.add(arriba, BorderLayout.NORTH);

        tabla.setModel(modelo(new ArrayList<MarcaLogos.Fila>()));
        JScrollPane sp = new JScrollPane(tabla);
        EstiloUI.tabla(tabla, sp);
        tabla.setRowHeight(ICONO_ALTO + 10);
        ajustarColumnas();
        cuerpo.add(sp, BorderLayout.CENTER);

        JLabel nota = new JLabel("<html>Conviene un logo con fondo transparente (PNG) o fondo blanco: se recorta solo y se achica para la web. "
                + "Las marcas con logo salen en la franja; si hay pocas, la web muestra los nombres. Se publica en unos minutos.</html>");
        nota.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        nota.setForeground(EstiloUI.MUTED);
        estado.setFont(EstiloUI.fuente(Font.PLAIN, 12));
        estado.setForeground(EstiloUI.MUTED);
        JPanel notas = new JPanel(new BorderLayout(0, 4));
        notas.setOpaque(false);
        notas.add(nota, BorderLayout.CENTER);
        notas.add(estado, BorderLayout.SOUTH);
        cuerpo.add(notas, BorderLayout.SOUTH);
        add(cuerpo, BorderLayout.CENTER);

        EstiloUI.botonAccion(btnCargar);
        EstiloUI.botonSecundario(btnQuitar);
        JButton cerrar = new JButton("Cerrar");
        EstiloUI.botonSecundario(cerrar);
        cerrar.setPreferredSize(new Dimension(120, 40));
        btnCargar.setPreferredSize(new Dimension(160, 40));
        btnQuitar.setPreferredSize(new Dimension(140, 40));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(6, 18, 16, 12));
        pie.add(btnCargar);
        pie.add(btnQuitar);
        pie.add(cerrar);
        add(pie, BorderLayout.SOUTH);

        cerrar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        btnCargar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                cargarLogo();
            }
        });
        btnQuitar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                quitarLogo();
            }
        });
        tabla.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    cargarLogo();
                }
            }
        });
        filtro.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                aplicarFiltro();
            }

            public void removeUpdate(DocumentEvent e) {
                aplicarFiltro();
            }

            public void changedUpdate(DocumentEvent e) {
                aplicarFiltro();
            }
        });
        tabla.getSelectionModel().addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    botones();
                }
            }
        });
        setSize(640, 560);
        setLocationRelativeTo(dueno);
        botones();
    }

    // ------------------------------------------------------------------ datos

    private void recargar() {
        try {
            todas = MarcaLogos.listar();
        } catch (Exception e) {
            todas = new ArrayList<MarcaLogos.Fila>();
            JOptionPane.showMessageDialog(this, "No se pudieron leer las marcas:\n" + e.getMessage(), "Logos de marcas", JOptionPane.ERROR_MESSAGE);
        }
        aplicarFiltro();
    }

    private void aplicarFiltro() {
        MarcaLogos.Fila sel = seleccion();
        String q = norm(filtro.getText());
        visibles.clear();
        for (MarcaLogos.Fila f : todas) {
            if (q.isEmpty() || norm(f.nombre).contains(q)) {
                visibles.add(f);
            }
        }
        tabla.setModel(modelo(visibles));
        ajustarColumnas();
        if (sel != null) {
            for (int i = 0; i < visibles.size(); i++) {
                if (visibles.get(i).id == sel.id) {
                    tabla.getSelectionModel().setSelectionInterval(i, i);
                    break;
                }
            }
        }
        int con = 0;
        for (MarcaLogos.Fila f : todas) {
            if (f.datos != null) {
                con++;
            }
        }
        estado.setText(con + " de " + todas.size() + " marcas tienen logo");
        botones();
    }

    /** Anchos de columna y celda del logo (usa el mismo fondo a rayas que el resto de la tabla). */
    private void ajustarColumnas() {
        tabla.getColumnModel().getColumn(0).setPreferredWidth(240);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(ICONO_ANCHO + 30);
        final java.awt.Color rayada = new java.awt.Color(249, 250, 252);
        tabla.getColumnModel().getColumn(1).setCellRenderer(new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, null, sel, false, fila, col);
                setIcon(v instanceof Icon ? (Icon) v : null);
                setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
                if (!sel) {
                    setBackground(fila % 2 == 0 ? java.awt.Color.WHITE : rayada);
                }
                return this;
            }
        });
    }

    private static DefaultTableModel modelo(List<MarcaLogos.Fila> filas) {
        DefaultTableModel m = new DefaultTableModel(new Object[] {"Marca", "Logo"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 1 ? Icon.class : String.class;
            }
        };
        for (MarcaLogos.Fila f : filas) {
            m.addRow(new Object[] {f.nombre, icono(f.datos)});
        }
        return m;
    }

    /** Miniatura del logo para la lista (null si todavía no tiene). */
    private static Icon icono(byte[] datos) {
        if (datos == null || datos.length == 0) {
            return null;
        }
        try {
            java.awt.image.BufferedImage img = ImageIO.read(new ByteArrayInputStream(datos));
            if (img == null) {
                return null;
            }
            double k = Math.min((double) ICONO_ANCHO / img.getWidth(), (double) ICONO_ALTO / img.getHeight());
            int w = Math.max(1, (int) Math.round(img.getWidth() * k));
            int h = Math.max(1, (int) Math.round(img.getHeight() * k));
            return new ImageIcon(img.getScaledInstance(w, h, Image.SCALE_SMOOTH));
        } catch (Exception e) {
            return null;
        }
    }

    private static String norm(String t) {
        String n = java.text.Normalizer.normalize(t == null ? "" : t, java.text.Normalizer.Form.NFD);
        return n.replaceAll("\\p{InCombiningDiacriticalMarks}+", "").toLowerCase().trim();
    }

    private MarcaLogos.Fila seleccion() {
        int f = tabla.getSelectedRow();
        return f >= 0 && f < visibles.size() ? visibles.get(f) : null;
    }

    private void botones() {
        MarcaLogos.Fila s = seleccion();
        btnCargar.setEnabled(s != null);
        btnQuitar.setEnabled(s != null && s.datos != null);
    }

    // ------------------------------------------------------------------ acciones

    private void cargarLogo() {
        MarcaLogos.Fila s = seleccion();
        if (s == null) {
            return;
        }
        File f = ImagenProductoUtil.elegirImagen(this);
        if (f == null) {
            return;
        }
        try {
            byte[] png = MarcaLogos.procesar(f);
            MarcaLogos.guardar(s.id, png);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar el logo de " + s.nombre + ":\n" + e.getMessage(), "Logos de marcas", JOptionPane.ERROR_MESSAGE);
            return;
        }
        recargar();
    }

    private void quitarLogo() {
        MarcaLogos.Fila s = seleccion();
        if (s == null || s.datos == null) {
            return;
        }
        int r = JOptionPane.showConfirmDialog(this, "¿Quitar el logo de " + s.nombre + "?\nDeja de mostrarse en la web.", "Logos de marcas",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            MarcaLogos.quitar(s.id);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "No se pudo quitar el logo:\n" + e.getMessage(), "Logos de marcas", JOptionPane.ERROR_MESSAGE);
            return;
        }
        recargar();
    }
}
