package com.boox.server;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.image.BufferedImage;

final class InkTheme {
    static final Color BACKGROUND = new Color(0x10111D);
    static final Color TEXT = new Color(0xF4F3FF);
    static final Color MUTED = new Color(0xB1B4CB);
    static final Color BLUE = new Color(0xBBA1FF);
    static final Color ERROR = new Color(0xFF8F9C);
    static final Color INK = new Color(0x131524);
    static final Color GRID = new Color(0x343651);
    static final Color SIGNAL = new Color(0x58E4C4);
    static final Color PANEL = new Color(0x1D1F32);
    static final Color FIELD = new Color(0x292C43);

    private InkTheme() {}

    static Graphics2D smooth(Graphics original) {
        Graphics2D g = (Graphics2D) original.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    static BufferedImage logo(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(image.getGraphics());
        g.scale(size / 64.0, size / 64.0);
        g.setPaint(new GradientPaint(5, 5, new Color(0xB593FF), 54, 62, new Color(0x5845D7)));
        g.fillRoundRect(0, 0, 64, 64, 20, 20);
        g.setColor(Color.WHITE);
        g.fillPolygon(new int[]{12, 20, 36, 47, 43}, new int[]{51, 22, 17, 28, 44}, 5);
        g.setColor(new Color(0x7760EA));
        g.setStroke(new BasicStroke(3));
        g.drawLine(12, 51, 29, 34);
        g.fillOval(25, 30, 8, 8);
        g.setColor(SIGNAL);
        g.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(41, 12, 52, 23);
        g.dispose();
        return image;
    }

    static JPanel surface(Color color, int radius) {
        JPanel panel = new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = smooth(graphics);
                g.setColor(color);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
                g.setColor(isFocusOwner() ? BLUE : GRID);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
                g.dispose();
            }
        };
        panel.setOpaque(false);
        return panel;
    }

    static JComponent field(JComponent control) {
        if (!(control instanceof JComboBox || control instanceof JTextField)) {
            return control;
        }
        JPanel panel = surface(FIELD, 14);
        panel.setLayout(new BorderLayout());
        panel.setBorder(new EmptyBorder(0, 10, 0, 6));
        control.setForeground(TEXT);
        control.setBackground(FIELD);
        control.setFont(control.getFont().deriveFont(Font.PLAIN, 13f));
        if (control instanceof JComboBox<?> combo) {
            combo.setUI(new BasicComboBoxUI() {
                @Override protected JButton createArrowButton() {
                    JButton arrow = new JButton() {
                        @Override protected void paintComponent(Graphics graphics) {
                            Graphics2D g = smooth(graphics);
                            int x = getWidth() / 2;
                            int y = getHeight() / 2;
                            g.setColor(MUTED);
                            g.setStroke(new BasicStroke(1.6f));
                            g.drawPolyline(new int[]{x-4,x,x+4}, new int[]{y-2,y+2,y-2}, 3);
                            g.dispose();
                        }
                    };
                    arrow.setOpaque(false);
                    arrow.setBorder(null);
                    return arrow;
                }
                @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean focus) {}
            });
            combo.setRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                        int index, boolean selected, boolean focus) {
                    super.getListCellRendererComponent(list, value, index, selected, focus);
                    setBorder(new EmptyBorder(4, 0, 4, 0));
                    setBackground(selected ? new Color(0x524595) : FIELD);
                    setForeground(combo.isEnabled() ? TEXT : MUTED);
                    return this;
                }
            });
        } else if (control instanceof JTextField text) {
            text.setCaretColor(SIGNAL);
            text.setDisabledTextColor(MUTED);
            text.setSelectionColor(new Color(0x6044AE));
        }
        control.setOpaque(false);
        control.setBorder(null);
        control.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) {
                panel.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BLUE, 1, true), new EmptyBorder(0, 9, 0, 5)));
            }
            @Override public void focusLost(FocusEvent e) { panel.setBorder(new EmptyBorder(0, 10, 0, 6)); }
        });
        panel.add(control);
        return panel;
    }

    static final class Action extends JButton {
        private float hover;
        private final boolean primary;
        private final Timer transition = new Timer(16, e -> animate());

        Action(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setContentAreaFilled(false);
            setOpaque(false);
            setFocusPainted(false);
            setBorder(new EmptyBorder(5, 12, 5, 12));
            setForeground(Color.WHITE);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getModel().addChangeListener(e -> transition.start());
        }

        private void animate() {
            float target = isEnabled() && getModel().isRollover() ? 1 : 0;
            hover += (target - hover) * .26f;
            if (Math.abs(target - hover) < .02f) {
                hover = target;
                transition.stop();
            }
            repaint();
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            int w = getWidth();
            int h = getHeight();
            boolean stop = getText().startsWith("Stop");
            Color start = stop ? new Color(0xBA365F) : new Color(0x8051EA);
            Color end = stop ? new Color(0xA3334B) : new Color(0x5344CD);
            g.setPaint(primary ? new GradientPaint(0, 0, start, w, h, end) : FIELD);
            int radius = primary ? 24 : 14;
            g.fillRoundRect(0, 0, w, h, radius, radius);
            g.setColor(new Color(255, 255, 255, getModel().isPressed() ? 60 : (int) (hover * 32)));
            g.fillRoundRect(0, 0, w, h, radius, radius);
            if (hasFocus()) {
                g.setColor(BLUE);
                g.drawRoundRect(1, 1, w - 3, h - 3, radius, radius);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
