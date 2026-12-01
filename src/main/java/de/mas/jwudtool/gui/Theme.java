/*
 * Dark UI kit for JWUDTool GUI. Pure Swing, no external libraries, Java 8+.
 */

package de.mas.jwudtool.gui;


import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.UIResource;
import javax.swing.plaf.basic.BasicProgressBarUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;

public final class Theme {
    private Theme() {
    }

    // ------------------------------------------------------------ palette
    public static final Color BG = new Color(0x0E1014);
    public static final Color SURFACE = new Color(0x161920);
    public static final Color SURFACE2 = new Color(0x1D2129);
    public static final Color SURFACE3 = new Color(0x262B35);
    public static final Color INPUT = new Color(0x0B0D11);
    public static final Color BORDER = new Color(0x272C36);
    public static final Color BORDER2 = new Color(0x363C49);
    public static final Color TEXT = new Color(0xE7EAF0);
    public static final Color TEXT2 = new Color(0xB4BCCB);
    public static final Color MUTED = new Color(0x7D8799);
    public static final Color FAINT = new Color(0x4C5466);
    public static final Color ACCENT = new Color(0x3D8BFF);
    public static final Color ACCENT_HOVER = new Color(0x5C9EFF);
    public static final Color ACCENT_PRESS = new Color(0x2F74DB);
    public static final Color GOOD = new Color(0x34D399);
    public static final Color WARN = new Color(0xF5B547);
    public static final Color BAD = new Color(0xFF5D6E);
    public static final Color SELECTION = mix(SURFACE, ACCENT, 0.22);

    public static Font UI;
    public static Font UI_BOLD;
    public static Font MONO;

    public static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    public static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    public static Graphics2D aa(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    // ------------------------------------------------------------ install

    private static Font pick(int style, float size, String... names) {
        Set<String> have = new HashSet<String>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String n : names) {
            if (have.contains(n)) return new Font(n, style, Math.round(size)).deriveFont(size);
        }
        return new Font(names[names.length - 1], style, Math.round(size)).deriveFont(size);
    }

