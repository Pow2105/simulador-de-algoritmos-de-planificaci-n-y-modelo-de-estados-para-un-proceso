package com.simulador.gui;

import com.simulador.api.ProcesoRestServer;
import com.simulador.model.Proceso;
import com.simulador.service.ProcesoService;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

public class MainFrame extends JFrame {

    // ─── Colores corporativos ─────────────────────────────────────────────────
    private static final Color COLOR_FONDO      = new Color(18, 18, 28);
    private static final Color COLOR_PANEL      = new Color(28, 30, 45);
    private static final Color COLOR_ACENTO     = new Color(99, 102, 241);
    private static final Color COLOR_ACENTO2    = new Color(16, 185, 129);
    private static final Color COLOR_TEXTO      = new Color(226, 232, 240);
    private static final Color COLOR_TEXTO_SEC  = new Color(148, 163, 184);
    private static final Color COLOR_BORDE      = new Color(51, 65, 85);
    private static final Color COLOR_EXPULSIVO  = new Color(239, 68, 68);
    private static final Color COLOR_NOEXP      = new Color(34, 197, 94);
    private static final Font  FONT_TITULO      = new Font("Segoe UI", Font.BOLD, 22);
    private static final Font  FONT_LABEL       = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font  FONT_BOLD        = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font  FONT_MONO        = new Font("JetBrains Mono", Font.PLAIN, 12);

    // ─── Servicios ────────────────────────────────────────────────────────────
    private final ProcesoService procesoService = new ProcesoService();
    private final ProcesoRestServer restServer = new ProcesoRestServer();
    private List<Proceso> procesosActuales = new ArrayList<>();

    // ─── Componentes UI ───────────────────────────────────────────────────────
    private JSpinner spinCantidad;
    private JComboBox<String> combOrden;
    private JTextField txtCatalogo, txtNombreCatalogo;
    private JTable tablaProcesos;
    private DefaultTableModel modeloTabla;
    private JLabel lblEstadoServer;
    private JLabel lblContador;
    private JButton btnCapturar, btnIniciarServer, btnDetenerServer;
    private int puertoServer = 8085;

    public MainFrame() {
        super("SYSTEM — Gestión de Procesos | Universidad de Córdoba");
        configurarVentana();
        construirUI();
        iniciarServerAutomatico();
    }

