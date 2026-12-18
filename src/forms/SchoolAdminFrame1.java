package forms;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.awt.image.BufferedImage;

/**
 * Animated version of the "School Admin" (Profile Overview) screen of the USTP Jasaan Event Management System.
 *
 * Animations included:
 *  - white curtain fade, sidebar buttons slide in, header drops in with a gold shimmer
 *  - gold title bar grows, filter buttons fade in, the white panel floats up
 *  - table rows cascade in (slide + fade + gold flash) on load and whenever a filter is toggled
 *  - Approve / Disapprove tint the row green / red and the status text changes color
 *  - message box: animated focus ring, shake when empty; buttons shake when nothing is selected
 *  - hover / press transitions on every control, toast messages
 *
 * THE LOGO IS NOT REDRAWN: it is loaded from your own "ustp_logo.png" and only scaled down if too big.
 *
 * Pending, approved and disapproved events are loaded and updated through MySQL.
 */
public class SchoolAdminFrame1 extends JFrame {

    // ------------------------------------------------------------------ theme
    static final Color NAVY = new Color(0, 0, 59);
    static final Color NAVY_HOVER = new Color(35, 35, 120);
    static final Color GOLD = new Color(240, 192, 48);
    static final Color PAGE_BG = new Color(221, 221, 221);
    static final Color LINE = new Color(208, 208, 208);
    static final Color GREEN = new Color(0, 153, 0);
    static final Color GREEN_HOVER = new Color(0, 190, 30);
    static final Color RED = new Color(255, 0, 0);
    static final Color RED_HOVER = new Color(255, 80, 80);
    static final String SERIF = "Times New Roman";
    static final String SANS = "Segoe UI";

    // ------------------------------------------------------------------- data
    private static final String[] COLS = {"EventName", "EventManager", "Description", "Date & Time",
            "Venue", "SchoolAdminReply", "Status"};

    // Starts empty; rows are loaded from persisted event data.
    private final List<String[]> events = new ArrayList<>();
    /** rows currently shown in the table (same order as the table model) */
    private final List<String[]> shown = new ArrayList<>();
    private String filter = null; // null = all, "Approved", "Disapproved"

    // ------------------------------------------------------------- components
    private final Sidebar sidebar = new Sidebar();
    private final HeaderPanel header = new HeaderPanel();
    private final TitleBand titleBand = new TitleBand("Profile Overview");
    private final FilterToggle approvedBtn = new FilterToggle("Approved");
    private final FilterToggle disapprovedBtn = new FilterToggle("Disapproved");
    private final Card card = new Card(new BorderLayout());
    private final DefaultTableModel model;
    private final JTable table;
    private final PlaceholderArea messageArea = new PlaceholderArea();
    private final FocusBox messageBox = new FocusBox();
    private final FlatButton sendBtn = new FlatButton("SENT", NAVY, NAVY_HOVER, Color.WHITE, GOLD);
    private final FlatButton approveBtn = new FlatButton("Approve", GREEN, GREEN_HOVER, Color.WHITE, Color.WHITE);
    private final FlatButton disapproveBtn = new FlatButton("Disapprove", RED, RED_HOVER, Color.WHITE, Color.WHITE);

    private final Map<Integer, Float> rowFlash = new HashMap<>();
    private final Map<Integer, Color> flashColor = new HashMap<>();
    private final Timer decayTimer;
    private Timer loadTimer;
    private Timer liveRefreshTimer;
    private String lastDataSignature;
    private int hoverRow = -1;
    private JLabel toastLabel;
    private int toastId = 0;
    private JPanel curtain;
    private float curtainAlpha = 1f;