    public static void install() {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        UI = pick(Font.PLAIN, 13f, "Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Noto Sans", "Ubuntu", "Cantarell", "DejaVu Sans",
                Font.SANS_SERIF);
        UI_BOLD = UI.deriveFont(Font.BOLD);
        MONO = pick(Font.PLAIN, 12f, "Cascadia Mono", "Consolas", "JetBrains Mono", "SF Mono", "Menlo", "Ubuntu Mono", "DejaVu Sans Mono",
                Font.MONOSPACED);

        MetalLookAndFeel.setCurrentTheme(new DarkMetal());
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (Exception ignored) {
        }
        Object[] d = {
                "Panel.background", BG,
                "Label.foreground", TEXT,
                "OptionPane.background", SURFACE,
                "OptionPane.messageForeground", TEXT,
                "OptionPane.messageFont", UI,
                "OptionPane.buttonFont", UI_BOLD,
                "Button.background", SURFACE3,
                "Button.foreground", TEXT,
                "Button.select", BORDER2,
                "Button.focus", alpha(ACCENT, 0),
                "Button.disabledText", FAINT,
                "Button.border", new BorderUIResource(BorderFactory.createCompoundBorder(new LineRound(BORDER2), new EmptyBorder(6, 14, 6, 14))),
                "ToggleButton.background", SURFACE2,
                "ToggleButton.foreground", TEXT,
                "CheckBox.foreground", TEXT,
                "CheckBox.background", BG,
                "CheckBox.disabledText", FAINT,
                "RadioButton.foreground", TEXT,
                "RadioButton.background", BG,
                "RadioButton.disabledText", FAINT,
                "TextField.background", INPUT,
                "TextField.foreground", TEXT,
                "TextField.caretForeground", TEXT,
                "TextField.selectionBackground", SELECTION,
                "TextField.selectionForeground", TEXT,
                "TextField.inactiveForeground", MUTED,
                "TextField.inactiveBackground", SURFACE,
                "TextField.border", new RoundBorder(),
                "PasswordField.background", INPUT,
                "PasswordField.foreground", TEXT,
                "PasswordField.caretForeground", TEXT,
                "PasswordField.border", new RoundBorder(),
                "FormattedTextField.background", INPUT,
                "FormattedTextField.foreground", TEXT,
                "TextArea.background", INPUT,
                "TextArea.foreground", TEXT2,
                "TextArea.caretForeground", TEXT,
                "TextArea.selectionBackground", SELECTION,
                "Table.background", SURFACE,
                "Table.foreground", TEXT,
                "Table.selectionBackground", SELECTION,
                "Table.selectionForeground", TEXT,
                "Table.gridColor", BORDER,
                "Table.focusCellHighlightBorder", new BorderUIResource(new EmptyBorder(0, 0, 0, 0)),
                "TableHeader.background", SURFACE,
                "TableHeader.foreground", MUTED,
                "List.background", INPUT,
                "List.foreground", TEXT,
                "List.selectionBackground", SELECTION,
                "List.selectionForeground", TEXT,
                "ComboBox.background", INPUT,
                "ComboBox.foreground", TEXT,
                "ComboBox.selectionBackground", SELECTION,
                "ComboBox.selectionForeground", TEXT,
                "ComboBox.buttonBackground", SURFACE3,
                "ScrollPane.background", SURFACE,
                "Viewport.background", SURFACE,
                "ScrollBarUI", ThinScrollBarUI.class.getName(),
                "ToolTip.background", SURFACE3,
                "ToolTip.foreground", TEXT,
                "ToolTip.border", new BorderUIResource(BorderFactory.createCompoundBorder(new LineRound(BORDER2), new EmptyBorder(4, 8, 4, 8))),
                "ToolTip.font", UI,
                "SplitPane.background", BG,
                "SplitPane.border", new BorderUIResource(new EmptyBorder(0, 0, 0, 0)),
                "FileChooser.listViewBackground", INPUT,
                "Separator.foreground", BORDER,
                "TitledBorder.titleColor", TEXT2,
        };
        for (int i = 0; i < d.length; i += 2) {
            Object v = d[i + 1];
            if (v instanceof Color && !(v instanceof UIResource)) v = new ColorUIResource((Color) v);
            UIManager.put(d[i], v);
        }
    }

    /** Makes Metal-drawn parts (file chooser, message boxes, menus) dark too. */
    static final class DarkMetal extends DefaultMetalTheme {
        @Override public String getName() { return "Dark"; }
        @Override protected ColorUIResource getPrimary1() { return new ColorUIResource(ACCENT); }
        @Override protected ColorUIResource getPrimary2() { return new ColorUIResource(ACCENT_PRESS); }
        @Override protected ColorUIResource getPrimary3() { return new ColorUIResource(SELECTION); }
        @Override protected ColorUIResource getSecondary1() { return new ColorUIResource(BORDER2); }
        @Override protected ColorUIResource getSecondary2() { return new ColorUIResource(BORDER); }
        @Override protected ColorUIResource getSecondary3() { return new ColorUIResource(SURFACE); }
        @Override protected ColorUIResource getWhite() { return new ColorUIResource(INPUT); }
        @Override protected ColorUIResource getBlack() { return new ColorUIResource(TEXT); }
        @Override public ColorUIResource getControlTextColor() { return new ColorUIResource(TEXT); }
        @Override public ColorUIResource getSystemTextColor() { return new ColorUIResource(TEXT); }
        @Override public ColorUIResource getUserTextColor() { return new ColorUIResource(TEXT); }
        @Override public ColorUIResource getInactiveControlTextColor() { return new ColorUIResource(FAINT); }
        @Override public ColorUIResource getMenuForeground() { return new ColorUIResource(TEXT); }
        @Override public FontUIResource getControlTextFont() { return new FontUIResource(UI); }
        @Override public FontUIResource getSystemTextFont() { return new FontUIResource(UI); }
        @Override public FontUIResource getUserTextFont() { return new FontUIResource(UI); }
        @Override public FontUIResource getMenuTextFont() { return new FontUIResource(UI); }
        @Override public FontUIResource getWindowTitleFont() { return new FontUIResource(UI_BOLD); }
        @Override public FontUIResource getSubTextFont() { return new FontUIResource(UI.deriveFont(11f)); }
    }

