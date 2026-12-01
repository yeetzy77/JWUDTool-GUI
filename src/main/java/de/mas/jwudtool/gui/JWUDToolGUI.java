/*
 * JWUDTool GUI - a drag-and-drop front end for Maschell's JWUDTool.
 *
 * This program does not contain any Wii U code itself. It builds the
 * command line for the official JWUDTool jar and runs it, streaming the
 * output into the window. Works on Windows, Linux and macOS with Java 8+.
 */

package de.mas.jwudtool.gui;


import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.prefs.Preferences;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultCellEditor;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;

public final class JWUDToolGUI extends JFrame {

    private static final String VERSION = "1.4";
    private static final String RELEASES_URL = "https://github.com/Maschell/JWUDTool/releases";
    private static final Pattern HEX32 = Pattern.compile("[0-9a-fA-F]{32}");
    private static final Pattern SPLIT_PART = Pattern.compile("game_part(\\d+)\\.wud", Pattern.CASE_INSENSITIVE);
    /** Placeholder in the -out path, replaced with the real game name once it has been read from the disc. */
    private static final javax.swing.KeyStroke PASTE_KEY = javax.swing.KeyStroke.getKeyStroke(
            System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac") ? "meta V" : "ctrl V");
    private static final String GAME_TOKEN = "<game name>";
    private static final Pattern TITLE_DIR = Pattern.compile("([0-9A-Fa-f]{16})");
    private static final Pattern PARTITION_DIR = Pattern.compile("(GM|GI)([0-9A-Fa-f]{16})|SI|UP[0-9A-Za-z]*");
    private static final Pattern LABELLED_DIR = Pattern.compile("(.+) \\((Game|Update|DLC|Demo|System title - not needed|Disc info - not needed|System update - not needed|Unknown title)\\)");

    private enum Action {
        COMPRESS("compress", "Compress", ".wud \u2192 .wux",
                "Shrinks a .wud or split wudump dump (game_part1.wud) into game.wux. Lossless."),
        DECOMPRESS("decompress", "Decompress", ".wux \u2192 .wud",
                "Rebuilds the full-size game.wud from a .wux."),
        EXTRACT("extract", "Extract", ".app / .tmd / .tik",
                "Pulls the encrypted title files out of the game partition (installable format). One folder per title ID."),
        DECRYPT("unlock", "Decrypt all", "Every file",
                "Decrypts every partition to normal files. One folder per partition."),
        DECRYPT_FILES("file", "Decrypt files", "Matching paths",
                "Decrypts just the files whose path matches a regular expression."),
        VERIFY("verify", "Verify", "Compare two",
                "Checks that two images hold the same data, e.g. a .wud and its .wux. Uses the first two images in the list.");

        final String glyph, title, sub, help;

        Action(String glyph, String title, String sub, String help) {
            this.glyph = glyph;
            this.title = title;
            this.sub = sub;
            this.help = help;
        }

        boolean needsKeys() {
            return this == EXTRACT || this == DECRYPT || this == DECRYPT_FILES;
        }

        boolean isCompression() {
            return this == COMPRESS || this == DECOMPRESS;
        }

        String defaultSubfolder() {
            switch (this) {
                case EXTRACT:
                    return "extracted";
                case DECRYPT:
                case DECRYPT_FILES:
                    return "decrypted";
                default:
                    return null;
            }
        }
    }

    /** One image in the queue. */
    private static final class Item {
        final File file;
        final String type;
        final long size;
        String titleKey = "";
        boolean keyFromFile;
        String status = "Ready";

        Item(File file, String type, long size) {
            this.file = file;
            this.type = type;
            this.size = size;
        }
    }

    private final Preferences prefs = Preferences.userNodeForPackage(JWUDToolGUI.class);
    private final List<Item> items = new ArrayList<Item>();
    private final ItemTableModel tableModel = new ItemTableModel();

    // setup (lives in the settings dialog)
    private final JTextField jarField = new Theme.Field();
    private final JTextField javaField = new Theme.Field();
    private final JLabel jarStatus = new JLabel();
    private Theme.FlatButton enginePill;

    // queue
    private final JTable table = new JTable(tableModel);
    private final CardLayout queueCards = new CardLayout();
    private final JPanel queueStack = Theme.transparent(queueCards);
    private Theme.DropZone dropZone;
    private final JLabel queueSummary = Theme.muted("");
    private final Timer dragTimer = new Timer(300, e -> setDragging(false));

    // action
    private final JToggleButton[] actionButtons = new JToggleButton[Action.values().length];
    private final Theme.Segmented extractSeg = new Theme.Segmented(new String[] { "all", "content", "ticket", "hashes" },
            new String[] { "Everything", "Content", "Ticket", "Hashes" });
    private final JTextField regexField = new Theme.Field();
    private final CardLayout paramCards = new CardLayout();
    private final JPanel paramStack = Theme.transparent(paramCards);
    private final JTextArea actionHelp = new JTextArea();

    // options / output
    private final javax.swing.JCheckBox verifyBox = Theme.toggle("Verify the result after (de)compressing");
    private final javax.swing.JCheckBox overwriteBox = Theme.toggle("Overwrite existing files");
    private final javax.swing.JCheckBox organiseBox = Theme.toggle("Put results in a folder named after the game");
    private final javax.swing.JCheckBox devBox = Theme.toggle("Kiosk / dev disc (no title key)");
    private final JRadioButton outNextTo = Theme.radio("Next to each image");
    private final JRadioButton outCustom = Theme.radio("Custom folder");
    private final JTextField outField = new Theme.Field();
    private Theme.FlatButton outBrowse;

    // keys
    private final Theme.SecretField commonKeyField = new Theme.SecretField();
    private final JLabel commonKeyStatus = new JLabel();

    // run bar
    private final JTextField previewField = new Theme.Field();
    private final Theme.FlatButton runButton = new Theme.FlatButton("Run  \u25B6", Theme.Kind.PRIMARY);
    private final Theme.FlatButton cancelButton = new Theme.FlatButton("Cancel", Theme.Kind.SECONDARY);
    private final Theme.FlatButton openOutButton = new Theme.FlatButton("Open output", Theme.Kind.GHOST);
    private final Theme.FlatButton logToggle = new Theme.FlatButton("Hide log", Theme.Kind.GHOST);
    private final JProgressBar progress = new JProgressBar();
    private final JLabel statusLabel = new JLabel("Drop images to get started.");
    private final JTextArea logArea = Theme.console();
    private JPanel logCard;
    private JComponent runBar;
    private javax.swing.JSplitPane split;
    private int savedSplit = -1;

    private volatile Process running;
    private volatile boolean cancelRequested;
    private File lastOutput;
    private int logLineStart = -1;

    public JWUDToolGUI() {
        super("JWUDTool");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImage(appIcon());
        buildUi();
        loadPrefs();
        refreshAll();
        setSize(1180, 950);
        setMinimumSize(new Dimension(980, 720));
        setLocationRelativeTo(null);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                savePrefs();
                Process p = running;
                if (p != null) {
                    cancelRequested = true;
                    p.destroy();
                }
            }
        });
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.BG);
        root.setBorder(new EmptyBorder(16, 18, 16, 18));
        root.add(buildHeader(), BorderLayout.NORTH);

        JPanel leftCol = fixedWidth(520, new BorderLayout(0, 14));
        leftCol.add(buildQueueCard(), BorderLayout.CENTER);
        leftCol.add(buildKeysCard(), BorderLayout.SOUTH);
        final JPanel rightCol = fixedWidth(480, new BorderLayout(0, 14));
        rightCol.add(buildActionCard(), BorderLayout.CENTER);
        rightCol.add(buildOutputCard(), BorderLayout.SOUTH);
        JPanel body = new JPanel(new GridBagLayout()) {
            @Override
            public Dimension getMinimumSize() {
                // never squash the action tiles / options; the image list can scroll instead
                return new Dimension(100, rightCol.getPreferredSize().height);
            }
        };
        body.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridx = 0;
        c.weightx = 0.52;
        c.insets = new Insets(0, 0, 0, 14);
        body.add(leftCol, c);
        c.gridx = 1;
        c.weightx = 0.48;
        c.insets = new Insets(0, 0, 0, 0);
        body.add(rightCol, c);
        JPanel south = Theme.transparent(new BorderLayout(0, 14));
        runBar = buildRunBar();
        south.add(runBar, BorderLayout.NORTH);
        logCard = buildLogCard();
        south.add(logCard, BorderLayout.CENTER);
        south.setMinimumSize(new Dimension(100, 120));

        // Draggable divider between the controls and the log; the log gets any spare height.
        split = new javax.swing.JSplitPane(javax.swing.JSplitPane.VERTICAL_SPLIT, body, south);
        split.setUI(new Theme.GripSplitUI());
        split.setBorder(null);
        split.setOpaque(false);
        split.setDividerSize(14);
        split.setResizeWeight(0);
        split.setContinuousLayout(true);
        root.add(split, BorderLayout.CENTER);

        setContentPane(root);

        TransferHandler drop = new FileDropHandler();
        root.setTransferHandler(drop);
        table.setTransferHandler(drop);
        dropZone.setTransferHandler(drop);
        logArea.setTransferHandler(drop);
        // Text fields have their own drop handling that pastes a dropped file's path as text.
        // Remove their drop targets so file drops anywhere in the window reach the file handler.
        removeTextDropTargets(root);

        // Ctrl+V anywhere (except while typing in a text box) adds files copied in a file manager.
        // This is the reliable route on compositors where drag-and-drop into XWayland apps fails (e.g. Hyprland).
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                PASTE_KEY, "pasteFiles");
        root.getActionMap().put("pasteFiles", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                pasteFiles();
            }
        });
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                PASTE_KEY, "pasteFiles");
        table.getInputMap(JComponent.WHEN_FOCUSED).put(
                PASTE_KEY, "pasteFiles");
        table.getActionMap().put("pasteFiles", root.getActionMap().get("pasteFiles"));
    }

    private static void removeTextDropTargets(Component c) {
        if (c instanceof javax.swing.text.JTextComponent && !(c instanceof JTextArea)) c.setDropTarget(null);
        if (c instanceof java.awt.Container) {
            for (Component k : ((java.awt.Container) c).getComponents()) removeTextDropTargets(k);
        }
    }

    private static JPanel fixedWidth(final int w, java.awt.LayoutManager lm) {
        JPanel p = new JPanel(lm) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(w, super.getPreferredSize().height);
            }
        };
        p.setOpaque(false);
        return p;
    }

    private JComponent buildHeader() {
        JPanel h = Theme.transparent(new BorderLayout());
        JPanel left = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JLabel logo = new JLabel(new LogoIcon());
        logo.setBorder(new EmptyBorder(0, 0, 0, 12));
        left.add(logo);
        JPanel names = Theme.transparent(new GridLayout(2, 1, 0, 0));
        names.add(Theme.label("JWUDTool", Theme.UI_BOLD.deriveFont(19f), Theme.TEXT));
        names.add(Theme.muted("Wii U disc image toolkit  \u00b7  compress, extract, decrypt, verify"));
        left.add(names);
        h.add(left, BorderLayout.WEST);

        enginePill = Theme.button("", Theme.Kind.SECONDARY, e -> showSettings());
        enginePill.setIconTextGap(9);
        JPanel right = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        right.add(enginePill);
        h.add(right, BorderLayout.EAST);
        return h;
    }

    private JComponent cardHeader(String title, String sub, JComponent trailing) {
        JPanel p = Theme.transparent(new BorderLayout(10, 0));
        JPanel t = Theme.transparent(new GridLayout(sub == null ? 1 : 2, 1, 0, 1));
        t.add(Theme.title(title));
        if (sub != null) t.add(Theme.muted(sub));
        p.add(t, BorderLayout.CENTER);
        if (trailing != null) p.add(trailing, BorderLayout.EAST);
        p.setBorder(new EmptyBorder(0, 0, 8, 0));
        return p;
    }

    private JComponent buildQueueCard() {
        Theme.Card card = new Theme.Card(new BorderLayout());

        JPanel tools = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        tools.add(Theme.button("+ Add", Theme.Kind.SECONDARY, e -> browseInputs()));
        Theme.FlatButton paste = Theme.button("Paste", Theme.Kind.GHOST, e -> pasteFiles());
        paste.setToolTipText("Add files you copied in your file manager (Ctrl+V)");
        tools.add(paste);
        tools.add(Theme.button("Key file\u2026", Theme.Kind.GHOST, e -> loadTitleKeyForSelection()));
        tools.add(Theme.button("Remove", Theme.Kind.GHOST, e -> removeSelected()));
        tools.add(Theme.button("Clear", Theme.Kind.GHOST, e -> {
            items.clear();
            tableModel.fireTableDataChanged();
            refreshAll();
        }));
        card.add(cardHeader("Images", null, tools), BorderLayout.NORTH);

        dropZone = new Theme.DropZone(this::browseInputs);
        queueStack.add(dropZone, "empty");

        styleTable();
        JScrollPane sp = Theme.scroll(table, Theme.SURFACE);
        sp.setPreferredSize(new Dimension(400, 30 + 38 * 3)); // about three rows; scrolls beyond that
        sp.setTransferHandler(new FileDropHandler());
        JPanel listWrap = Theme.transparent(new BorderLayout(0, 8));
        listWrap.add(sp, BorderLayout.CENTER);
        JPanel foot = Theme.transparent(new BorderLayout());
        foot.add(queueSummary, BorderLayout.WEST);
        foot.add(Theme.label("Double-click a title key to edit  \u00b7  drop more files anytime", Theme.UI.deriveFont(11.5f), Theme.FAINT),
                BorderLayout.EAST);
        listWrap.add(foot, BorderLayout.SOUTH);
        queueStack.add(listWrap, "list");
        card.add(queueStack, BorderLayout.CENTER);
        return card;
    }

    private void styleTable() {
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setRowHeight(38);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setBackground(Theme.SURFACE);
        table.setForeground(Theme.TEXT);
        table.setSelectionBackground(Theme.SELECTION);
        table.setSelectionForeground(Theme.TEXT);
        table.setFont(Theme.UI);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setBackground(Theme.SURFACE);
        header.setBorder(null);
        header.setPreferredSize(new Dimension(10, 30));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                l.setText(String.valueOf(v).toUpperCase(Locale.ROOT));
                l.setFont(Theme.UI_BOLD.deriveFont(10.5f));
                l.setForeground(Theme.MUTED);
                l.setBackground(Theme.SURFACE);
                l.setHorizontalAlignment(c == 1 ? SwingConstants.RIGHT : SwingConstants.LEFT);
                l.setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(0, 12, 0, 12)));
                return l;
            }
        });

        int[] widths = { 200, 85, 120, 120 };
        int[] mins = { 120, 75, 105, 100 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            table.getColumnModel().getColumn(i).setMinWidth(mins[i]);
            table.getColumnModel().getColumn(i).setCellRenderer(new CellRenderer());
        }

        JTextField editor = new JTextField();
        editor.setFont(Theme.MONO);
        editor.setBackground(Theme.INPUT);
        editor.setForeground(Theme.TEXT);
        editor.setCaretColor(Theme.TEXT);
        editor.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.ACCENT), new EmptyBorder(0, 8, 0, 8)));
        DefaultCellEditor ed = new DefaultCellEditor(editor);
        ed.setClickCountToStart(2);
        table.getColumnModel().getColumn(2).setCellEditor(ed);
        table.getSelectionModel().addListSelectionListener(e -> refreshPreview());
    }

    private JComponent buildActionCard() {
        Theme.Card card = new Theme.Card(new BorderLayout());
        card.add(cardHeader("Action", null, null), BorderLayout.NORTH);

        JPanel tiles = Theme.transparent(new GridLayout(2, 3, 8, 8));
        ButtonGroup group = new ButtonGroup();
        for (Action a : Action.values()) {
            Theme.Tile t = new Theme.Tile(a.glyph, a.title, a.sub);
            t.setToolTipText(a.help);
            t.addActionListener(e -> refreshAll());
            actionButtons[a.ordinal()] = t;
            group.add(t);
            tiles.add(t);
        }
        actionButtons[0].setSelected(true);

        JPanel center = Theme.transparent(new BorderLayout(0, 10));
        center.add(tiles, BorderLayout.NORTH);

        // per-action parameters
        JPanel none = Theme.transparent(new BorderLayout());
        none.add(actionHelp, BorderLayout.NORTH);
        paramStack.add(none, "none");

        JPanel ex = Theme.transparent(new BorderLayout(0, 6));
        ex.add(Theme.caption("What to extract"), BorderLayout.NORTH);
        JPanel exRow = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        exRow.add(extractSeg);
        ex.add(exRow, BorderLayout.CENTER);
        extractSeg.addActionListener(e -> refreshPreview());
        paramStack.add(ex, "extract");

        JPanel df = Theme.transparent(new BorderLayout(0, 6));
        regexField.setFont(Theme.MONO.deriveFont(13f));
        regexField.setToolTipText("File path pattern (regular expression), e.g. /code/app.xml or /content/Sound/.*");
        df.add(regexField, BorderLayout.NORTH);
        JPanel chips = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setBorder(new EmptyBorder(0, 0, 0, 0));
        for (final String preset : new String[] { "/code/app.xml", "/meta/meta.xml", "/.*.bfstm", "/content/Sound/.*" }) {
            chips.add(Theme.button(preset, Theme.Kind.CHIP, e -> regexField.setText(preset)));
        }
        df.add(chips, BorderLayout.CENTER);
        onChange(regexField, this::refreshPreview);
        paramStack.add(df, "files");

        actionHelp.setEditable(false);
        actionHelp.setFocusable(false);
        actionHelp.setLineWrap(true);
        actionHelp.setWrapStyleWord(true);
        actionHelp.setOpaque(false);
        actionHelp.setBorder(null);
        actionHelp.setFont(Theme.UI.deriveFont(12f));
        actionHelp.setForeground(Theme.MUTED);
        center.add(paramStack, BorderLayout.CENTER);
        card.add(center, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildOutputCard() {
        Theme.Card card = new Theme.Card(new BorderLayout());
        card.add(cardHeader("Output & options", null, null), BorderLayout.NORTH);
        JPanel p = Theme.transparent(null);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));

        ButtonGroup outGroup = new ButtonGroup();
        outGroup.add(outNextTo);
        outGroup.add(outCustom);
        outNextTo.setSelected(true);
        outNextTo.addActionListener(e -> refreshAll());
        outCustom.addActionListener(e -> refreshAll());
        onChange(outField, this::refreshPreview);
        outBrowse = Theme.button("Browse\u2026", Theme.Kind.SECONDARY, e -> browseOutput());

        JPanel r1 = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        r1.add(outNextTo);
        JPanel r2 = Theme.transparent(new BorderLayout(10, 0));
        r2.add(outCustom, BorderLayout.WEST);
        r2.add(outField, BorderLayout.CENTER);
        r2.add(outBrowse, BorderLayout.EAST);
        for (JComponent j : new JComponent[] { r1, r2, verifyBox, overwriteBox, organiseBox }) j.setAlignmentX(0f);

        p.add(r1);
        p.add(Box.createVerticalStrut(4));
        p.add(r2);
        p.add(Box.createVerticalStrut(6));
        JPanel sep = new JPanel();
        sep.setBackground(Theme.BORDER);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setPreferredSize(new Dimension(10, 1));
        sep.setAlignmentX(0f);
        p.add(sep);
        p.add(Box.createVerticalStrut(4));
        p.add(verifyBox);
        p.add(overwriteBox);
        p.add(organiseBox);
        organiseBox.setToolTipText("Reads the game's name from the disc and labels each title folder (Game, Update, System title...)");
        organiseBox.setSelected(true);
        organiseBox.addActionListener(e -> refreshPreview());
        verifyBox.setSelected(true);
        verifyBox.addActionListener(e -> refreshPreview());
        overwriteBox.addActionListener(e -> refreshPreview());
        devBox.addActionListener(e -> refreshAll());
        card.add(p, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildKeysCard() {
        Theme.Card card = new Theme.Card(new BorderLayout());
        card.add(cardHeader("Keys", null, Theme.muted("Only needed for Extract and Decrypt")), BorderLayout.NORTH);
        JPanel p = Theme.transparent(new BorderLayout(0, 6));
        p.add(Theme.caption("Wii U common key"), BorderLayout.NORTH);
        commonKeyField.setToolTipText("32 hex characters. Leave empty to use common.key next to the JWUDTool jar or in ~/.wiiu");
        JPanel btns = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        final Theme.FlatButton show = Theme.button("Show", Theme.Kind.GHOST, null);
        show.addActionListener(e -> {
            boolean hidden = commonKeyField.getEchoChar() != 0;
            commonKeyField.setEchoChar(hidden ? (char) 0 : '\u2022');
            show.setText(hidden ? "Hide" : "Show");
        });
        btns.add(show);
        btns.add(Theme.button("Load file\u2026", Theme.Kind.SECONDARY, e -> loadCommonKeyFile()));
        btns.add(Theme.button("Save to ~/.wiiu", Theme.Kind.SECONDARY, e -> saveCommonKey()));
        commonKeyStatus.setFont(Theme.UI.deriveFont(12f));
        commonKeyStatus.setIconTextGap(8);
        JPanel under = Theme.transparent(new BorderLayout(8, 0));
        under.setBorder(new EmptyBorder(8, 0, 0, 0));
        under.add(commonKeyStatus, BorderLayout.CENTER);
        under.add(btns, BorderLayout.EAST);
        JPanel rows = Theme.transparent(new BorderLayout());
        rows.add(commonKeyField, BorderLayout.NORTH);
        rows.add(under, BorderLayout.CENTER);
        devBox.setBorder(new EmptyBorder(8, 0, 0, 0));
        rows.add(devBox, BorderLayout.SOUTH);
        p.add(rows, BorderLayout.CENTER);
        onChange(commonKeyField, this::refreshAll);
        card.add(p, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildRunBar() {
        Theme.Card card = new Theme.Card(new BorderLayout(0, 12));
        card.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel top = Theme.transparent(new BorderLayout(12, 0));
        statusLabel.setFont(Theme.UI.deriveFont(13f));
        statusLabel.setForeground(Theme.TEXT2);
        statusLabel.setIconTextGap(10);
        statusLabel.setIcon(new Theme.DotIcon(Theme.MUTED));
        top.add(statusLabel, BorderLayout.CENTER);
        JPanel buttons = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(openOutButton);
        buttons.add(cancelButton);
        buttons.add(runButton);
        top.add(buttons, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        progress.setUI(new Theme.SlimProgressUI());
        progress.setBorder(null);
        progress.setOpaque(false);
        card.add(progress, BorderLayout.CENTER);

        JPanel cmd = Theme.transparent(new BorderLayout(8, 0));
        JLabel cap = Theme.caption("Command");
        cmd.add(cap, BorderLayout.WEST);
        previewField.setEditable(false);
        previewField.setFont(Theme.MONO.deriveFont(11.5f));
        previewField.setForeground(Theme.MUTED);
        previewField.setFocusable(true);
        cmd.add(previewField, BorderLayout.CENTER);
        JPanel cmdBtns = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        cmdBtns.add(Theme.button("Copy", Theme.Kind.GHOST, e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(previewField.getText()), null);
            setStatus("Command copied (keys are hidden in the copy).", Theme.MUTED);
        }));
        cmdBtns.add(logToggle);
        cmd.add(cmdBtns, BorderLayout.EAST);
        card.add(cmd, BorderLayout.SOUTH);

        runButton.addActionListener(e -> startRun());
        cancelButton.addActionListener(e -> cancelRun());
        openOutButton.addActionListener(e -> {
            if (lastOutput != null) openFolder(lastOutput);
        });
        logToggle.addActionListener(e -> {
            boolean show = !logCard.isVisible();
            if (!show) savedSplit = split.getDividerLocation();
            logCard.setVisible(show);
            logToggle.setText(show ? "Hide log" : "Show log");
            split.setEnabled(show);
            if (show) {
                split.setDividerLocation(savedSplit > 0 ? savedSplit : split.getHeight() / 2);
            } else {
                split.setDividerLocation(split.getHeight() - split.getDividerSize() - runBar.getPreferredSize().height);
            }
            revalidate();
        });
        cancelButton.setEnabled(false);
        openOutButton.setEnabled(false);
        return card;
    }

    private JPanel buildLogCard() {
        Theme.Card card = new Theme.Card(new BorderLayout(), Theme.INPUT);
        card.setBorder(new EmptyBorder(10, 14, 10, 8));
        JPanel head = Theme.transparent(new BorderLayout());
        head.add(Theme.caption("Log"), BorderLayout.WEST);
        head.add(Theme.button("Clear", Theme.Kind.GHOST, e -> {
            logArea.setText("");
            logLineStart = -1;
        }), BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        logArea.setBorder(new EmptyBorder(4, 0, 4, 4));
        JScrollPane sp = Theme.scroll(logArea, Theme.INPUT);
        sp.setPreferredSize(new Dimension(900, 120));
        sp.setMinimumSize(new Dimension(100, 40));
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private void showSettings() {
        final JDialog d = new JDialog(this, "JWUDTool setup", true);
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(Theme.SURFACE);
        root.setBorder(new EmptyBorder(20, 22, 18, 22));
        JPanel head = Theme.transparent(new GridLayout(2, 1, 0, 2));
        head.add(Theme.label("Setup", Theme.UI_BOLD.deriveFont(17f), Theme.TEXT));
        head.add(Theme.muted(BUILTIN != null ? "JWUDTool is built into this app. You only need these settings to use a different version."
                : "Choose the JWUDTool jar to use. Putting it next to this app also works."));
        root.add(head, BorderLayout.NORTH);

        JPanel form = Theme.transparent(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(4, 0, 4, 8);
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        form.add(Theme.caption(BUILTIN != null ? "Use a different JWUDTool jar (optional)" : "JWUDTool jar"), c);
        c.gridy = 1;
        c.gridwidth = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(jarField, c);
        c.gridx = 1;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        JPanel jarBtns = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 6, 0));
        jarBtns.add(Theme.button("Browse\u2026", Theme.Kind.SECONDARY, e -> browseJar()));
        if (BUILTIN != null) jarBtns.add(Theme.button("Use built-in", Theme.Kind.GHOST, e -> jarField.setText("")));
        form.add(jarBtns, c);
        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 2;
        jarStatus.setFont(Theme.UI.deriveFont(12f));
        jarStatus.setIconTextGap(8);
        form.add(jarStatus, c);
        c.gridy = 3;
        c.insets = new Insets(14, 0, 4, 8);
        form.add(Theme.caption("Java executable"), c);
        c.gridy = 4;
        c.gridwidth = 1;
        c.weightx = 1;
        c.insets = new Insets(4, 0, 4, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(javaField, c);
        c.gridx = 1;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        form.add(Theme.button("Browse\u2026", Theme.Kind.SECONDARY, e -> browseJava()), c);
        root.add(form, BorderLayout.CENTER);

        JPanel btns = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.add(Theme.button("Download JWUDTool", Theme.Kind.GHOST, e -> openUri(RELEASES_URL)));
        btns.add(Theme.button("Done", Theme.Kind.PRIMARY, e -> d.dispose()));
        root.add(btns, BorderLayout.SOUTH);

        d.setContentPane(root);
        d.setSize(700, 340);
        d.setLocationRelativeTo(this);
        refreshAll();
        d.setVisible(true);
        savePrefs();
        refreshAll();
    }

    // ------------------------------------------------------------- inputs

    private void addFiles(List<File> files) {
        int added = 0;
        List<String> notes = new ArrayList<String>();
        for (File f : expandFolders(files)) {
            String name = f.getName().toLowerCase(Locale.ROOT);
            if (name.endsWith(".key")) {
                handleKeyFile(f, notes);
                continue;
            }
            Item item = probe(f, notes);
            if (item == null) continue;
            if (containsFile(item.file)) {
                notes.add(item.file.getAbsoluteFile().getParentFile().getName() + " / " + item.file.getName() + " is already in the list.");
                continue;
            }
            File gameKey = new File(item.file.getAbsoluteFile().getParentFile(), "game.key");
            String key = readKeyHex(gameKey);
            if (key != null) {
                item.titleKey = key;
                item.keyFromFile = true;
            }
            items.add(item);
            added++;
        }
        tableModel.fireTableDataChanged();
        if (added > 0 && table.getSelectedRow() < 0) table.setRowSelectionInterval(0, 0);
        refreshAll();
        if (added > 0) setStatus("Added " + added + " image" + (added == 1 ? "" : "s") + ".", Theme.ACCENT);
        for (String n : notes) log("[GUI] " + n + "\n");
        if (added == 0 && !notes.isEmpty()) setStatus(notes.get(notes.size() - 1), Theme.WARN);
        else if (added == 0 && notes.isEmpty() && !files.isEmpty()) {
            boolean dup = false;
            for (File f : files) dup |= containsFile(f);
            setStatus(dup ? "Already in the list." : "Nothing to add \u2014 no .wud / .wux images found there.", Theme.WARN);
        }
    }

    private List<File> expandFolders(List<File> files) {
        List<File> out = new ArrayList<File>();
        for (File f : files) {
            if (f.isDirectory()) {
                int before = out.size();
                scanFolder(f, out, 0);
                if (out.size() == before) log("[GUI] No .wud / .wux images found in " + f.getAbsolutePath() + "\n");
            } else {
                out.add(f);
            }
        }
        return out;
    }

    /** Finds images in a folder and up to three levels below it (e.g. WUDUMP/GameName/game_part1.wud). */
    private static void scanFolder(File dir, List<File> out, int depth) {
        File[] children = dir.listFiles();
        if (children == null) return;
        Arrays.sort(children);
        for (File ch : children) {
            String n = ch.getName().toLowerCase(Locale.ROOT);
            if (ch.isFile()) {
                Matcher m = SPLIT_PART.matcher(ch.getName());
                if (m.matches() && !m.group(1).equals("1")) continue; // other parts are found via game_part1.wud
                if (n.endsWith(".wud") || n.endsWith(".wux")) out.add(ch);
            } else if (ch.isDirectory() && depth < 3 && !n.equals("extracted") && !n.equals("decrypted")) {
                scanFolder(ch, out, depth + 1);
            }
        }
    }

    private Item probe(File f, List<String> notes) {
        if (!f.isFile()) {
            notes.add("Skipped (not a file): " + f);
            return null;
        }
        String name = f.getName();
        String lower = name.toLowerCase(Locale.ROOT);
        Matcher m = SPLIT_PART.matcher(name);
        if (m.matches()) {
            int part = Integer.parseInt(m.group(1));
            if (part != 1) {
                File first = new File(f.getAbsoluteFile().getParentFile(), "game_part1.wud");
                if (first.isFile() && !containsFile(first)) return probe(first, notes);
                if (first.isFile()) notes.add(f.getAbsoluteFile().getParentFile().getName() + " is already in the list.");
                if (!first.isFile()) notes.add("Skipped " + name + " - for split dumps add game_part1.wud; the other parts are found automatically.");
                return null;
            }
            long total = 0;
            int parts = 0;
            for (int i = 1; i < 100; i++) {
                File p = new File(f.getAbsoluteFile().getParentFile(), "game_part" + i + ".wud");
                if (!p.isFile()) break;
                total += p.length();
                parts++;
            }
            return new Item(f, "WUD \u00d7" + parts, total);
        }
        boolean wuxMagic = hasWuxMagic(f);
        if (lower.endsWith(".wux") || wuxMagic) {
            if (!wuxMagic) notes.add(name + " does not start with the WUX0 header - it may be damaged.");
            return new Item(f, "WUX", f.length());
        }
        if (lower.endsWith(".wud")) return new Item(f, "WUD", f.length());
        notes.add("Skipped " + name + " - not a .wud, .wux or game_part1.wud.");
        return null;
    }

    private static boolean hasWuxMagic(File f) {
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            if (r.length() < 8) return false;
            byte[] b = new byte[8];
            r.readFully(b);
            // 'WUX0' followed by 0x1099d02e (little endian)
            return b[0] == 'W' && b[1] == 'U' && b[2] == 'X' && b[3] == '0'
                    && (b[4] & 0xff) == 0x2e && (b[5] & 0xff) == 0xd0 && (b[6] & 0xff) == 0x99 && (b[7] & 0xff) == 0x10;
        } catch (IOException e) {
            return false;
        }
    }

    private boolean containsFile(File f) {
        for (Item i : items) {
            if (i.file.getAbsoluteFile().equals(f.getAbsoluteFile())) return true;
        }
        return false;
    }

    private void handleKeyFile(File f, List<String> notes) {
        String hex = readKeyHex(f);
        if (hex == null) {
            notes.add(f.getName() + " is not a 16-byte key file.");
            return;
        }
        if (f.getName().equalsIgnoreCase("common.key") || f.getName().equalsIgnoreCase("devcommon.key")) {
            commonKeyField.setText(hex);
            notes.add("Common key loaded from " + f.getName() + ".");
            return;
        }
        int applied = 0;
        int[] sel = table.getSelectedRows();
        if (sel.length > 0) {
            for (int r : sel) {
                items.get(r).titleKey = hex;
                items.get(r).keyFromFile = false;
                applied++;
            }
        } else {
            for (Item i : items) {
                if (i.file.getAbsoluteFile().getParentFile().equals(f.getAbsoluteFile().getParentFile())) {
                    i.titleKey = hex;
                    i.keyFromFile = false;
                    applied++;
                }
            }
        }
        notes.add(applied > 0 ? "Title key from " + f.getName() + " applied to " + applied + " image(s)."
                : "Select an image first, then drop its title key file.");
    }

    private static String readKeyHex(File f) {
        if (f == null || !f.isFile() || f.length() != 16) return null;
        try {
            byte[] b = Files.readAllBytes(f.toPath());
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02X", x));
            return sb.toString();
        } catch (IOException e) {
            return null;
        }
    }

    private static String cleanHex(String s) {
        return s == null ? "" : s.replaceAll("[\\s:\\-]", "").replaceFirst("^0[xX]", "");
    }

    private String commonKeyText() {
        return cleanHex(new String(commonKeyField.getPassword()));
    }

    // --------------------------------------------------------------- state

    private Action action() {
        for (Action a : Action.values()) {
            if (actionButtons[a.ordinal()].isSelected()) return a;
        }
        return Action.COMPRESS;
    }

    /** This app's own jar, if it has JWUDTool built in (the normal release build); otherwise null. */
    private static final File BUILTIN = findBuiltinEngine();

    private static File findBuiltinEngine() {
        try {
            Class.forName("de.mas.jwudtool.Main", false, JWUDToolGUI.class.getClassLoader());
            Class.forName("de.mas.wiiu.jnus.WUDLoader", false, JWUDToolGUI.class.getClassLoader());
            File self = new File(JWUDToolGUI.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return self.isFile() ? self : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** A separately chosen JWUDTool jar (optional override), or null to use the built-in one. */
    private File jarFile() {
        String s = jarField.getText().trim();
        return s.isEmpty() ? null : new File(s);
    }

    private boolean usingBuiltin() {
        return jarFile() == null && BUILTIN != null;
    }

    private boolean engineOk() {
        File j = jarFile();
        return j != null ? j.isFile() : BUILTIN != null;
    }

    /** Folder JWUDTool runs in; a common.key placed here is picked up automatically. */
    private File jarDir() {
        File j = usingBuiltin() ? BUILTIN : jarFile();
        return j != null && j.getAbsoluteFile().getParentFile() != null ? j.getAbsoluteFile().getParentFile() : new File(".").getAbsoluteFile();
    }

    /** Where a common key will come from, or null if none can be found. */
    private String commonKeySource() {
        String typed = commonKeyText();
        if (!typed.isEmpty()) return HEX32.matcher(typed).matches() ? "entered above" : null;
        File home = new File(System.getProperty("user.home"), ".wiiu");
        if (devBox.isSelected()) {
            if (readKeyHex(new File(home, "devcommon.key")) != null) return new File(home, "devcommon.key").getPath();
        } else if (readKeyHex(new File(home, "common.key")) != null) {
            return new File(home, "common.key").getPath();
        }
        File besideJar = new File(jarDir(), "common.key");
        if (readKeyHex(besideJar) != null) return besideJar.getPath();
        return null;
    }

    private File outputFor(Item item) {
        if (outCustom.isSelected() && !outField.getText().trim().isEmpty()) {
            return new File(outField.getText().trim());
        }
        File base = item.file.getAbsoluteFile().getParentFile();
        String sub = action().defaultSubfolder();
        return sub == null ? base : new File(base, sub);
    }

    private void refreshAll() {
        File jar = jarFile();
        boolean jarOk = engineOk();
        if (jar == null && BUILTIN != null) {
            setInfo(jarStatus, Theme.GOOD, "Using the built-in JWUDTool. Leave this empty unless you want a different version.");
        } else if (jar == null) {
            setInfo(jarStatus, Theme.BAD, "No JWUDTool found. Download JWUDTool-0.4.jar and choose it here.");
        } else if (!jarOk) {
            setInfo(jarStatus, Theme.BAD, "Not found: " + jar.getPath());
        } else {
            setInfo(jarStatus, Theme.GOOD, "Using " + jar.getName() + ". A common.key next to it is picked up automatically.");
        }
        if (enginePill != null) {
            enginePill.setIcon(new Theme.DotIcon(jarOk ? Theme.GOOD : Theme.WARN));
            enginePill.setText(!jarOk ? "Set up JWUDTool" : jar == null ? "JWUDTool built in" : jar.getName());
            enginePill.setToolTipText(!jarOk ? "Choose the JWUDTool jar"
                    : (jar == null ? "Built-in JWUDTool (" + BUILTIN.getName() + ")" : jar.getAbsolutePath()) + " - click for settings");
        }

        Action a = action();
        actionHelp.setText(a.help);
        paramCards.show(paramStack, a == Action.EXTRACT ? "extract" : a == Action.DECRYPT_FILES ? "files" : "none");
        verifyBox.setEnabled(a.isCompression());
        devBox.setEnabled(a.needsKeys());
        organiseBox.setEnabled(a.needsKeys());
        boolean outOn = a != Action.VERIFY;
        outNextTo.setEnabled(outOn);
        outCustom.setEnabled(outOn);
        outField.setEnabled(outOn && outCustom.isSelected());
        if (outBrowse != null) outBrowse.setEnabled(outOn);
        outNextTo.setText(a.defaultSubfolder() == null ? "Next to each image" : "Next to each image, in \u201C" + a.defaultSubfolder() + "\u201D");

        String typed = commonKeyText();
        String src = commonKeySource();
        if (!typed.isEmpty() && src == null) {
            setInfo(commonKeyStatus, Theme.BAD, "Must be 32 hex characters (16 bytes) \u2014 currently " + typed.length() + ".");
        } else if (src != null) {
            setInfo(commonKeyStatus, Theme.GOOD, "Common key " + (src.startsWith("entered") ? src : "found: " + src));
        } else {
            setInfo(commonKeyStatus, a.needsKeys() ? Theme.WARN : Theme.FAINT,
                    "No " + (devBox.isSelected() ? "devcommon.key" : "common.key") + " found in ~/.wiiu or next to the jar.");
        }

        queueCards.show(queueStack, items.isEmpty() ? "empty" : "list");
        long total = 0;
        for (Item i : items) total += i.size;
        queueSummary.setText(items.size() + " image" + (items.size() == 1 ? "" : "s") + "  \u00b7  " + humanSize(total));
        refreshPreview();
    }

    private void refreshPreview() {
        if (items.isEmpty()) {
            previewField.setText("Add an image to see the exact command that will run.");
            return;
        }
        int r = Math.max(0, table.getSelectedRow());
        if (r >= items.size()) r = 0;
        List<String> cmd = action() == Action.VERIFY ? verifyCommand() : buildCommand(items.get(r));
        previewField.setText(displayCommand(cmd));
        previewField.setCaretPosition(0);
    }

    private List<String> baseCommand() {
        List<String> cmd = new ArrayList<String>();
        cmd.add(javaField.getText().trim().isEmpty() ? defaultJava() : javaField.getText().trim());
        if (usingBuiltin()) {
            // run the JWUDTool command line that is bundled inside this jar
            cmd.add("-cp");
            cmd.add(BUILTIN.getAbsolutePath());
            cmd.add("de.mas.jwudtool.Main");
        } else {
            cmd.add("-jar");
            File jar = jarFile();
            cmd.add(jar == null ? "JWUDTool.jar" : jar.getAbsolutePath());
        }
        return cmd;
    }

    private List<String> buildCommand(Item item) {
        Action a = action();
        List<String> cmd = baseCommand();
        cmd.add("-in");
        cmd.add(item.file.getAbsolutePath());
        switch (a) {
            case COMPRESS:
                cmd.add("-compress");
                break;
            case DECOMPRESS:
                cmd.add("-decompress");
                break;
            case EXTRACT:
                cmd.add("-extract");
                cmd.add(extractSeg.getSelected());
                break;
            case DECRYPT:
                cmd.add("-decrypt");
                break;
            case DECRYPT_FILES:
                cmd.add("-decryptFile");
                cmd.add(regexText());
                break;
            default:
                break;
        }
        cmd.add("-out");
        cmd.add(organising() ? new File(outputFor(item), GAME_TOKEN).getAbsolutePath() : outputFor(item).getAbsolutePath());
        if (a.isCompression() && !verifyBox.isSelected()) cmd.add("-noVerify");
        if (overwriteBox.isSelected()) cmd.add("-overwrite");
        if (a.needsKeys()) addKeys(cmd, item);
        return cmd;
    }

    private boolean organising() {
        return action().needsKeys() && organiseBox.isSelected();
    }

    /** Command that decrypts only meta/meta.xml into a temp folder, so the game's name can be read. */
    private List<String> nameProbeCommand(Item item, File tmp) {
        List<String> cmd = baseCommand();
        cmd.add("-in");
        cmd.add(item.file.getAbsolutePath());
        cmd.add("-decryptFile");
        cmd.add("/meta/meta\\.xml");
        cmd.add("-out");
        cmd.add(tmp.getAbsolutePath());
        cmd.add("-overwrite");
        addKeys(cmd, item);
        return cmd;
    }

    private void addKeys(List<String> cmd, Item item) {
        if (devBox.isSelected()) {
            cmd.add("-dev");
        } else {
            String tk = cleanHex(item.titleKey);
            if (HEX32.matcher(tk).matches()) {
                cmd.add("-titleKey");
                cmd.add(tk);
            }
        }
        String ck = commonKeyText();
        if (HEX32.matcher(ck).matches()) {
            cmd.add("-commonkey");
            cmd.add(ck);
        }
    }

    private List<String> verifyCommand() {
        List<String> cmd = baseCommand();
        cmd.add("-verify");
        cmd.add(items.size() > 0 ? items.get(0).file.getAbsolutePath() : "<image 1>");
        cmd.add(items.size() > 1 ? items.get(1).file.getAbsolutePath() : "<image 2>");
        return cmd;
    }

    private String regexText() {
        return regexField.getText().trim();
    }

    /** Command as text, with keys masked so the log is safe to share. */
    private static String displayCommand(List<String> cmd) {
        StringBuilder sb = new StringBuilder();
        boolean maskNext = false;
        for (String s : cmd) {
            if (sb.length() > 0) sb.append(' ');
            String v = maskNext ? s.substring(0, Math.min(4, s.length())) + "****" : s;
            maskNext = s.equals("-titleKey") || s.equals("-commonkey");
            sb.append(v.contains(" ") || v.isEmpty() ? "\"" + v + "\"" : v);
        }
        return sb.toString();
    }

    // ----------------------------------------------------------------- run

    private String findProblem() {
        if (!engineOk()) return "Choose the JWUDTool .jar first (button at the top right).";
        if (items.isEmpty()) return "Add at least one image (drag it into the window).";
        Action a = action();
        if (a == Action.VERIFY) {
            if (items.size() != 2) return "Verify compares exactly two images. You have " + items.size() + " in the list.";
            return null;
        }
        if (outCustom.isSelected() && outField.getText().trim().isEmpty()) return "Choose an output folder, or pick \"Next to each image\".";
        if (a == Action.DECRYPT_FILES) {
            String re = regexText();
            if (re.isEmpty()) return "Enter which files to decrypt, e.g. /code/app.xml";
            try {
                Pattern.compile(re);
            } catch (PatternSyntaxException e) {
                return "That file pattern isn't a valid regular expression:\n" + e.getDescription();
            }
        }
        if (a == Action.COMPRESS) {
            for (Item i : items) {
                if (i.type.startsWith("WUX")) return i.file.getName() + " is already compressed (.wux). Remove it from the list or pick another action.";
            }
        }
        if (a == Action.DECOMPRESS) {
            for (Item i : items) {
                if (!i.type.startsWith("WUX")) return i.file.getName() + " isn't a .wux - only .wux files can be decompressed.";
            }
        }
        if (a.isCompression()) {
            Set<File> outs = new HashSet<File>();
            for (Item i : items) {
                if (!outs.add(outputFor(i).getAbsoluteFile())) {
                    return "Two images would both write " + (a == Action.COMPRESS ? "game.wux" : "game.wud") + " into\n" + outputFor(i)
                            + "\nJWUDTool always uses that file name, so keep each game in its own folder or run them one at a time.";
                }
            }
        }
        if (a.needsKeys()) {
            String typed = commonKeyText();
            if (!typed.isEmpty() && !HEX32.matcher(typed).matches()) return "The common key must be exactly 32 hex characters.";
            if (commonKeySource() == null) return "Extract / Decrypt need the Wii U " + (devBox.isSelected() ? "dev " : "")
                    + "common key. Paste it into the Keys box or load your common.key file.";
            if (!devBox.isSelected()) {
                for (Item i : items) {
                    String tk = cleanHex(i.titleKey);
                    if (!tk.isEmpty() && !HEX32.matcher(tk).matches()) return "The title key for " + i.file.getName() + " must be 32 hex characters.";
                    if (tk.isEmpty() && !new File(i.file.getAbsoluteFile().getParentFile(), "game.key").isFile()) {
                        return i.file.getName() + " has no title key.\nPut its game.key next to the image, drop the .key file on the row, "
                                + "or double-click the Title key cell and type it.\n(Kiosk discs: turn on \"Kiosk / dev disc\".)";
                    }
                }
            }
        }
        return null;
    }

    private void startRun() {
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        String problem = findProblem();
        if (problem != null) {
            JOptionPane.showMessageDialog(this, problem, "Can't start yet", JOptionPane.WARNING_MESSAGE);
            return;
        }
        savePrefs();
        final Action a = action();
        final List<Item> work = new ArrayList<Item>(a == Action.VERIFY ? items.subList(0, 1) : items);
        final List<List<String>> commands = new ArrayList<List<String>>();
        final List<File> outputs = new ArrayList<File>();
        final List<List<String>> probes = new ArrayList<List<String>>();
        final List<File> probeDirs = new ArrayList<File>();
        final boolean organise = organising();
        for (Item i : work) {
            commands.add(a == Action.VERIFY ? verifyCommand() : buildCommand(i));
            outputs.add(a == Action.VERIFY ? null : outputFor(i));
            File tmp = null;
            if (organise) {
                try {
                    tmp = Files.createTempDirectory("jwudgui-name").toFile();
                } catch (IOException e) {
                    tmp = null;
                }
            }
            probeDirs.add(tmp);
            probes.add(tmp == null ? null : nameProbeCommand(i, tmp));
            i.status = "Waiting";
        }
        if (a == Action.VERIFY) items.get(1).status = "Waiting";
        tableModel.fireTableDataChanged();
        cancelRequested = false;
        setRunning(true);

        Thread t = new Thread(() -> {
            int ok = 0, failed = 0;
            for (int n = 0; n < work.size() && !cancelRequested; n++) {
                Item item = work.get(n);
                File out = outputs.get(n);
                final int idx = n;
                ui(() -> {
                    item.status = "Running";
                    tableModel.fireTableDataChanged();
                    setStatus((work.size() > 1 ? (idx + 1) + " of " + work.size() + "  \u00b7  " : "") + a.title + "  \u00b7  "
                            + item.file.getName(), Theme.ACCENT);
                });
                List<String> cmd = commands.get(n);
                File target = out;
                if (organise) {
                    String name = readGameName(probes.get(n), probeDirs.get(n), item);
                    if (cancelRequested) break;
                    target = new File(out, name);
                    cmd = new ArrayList<String>(cmd);
                    for (int k = 0; k < cmd.size(); k++) cmd.set(k, cmd.get(k).replace(GAME_TOKEN, name));
                    unlabelFolders(target);
                }
                String result = runOne(cmd, target, a);
                boolean good = result.startsWith("Done") || result.startsWith("Same");
                if (good) ok++; else failed++;
                if (organise) labelFolders(target);
                final File finalOut = target;
                ui(() -> {
                    item.status = result;
                    if (a == Action.VERIFY) items.get(1).status = result;
                    if (finalOut != null) lastOutput = finalOut;
                    tableModel.fireTableDataChanged();
                });
            }
            final int fOk = ok, fFailed = failed;
            ui(() -> {
                setRunning(false);
                if (cancelRequested) {
                    for (Item i : items) if (i.status.equals("Waiting")) i.status = "Ready";
                    tableModel.fireTableDataChanged();
                    setStatus("Cancelled.", Theme.WARN);
                } else if (fFailed == 0) {
                    setStatus("All done \u2014 " + fOk + " finished successfully.", Theme.GOOD);
                } else {
                    setStatus(fOk + " finished, " + fFailed + " need attention \u2014 see the log.", Theme.BAD);
                }
                openOutButton.setEnabled(lastOutput != null && lastOutput.isDirectory());
            });
        }, "jwudtool-runner");
        t.setDaemon(true);
        t.start();
    }

    /** Runs one JWUDTool process and returns a short status for the table. */
    private String runOne(List<String> cmd, File out, Action a) {
        StringBuilder all = new StringBuilder();
        Integer code = runProcess(cmd, all, true);
        if (code == null) return all.length() == 0 ? "Failed to start" : "Interrupted";
        if (cancelRequested) return "Cancelled";
        return summarise(all.toString(), code, a);
    }

    /** Runs a process, collecting its output. Returns the exit code, or null if it couldn't run. */
    private Integer runProcess(List<String> cmd, StringBuilder all, boolean echo) {
        if (echo) log("\n> " + displayCommand(cmd) + "\n");
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(jarDir()); // README: common.key goes next to the jar
            pb.redirectErrorStream(true);
            Process p = pb.start();
            running = p;
            try (Reader r = new InputStreamReader(p.getInputStream(), Charset.defaultCharset())) {
                char[] buf = new char[4096];
                int len;
                while ((len = r.read(buf)) != -1) {
                    String chunk = new String(buf, 0, len);
                    all.append(chunk);
                    if (all.length() > 200_000) all.delete(0, 100_000);
                    if (echo) log(chunk);
                }
            }
            return p.waitFor();
        } catch (IOException e) {
            log("[GUI] Could not start Java: " + e.getMessage() + "\n");
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            all.append("interrupted");
            return null;
        } finally {
            running = null;
        }
    }

    // ------------------------------------------------------ game folders

    /** Decrypts just meta.xml to a temp folder and returns a folder-safe game name. */
    private String readGameName(List<String> probe, File tmp, Item item) {
        String name = null;
        if (probe != null) {
            log("\n[GUI] Reading the game's name from the disc\u2026\n");
            Integer code = runProcess(probe, new StringBuilder(), false);
            if (code != null && !cancelRequested) name = nameFromMeta(tmp);
            deleteTree(tmp);
        }
        if (name == null) {
            name = fallbackName(item);
            if (!cancelRequested) log("[GUI] Couldn't read the name from the disc, using \"" + name + "\" instead.\n");
        } else {
            log("[GUI] Game: " + name + "\n");
        }
        return name;
    }

    private static final Pattern META_TITLE_ID = Pattern.compile("<title_id[^>]*>\\s*([0-9A-Fa-f]{16})\\s*</title_id>");

    /** Finds the base game's meta.xml under dir and returns its English name (or any name it has). */
    static String nameFromMeta(File dir) {
        List<File> metas = new ArrayList<File>();
        collectMeta(dir, metas, 0);
        String fallback = null;
        for (File m : metas) {
            String xml;
            try {
                xml = new String(Files.readAllBytes(m.toPath()), "UTF-8");
            } catch (IOException e) {
                continue;
            }
            String name = metaName(xml);
            if (name == null) continue;
            Matcher id = META_TITLE_ID.matcher(xml);
            if (id.find() && id.group(1).toUpperCase(Locale.ROOT).startsWith("00050000")) return name;
            if (fallback == null) fallback = name;
        }
        return fallback;
    }

    private static void collectMeta(File dir, List<File> out, int depth) {
        File[] kids = dir == null || depth > 4 ? null : dir.listFiles();
        if (kids == null) return;
        Arrays.sort(kids);
        for (File k : kids) {
            if (k.isDirectory()) collectMeta(k, out, depth + 1);
            else if (k.getName().equalsIgnoreCase("meta.xml")) out.add(k);
        }
    }

    private static String metaName(String xml) {
        String[] tags = { "longname_en", "shortname_en", "longname_ja", "shortname_ja", "longname_fr", "longname_de", "longname_es", "longname_it" };
        for (String t : tags) {
            Matcher m = Pattern.compile("<" + t + "[^>]*>(.*?)</" + t + ">", Pattern.DOTALL).matcher(xml);
            if (m.find()) {
                String v = sanitizeFolderName(unescapeXml(m.group(1)));
                if (!v.isEmpty()) return v;
            }
        }
        return null;
    }

    private static String unescapeXml(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&#10;", "\n")
                .replace("&amp;", "&");
    }

    /** Makes a name safe as a folder on Windows, Linux and macOS. */
    static String sanitizeFolderName(String s) {
        String v = s.replaceAll("[\\r\\n\\t]+", " ");
        v = v.replaceAll("[\\u2122\\u00AE\\u00A9]", "");
        v = v.replace(":", " -").replaceAll("[<>\"/\\\\|?*\\x00-\\x1F]", "");
        v = v.replaceAll("\\s+", " ").trim();
        v = v.replaceAll("[. ]+$", "");
        if (v.length() > 80) v = v.substring(0, 80).trim();
        if (v.matches("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])")) v = v + "_";
        return v;
    }

    private static String fallbackName(Item item) {
        String file = item.file.getName().replaceFirst("\\.[^.]*$", "");
        File parent = item.file.getAbsoluteFile().getParentFile();
        boolean generic = file.equalsIgnoreCase("game") || file.toLowerCase(Locale.ROOT).startsWith("game_part");
        String n = sanitizeFolderName(generic && parent != null ? parent.getName() : file);
        return n.isEmpty() ? "Wii U game" : n;
    }

    /** What a title ID is: base game, update, DLC, or a system title the user doesn't need. */
    static String titleLabel(String titleId) {
        String hi = titleId.substring(0, 8).toUpperCase(Locale.ROOT);
        if (hi.equals("00050000")) return "Game";
        if (hi.equals("0005000E")) return "Update";
        if (hi.equals("0005000C")) return "DLC";
        if (hi.equals("00050002")) return "Demo";
        if (hi.equals("00050010") || hi.equals("0005001B") || hi.equals("00050030")) return "System title - not needed";
        return "Unknown title";
    }

    static String folderLabel(String dirName) {
        if (TITLE_DIR.matcher(dirName).matches()) return titleLabel(dirName);
        Matcher m = PARTITION_DIR.matcher(dirName);
        if (!m.matches()) return null;
        if (m.group(2) != null) return titleLabel(m.group(2));
        if (dirName.equals("SI")) return "Disc info - not needed";
        return "System update - not needed";
    }

    /** Renames e.g. 000500001019E600 to "000500001019E600 (Game)". */
    private void labelFolders(File dir) {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        Arrays.sort(kids);
        for (File k : kids) {
            if (!k.isDirectory()) continue;
            String label = folderLabel(k.getName());
            if (label == null) continue;
            File to = new File(dir, k.getName() + " (" + label + ")");
            if (to.exists()) {
                log("[GUI] " + k.getName() + " is the " + label + " (left unrenamed: \"" + to.getName() + "\" already exists)\n");
            } else if (k.renameTo(to)) {
                log("[GUI] " + k.getName() + "  \u2192  " + label + "\n");
            } else {
                log("[GUI] " + k.getName() + " is the " + label + " (couldn't rename the folder)\n");
            }
        }
        log("[GUI] Saved in: " + dir.getAbsolutePath() + "\n");
    }

    /** Before a re-run, turn labelled folders back into plain IDs so JWUDTool's overwrite/skip rules still apply. */
    private void unlabelFolders(File dir) {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            Matcher m = LABELLED_DIR.matcher(k.getName());
            if (k.isDirectory() && m.matches() && folderLabel(m.group(1)) != null) {
                File raw = new File(dir, m.group(1));
                if (!raw.exists()) k.renameTo(raw);
            }
        }
    }

    private static void deleteTree(File f) {
        if (f == null) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }

    private static String summarise(String out, int code, Action a) {
        String o = out.toLowerCase(Locale.ROOT);
        if (o.contains("exception") || o.contains("error:")) {
            if (o.contains("game.key") && o.contains("does not exist")) return "Error: no title key";
            if (o.contains("outofmemory")) return "Error: out of memory";
            return "Error \u00b7 see log";
        }
        if (o.contains("already exists")) return "Skipped: output exists";
        if (o.contains("is invalid")) return "Error: result invalid";
        if (o.contains("already decompressed")) return "Skipped: not a .wux";
        if (a == Action.VERIFY) {
            if (o.contains("same data")) return "Same data";
            if (o.contains("are different")) return "Different";
        }
        if (a.isCompression() && !o.contains("successful")) return "Check log";
        if (code != 0) return "Exit code " + code;
        return "Done";
    }

    private void cancelRun() {
        cancelRequested = true;
        Process p = running;
        if (p != null) {
            p.destroy();
            log("\n[GUI] Cancelled by user. Partly written output may be left behind.\n");
        }
    }

    private void setRunning(boolean on) {
        runButton.setEnabled(!on);
        cancelButton.setEnabled(on);
        progress.setIndeterminate(on);
        table.setEnabled(!on);
        for (JToggleButton b : actionButtons) b.setEnabled(!on);
    }

    // ------------------------------------------------------------- helpers

    private void log(String text) {
        ui(() -> appendLog(text));
    }

    /** Appends text, treating a lone '\r' as "rewrite the current line" so progress counters don't flood the log. */
    private void appendLog(String text) {
        Document doc = logArea.getDocument();
        try {
            int i = 0;
            while (i < text.length()) {
                char ch = text.charAt(i);
                if (ch == '\r') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                        doc.insertString(doc.getLength(), "\n", null);
                        logLineStart = -1;
                        i += 2;
                        continue;
                    }
                    String all = doc.getText(0, doc.getLength());
                    logLineStart = all.lastIndexOf('\n') + 1;
                    i++;
                    continue;
                }
                int next = i;
                while (next < text.length() && text.charAt(next) != '\r') next++;
                String piece = text.substring(i, next);
                if (logLineStart >= 0 && !piece.isEmpty()) {
                    doc.remove(logLineStart, doc.getLength() - logLineStart);
                    logLineStart = -1;
                }
                doc.insertString(doc.getLength(), piece, null);
                i = next;
            }
            if (doc.getLength() > 400_000) {
                doc.remove(0, doc.getLength() - 300_000);
                logLineStart = -1;
            }
            logArea.setCaretPosition(doc.getLength());
        } catch (BadLocationException ignored) {
        }
    }

    private static void ui(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) r.run(); else SwingUtilities.invokeLater(r);
    }

    private void setStatus(String s, Color dot) {
        statusLabel.setText(s);
        statusLabel.setIcon(new Theme.DotIcon(dot));
    }

    private static void setInfo(JLabel l, Color color, String text) {
        l.setForeground(color == Theme.GOOD ? Theme.TEXT2 : color == Theme.FAINT ? Theme.MUTED : color);
        l.setIcon(new Theme.DotIcon(color));
        l.setText(text);
    }

    private static void onChange(JTextField f, Runnable r) {
        f.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { r.run(); }
            public void removeUpdate(DocumentEvent e) { r.run(); }
            public void changedUpdate(DocumentEvent e) { r.run(); }
        });
    }

    private void setDragging(boolean on) {
        if (dropZone != null) dropZone.setDragging(on);
        if (!on) dragTimer.stop();
    }

    private static String defaultJava() {
        boolean win = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        File j = new File(System.getProperty("java.home"), "bin" + File.separator + (win ? "java.exe" : "java"));
        return j.isFile() ? j.getAbsolutePath() : "java";
    }

    private JFileChooser chooser(File start) {
        return new JFileChooser(start != null ? start : new File(prefs.get("lastDir", System.getProperty("user.home"))));
    }

    private void remember(File dir) {
        if (dir != null) prefs.put("lastDir", dir.getAbsolutePath());
    }

    private void browseJar() {
        JFileChooser fc = chooser(jarFile() != null ? jarFile().getAbsoluteFile().getParentFile() : null);
        fc.setFileFilter(new FileNameExtensionFilter("Java archive (*.jar)", "jar"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) jarField.setText(fc.getSelectedFile().getAbsolutePath());
    }

    private void browseJava() {
        JFileChooser fc = chooser(new File(System.getProperty("java.home")));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) javaField.setText(fc.getSelectedFile().getAbsolutePath());
    }

    /** Adds files from the clipboard: copied files (uri-list / GNOME / KDE formats) or pasted paths. */
    private void pasteFiles() {
        if (running != null) return;
        List<File> files = new ArrayList<File>();
        try {
            Transferable t = Toolkit.getDefaultToolkit().getSystemClipboard().getContents(null);
            if (t != null) files = filesFromTransferable(t);
        } catch (Exception e) {
            log("[GUI] Couldn't read the clipboard: " + e + "\n");
        }
        if (files.isEmpty()) {
            setStatus("Clipboard has no files. Copy the image in your file manager (Ctrl+C), then paste here.", Theme.WARN);
            return;
        }
        addFiles(files);
    }

    @SuppressWarnings("unchecked")
    static List<File> filesFromTransferable(Transferable t) {
        List<File> out = new ArrayList<File>();
        try {
            if (t.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                for (Object o : (List<Object>) t.getTransferData(DataFlavor.javaFileListFlavor)) out.add((File) o);
                if (!out.isEmpty()) return out;
            }
        } catch (Exception ignored) {
        }
        List<DataFlavor> textual = new ArrayList<DataFlavor>();
        for (DataFlavor f : t.getTransferDataFlavors()) {
            String mime = f.getPrimaryType() + "/" + f.getSubType();
            if (mime.equals("text/uri-list") || mime.equals("x-special/gnome-copied-files") || mime.equals("application/x-kde-cutselection")) {
                textual.add(0, f);
            }
        }
        textual.add(DataFlavor.stringFlavor);
        for (DataFlavor f : textual) {
            String text = readFlavorText(t, f);
            if (text == null) continue;
            for (String line : text.split("[\r\n]+")) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.equals("copy") || line.equals("cut")) continue;
                if (line.length() > 1 && (line.startsWith("\"") && line.endsWith("\"") || line.startsWith("'") && line.endsWith("'"))) {
                    line = line.substring(1, line.length() - 1);
                }
                File file = null;
                if (line.startsWith("file:")) {
                    try {
                        file = new File(new URI(line.replace(" ", "%20")));
                    } catch (Exception e) {
                        file = null;
                    }
                } else if (line.startsWith("~/")) {
                    file = new File(System.getProperty("user.home"), line.substring(2));
                } else {
                    file = new File(line);
                }
                if (file != null && file.isAbsolute() && file.exists()) out.add(file);
            }
            if (!out.isEmpty()) return out;
        }
        return out;
    }

    private static String readFlavorText(Transferable t, DataFlavor f) {
        try {
            if (!t.isDataFlavorSupported(f)) return null;
            Object data = t.getTransferData(f);
            if (data instanceof String) return (String) data;
            if (data instanceof Reader) {
                StringBuilder sb = new StringBuilder();
                char[] buf = new char[2048];
                int n;
                try (Reader r = (Reader) data) {
                    while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
                }
                return sb.toString();
            }
            if (data instanceof java.io.InputStream) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                int n;
                try (java.io.InputStream in = (java.io.InputStream) data) {
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                }
                return new String(bo.toByteArray(), "UTF-8");
            }
            if (data instanceof byte[]) return new String((byte[]) data, "UTF-8");
        } catch (Exception ignored) {
        }
        return null;
    }

    private void browseInputs() {
        JFileChooser fc = chooser(null);
        fc.setMultiSelectionEnabled(true);
        fc.setFileFilter(new FileNameExtensionFilter("Wii U images and keys (*.wud, *.wux, *.key)", "wud", "wux", "key"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            remember(fc.getCurrentDirectory());
            addFiles(Arrays.asList(fc.getSelectedFiles()));
        }
    }

    private void browseOutput() {
        JFileChooser fc = chooser(outField.getText().isEmpty() ? null : new File(outField.getText()));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            outField.setText(fc.getSelectedFile().getAbsolutePath());
            outCustom.setSelected(true);
            refreshAll();
        }
    }

    private void removeSelected() {
        int[] rows = table.getSelectedRows();
        for (int i = rows.length - 1; i >= 0; i--) items.remove(rows[i]);
        tableModel.fireTableDataChanged();
        refreshAll();
    }

    private void loadTitleKeyForSelection() {
        if (table.getSelectedRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Select the image(s) the key belongs to first.");
            return;
        }
        JFileChooser fc = chooser(items.get(table.getSelectedRow()).file.getAbsoluteFile().getParentFile());
        fc.setFileFilter(new FileNameExtensionFilter("Key files (*.key)", "key"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        List<String> notes = new ArrayList<String>();
        handleKeyFile(fc.getSelectedFile(), notes);
        tableModel.fireTableDataChanged();
        refreshAll();
        for (String n : notes) log("[GUI] " + n + "\n");
    }

    private void loadCommonKeyFile() {
        JFileChooser fc = chooser(null);
        fc.setFileFilter(new FileNameExtensionFilter("Key files (*.key)", "key"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        String hex = readKeyHex(fc.getSelectedFile());
        if (hex == null) {
            JOptionPane.showMessageDialog(this, "That file isn't a 16-byte key file.", "Not a key", JOptionPane.WARNING_MESSAGE);
        } else {
            commonKeyField.setText(hex);
        }
    }

    private void saveCommonKey() {
        String hex = commonKeyText();
        if (!HEX32.matcher(hex).matches()) {
            JOptionPane.showMessageDialog(this, "Enter or load a valid 32-character common key first.");
            return;
        }
        File dir = new File(System.getProperty("user.home"), ".wiiu");
        File target = new File(dir, devBox.isSelected() ? "devcommon.key" : "common.key");
        if (target.exists() && JOptionPane.showConfirmDialog(this, target + " already exists. Replace it?", "Replace key",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            Files.createDirectories(dir.toPath());
            byte[] b = new byte[16];
            for (int i = 0; i < 16; i++) b[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
            Files.write(target.toPath(), b);
            commonKeyField.setText("");
            refreshAll();
            JOptionPane.showMessageDialog(this, "Saved to " + target + "\nJWUDTool will now find it automatically (GUI and command line).");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Couldn't save: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void openFolder(File f) {
        try {
            Desktop.getDesktop().open(f);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Output is in:\n" + f.getAbsolutePath());
        }
    }

    private void openUri(String uri) {
        try {
            Desktop.getDesktop().browse(new URI(uri));
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Download JWUDTool from:\n" + uri);
        }
    }

    // ----------------------------------------------------------- settings

    private void loadPrefs() {
        String jar = prefs.get("jar", "");
        if (!jar.isEmpty() && !new File(jar).isFile()) jar = "";
        if (jar.isEmpty() && BUILTIN == null) {
            File found = findJarNearby();
            jar = found == null ? "" : found.getAbsolutePath();
        }
        jarField.setText(jar);
        javaField.setText(prefs.get("java", defaultJava()));
        String act = prefs.get("action", Action.COMPRESS.name());
        for (Action a : Action.values()) if (a.name().equals(act)) actionButtons[a.ordinal()].setSelected(true);
        extractSeg.setSelected(prefs.get("extract", "all"));
        regexField.setText(prefs.get("regex", "/code/app.xml"));
        verifyBox.setSelected(prefs.getBoolean("verify", true));
        overwriteBox.setSelected(prefs.getBoolean("overwrite", false));
        organiseBox.setSelected(prefs.getBoolean("organise", true));
        final int sp = prefs.getInt("split", -1);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                SwingUtilities.invokeLater(() -> {
                    int top = split.getTopComponent().getPreferredSize().height;
                    int max = split.getHeight() - split.getDividerSize() - 200; // always leave room for run bar + some log
                    split.setDividerLocation(sp > 0 ? Math.min(sp, Math.max(top, max)) : Math.min(top, Math.max(max, 0)));
                });
            }
        });
        outField.setText(prefs.get("outDir", ""));
        if (prefs.getBoolean("outCustom", false)) outCustom.setSelected(true);
    }

    private void savePrefs() {
        prefs.put("jar", jarField.getText().trim());
        prefs.put("java", javaField.getText().trim());
        prefs.put("action", action().name());
        prefs.put("extract", extractSeg.getSelected());
        prefs.put("regex", regexText());
        prefs.putBoolean("verify", verifyBox.isSelected());
        prefs.putBoolean("overwrite", overwriteBox.isSelected());
        prefs.putBoolean("organise", organiseBox.isSelected());
        if (split != null && logCard.isVisible() && split.getDividerLocation() > 0) prefs.putInt("split", split.getDividerLocation());
        prefs.put("outDir", outField.getText().trim());
        prefs.putBoolean("outCustom", outCustom.isSelected());
    }

    /** Looks for JWUDTool*.jar next to this GUI and in the current folder. */
    private static File findJarNearby() {
        List<File> dirs = new ArrayList<File>();
        try {
            File self = new File(JWUDToolGUI.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            dirs.add(self.isFile() ? self.getParentFile() : self);
        } catch (Exception ignored) {
        }
        dirs.add(new File(".").getAbsoluteFile());
        for (File d : dirs) {
            File[] cands = d == null ? null : d.listFiles((dir, name) -> {
                String n = name.toLowerCase(Locale.ROOT);
                return n.startsWith("jwudtool") && n.endsWith(".jar") && !n.contains("gui");
            });
            if (cands != null && cands.length > 0) {
                Arrays.sort(cands);
                return cands[cands.length - 1];
            }
        }
        return null;
    }

    // ------------------------------------------------------- table + drop

    private final class ItemTableModel extends AbstractTableModel {
        private final String[] cols = { "Image", "Size", "Title key", "Status" };

        public int getRowCount() { return items.size(); }
        public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }

        public Object getValueAt(int r, int c) {
            Item i = items.get(r);
            switch (c) {
                case 0: return i.file.getName();
                case 1: return humanSize(i.size) + (i.type.startsWith("WUD \u00d7") ? " " + i.type.substring(4) : "");
                case 2: return i.titleKey;
                default: return i.status;
            }
        }

        @Override public boolean isCellEditable(int r, int c) { return c == 2; }

        @Override public void setValueAt(Object v, int r, int c) {
            if (c == 2) {
                String s = cleanHex(String.valueOf(v)).toUpperCase(Locale.ROOT);
                Item i = items.get(r);
                if (!s.equals(i.titleKey)) {
                    i.titleKey = s;
                    i.keyFromFile = false;
                }
                fireTableRowsUpdated(r, r);
                refreshPreview();
            }
        }
    }

    private final class CellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, false, r, c);
            l.setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(0, 12, 0, 12)));
            l.setBackground(sel ? Theme.SELECTION : Theme.SURFACE);
            l.setFont(Theme.UI);
            l.setForeground(Theme.TEXT2);
            l.setIcon(null);
            l.setToolTipText(null);
            l.setHorizontalAlignment(c == 1 ? SwingConstants.RIGHT : SwingConstants.LEFT);
            if (r >= items.size()) return l;
            Item it = items.get(r);
            switch (c) {
                case 0: {
                    File parent = it.file.getAbsoluteFile().getParentFile();
                    String folder = parent == null ? "" : parent.getName();
                    l.setText("<html><nobr><span style='color:" + Theme.hex(Theme.TEXT) + "'><b>" + esc(folder) + "</b></span>"
                            + "<span style='color:" + Theme.hex(Theme.MUTED) + "'> / " + esc(it.file.getName()) + "</span></nobr></html>");
                    l.setToolTipText(it.type + "  \u00b7  " + it.file.getAbsolutePath());
                    break;
                }
                case 1:
                    l.setForeground(Theme.MUTED);
                    break;
                case 2: {
                    String k = cleanHex(it.titleKey);
                    if (k.isEmpty()) {
                        l.setText("none");
                        l.setForeground(Theme.FAINT);
                    } else if (!HEX32.matcher(k).matches()) {
                        l.setText("invalid (" + k.length() + "/32)");
                        l.setForeground(Theme.BAD);
                    } else if (it.keyFromFile) {
                        l.setText("game.key");
                        l.setIcon(new Theme.DotIcon(Theme.GOOD));
                    } else {
                        l.setText(k.substring(0, 4) + " \u2022\u2022 " + k.substring(28));
                        l.setIcon(new Theme.DotIcon(Theme.ACCENT));
                    }
                    l.setIconTextGap(8);
                    break;
                }
                default: {
                    String s = it.status;
                    Color col = s.startsWith("Done") || s.startsWith("Same") ? Theme.GOOD
                            : s.startsWith("Error") || s.startsWith("Diff") || s.startsWith("Failed") ? Theme.BAD
                            : s.startsWith("Skipped") || s.startsWith("Check") || s.startsWith("Cancel") ? Theme.WARN
                            : s.startsWith("Running") ? Theme.ACCENT : Theme.FAINT;
                    l.setIcon(new Theme.DotIcon(col));
                    l.setIconTextGap(9);
                    l.setForeground(col == Theme.FAINT ? Theme.MUTED : col);
                    l.setText(s);
                }
            }
            return l;
        }
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String humanSize(long b) {
        if (b < 1024) return b + " B";
        String[] u = { "KB", "MB", "GB", "TB" };
        double v = b;
        int i = -1;
        do {
            v /= 1024;
            i++;
        } while (v >= 1024 && i < u.length - 1);
        return String.format(Locale.ROOT, "%.1f %s", v, u[i]);
    }

    /** Accepts file drops from Windows Explorer, macOS Finder and Linux file managers (uri-list). */
    private final class FileDropHandler extends TransferHandler {
        private final DataFlavor uriList = flavor("text/uri-list;class=java.lang.String");

        private DataFlavor flavor(String mime) {
            try {
                return new DataFlavor(mime);
            } catch (ClassNotFoundException e) {
                return null;
            }
        }

        @Override
        public boolean canImport(TransferSupport s) {
            if (!s.isDrop()) return false;
            if (running != null) return false;
            boolean ok = s.isDataFlavorSupported(DataFlavor.javaFileListFlavor) || (uriList != null && s.isDataFlavorSupported(uriList));
            if (ok && (s.getSourceDropActions() & COPY) == COPY) s.setDropAction(COPY); // never let the file manager treat it as a move
            if (ok) {
                setDragging(true);
                dragTimer.restart();
            }
            return ok;
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean importData(TransferSupport s) {
            setDragging(false);
            if (!canImport(s)) return false;
            List<File> files = filesFromTransferable(s.getTransferable());
            if (files.isEmpty()) return false;
            final List<File> f = files;
            SwingUtilities.invokeLater(() -> {
                setDragging(false);
                addFiles(f);
            });
            return true;
        }
    }

    // ---------------------------------------------------------------- icons

    private static final class LogoIcon implements javax.swing.Icon {
        public int getIconWidth() { return 40; }
        public int getIconHeight() { return 40; }

        public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
            java.awt.Graphics2D g2 = Theme.aa(g);
            g2.setPaint(new java.awt.GradientPaint(x, y, Theme.ACCENT_HOVER, x + 40, y + 40, new Color(0x2257C9)));
            g2.fill(new java.awt.geom.RoundRectangle2D.Double(x, y, 40, 40, 12, 12));
            Theme.glyph(g2, "disc", x + 8, y + 8, 24, Color.WHITE);
            g2.dispose();
        }
    }

    private static java.awt.Image appIcon() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        g.scale(1.6, 1.6);
        new LogoIcon().paintIcon(null, g, 0, 0);
        g.dispose();
        return img;
    }

    // ---------------------------------------------------------------- main

    private static final int INSTANCE_PORT = 47231;

    /** If another copy is already open, hand it our files and return true. */
    private static boolean sendToRunningInstance(String[] args) {
        try (java.net.Socket sock = new java.net.Socket()) {
            sock.connect(new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), INSTANCE_PORT), 400);
            java.io.Writer w = new java.io.OutputStreamWriter(sock.getOutputStream(), "UTF-8");
            w.write("JWUDTOOL-GUI\n");
            for (String a : args) w.write(new File(a).getAbsolutePath() + "\n");
            w.flush();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Accepts file paths from later launches (e.g. "Open with" in a file manager). */
    private void listenForOtherInstances() {
        final java.net.ServerSocket server;
        try {
            server = new java.net.ServerSocket(INSTANCE_PORT, 5, java.net.InetAddress.getLoopbackAddress());
        } catch (IOException e) {
            return; // port busy: just run without single-instance support
        }
        Thread t = new Thread(() -> {
            while (true) {
                try (java.net.Socket c = server.accept();
                     java.io.BufferedReader r = new java.io.BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                    if (!"JWUDTOOL-GUI".equals(r.readLine())) continue;
                    final List<File> files = new ArrayList<File>();
                    String line;
                    while ((line = r.readLine()) != null && files.size() < 500) if (!line.isEmpty()) files.add(new File(line));
                    SwingUtilities.invokeLater(() -> {
                        setState(java.awt.Frame.NORMAL);
                        toFront();
                        requestFocus();
                        if (!files.isEmpty()) addFiles(files);
                    });
                } catch (IOException ignored) {
                }
            }
        }, "jwudtool-instance");
        t.setDaemon(true);
        t.start();
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--version")) {
            System.out.println("JWUDTool GUI " + VERSION);
            return;
        }
        // Command-line use: "java -jar JWUDTool-GUI.jar -in game.wud -compress" behaves exactly like JWUDTool.
        if (args.length > 0 && args[0].startsWith("-")) {
            try {
                de.mas.jwudtool.Main.main(args);
            } catch (Exception e) {
                e.printStackTrace();
                System.exit(1);
            }
            return;
        }
        // Opening files while the app is already running adds them to the open window.
        if (args.length > 0 && sendToRunningInstance(args)) return;
        // Any file paths given on the command line (or via "Open with") are added to the queue.
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            JWUDToolGUI g = new JWUDToolGUI();
            g.setVisible(true);
            g.listenForOtherInstances();
            if (args.length > 0) {
                List<File> files = new ArrayList<File>();
                for (String a : args) files.add(new File(a));
                g.addFiles(files);
            } else if (!g.engineOk()) {
                SwingUtilities.invokeLater(g::showSettings);
            }
        });
    }
}
