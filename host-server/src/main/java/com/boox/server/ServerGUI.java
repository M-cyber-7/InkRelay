package com.boox.server;

import static com.boox.server.InkTheme.*;

import com.boox.server.injector.InputInjector;
import com.boox.server.injector.windows.WindowsDisplays;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Path2D;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayDeque;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ExecutionException;

public final class ServerGUI extends JFrame {
    private static final int HISTORY_SIZE = 120;

    private final VirtualTabletServer server;
    private final boolean windows = VirtualTabletServer.isWindows();
    private final JComboBox<String> transport = new JComboBox<>(new String[]{"Wi-Fi (UDP)", "USB (ADB)"});
    private final JTextField port = new JTextField("9999");
    private final JTextField tabletAddress = new JTextField();
    private final JComboBox<String> hostAddress = new JComboBox<>();
    private final JTextField connection = new JTextField();
    private final JComboBox<DisplayOption> display = new JComboBox<>();
    private final JComboBox<String> orientation = new JComboBox<>(new String[]{"Portrait", "Landscape"});
    private final JComboBox<String> mapping = new JComboBox<>(new String[]{"Fit proportions", "Fill display"});
    private final JComboBox<String> output = new JComboBox<>(new String[]{"Windows Ink", "Mouse only"});
    private final JCheckBox pressure = new JCheckBox("Variable pen pressure", true);
    private final JButton copy = new InkTheme.Action("Copy", false);
    private final JButton startStop = new InkTheme.Action("Start server", true);
    private final JLabel status = label("Stopped", 14, true, MUTED);
    private final JLabel coordinates = label("Waiting for pen input", 13, false, MUTED);
    private final JLabel pressureValue = label("0%", 32, true, SIGNAL);
    private final JLabel hint = label(" ", 13, false, MUTED);
    private final Pad pad = new Pad();
    private final ArrayDeque<Float> pressureHistory = new ArrayDeque<>(HISTORY_SIZE);
    private final List<JComponent> settings = List.of(transport, port, tabletAddress,
            display, orientation, mapping, output, pressure);
    private volatile Sample incoming;
    private Sample displayed;
    private boolean running;
    private boolean busy;
    private boolean closing;

    public ServerGUI(VirtualTabletServer server) {
        super("InkRelay");
        this.server = server;
        setIconImage(logo(128));
        UIManager.put("ComboBox.disabledForeground", MUTED);
        UIManager.put("CheckBox.disabledText", MUTED);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        JPanel page = new JPanel(new BorderLayout(0, 12));
        page.setBackground(BACKGROUND);
        page.setBorder(new EmptyBorder(16, 24, 10, 24));
        page.add(header(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(18, 0));
        body.setOpaque(false);
        JPanel controls = new JPanel(new GridLayout(2, 1, 0, 12));
        controls.setOpaque(false);
        controls.setPreferredSize(new Dimension(412, 554));
        controls.add(connectionCard());
        controls.add(displayCard());
        body.add(controls, BorderLayout.WEST);
        body.add(inputCard(), BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);
        page.add(hint, BorderLayout.SOUTH);
        setContentPane(page);

        loadDisplays();
        loadAddresses();
        transport.addActionListener(e -> refreshConnection());
        hostAddress.addActionListener(e -> refreshConnection());
        port.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { refreshConnection(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { refreshConnection(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { refreshConnection(); }
        });
        output.addActionListener(e -> refreshConnection());
        startStop.addActionListener(e -> changeRunningState());
        refreshConnection();

        Timer timer = new Timer(32, e -> {
            refreshLiveInput();
            pad.animate();
        });
        timer.start();
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                closing = true;
                if (!busy && running) {
                    changeRunningState();
                } else if (!busy) {
                    dispose();
                }
            }
            @Override public void windowClosed(WindowEvent event) { timer.stop(); }
        });
        getRootPane().setDefaultButton(startStop);
        pack();
        setMinimumSize(new Dimension(896, 640));
        setLocationRelativeTo(null);
    }