    // ------------------------------------------------------------ borders

    /** Rounded input border that lights up when focused. */
    public static final class RoundBorder extends AbstractBorder implements UIResource {
        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = aa(g);
            g2.setColor(c.hasFocus() && c.isEnabled() ? ACCENT : BORDER2);
            g2.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 10, 10));
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(8, 11, 8, 11);
        }

        @Override
        public Insets getBorderInsets(Component c, Insets i) {
            i.set(8, 11, 8, 11);
            return i;
        }
    }

    static final class LineRound extends AbstractBorder {
        private final Color color;

        LineRound(Color color) {
            this.color = color;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = aa(g);
            g2.setColor(color);
            g2.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 10, 10));
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(1, 1, 1, 1);
        }
    }

    // ------------------------------------------------------------ components

    /** Rounded surface panel. */
    public static class Card extends JPanel {
        private final Color fill;

        public Card(LayoutManager lm) {
            this(lm, SURFACE);
        }

        public Card(LayoutManager lm, Color fill) {
            super(lm);
            this.fill = fill;
            setOpaque(false);
            setBorder(new EmptyBorder(13, 18, 13, 18));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            g2.setColor(fill);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 18, 18));
            g2.setColor(BORDER);
            g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 18, 18));
            g2.dispose();
        }
    }

    public static JPanel transparent(LayoutManager lm) {
        JPanel p = new JPanel(lm);
        p.setOpaque(false);
        return p;
    }

    public static JLabel label(String text, Font f, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }

    public static JLabel title(String text) {
        return label(text, UI_BOLD.deriveFont(14f), TEXT);
    }

    public static JLabel muted(String text) {
        return label(text, UI.deriveFont(12f), MUTED);
    }

    public static JLabel caption(String text) {
        return label(text.toUpperCase(), UI_BOLD.deriveFont(10.5f), MUTED);
    }

    public enum Kind {
        PRIMARY, SECONDARY, GHOST, CHIP
    }

    public static class FlatButton extends JButton {
        private final Kind kind;
        private boolean hover;

        public FlatButton(String text, Kind kind) {
            super(text);
            this.kind = kind;
            setContentAreaFilled(false);
            setBorderPainted(true);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            switch (kind) {
                case PRIMARY:
                    setFont(UI_BOLD.deriveFont(14f));
                    setForeground(Color.WHITE);
                    setBorder(new EmptyBorder(10, 26, 10, 26));
                    break;
                case CHIP:
                    setFont(MONO.deriveFont(11f));
                    setForeground(TEXT2);
                    setBorder(new EmptyBorder(4, 10, 4, 10));
                    break;
                case GHOST:
                    setFont(UI.deriveFont(12.5f));
                    setForeground(TEXT2);
                    setBorder(new EmptyBorder(7, 12, 7, 12));
                    break;
                default:
                    setFont(UI.deriveFont(12.5f));
                    setForeground(TEXT);
                    setBorder(new EmptyBorder(7, 14, 7, 14));
            }
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            boolean on = isEnabled();
            boolean pressed = getModel().isArmed() && getModel().isPressed();
            double w = getWidth(), h = getHeight();
            double arc = kind == Kind.CHIP ? h : 12;
            RoundRectangle2D shape = new RoundRectangle2D.Double(0, 0, w, h, arc, arc);
            RoundRectangle2D edge = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, arc, arc);
            if (!on) g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            switch (kind) {
                case PRIMARY:
                    g2.setColor(pressed ? ACCENT_PRESS : hover && on ? ACCENT_HOVER : ACCENT);
                    g2.fill(shape);
                    break;
                case SECONDARY:
                case CHIP:
                    g2.setColor(pressed ? SURFACE2 : hover && on ? SURFACE3 : SURFACE2);
                    g2.fill(shape);
                    g2.setColor(hover && on ? BORDER2 : BORDER);
                    g2.draw(edge);
                    break;
                default:
                    if (hover && on) {
                        g2.setColor(SURFACE3);
                        g2.fill(shape);
                    }
            }
            if (isFocusOwner() && on) {
                g2.setColor(alpha(ACCENT, 160));
                g2.draw(edge);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static FlatButton button(String text, Kind kind, ActionListener l) {
        FlatButton b = new FlatButton(text, kind);
        if (l != null) b.addActionListener(l);
        return b;
    }

    /** Text field with a rounded dark background. */
    public static class Field extends JTextField {
        public Field() {
            setOpaque(false);
            setBorder(new RoundBorder());
            setBackground(INPUT);
            setForeground(TEXT);
            setCaretColor(TEXT);
            setSelectionColor(SELECTION);
            setFont(UI);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            g2.setColor(isEnabled() ? getBackground() : SURFACE);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class SecretField extends JPasswordField {
        public SecretField() {
            setOpaque(false);
            setBorder(new RoundBorder());
            setBackground(INPUT);
            setForeground(TEXT);
            setCaretColor(TEXT);
            setSelectionColor(SELECTION);
            setFont(MONO.deriveFont(13f));
            setEchoChar('•');
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            g2.setColor(getBackground());
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static JScrollPane scroll(Component c, Color bg) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setViewportBorder(null);
        sp.getViewport().setBackground(bg);
        sp.setBackground(bg);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.setCorner(JScrollPane.UPPER_RIGHT_CORNER, plain(bg));
        sp.setCorner(JScrollPane.LOWER_RIGHT_CORNER, plain(bg));
        return sp;
    }

    private static JComponent plain(Color bg) {
        JPanel p = new JPanel();
        p.setBackground(bg);
        return p;
    }

    // -------------------------------------------------- switch / radio icons

    public static JCheckBox toggle(String text) {
        JCheckBox b = new JCheckBox(text);
        b.setOpaque(false);
        b.setFont(UI.deriveFont(13f));
        b.setForeground(TEXT);
        b.setFocusPainted(false);
        b.setIconTextGap(12);
        b.setBorder(new EmptyBorder(3, 0, 3, 0));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setIcon(new SwitchIcon(false, true));
        b.setSelectedIcon(new SwitchIcon(true, true));
        b.setRolloverIcon(new SwitchIcon(false, true));
        b.setRolloverSelectedIcon(new SwitchIcon(true, true));
        b.setDisabledIcon(new SwitchIcon(false, false));
        b.setDisabledSelectedIcon(new SwitchIcon(true, false));
        return b;
    }

    static final class SwitchIcon implements Icon {
        private final boolean on, enabled;

        SwitchIcon(boolean on, boolean enabled) {
            this.on = on;
            this.enabled = enabled;
        }

        public int getIconWidth() { return 34; }
        public int getIconHeight() { return 20; }

        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = aa(g);
            if (!enabled) g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            g2.setColor(on ? ACCENT : SURFACE3);
            g2.fill(new RoundRectangle2D.Double(x, y, 34, 20, 20, 20));
            if (!on) {
                g2.setColor(BORDER2);
                g2.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, 33, 19, 19, 19));
            }
            g2.setColor(on ? Color.WHITE : TEXT2);
            g2.fill(new Ellipse2D.Double(on ? x + 17 : x + 3, y + 3, 14, 14));
            g2.dispose();
        }
    }

    public static JRadioButton radio(String text) {
        JRadioButton b = new JRadioButton(text);
        b.setOpaque(false);
        b.setFont(UI.deriveFont(13f));
        b.setForeground(TEXT);
        b.setFocusPainted(false);
        b.setIconTextGap(10);
        b.setBorder(new EmptyBorder(4, 0, 4, 0));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setIcon(new RadioIcon(false, true));
        b.setSelectedIcon(new RadioIcon(true, true));
        b.setRolloverIcon(new RadioIcon(false, true));
        b.setRolloverSelectedIcon(new RadioIcon(true, true));
        b.setDisabledIcon(new RadioIcon(false, false));
        b.setDisabledSelectedIcon(new RadioIcon(true, false));
        return b;
    }

    static final class RadioIcon implements Icon {
        private final boolean on, enabled;

        RadioIcon(boolean on, boolean enabled) {
            this.on = on;
            this.enabled = enabled;
        }

        public int getIconWidth() { return 18; }
        public int getIconHeight() { return 18; }

        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = aa(g);
            if (!enabled) g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            g2.setColor(INPUT);
            g2.fill(new Ellipse2D.Double(x + 1, y + 1, 16, 16));
            g2.setStroke(new BasicStroke(on ? 2f : 1.3f));
            g2.setColor(on ? ACCENT : BORDER2);
            g2.draw(new Ellipse2D.Double(x + 1.5, y + 1.5, 15, 15));
            if (on) g2.fill(new Ellipse2D.Double(x + 5.5, y + 5.5, 7, 7));
            g2.dispose();
        }
    }

    public static final class DotIcon implements Icon {
        private final Color color;

        public DotIcon(Color color) {
            this.color = color;
        }

        public int getIconWidth() { return 8; }
        public int getIconHeight() { return 8; }

        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = aa(g);
            g2.setColor(alpha(color, 60));
            g2.fill(new Ellipse2D.Double(x - 2, y - 2, 12, 12));
            g2.setColor(color);
            g2.fill(new Ellipse2D.Double(x, y, 8, 8));
            g2.dispose();
        }
    }

    public static final class GlyphIcon implements Icon {
        private final String glyph;
        private final int size;
        private final Color color;

        public GlyphIcon(String glyph, int size, Color color) {
            this.glyph = glyph;
            this.size = size;
            this.color = color;
        }

        public int getIconWidth() { return size; }
        public int getIconHeight() { return size; }

        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = aa(g);
            glyph(g2, glyph, x, y, size, color);
            g2.dispose();
        }
    }

    // --------------------------------------------------------- segmented

    public static final class Segmented extends JPanel {
        private final List<JToggleButton> buttons = new ArrayList<JToggleButton>();
        private final String[] values;

        public Segmented(String[] values, String[] labels) {
            super(new FlowLayout(FlowLayout.LEFT, 2, 0));
            this.values = values;
            setOpaque(false);
            setBorder(new EmptyBorder(3, 3, 3, 3));
            ButtonGroup g = new ButtonGroup();
            for (int i = 0; i < values.length; i++) {
                JToggleButton b = new JToggleButton(labels[i]) {
                    @Override
                    protected void paintComponent(Graphics gr) {
                        Graphics2D g2 = aa(gr);
                        if (isSelected()) {
                            g2.setColor(SURFACE3);
                            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 8, 8));
                        }
                        g2.dispose();
                        setForeground(isSelected() ? TEXT : MUTED);
                        super.paintComponent(gr);
                    }
                };
                b.setContentAreaFilled(false);
                b.setBorderPainted(false);
                b.setFocusPainted(false);
                b.setOpaque(false);
                b.setFont(UI.deriveFont(12.5f));
                b.setBorder(new EmptyBorder(5, 14, 5, 14));
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                g.add(b);
                buttons.add(b);
                add(b);
            }
            buttons.get(0).setSelected(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            g2.setColor(INPUT);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 11, 11));
            g2.setColor(BORDER);
            g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 11, 11));
            g2.dispose();
        }

        public String getSelected() {
            for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).isSelected()) return values[i];
            return values[0];
        }

        public void setSelected(String v) {
            for (int i = 0; i < values.length; i++) if (values[i].equals(v)) buttons.get(i).setSelected(true);
        }

        public void addActionListener(ActionListener l) {
            for (JToggleButton b : buttons) b.addActionListener(l);
        }

        @Override
        public void setEnabled(boolean e) {
            super.setEnabled(e);
            for (JToggleButton b : buttons) b.setEnabled(e);
        }
    }

    // ------------------------------------------------------------ tiles

    /** Selectable card used for choosing the action. */
    public static final class Tile extends JToggleButton {
        private final String glyph, heading, sub;
        private boolean hover;

        public Tile(String glyph, String heading, String sub) {
            this.glyph = glyph;
            this.heading = heading;
            this.sub = sub;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(150, 54));
            setMinimumSize(new Dimension(110, 54));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int w = getWidth(), h = getHeight();
            boolean sel = isSelected();
            g2.setColor(sel ? mix(SURFACE2, ACCENT, 0.13) : hover ? SURFACE3 : SURFACE2);
            g2.fill(new RoundRectangle2D.Double(0, 0, w, h, 14, 14));
            g2.setStroke(new BasicStroke(sel ? 1.6f : 1f));
            g2.setColor(sel ? ACCENT : hover ? BORDER2 : BORDER);
            g2.draw(new RoundRectangle2D.Double(0.8, 0.8, w - 1.6, h - 1.6, 14, 14));
            int box = 34, bx = 12, by = (h - box) / 2;
            g2.setStroke(new BasicStroke(1f));
            g2.setColor(sel ? ACCENT : SURFACE3);
            g2.fill(new RoundRectangle2D.Double(bx, by, box, box, 10, 10));
            glyph(g2, glyph, bx + 7, by + 7, 20, sel ? Color.WHITE : TEXT2);
            int tx = bx + box + 12, avail = w - tx - 10;
            g2.setFont(UI_BOLD.deriveFont(13f));
            g2.setColor(TEXT);
            FontMetrics fm = g2.getFontMetrics();
            int ty = h / 2 - 2;
            g2.drawString(ellipsize(heading, fm, avail), tx, ty);
            g2.setFont(UI.deriveFont(11.5f));
            g2.setColor(sel ? TEXT2 : MUTED);
            FontMetrics fm2 = g2.getFontMetrics();
            g2.drawString(ellipsize(sub, fm2, avail), tx, ty + fm2.getAscent() + 3);
            if (isFocusOwner()) {
                g2.setColor(alpha(ACCENT, 120));
                g2.draw(new RoundRectangle2D.Double(2.5, 2.5, w - 5, h - 5, 12, 12));
            }
            g2.dispose();
        }
    }

    static String ellipsize(String s, FontMetrics fm, int width) {
        if (fm.stringWidth(s) <= width) return s;
        String e = "…";
        int n = s.length();
        while (n > 0 && fm.stringWidth(s.substring(0, n) + e) > width) n--;
        return s.substring(0, n) + e;
    }

    // ------------------------------------------------------------ drop zone

    public static final class DropZone extends JComponent {
        private boolean hover;
        private boolean dragging;

        public DropZone(final Runnable onClick) {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(400, 170));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        public void setDragging(boolean d) {
            if (d != dragging) {
                dragging = d;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = aa(g);
            int w = getWidth(), h = getHeight();
            boolean lit = hover || dragging;
            g2.setColor(dragging ? alpha(ACCENT, 28) : lit ? alpha(ACCENT, 12) : alpha(INPUT, 255));
            g2.fill(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 16, 16));
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] { 6f, 6f }, 0f));
            g2.setColor(lit ? ACCENT : BORDER2);
            g2.draw(new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, 16, 16));
            int cy = h / 2 - 34;
            g2.setStroke(new BasicStroke(1f));
            g2.setColor(lit ? alpha(ACCENT, 50) : SURFACE2);
            g2.fill(new Ellipse2D.Double(w / 2.0 - 28, cy - 28, 56, 56));
            glyph(g2, "drop", w / 2 - 14, cy - 14, 28, lit ? ACCENT : TEXT2);
            center(g2, dragging ? "Release to add" : "Drop Wii U images here", UI_BOLD.deriveFont(15f), TEXT, w, cy + 50);
            center(g2, ".wud  ·  .wux  ·  game_part1.wud  ·  whole folders  ·  .key files", UI.deriveFont(12f), MUTED, w, cy + 72);
            center(g2, "or click to browse  \u00b7  or copy files and press Ctrl+V", UI_BOLD.deriveFont(12f), ACCENT, w, cy + 96);
            g2.dispose();
        }

        private static void center(Graphics2D g2, String s, Font f, Color c, int w, int y) {
            g2.setFont(f);
            g2.setColor(c);
            g2.drawString(s, (w - g2.getFontMetrics().stringWidth(s)) / 2, y);
        }
    }

    // ------------------------------------------------------------ console

    public static JTextArea console() {
        JTextArea a = new JTextArea();
        a.setEditable(false);
        a.setFont(MONO);
        a.setBackground(INPUT);
        a.setForeground(TEXT2);
        a.setCaretColor(TEXT);
        a.setSelectionColor(SELECTION);
        a.setBorder(new EmptyBorder(10, 12, 10, 12));
        return a;
    }

    // ------------------------------------------------------------ UIs

    /** Split pane with an invisible divider that shows a small grip and a resize cursor. */
    public static final class GripSplitUI extends javax.swing.plaf.basic.BasicSplitPaneUI {
        @Override
        public javax.swing.plaf.basic.BasicSplitPaneDivider createDefaultDivider() {
            return new javax.swing.plaf.basic.BasicSplitPaneDivider(this) {
                private boolean hover;
                {
                    setBorder(null);
                    addMouseListener(new MouseAdapter() {
                        @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                        @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                    });
                }

                @Override
                public void paint(Graphics g) {
                    if (!splitPane.isEnabled()) return;
                    Graphics2D g2 = aa(g);
                    int w = getWidth(), h = getHeight();
                    g2.setColor(hover ? ACCENT : BORDER2);
                    g2.fill(new RoundRectangle2D.Double(w / 2.0 - 22, h / 2.0 - 2, 44, 4, 4, 4));
                    g2.dispose();
                }
            };
        }
    }

    public static final class ThinScrollBarUI extends BasicScrollBarUI {
        public static ComponentUI createUI(JComponent c) {
            return new ThinScrollBarUI();
        }

        @Override
        protected void installDefaults() {
            super.installDefaults();
            scrollbar.setOpaque(false);
            scrollbar.setBorder(null);
        }

        @Override
        protected void configureScrollBarColors() {
            thumbColor = SURFACE3;
            trackColor = SURFACE;
        }

        @Override
        public Dimension getPreferredSize(JComponent c) {
            return scrollbar.getOrientation() == JScrollBar.VERTICAL ? new Dimension(11, 40) : new Dimension(40, 11);
        }

        @Override
        protected JButton createDecreaseButton(int o) {
            return zero();
        }

        @Override
        protected JButton createIncreaseButton(int o) {
            return zero();
        }

        private static JButton zero() {
            JButton b = new JButton();
            Dimension z = new Dimension(0, 0);
            b.setPreferredSize(z);
            b.setMinimumSize(z);
            b.setMaximumSize(z);
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = aa(g);
            g2.setColor(isThumbRollover() || isDragging ? BORDER2 : SURFACE3);
            boolean v = scrollbar.getOrientation() == JScrollBar.VERTICAL;
            double pad = 3;
            double ww = v ? r.width - pad * 2 : r.width - 4;
            double hh = v ? r.height - 4 : r.height - pad * 2;
            double arc = Math.min(ww, hh);
            g2.fill(new RoundRectangle2D.Double(r.x + (v ? pad : 2), r.y + (v ? 2 : pad), ww, hh, arc, arc));
            g2.dispose();
        }
    }

    public static final class SlimProgressUI extends BasicProgressBarUI {
        @Override
        public Dimension getPreferredSize(JComponent c) {
            return new Dimension(100, 4);
        }

        @Override
        protected int getBoxLength(int availableLength, int otherDimension) {
            return Math.max(40, availableLength / 4);
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            Graphics2D g2 = aa(g);
            int w = c.getWidth(), h = c.getHeight();
            g2.setColor(SURFACE3);
            g2.fill(new RoundRectangle2D.Double(0, 0, w, h, h, h));
            JProgressBar pb = (JProgressBar) c;
            g2.setColor(ACCENT);
            if (pb.isIndeterminate()) {
                Rectangle box = getBox(null);
                if (box != null) g2.fill(new RoundRectangle2D.Double(box.x, 0, box.width, h, h, h));
            } else if (pb.getMaximum() > pb.getMinimum()) {
                double f = (pb.getValue() - pb.getMinimum()) / (double) (pb.getMaximum() - pb.getMinimum());
                if (f > 0) g2.fill(new RoundRectangle2D.Double(0, 0, w * f, h, h, h));
            }
            g2.dispose();
        }
    }

    // ------------------------------------------------------------ glyphs

    /** Small line icons drawn on a 24x24 grid. */
    public static void glyph(Graphics2D g, String kind, double x, double y, double size, Color c) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, y);
        g2.scale(size / 24.0, size / 24.0);
        g2.setColor(c);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if ("compress".equals(kind)) {
            pl(g2, 4, 12, 20, 12);
            pl(g2, 12, 2, 12, 9);
            pl(g2, 8.5, 5.5, 12, 9, 15.5, 5.5);
            pl(g2, 12, 22, 12, 15);
            pl(g2, 8.5, 18.5, 12, 15, 15.5, 18.5);
        } else if ("decompress".equals(kind)) {
            pl(g2, 4, 12, 20, 12);
            pl(g2, 12, 9, 12, 2);
            pl(g2, 8.5, 5.5, 12, 2, 15.5, 5.5);
            pl(g2, 12, 15, 12, 22);
            pl(g2, 8.5, 18.5, 12, 22, 15.5, 18.5);
        } else if ("extract".equals(kind)) {
            pl(g2, 4, 13, 4, 20, 20, 20, 20, 13);
            pl(g2, 12, 15, 12, 3);
            pl(g2, 8, 7, 12, 3, 16, 7);
        } else if ("drop".equals(kind)) {
            pl(g2, 4, 13, 4, 20, 20, 20, 20, 13);
            pl(g2, 12, 3, 12, 15);
            pl(g2, 8, 11, 12, 15, 16, 11);
        } else if ("unlock".equals(kind)) {
            g2.draw(new RoundRectangle2D.Double(4.5, 11, 15, 10.5, 4, 4));
            g2.draw(new Arc2D.Double(7.5, 1.5, 9, 9, 0, 180, Arc2D.OPEN));
            pl(g2, 7.5, 6, 7.5, 11);
            pl(g2, 16.5, 6, 16.5, 7.5);
            pl(g2, 12, 15, 12, 17.5);
        } else if ("file".equals(kind)) {
            pl(g2, 6, 2.5, 14, 2.5, 19, 7.5, 19, 21.5, 6, 21.5, 6, 2.5);
            pl(g2, 14, 2.5, 14, 7.5, 19, 7.5);
            pl(g2, 9, 12.5, 16, 12.5);
            pl(g2, 9, 16.5, 14, 16.5);
        } else if ("verify".equals(kind)) {
            g2.draw(new Ellipse2D.Double(3, 3, 18, 18));
            pl(g2, 8, 12.5, 11, 15.5, 16.5, 9);
        } else if ("disc".equals(kind)) {
            g2.draw(new Ellipse2D.Double(2.5, 2.5, 19, 19));
            g2.draw(new Ellipse2D.Double(9, 9, 6, 6));
            g2.draw(new Arc2D.Double(5.5, 5.5, 13, 13, 100, 60, Arc2D.OPEN));
        } else if ("key".equals(kind)) {
            g2.draw(new Ellipse2D.Double(3, 8, 8, 8));
            pl(g2, 11, 12, 21, 12, 21, 15.5);
            pl(g2, 17, 12, 17, 15);
        } else if ("gear".equals(kind)) {
            g2.draw(new Ellipse2D.Double(8.5, 8.5, 7, 7));
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                pl(g2, 12 + Math.cos(a) * 6.5, 12 + Math.sin(a) * 6.5, 12 + Math.cos(a) * 9.5, 12 + Math.sin(a) * 9.5);
            }
        }
        g2.dispose();
    }

    private static void pl(Graphics2D g, double... p) {
        Path2D path = new Path2D.Double();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        g.draw(path);
    }
}