    private void configurarVentana() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 750);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        getContentPane().setBackground(COLOR_FONDO);
        setLayout(new BorderLayout(0, 0));
    }

    private void construirUI() {
        add(crearHeader(), BorderLayout.NORTH);
        add(crearPanelCentral(), BorderLayout.CENTER);
        add(crearStatusBar(), BorderLayout.SOUTH);
    }

    // ─── Header ──────────────────────────────────────────────────────────────
    private JPanel crearHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(COLOR_PANEL);
        header.setBorder(new CompoundBorder(
            new MatteBorder(0, 0, 1, 0, COLOR_BORDE),
            new EmptyBorder(16, 24, 16, 24)
        ));

        // Logo + título
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        izq.setOpaque(false);
        JLabel icono = new JLabel("⚙");
        icono.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 28));
        icono.setForeground(COLOR_ACENTO);
        JPanel txtPanel = new JPanel(new GridLayout(2, 1));
        txtPanel.setOpaque(false);
        JLabel titulo = new JLabel("Gestión de Procesos — App 1");
        titulo.setFont(FONT_TITULO);
        titulo.setForeground(COLOR_TEXTO);
        JLabel subtitulo = new JLabel("Universidad de Córdoba · Sistemas Operativos");
        subtitulo.setFont(FONT_LABEL);
        subtitulo.setForeground(COLOR_TEXTO_SEC);
        txtPanel.add(titulo);
        txtPanel.add(subtitulo);
        izq.add(icono);
        izq.add(txtPanel);

        // Badge servidor
        lblEstadoServer = new JLabel("● Servidor Offline");
        lblEstadoServer.setFont(FONT_BOLD);
        lblEstadoServer.setForeground(new Color(239, 68, 68));

        header.add(izq, BorderLayout.WEST);
        header.add(lblEstadoServer, BorderLayout.EAST);
        return header;
    }

    // ─── Panel central ────────────────────────────────────────────────────────
    private JPanel crearPanelCentral() {
        JPanel centro = new JPanel(new BorderLayout(0, 16));
        centro.setBackground(COLOR_FONDO);
        centro.setBorder(new EmptyBorder(16, 16, 0, 16));
        centro.add(crearPanelControles(), BorderLayout.NORTH);
        centro.add(crearPanelTabla(), BorderLayout.CENTER);
        return centro;
    }

    private JPanel crearPanelControles() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(COLOR_PANEL);
        panel.setBorder(new CompoundBorder(
            new LineBorder(COLOR_BORDE, 1, true),
            new EmptyBorder(16, 20, 16, 20)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;

        // Row 0: Catálogo
        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(labelEstilo("N° Catálogo:"), gbc);
        gbc.gridx = 1;
        txtCatalogo = campoCampo("1", 80);
        panel.add(txtCatalogo, gbc);

        gbc.gridx = 2;
        panel.add(labelEstilo("Nombre Catálogo:"), gbc);
        gbc.gridx = 3; gbc.weightx = 1; gbc.fill = GridBagConstraints.HORIZONTAL;
        txtNombreCatalogo = campoCampo("Mi Catálogo 2026", 180);
        panel.add(txtNombreCatalogo, gbc);

        // Row 1: Captura
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
        panel.add(labelEstilo("Cantidad Procesos:"), gbc);
        gbc.gridx = 1;
        SpinnerNumberModel spinModel = new SpinnerNumberModel(5, 1, 50, 1);
        spinCantidad = new JSpinner(spinModel);
        estilizarSpinner(spinCantidad);
        panel.add(spinCantidad, gbc);

        gbc.gridx = 2;
        panel.add(labelEstilo("Ordenar por:"), gbc);
        gbc.gridx = 3;
        combOrden = new JComboBox<>(new String[]{"CPU (Mayor uso)", "Memoria (Mayor uso)"});
        estilizarCombo(combOrden);
        panel.add(combOrden, gbc);

        // Row 2: Botones
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 4;
        gbc.fill = GridBagConstraints.NONE;
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        btnPanel.setOpaque(false);

        btnCapturar = botonEstilo("⟳  Capturar Procesos", COLOR_ACENTO);
        btnIniciarServer = botonEstilo("▶  Iniciar Servidor REST", COLOR_ACENTO2);
        btnDetenerServer = botonEstilo("■  Detener Servidor", new Color(239, 68, 68));
        btnDetenerServer.setEnabled(false);

        btnCapturar.addActionListener(e -> capturarProcesos());
        btnIniciarServer.addActionListener(e -> iniciarServidor());
        btnDetenerServer.addActionListener(e -> detenerServidor());

        btnPanel.add(btnCapturar);
        btnPanel.add(btnIniciarServer);
        btnPanel.add(btnDetenerServer);
        panel.add(btnPanel, gbc);

        return panel;
    }

    private JPanel crearPanelTabla() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(COLOR_PANEL);
        panel.setBorder(new CompoundBorder(
            new LineBorder(COLOR_BORDE, 1, true),
            new EmptyBorder(0, 0, 0, 0)
        ));

        // Header tabla
        JPanel tablaHeader = new JPanel(new BorderLayout());
        tablaHeader.setBackground(COLOR_PANEL);
        tablaHeader.setBorder(new EmptyBorder(12, 16, 12, 16));
        JLabel tituloTabla = new JLabel("Listado de Procesos Capturados");
        tituloTabla.setFont(FONT_BOLD);
        tituloTabla.setForeground(COLOR_TEXTO);
        lblContador = new JLabel("0 procesos");
        lblContador.setFont(FONT_LABEL);
        lblContador.setForeground(COLOR_TEXTO_SEC);
        tablaHeader.add(tituloTabla, BorderLayout.WEST);
        tablaHeader.add(lblContador, BorderLayout.EAST);

        // Tabla
        String[] cols = {"Cat.", "Nombre Cat.", "PID", "Proceso", "Usuario", "Descripción", "Prioridad", "CPU%", "Mem%", "Quantum"};
        modeloTabla = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tablaProcesos = new JTable(modeloTabla);
        estilizarTabla(tablaProcesos);

        JScrollPane scroll = new JScrollPane(tablaProcesos);
        scroll.setBackground(COLOR_PANEL);
        scroll.getViewport().setBackground(new Color(22, 24, 38));
        scroll.setBorder(new MatteBorder(1, 0, 0, 0, COLOR_BORDE));

        panel.add(tablaHeader, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    // ─── Status bar ───────────────────────────────────────────────────────────
    private JPanel crearStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(new Color(15, 15, 25));
        bar.setBorder(new EmptyBorder(6, 16, 6, 16));
        JLabel info = new JLabel("REST API: http://localhost:" + puertoServer + "/api/procesos  |  App 2 Web: http://localhost:8080");
        info.setFont(FONT_MONO);
        info.setForeground(COLOR_TEXTO_SEC);
        bar.add(info, BorderLayout.WEST);
        JLabel ver = new JLabel("v1.0 — Ingeniería de Sistemas");
        ver.setFont(FONT_MONO);
        ver.setForeground(COLOR_ACENTO);
        bar.add(ver, BorderLayout.EAST);
        return bar;
    }

    // ─── Acciones ─────────────────────────────────────────────────────────────
    private void capturarProcesos() {
        btnCapturar.setEnabled(false);
        btnCapturar.setText("Capturando...");
        int cantidad = (int) spinCantidad.getValue();
        String orden = combOrden.getSelectedIndex() == 0 ? "cpu" : "memoria";

        SwingWorker<List<Proceso>, Void> worker = new SwingWorker<>() {
            @Override protected List<Proceso> doInBackground() {
                return procesoService.obtenerProcesosSO(cantidad, orden);
            }
            @Override protected void done() {
                try {
                    procesosActuales = get();
                    int catalogo = Integer.parseInt(txtCatalogo.getText().trim());
                    String nomCat = txtNombreCatalogo.getText().trim();
                    // Asignar catálogo y tiempos de llegada
                    for (int i = 0; i < procesosActuales.size(); i++) {
                        Proceso p = procesosActuales.get(i);
                        p.setCatalogo(catalogo * 100 + i + 1);
                        p.setNombreCatalogo(nomCat);
                        p.setTiempoLlegada(i == 0 ? 0 : procesosActuales.get(i-1).getTiempoLlegada() + 1);
                    }
                    actualizarTabla(procesosActuales);
                    restServer.actualizarCatalogo(procesosActuales, catalogo, nomCat);
                    lblContador.setText(procesosActuales.size() + " procesos capturados");
                    mostrarNotificacion("✔ " + procesosActuales.size() + " procesos capturados correctamente", COLOR_ACENTO2);
                } catch (Exception e) {
                    mostrarNotificacion("✘ Error al capturar: " + e.getMessage(), COLOR_EXPULSIVO);
                } finally {
                    btnCapturar.setEnabled(true);
                    btnCapturar.setText("⟳  Capturar Procesos");
                }
            }
        };
        worker.execute();
    }

    private void actualizarTabla(List<Proceso> procesos) {
        modeloTabla.setRowCount(0);
        for (Proceso p : procesos) {
            modeloTabla.addRow(new Object[]{
                p.getCatalogo(),
                p.getNombreCatalogo(),
                p.getPid(),
                p.getNombre(),
                p.getUsuario(),
                p.getDescripcion(),
                p.getPrioridadTexto(),
                String.format("%.1f%%", p.getCpuUso()),
                String.format("%.1f%%", p.getMemoriaUso()),
                p.getQuantum()
            });
        }
        // Renderer de prioridad con color
        tablaProcesos.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                boolean exp = "Expulsivo".equals(v);
                setForeground(exp ? COLOR_EXPULSIVO : COLOR_NOEXP);
                setFont(FONT_BOLD);
                setBackground(sel ? new Color(60, 70, 100) : new Color(22, 24, 38));
                return this;
            }
        });
    }

    private void iniciarServidor() {
        try {
            restServer.iniciar(puertoServer);
            lblEstadoServer.setText("● Servidor Online — puerto " + puertoServer);
            lblEstadoServer.setForeground(COLOR_ACENTO2);
            btnIniciarServer.setEnabled(false);
            btnDetenerServer.setEnabled(true);
            mostrarNotificacion("✔ REST API iniciada en http://localhost:" + puertoServer, COLOR_ACENTO2);
        } catch (Exception e) {
            mostrarNotificacion("✘ Error al iniciar servidor: " + e.getMessage(), COLOR_EXPULSIVO);
        }
    }

    private void detenerServidor() {
        restServer.detener();
        lblEstadoServer.setText("● Servidor Offline");
        lblEstadoServer.setForeground(COLOR_EXPULSIVO);
        btnIniciarServer.setEnabled(true);
        btnDetenerServer.setEnabled(false);
        mostrarNotificacion("Servidor REST detenido", COLOR_TEXTO_SEC);
    }

    private void iniciarServerAutomatico() {
        SwingUtilities.invokeLater(() -> {
            try {
                restServer.iniciar(puertoServer);
                lblEstadoServer.setText("● Servidor Online — puerto " + puertoServer);
                lblEstadoServer.setForeground(COLOR_ACENTO2);
                btnIniciarServer.setEnabled(false);
                btnDetenerServer.setEnabled(true);
            } catch (Exception ignored) {}
        });
    }

    private void mostrarNotificacion(String msg, Color color) {
        JLabel notif = new JLabel("  " + msg + "  ");
        notif.setFont(FONT_LABEL);
        notif.setForeground(color);
        notif.setOpaque(true);
        notif.setBackground(new Color(15, 15, 25));
        notif.setBorder(new EmptyBorder(4, 0, 4, 0));

        JOptionPane pane = new JOptionPane(notif, JOptionPane.PLAIN_MESSAGE);
        JDialog dlg = pane.createDialog(this, "");
        dlg.setAutoRequestFocus(false);
        Timer t = new Timer(2200, e -> dlg.dispose());
        t.setRepeats(false);
        t.start();
        dlg.setVisible(true);
    }

    // ─── Utilidades de estilo ─────────────────────────────────────────────────
    private JLabel labelEstilo(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(FONT_LABEL);
        l.setForeground(COLOR_TEXTO_SEC);
        return l;
    }

    private JTextField campoCampo(String defVal, int width) {
        JTextField f = new JTextField(defVal, width);
        f.setBackground(new Color(22, 24, 38));
        f.setForeground(COLOR_TEXTO);
        f.setCaretColor(COLOR_TEXTO);
        f.setFont(FONT_LABEL);
        f.setBorder(new CompoundBorder(
            new LineBorder(COLOR_BORDE, 1, true),
            new EmptyBorder(4, 8, 4, 8)
        ));
        return f;
    }

    private JButton botonEstilo(String texto, Color color) {
        JButton b = new JButton(texto);
        b.setFont(FONT_BOLD);
        b.setBackground(color);
        b.setForeground(Color.WHITE);
        b.setBorder(new EmptyBorder(8, 18, 8, 18));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            Color orig = color;
            public void mouseEntered(MouseEvent e) { b.setBackground(color.brighter()); }
            public void mouseExited(MouseEvent e) { b.setBackground(orig); }
        });
        return b;
    }

    private void estilizarSpinner(JSpinner s) {
        s.setFont(FONT_LABEL);
        s.getEditor().getComponent(0).setBackground(new Color(22, 24, 38));
        s.getEditor().getComponent(0).setForeground(COLOR_TEXTO);
        ((JSpinner.DefaultEditor) s.getEditor()).getTextField().setCaretColor(COLOR_TEXTO);
        s.setBorder(new LineBorder(COLOR_BORDE, 1, true));
    }

    private void estilizarCombo(JComboBox<?> c) {
        c.setFont(FONT_LABEL);
        c.setBackground(new Color(22, 24, 38));
        c.setForeground(COLOR_TEXTO);
        c.setBorder(new LineBorder(COLOR_BORDE, 1, true));
        c.setRenderer(new DefaultListCellRenderer() {
            public Component getListCellRendererComponent(JList<?> l, Object v, int idx, boolean sel, boolean foc) {
                super.getListCellRendererComponent(l, v, idx, sel, foc);
                setBackground(sel ? COLOR_ACENTO : new Color(28, 30, 45));
                setForeground(COLOR_TEXTO);
                setBorder(new EmptyBorder(4, 8, 4, 8));
                return this;
            }
        });
    }

    private void estilizarTabla(JTable tabla) {
        tabla.setFont(FONT_LABEL);
        tabla.setRowHeight(32);
        tabla.setBackground(new Color(22, 24, 38));
        tabla.setForeground(COLOR_TEXTO);
        tabla.setGridColor(COLOR_BORDE);
        tabla.setSelectionBackground(new Color(60, 70, 120));
        tabla.setSelectionForeground(COLOR_TEXTO);
        tabla.setShowHorizontalLines(true);
        tabla.setShowVerticalLines(false);
        tabla.setIntercellSpacing(new Dimension(0, 1));
        // Header
        JTableHeader header = tabla.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(new Color(28, 30, 45));
        header.setForeground(COLOR_TEXTO_SEC);
        header.setBorder(new MatteBorder(0, 0, 1, 0, COLOR_BORDE));
        // Anchos de columna
        int[] anchos = {50, 120, 70, 90, 90, 220, 100, 65, 65, 70};
        for (int i = 0; i < anchos.length && i < tabla.getColumnCount(); i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        // Renderer base oscuro
        DefaultTableCellRenderer baseRender = new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                setBackground(sel ? new Color(60, 70, 120)
                        : r % 2 == 0 ? new Color(22, 24, 38) : new Color(26, 28, 44));
                setForeground(COLOR_TEXTO);
                setBorder(new EmptyBorder(0, 8, 0, 8));
                return this;
            }
        };
        for (int i = 0; i < tabla.getColumnCount(); i++) {
            if (i != 6) tabla.getColumnModel().getColumn(i).setCellRenderer(baseRender);
        }
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}