    private JPanel header() {
        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 3));
        titles.setOpaque(false);
        titles.add(label("InkRelay", 28, true, TEXT));
        titles.add(status);
        header.add(new JLabel(new ImageIcon(logo(54))), BorderLayout.WEST);
        header.add(titles, BorderLayout.CENTER);
        startStop.setFont(startStop.getFont().deriveFont(Font.BOLD, 14f));
        startStop.setForeground(Color.WHITE);
        startStop.setBackground(BLUE);
        startStop.setOpaque(false);
        startStop.setBorder(new EmptyBorder(13, 22, 13, 22));
        startStop.setPreferredSize(new Dimension(148, 46));
        JPanel buttonArea = new JPanel(new GridBagLayout());
        buttonArea.setOpaque(false);
        buttonArea.add(startStop);
        header.add(buttonArea, BorderLayout.EAST);
        return header;
    }

    private JPanel connectionCard() {
        JPanel card = card("Connection");
        field(card, "Transport", transport);
        field(card, "Port", port);
        tabletAddress.setToolTipText("Optional. Accept Wi-Fi data only from this tablet IP address.");
        field(card, "Tablet IP filter", tabletAddress);
        field(card, "Host interface", hostAddress);
        connection.setEditable(false);
        JPanel value = new JPanel(new BorderLayout(5, 0));
        value.setOpaque(false);
        value.add(InkTheme.field(connection));
        value.add(copy, BorderLayout.EAST);
        copy.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                    new StringSelection(connection.getText()), null);
            setHint("Copied to clipboard.", MUTED);
        });
        field(card, "Tablet setup", value);
        return card;
    }

    private JPanel displayCard() {
        JPanel card = card("Display & pen");
        field(card, "Target display", display);
        field(card, "Tablet rotation", orientation);
        field(card, "Mapping", mapping);
        if (windows) {
            field(card, "Output", output);
            pressure.setOpaque(false);
            pressure.setForeground(TEXT);
            field(card, "Pressure", pressure);
        } else {
            card.add(label("Input is forwarded through Linux uinput.", 13, false, MUTED));
        }
        return card;
    }

    private JPanel inputCard() {
        JPanel card = card("Live pen input");
        JPanel values = new JPanel(new BorderLayout(0, 5));
        values.setOpaque(false);
        JPanel reading = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        reading.setOpaque(false);
        reading.add(pressureValue);
        reading.add(Box.createHorizontalStrut(14));
        reading.add(label("Tablet pressure", 13, false, MUTED));
        values.add(reading, BorderLayout.NORTH);
        values.add(coordinates, BorderLayout.CENTER);
        values.setAlignmentX(Component.LEFT_ALIGNMENT);
        values.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
        card.add(values);
        card.add(Box.createVerticalStrut(12));
        pad.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(pad);
        return card;
    }

    private static JPanel card(String title) {
        JPanel panel = surface(PANEL, 30);
        panel.setBorder(new EmptyBorder(16, 18, 12, 18));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(label(title, 18, true, BLUE));
        panel.add(Box.createVerticalStrut(12));
        return panel;
    }

    private static void field(JPanel card, String name, JComponent control) {
        JPanel row = new JPanel(new BorderLayout(9, 0));
        row.setOpaque(false);
        JLabel label = label(name, 13, false, MUTED);
        label.setPreferredSize(new Dimension(109, 26));
        label.setLabelFor(control);
        row.add(label, BorderLayout.WEST);
        row.add(InkTheme.field(control), BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(row);
        card.add(Box.createVerticalStrut(7));
    }

    private static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel label = new JLabel(text, SwingConstants.LEFT);
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, (float) size));
        label.setForeground(color);
        return label;
    }

    private void loadDisplays() {
        if (windows) {
            for (WindowsDisplays.Display nativeDisplay : WindowsDisplays.monitors()) {
                String name = nativeDisplay.name().replace("\\\\.\\", "");
                display.addItem(new DisplayOption(name, nativeDisplay.bounds()));
            }
        } else {
            GraphicsDevice[] devices = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
            for (int i = 0; i < devices.length; i++) {
                display.addItem(new DisplayOption("Display " + (i + 1),
                        devices[i].getDefaultConfiguration().getBounds()));
            }
        }
    }

    private void loadAddresses() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface adapter = interfaces.nextElement();
                if (!adapter.isUp() || adapter.isLoopback()) {
                    continue;
                }
                adapter.inetAddresses().filter(Inet4Address.class::isInstance)
                        .map(InetAddress::getHostAddress).forEach(hostAddress::addItem);
            }
        } catch (SocketException e) {
            setHint("Could not read local network interfaces.", InkTheme.ERROR);
        }
    }

    private boolean isUsb() {
        return transport.getSelectedIndex() == 1;
    }

    private void refreshConnection() {
        boolean usb = isUsb();
        String number = port.getText().trim();
        String address = (String) hostAddress.getSelectedItem();
        connection.setText(usb ? "adb reverse tcp:" + number + " tcp:" + number
                : address == null ? "" : address + ":" + number);
        connection.setCaretPosition(0);
        hostAddress.setEnabled(!usb && hostAddress.getItemCount() > 0);
        tabletAddress.setEnabled(!usb && !running && !busy);
        pressure.setEnabled(windows && !running && !busy && output.getSelectedIndex() == 0);
        copy.setEnabled(!connection.getText().isBlank());
    }

    private void changeRunningState() {
        if (busy) {
            return;
        }
        boolean stopping = running;
        int number;
        DisplayOption target = (DisplayOption) display.getSelectedItem();
        try {
            number = Integer.parseInt(port.getText().trim());
            if (number < 1 || number > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            setHint("Enter a port from 1 to 65535.", InkTheme.ERROR);
            port.requestFocusInWindow();
            return;
        }
        if (!stopping && target == null) {
            setHint("No target display is available.", InkTheme.ERROR);
            return;
        }

        boolean usb = isUsb();
        String tablet = tabletAddress.getText().trim();
        if (!usb && !tablet.isEmpty() && !tablet.matches("[0-9.]+|[0-9a-fA-F:.]*:[0-9a-fA-F:.]*")) {
            setHint("Enter the tablet’s numeric IP address, or leave the field blank.", InkTheme.ERROR);
            return;
        }
        String mode = mapping.getSelectedIndex() == 0 ? "letterbox" : "stretch";
        boolean landscape = orientation.getSelectedIndex() == 1;
        boolean forwardPressure = pressure.isSelected();
        boolean mouse = windows && output.getSelectedIndex() == 1;
        busy = true;
        setRunningControls();
        setHint(" ", MUTED);

        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                if (stopping) {
                    server.stopServer();
                } else {
                    InetAddress allowed = usb || tablet.isEmpty() ? null : InetAddress.getByName(tablet);
                    server.startServer(usb, number, allowed, target.bounds(), mode, landscape, forwardPressure, mouse,
                            (x, y, mx, my, value, action) -> incoming = new Sample(mx, my, value, action));
                }
                return null;
            }

            @Override protected void done() {
                boolean success = false;
                try {
                    get();
                    running = !stopping;
                    success = true;
                    if (stopping) {
                        incoming = null;
                        displayed = null;
                        pressureHistory.clear();
                        pressureValue.setText("0%");
                        coordinates.setText("Waiting for pen input");
                        pad.repaint();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    setHint(e.getCause().getMessage(), InkTheme.ERROR);
                } finally {
                    busy = false;
                    if (closing && running && success) {
                        changeRunningState();
                    } else if (closing) {
                        dispose();
                    } else {
                        setRunningControls();
                    }
                }
            }
        }.execute();
    }

    private void setRunningControls() {
        startStop.setText(running ? "Stop server" : "Start server");
        startStop.setEnabled(!busy);
        status.setText(busy ? (running ? "Stopping…" : "Starting…")
                : running ? "Listening for pen input" : "Stopped");
        status.setForeground(running ? SIGNAL : MUTED);
        settings.forEach(component -> component.setEnabled(!running && !busy));
        refreshConnection();
        pad.repaint();
    }

    private void refreshLiveInput() {
        if (!running || busy) {
            return;
        }
        String error = server.getError();
        if (error != null) {
            setHint(error, InkTheme.ERROR);
        }
        Sample sample = incoming;
        if (sample == null || sample == displayed) {
            return;
        }
        displayed = sample;
        pad.lastSample = System.nanoTime();
        float value = sample.touching() ? sample.pressure() : 0;
        pressureValue.setText(Math.round(value * 100) + "%");
        String action = sample.touching() ? "Contact" : switch (sample.action()) {
            case InputInjector.ACTION_UP -> "Lifted";
            case InputInjector.ACTION_HOVER_EXIT -> "Out of range";
            default -> "Hovering";
        };
        coordinates.setText(String.format("%s   ·   X %.1f%%   Y %.1f%%",
                action, 100 * sample.x(), 100 * sample.y()));
        status.setText("Receiving pen input");
        if (pressureHistory.size() == HISTORY_SIZE) {
            pressureHistory.removeFirst();
        }
        pressureHistory.addLast(value);
        pad.repaint();
    }

    private void setHint(String text, Color color) {
        hint.setText(text == null ? " " : text);
        hint.setForeground(color);
    }

    private record DisplayOption(String name, Rectangle bounds) {
        @Override public String toString() { return name + "  ·  " + bounds.width + " × " + bounds.height; }
    }

    private record Sample(float x, float y, float pressure, int action) {
        boolean touching() { return action == InputInjector.ACTION_DOWN || action == InputInjector.ACTION_MOVE; }
    }

    private final class Pad extends JPanel {
        private float meter;
        private long lastSample;

        void animate() {
            float target = displayed != null && displayed.touching() ? displayed.pressure() : 0;
            if (Math.abs(meter - target) > .001f) {
                meter += (target - meter) * .25f;
                repaint();
            } else if (meter != target) {
                meter = target;
                repaint();
            }
            if (running && !busy && displayed != null && System.nanoTime() - lastSample > 2_000_000_000L) {
                status.setText("Listening for pen input");
            }
        }

        Pad() {
            setOpaque(false);
            setPreferredSize(new Dimension(450, 360));
            getAccessibleContext().setAccessibleName("Live display position and pressure history");
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            g.setPaint(new GradientPaint(0, 0, new Color(0x23243E), width, height, INK));
            g.fillRoundRect(0, 0, width, height, 18, 18);

            int left = 20;
            int right = width - 20;
            int top = 61;
            int plotBottom = height - 116;
            int historyTop = height - 65;
            int historyBottom = height - 20;
            g.setColor(SIGNAL);
            g.setFont(getFont().deriveFont(Font.BOLD, 12f));
            g.setColor(GRID);
            g.fillRoundRect(left, 16, right - left, 8, 8, 8);
            g.setPaint(new GradientPaint(left, 0, BLUE, right, 0, SIGNAL));
            g.fillRoundRect(left, 16, Math.round(meter * (right - left)), 8, 8, 8);
            g.setColor(MUTED);
            g.drawString("Mapped position", left, 49);
            g.drawString("Recent pressure", left, historyTop - 10);
            g.setColor(GRID);
            for (int line = 0; line <= 4; line++) {
                int x = left + (right - left) * line / 4;
                int y = top + (plotBottom - top) * line / 4;
                g.drawLine(x, top, x, plotBottom);
                g.drawLine(left, y, right, y);
            }
            g.drawLine(left, historyBottom, right, historyBottom);
            if (displayed == null) {
                String message = running ? "Move your pen on the tablet" : "Start the server to preview pen input";
                int textWidth = g.getFontMetrics().stringWidth(message);
                int mid = (top + plotBottom) / 2;
                g.setColor(INK);
                g.fillRoundRect((width - textWidth) / 2 - 14, mid - 17, textWidth + 28, 34, 20, 20);
                g.setColor(MUTED);
                g.drawString(message, (width - textWidth) / 2, mid + 4);
            }

            if (displayed != null && displayed.action() != InputInjector.ACTION_HOVER_EXIT) {
                int x = left + Math.round(displayed.x() * (right - left));
                int y = top + Math.round(displayed.y() * (plotBottom - top));
                int radius = displayed.touching() ? 6 + Math.round(displayed.pressure() * 8) : 5;
                g.setColor(SIGNAL);
                g.setStroke(new BasicStroke(2f));
                g.drawOval(x - radius, y - radius, radius * 2, radius * 2);
                if (displayed.touching()) {
                    g.fillOval(x - 3, y - 3, 6, 6);
                }
            }

            if (!pressureHistory.isEmpty()) {
                Path2D trace = new Path2D.Float();
                int index = HISTORY_SIZE - pressureHistory.size();
                for (float value : pressureHistory) {
                    double x = left + (right - left) * index++ / (HISTORY_SIZE - 1.0);
                    double y = historyBottom - (historyBottom - historyTop) * value;
                    if (trace.getCurrentPoint() == null) {
                        trace.moveTo(x, y);
                    } else {
                        trace.lineTo(x, y);
                    }
                }
                g.setColor(SIGNAL);
                g.setStroke(new BasicStroke(2f));
                g.draw(trace);
                trace.lineTo(right, historyBottom);
                trace.lineTo(left + (right - left) * (HISTORY_SIZE - pressureHistory.size())
                        / (HISTORY_SIZE - 1.0), historyBottom);
                trace.closePath();
                g.setPaint(new GradientPaint(0, historyTop, new Color(88, 228, 196, 95),
                        0, historyBottom, new Color(88, 228, 196, 0)));
                g.fill(trace);
            }
            g.dispose();
        }
    }
}