    // ============================================================ constructor
    public SchoolAdminFrame1() {
        super("Event Management System - School Admin");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 600));

        model = new DefaultTableModel(COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        decayTimer = new Timer(15, e -> {
            Iterator<Map.Entry<Integer, Float>> it = rowFlash.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, Float> en = it.next();
                float v = en.getValue() - 0.035f;
                if (v <= 0) { flashColor.remove(en.getKey()); it.remove(); } else en.setValue(v);
            }
            table.repaint();
            if (rowFlash.isEmpty()) ((Timer) e.getSource()).stop();
        });

        setupTable();
        buildUI();
        wireEvents();
        buildToast();
        buildCurtain();
        card.intro = 0;

        pack();
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) {
                // Load pending events immediately when the School Admin panel opens.
                refreshEvents(true);
                playIntro();
                // Keep the approval panel in sync when a manager posts an event
                // while the School Admin window is already open.
                liveRefreshTimer = new Timer(4000, tick -> refreshEvents(false));
                liveRefreshTimer.start();
            }
            @Override public void windowActivated(WindowEvent e) {
                // Refresh as soon as the School Admin returns to this window.
                refreshEvents(false);
            }
            @Override public void windowClosed(WindowEvent e) {
                if (liveRefreshTimer != null) liveRefreshTimer.stop();
                if (loadTimer != null) loadTimer.stop();
                if (decayTimer != null) decayTimer.stop();
            }
        });
            setExtendedState(MAXIMIZED_BOTH);
    }

    // ============================================================ UI building
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setPreferredSize(new Dimension(1029, 652));
        root.add(sidebar, BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(PAGE_BG);
        main.add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 0));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(0, 6, 6, 6));

        // title band with the two filter buttons on the right
        JPanel band = new JPanel(new BorderLayout());
        band.setOpaque(false);
        band.add(titleBand, BorderLayout.CENTER);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 7, 0));
        filters.setOpaque(false);
        filters.setBorder(new EmptyBorder(12, 0, 0, 0));
        approvedBtn.setPreferredSize(new Dimension(154, 23));
        disapprovedBtn.setPreferredSize(new Dimension(154, 23));
        filters.add(approvedBtn);
        filters.add(disapprovedBtn);
        band.add(filters, BorderLayout.EAST);
        body.add(band, BorderLayout.NORTH);

        // white card
        card.setBackground(Color.WHITE);
        card.setBorder(new EmptyBorder(11, 11, 12, 11));
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(LINE));
        sp.getViewport().setBackground(Color.WHITE);
        card.add(sp, BorderLayout.CENTER);
        card.add(buildBottomBar(), BorderLayout.SOUTH);
        JPanel cardWrap = new JPanel(new BorderLayout());
        cardWrap.setOpaque(false);
        cardWrap.setBorder(new EmptyBorder(0, 0, 0, 0));
        cardWrap.add(card, BorderLayout.CENTER);
        body.add(cardWrap, BorderLayout.CENTER);

        main.add(body, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new GridBagLayout());
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(52, 0, 0, 0));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.anchor = GridBagConstraints.CENTER;

        messageBox.setPreferredSize(new Dimension(265, 39));
        messageBox.attach(messageArea);
        g.insets = new Insets(0, 0, 0, 18);
        bar.add(messageBox, g);

        sendBtn.setPreferredSize(new Dimension(89, 37));
        g.insets = new Insets(0, 0, 0, 0);
        bar.add(sendBtn, g);

        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        bar.add(Box.createHorizontalGlue(), g);
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;

        approveBtn.setPreferredSize(new Dimension(158, 37));
        disapproveBtn.setPreferredSize(new Dimension(158, 37));
        g.insets = new Insets(0, 0, 0, 30);
        bar.add(approveBtn, g);
        g.insets = new Insets(0, 0, 0, 0);
        bar.add(disapproveBtn, g);
        return bar;
    }

    private void setupTable() {
        table.setRowHeight(28);
        table.setFont(new Font(SANS, Font.PLAIN, 12));
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(235, 235, 240));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setDefaultRenderer(Object.class, new RowRenderer());
        JTableHeader th = table.getTableHeader();
        th.setReorderingAllowed(false);
        th.setPreferredSize(new Dimension(0, 26));
        th.setDefaultRenderer(new HeaderRenderer());

        table.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                int r = table.rowAtPoint(e.getPoint());
                if (r != hoverRow) { hoverRow = r; table.repaint(); }
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) { hoverRow = -1; table.repaint(); }
        });
    }

    // ================================================================== logic
    private void wireEvents() {
        approvedBtn.addActionListener(e -> toggleFilter("Approved"));
        disapprovedBtn.addActionListener(e -> toggleFilter("Disapproved"));
        approveBtn.addActionListener(e -> decide("Approved", new Color(120, 230, 130), approveBtn));
        disapproveBtn.addActionListener(e -> decide("Disapproved", new Color(255, 140, 140), disapproveBtn));
        sendBtn.addActionListener(e -> sendReply());
        sidebar.setNavListener(this::onNavigate);

        // Ctrl+Enter in the message box = send
        messageArea.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "send");
        messageArea.getActionMap().put("send", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { sendReply(); }
        });
    }

    /** Hook: connect these to your other frames. */
    protected void onNavigate(String page) {
        if ("POSTED EVENT".equalsIgnoreCase(page)) return; // this is the School Admin's current screen
        AppNavigation.open(this, page);
    }

    private void toggleFilter(String f) {
        filter = f.equals(filter) ? null : f;
        approvedBtn.sel.to("Approved".equals(filter) ? 1f : 0f);
        disapprovedBtn.sel.to("Disapproved".equals(filter) ? 1f : 0f);
        loadRows(true);
    }

    private boolean matches(String[] ev) {
        return filter == null || ev[6].equals(filter);
    }

    /** Fills the table; animate=true makes rows drop in one after another with a gold flash. */
    private void refreshEvents(boolean animate) {
        try {
            DefaultTableModel db = DB.schoolEvents("ALL");
            List<String[]> loaded = new ArrayList<>();
            StringBuilder signature = new StringBuilder();
            for (int i = 0; i < db.getRowCount(); i++) {
                String id = String.valueOf(db.getValueAt(i, 0));
                String name = String.valueOf(db.getValueAt(i, 1));
                String date = String.valueOf(db.getValueAt(i, 3));
                try {
                    java.time.LocalDateTime dt = java.time.LocalDateTime.parse(date.replace(' ', 'T'));
                    date = dt.format(java.time.format.DateTimeFormatter.ofPattern("MM/dd/yyyy hh:mm a"));
                } catch (Exception ignored) { }
                String dbStatus = String.valueOf(db.getValueAt(i, 7));
                String displayStatus = dbStatus.equalsIgnoreCase("APPROVED") ? "Approved"
                        : dbStatus.equalsIgnoreCase("DISAPPROVED") ? "Disapproved" : "Pending";
                String[] row = {name, String.valueOf(db.getValueAt(i, 8)),
                    String.valueOf(db.getValueAt(i, 5)), date, String.valueOf(db.getValueAt(i, 4)),
                    String.valueOf(db.getValueAt(i, 6)), displayStatus, id};
                loaded.add(row);
                signature.append(java.util.Arrays.toString(row)).append('\n');
            }

            // Avoid clearing the table every few seconds when nothing changed;
            // this keeps the selected row and current interaction stable.
            String currentSignature = signature.toString();
            if (currentSignature.equals(lastDataSignature)) return;
            lastDataSignature = currentSignature;
            events.clear();
            events.addAll(loaded);
            loadRows(animate);
        } catch (Exception ex) {
            DB.error(ex);
        }
    }

    private void loadRows(boolean animate) {
        if (loadTimer != null) loadTimer.stop();
        model.setRowCount(0);
        rowFlash.clear();
        flashColor.clear();
        shown.clear();
        final List<String[]> rows = new ArrayList<>();
        for (String[] ev : events) if (matches(ev)) rows.add(ev);

        if (!animate) {
            for (String[] r : rows) { shown.add(r); model.addRow(r); }
            return;
        }
        final int[] next = {0};
        final int[] tick = {0};
        loadTimer = new Timer(15, e -> {
            tick[0]++;
            if (next[0] < rows.size() && tick[0] % 4 == 0) {
                String[] r = rows.get(next[0]);
                shown.add(r);
                model.addRow(r);
                flash(next[0], new Color(255, 237, 176));
                next[0]++;
            }
            if (next[0] >= rows.size()) ((Timer) e.getSource()).stop();
        });
        loadTimer.start();
    }

    private void flash(int row, Color c) {
        rowFlash.put(row, 1f);
        flashColor.put(row, c);
        decayTimer.start();
    }

    private void decide(String newStatus, Color tint, FlatButton source) {
        int r = table.getSelectedRow();
        if (r < 0 || r >= shown.size()) {
            source.shake();
            showToast("Select an event first");
            return;
        }
        final String[] ev = shown.get(r);
        if ("Disapproved".equals(newStatus) && messageArea.getText().trim().isEmpty()) { showToast("Enter the reason for disapproval before continuing"); messageBox.shake(); return; }
        if (ev[6].equals(newStatus)) {
            source.shake();
            showToast("Already " + newStatus.toLowerCase());
            return;
        }
        String decisionMessage=messageArea.getText().trim();
        try { DB.approveEvent(Integer.parseInt(ev[7]), Session.user.id, newStatus.toUpperCase(), decisionMessage); }
        catch(Exception ex) { DB.error(ex); return; }
        ev[5]=decisionMessage;
        ev[6] = newStatus;
        model.setValueAt(decisionMessage, r, 5);
        model.setValueAt(newStatus, r, 6);
        messageArea.setText("");
        flash(r, tint);
        showToast(ev[0] + ": " + newStatus);
        later(800, () -> refreshEvents(false));
    }

    private void sendReply() {
        int r = table.getSelectedRow();
        String msg = messageArea.getText().trim();
        if (r < 0 || r >= shown.size()) {
            sendBtn.shake();
            showToast("Select an event first");
            return;
        }
        if (msg.isEmpty()) {
            messageBox.shake();
            showToast("Write a message first");
            return;
        }
        String[] ev = shown.get(r);
        if("Pending".equalsIgnoreCase(ev[6])) { showToast("Approve or disapprove the event before sending a message"); return; }
        try { DB.approveEvent(Integer.parseInt(ev[7]), Session.user.id, ev[6].toUpperCase(), msg); }
        catch(Exception ex) { DB.error(ex); return; }
        ev[5] = msg;
        model.setValueAt(msg, r, 5);
        flash(r, new Color(200, 215, 255));
        messageArea.setText("");
        showToast("Reply sent to " + ev[1]);
    }

    // ===================================================== intro / toast / misc
    private void playIntro() {
        animate(550, 0, p -> { curtainAlpha = (float) (1 - p); curtain.repaint(); }, () -> curtain.setVisible(false));
        for (int i = 0; i < 2; i++) {
            final int k = i;
            animate(450, 150 + i * 120, p -> {
                sidebar.slide[k] = (float) easeOut(p);
                sidebar.doLayout();
                sidebar.repaint();
            }, null);
        }
        animate(600, 100, p -> { header.intro = (float) easeOut(p); header.repaint(); }, null);
        animate(600, 300, p -> { titleBand.progress = (float) easeOut(p); titleBand.repaint(); }, null);
        animate(500, 500, p -> { approvedBtn.alpha = (float) p; approvedBtn.repaint(); }, null);
        animate(500, 600, p -> { disapprovedBtn.alpha = (float) p; disapprovedBtn.repaint(); }, null);
        animate(650, 400, p -> { card.intro = (float) easeOut(p); card.repaint(); }, () -> { card.intro = 1f; card.repaint(); });
        later(900, () -> loadRows(true));
    }

    private void buildToast() {
        toastLabel = new JLabel("", SwingConstants.CENTER);
        toastLabel.setOpaque(true);
        toastLabel.setBackground(NAVY);
        toastLabel.setForeground(GOLD);
        toastLabel.setFont(new Font(SANS, Font.BOLD, 12));
        toastLabel.setBorder(new MatteBorder(0, 4, 0, 0, GOLD));
        toastLabel.setBounds(0, -100, 320, 34);
        getLayeredPane().add(toastLabel, JLayeredPane.POPUP_LAYER);
    }

    private void showToast(String msg) {
        final int id = ++toastId;
        toastLabel.setText(msg);
        JLayeredPane lp = getLayeredPane();
        final int w = 320, h = 34;
        final int x = (lp.getWidth() - w) / 2;
        final int yHide = lp.getHeight() + 4;
        final int yShow = lp.getHeight() - 64;
        toastLabel.setSize(w, h);
        animate(300, 0, p -> {
            if (id == toastId) toastLabel.setLocation(x, (int) (yHide + (yShow - yHide) * easeOut(p)));
        }, () -> {
            Timer hold = new Timer(2000, e -> {
                if (id != toastId) return;
                animate(250, 0, p -> {
                    if (id == toastId) toastLabel.setLocation(x, (int) (yShow + (yHide - yShow) * p));
                }, null);
            });
            hold.setRepeats(false);
            hold.start();
        });
    }

    private void buildCurtain() {
        curtain = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(new Color(255, 255, 255, (int) (255 * curtainAlpha)));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        curtain.setOpaque(false);
        setGlassPane(curtain);
        curtain.setVisible(true);
    }

    // ========================================================= anim helpers
    static void animate(int durationMs, int delayMs, DoubleConsumer frame, Runnable done) {
        final long[] start = {-1};
        Timer t = new Timer(15, null);
        t.setInitialDelay(Math.max(0, delayMs));
        t.addActionListener(e -> {
            if (start[0] < 0) start[0] = System.nanoTime();
            double p = Math.min(1.0, (System.nanoTime() - start[0]) / 1e6 / durationMs);
            frame.accept(p);
            if (p >= 1.0) {
                t.stop();
                if (done != null) done.run();
            }
        });
        t.start();
    }

    static void later(int ms, Runnable r) {
        Timer t = new Timer(ms, e -> r.run());
        t.setRepeats(false);
        t.start();
    }

    /** Runs r every ms milliseconds, but only while the component is actually on screen. */
    static void loopWhileShowing(JComponent c, int ms, Runnable r) {
        Timer t = new Timer(ms, e -> r.run());
        c.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (c.isShowing()) t.start(); else t.stop();
            }
        });
    }

    static double easeOut(double t) { return 1 - Math.pow(1 - t, 3); }

    static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }

    static Color mix(Color a, Color b, float t) {
        t = clamp(t);
        return new Color(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    static AlphaComposite al(float a) { return AlphaComposite.SrcOver.derive(clamp(a)); }

    static Graphics2D g2(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    static void centerText(Graphics2D g, String s, int x, int y, int w, int h) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, x + (w - fm.stringWidth(s)) / 2, y + (h - fm.getHeight()) / 2 + fm.getAscent());
    }

    /** Smooth "chase the target" tween used for hover / focus / selected states. */
    static class Tween {
        float v, target;
        final Timer timer;
        Tween(JComponent c) {
            timer = new Timer(15, e -> {
                v += (target - v) * 0.2f;
                if (Math.abs(target - v) < 0.005f) { v = target; ((Timer) e.getSource()).stop(); }
                c.repaint();
            });
        }
        void to(float x) { target = x; timer.start(); }
    }

    static void hoverOn(JComponent c, Tween t) {
        c.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { t.to(1f); }
            @Override public void mouseExited(MouseEvent e) { t.to(0f); }
        });
    }

    // =============================================================== sidebar
    static class Sidebar extends JPanel {
        final Logo logo = new Logo();
        final SideButton posted = new SideButton("POSTED EVENT", true);
        final SideButton logout = new SideButton("LOGOUT", false);
        final float[] slide = new float[2];

        Sidebar() {
            setLayout(null);
            setBackground(NAVY);
            setPreferredSize(new Dimension(186, 0));
            add(logo);
            add(posted);
            add(logout);
        }

        void setNavListener(java.util.function.Consumer<String> l) {
            posted.addActionListener(e -> l.accept("POSTED EVENT"));
            logout.addActionListener(e -> l.accept("LOGOUT"));
        }

        @Override public void doLayout() {
            logo.setBounds(0, 6, getWidth(), 140);
            posted.setBounds(23 - Math.round((1 - slide[0]) * 220), 159, 142, 32);
            logout.setBounds(23 - Math.round((1 - slide[1]) * 220), getHeight() - 42, 142, 32);
        }
    }

    static class SideButton extends JButton {
        final Tween hover = new Tween(this);
        final boolean active;

        SideButton(String text, boolean active) {
            super(text);
            this.active = active;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(new Font(SANS, Font.PLAIN, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            hoverOn(this, hover);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            if (getModel().isPressed()) {
                g.translate(w / 2.0, h / 2.0);
                g.scale(0.97, 0.97);
                g.translate(-w / 2.0, -h / 2.0);
            }
            g.setColor(active ? GOLD : mix(NAVY, NAVY_HOVER, hover.v));
            g.fillRect(0, 0, w, h);
            g.setColor(active ? GOLD : mix(new Color(200, 200, 230), Color.WHITE, hover.v));
            g.drawRect(0, 0, w - 1, h - 1);
            if (!active) {
                g.setColor(GOLD);
                g.fillRect(0, h - 3, Math.round(w * hover.v), 3);
            }
            g.setFont(getFont());
            g.setColor(active ? NAVY : Color.WHITE);
            centerText(g, getText(), 0, 0, w, h);
            g.dispose();
        }
    }

    /** Your USTP logo: loaded from ustp_logo.png and drawn as-is (only scaled DOWN if it does not fit). */
    static class Logo extends JComponent {
        static final BufferedImage IMG = load();

        static BufferedImage load() { return ImageAssets.loadLogo(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            if (IMG == null) {
                g.setColor(Color.WHITE);
                g.setFont(new Font(SANS, Font.PLAIN, 10));
                centerText(g, "put ustp_logo.png in project folder", 0, 0, getWidth(), getHeight());
                g.dispose();
                return;
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            double s = Math.min(1.0, Math.min((getWidth() - 30.0) / IMG.getWidth(), (double) getHeight() / IMG.getHeight()));
            int w = (int) Math.round(IMG.getWidth() * s), h = (int) Math.round(IMG.getHeight() * s);
            g.drawImage(IMG, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
            g.dispose();
        }
    }

    // ================================================================ header
    static class HeaderPanel extends JComponent {
        float intro, phase;

        HeaderPanel() {
            setPreferredSize(new Dimension(0, 51));
            loopWhileShowing(this, 25, () -> { phase = (phase + 0.008f) % 1f; repaint(); });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(NAVY);
            g.fillRect(0, 0, w, h);

            g.setComposite(al(intro));
            g.setColor(Color.WHITE);
            g.setFont(new Font(SERIF, Font.BOLD, 24));
            FontMetrics fm = g.getFontMetrics();
            int y = (h - fm.getHeight()) / 2 + fm.getAscent() + 2;
            g.drawString("EVENT MANAGEMENT SYSTEM USTP JASAAN", 8, y - Math.round((1 - intro) * 30));
            g.setFont(new Font(SANS, Font.BOLD, 17));
            fm = g.getFontMetrics();
            g.drawString("SCHOOL ADMIN", w - 8 - fm.stringWidth("SCHOOL ADMIN") + Math.round((1 - intro) * 60), y - 3);

            g.setComposite(AlphaComposite.SrcOver);
            float x0 = phase * (w + 300) - 300;
            g.setPaint(new LinearGradientPaint(x0, 0, x0 + 300, 0, new float[]{0f, 0.5f, 1f},
                    new Color[]{new Color(240, 192, 48, 0), new Color(240, 192, 48, 230), new Color(240, 192, 48, 0)}));
            g.fillRect(0, h - 3, w, 3);
            g.dispose();
        }
    }

    static class TitleBand extends JComponent {
        final String title;
        float progress;

        TitleBand(String title) {
            this.title = title;
            setPreferredSize(new Dimension(300, 52));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int h = getHeight();
            int barH = Math.round((h - 12) * progress);
            g.setColor(GOLD);
            g.fillRect(0, (h - barH) / 2, 10, barH);
            g.setComposite(al(progress));
            g.setColor(NAVY);
            g.setFont(new Font(SERIF, Font.BOLD, 26));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(title, 28 - Math.round((1 - progress) * 30), (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    // ================================================================== card
    static class Card extends JPanel {
        float intro = 1f;

        Card(LayoutManager lm) {
            super(lm);
        }

        @Override public void paint(Graphics g) {
            if (intro >= 1f) { super.paint(g); return; }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(al(intro));
            g2.translate(0, (1 - intro) * 28);
            super.paint(g2);
            g2.dispose();
        }
    }

    // ============================================================== controls
    /** Approved / Disapproved filter button: white, turns navy when active. */
    static class FilterToggle extends JButton {
        final Tween sel = new Tween(this);
        final Tween hover = new Tween(this);
        float alpha;

        FilterToggle(String text) {
            super(text);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(new Font(SANS, Font.PLAIN, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            hoverOn(this, hover);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            g.setComposite(al(alpha));
            int w = getWidth(), h = getHeight();
            if (getModel().isPressed()) {
                g.translate(w / 2.0, h / 2.0);
                g.scale(0.97, 0.97);
                g.translate(-w / 2.0, -h / 2.0);
            }
            Color bg = mix(Color.WHITE, NAVY, sel.v);
            bg = mix(bg, new Color(228, 228, 246), hover.v * (1 - sel.v));
            g.setColor(bg);
            g.fillRect(0, 0, w, h);
            g.setColor(mix(new Color(185, 185, 185), NAVY, sel.v));
            g.drawRect(0, 0, w - 1, h - 1);
            g.setColor(GOLD);
            int bw = Math.round(w * hover.v);
            g.fillRect((w - bw) / 2, h - 2, bw, 2);
            g.setFont(getFont());
            g.setColor(mix(new Color(20, 20, 20), Color.WHITE, sel.v));
            centerText(g, getText(), 0, 0, w, h);
            g.dispose();
        }
    }

    static class FlatButton extends JButton {
        final Tween hover = new Tween(this);
        final Color bg, bgHover, fg, line;
        float shakeX;

        FlatButton(String text, Color bg, Color bgHover, Color fg, Color line) {
            super(text);
            this.bg = bg;
            this.bgHover = bgHover;
            this.fg = fg;
            this.line = line;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(new Font(SANS, Font.PLAIN, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            hoverOn(this, hover);
        }

        void shake() {
            animate(450, 0, p -> { shakeX = (float) (Math.sin(p * Math.PI * 8) * 8 * (1 - p)); repaint(); },
                    () -> { shakeX = 0; repaint(); });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.translate(shakeX, 0);
            if (getModel().isPressed()) {
                g.translate(w / 2.0, h / 2.0);
                g.scale(0.95, 0.95);
                g.translate(-w / 2.0, -h / 2.0);
            }
            g.setColor(mix(bg, bgHover, hover.v));
            g.fillRect(0, 0, w, h);
            g.setColor(line);
            g.fillRect(0, h - 3, Math.round(w * hover.v), 3);
            g.setFont(getFont());
            g.setColor(fg);
            centerText(g, getText(), 0, 0, w, h);
            g.dispose();
        }
    }

    /** Text area that shows "Write a message........." while it is empty. */
    static class PlaceholderArea extends JTextArea {
        PlaceholderArea() {
            setFont(new Font(SANS, Font.PLAIN, 12));
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(false);
            setForeground(new Color(30, 30, 30));
            setCaretColor(NAVY);
            setBorder(new EmptyBorder(6, 6, 6, 6));
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (getText().isEmpty()) {
                Graphics2D g = g2(g0);
                g.setFont(getFont());
                g.setColor(new Color(150, 150, 150));
                Insets in = getInsets();
                g.drawString("Write a message.........", in.left, in.top + g.getFontMetrics().getAscent());
                g.dispose();
            }
        }
    }

    /** Frame around the message area: border fades to gold on focus, shakes on error. */
    static class FocusBox extends JPanel {
        final Tween focus = new Tween(this);
        float shakeX;

        FocusBox() {
            super(new BorderLayout());
            setBackground(Color.WHITE);
        }

        void attach(PlaceholderArea area) {
            JScrollPane sp = new JScrollPane(area);
            sp.setBorder(new EmptyBorder(1, 1, 1, 1));
            sp.getViewport().setBackground(Color.WHITE);
            add(sp, BorderLayout.CENTER);
            area.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focus.to(1f); }
                @Override public void focusLost(FocusEvent e) { focus.to(0f); }
            });
        }

        void shake() {
            animate(450, 0, p -> { shakeX = (float) (Math.sin(p * Math.PI * 8) * 8 * (1 - p)); repaint(); },
                    () -> { shakeX = 0; repaint(); });
        }

        @Override public void paint(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(shakeX, 0);
            super.paint(g2);
            g2.setColor(mix(new Color(185, 185, 185), GOLD, focus.v));
            g2.setStroke(new BasicStroke(1f + focus.v * 1.5f));
            g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            g2.dispose();
        }
    }

    // ================================================================= table
    private class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, false, row, col);
            float f = rowFlash.getOrDefault(row, 0f);
            f = f * f;
            Color tint = flashColor.getOrDefault(row, new Color(255, 237, 176));
            Color base = sel ? new Color(255, 236, 170)
                    : row == hoverRow ? new Color(255, 247, 220)
                    : (row % 2 == 0 ? Color.WHITE : new Color(249, 249, 253));
            setBackground(mix(base, tint, f));

            Color fg = new Color(35, 35, 35);
            int style = Font.PLAIN;
            if (col == 6) {
                style = Font.BOLD;
                String s = String.valueOf(v);
                fg = s.equals("Approved") ? new Color(0, 130, 40)
                        : s.equals("Disapproved") ? new Color(200, 20, 20) : new Color(200, 120, 0);
            } else if (col == 5) {
                style = Font.ITALIC;
                fg = new Color(80, 80, 110);
            }
            setForeground(mix(fg, base, f * 0.6f));
            setFont(new Font(SANS, style, 12));
            setBorder(new EmptyBorder(0, 8 + Math.round(36 * f), 0, 8));
            setHorizontalAlignment(CENTER);
            setToolTipText(v == null || String.valueOf(v).isEmpty() ? null : v.toString());
            return this;
        }
    }

    private static class HeaderRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, false, false, row, col);
            setHorizontalAlignment(CENTER);
            setOpaque(true);
            setBackground(Color.WHITE);
            setForeground(new Color(40, 40, 40));
            setFont(new Font(SANS, Font.PLAIN, 12));
            setBorder(new MatteBorder(0, 0, 1, 1, new Color(215, 215, 215)));
            return this;
        }
    }

    // ================================================================== main
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SchoolAdminFrame1().setVisible(true));
    }
}