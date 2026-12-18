package forms;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.Timer;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.DoubleConsumer;

/**
 * Animated version of the card-based Student "Event Registration" screen (USTP Jasaan).
 *
 * Animations included:
 *  - white curtain fade, sidebar buttons slide in, header drops in with a gold shimmer
 *  - gold title bars grow, tabs fade in, panels float up
 *  - event cards cascade in (slide + fade); on hover they lift, grow a shadow and zoom the poster
 *  - "View Details" opens an animated pop-up (dimmed backdrop + slide-up box); Esc or a click outside closes it
 *  - "Register & Get QR" marks the card as REGISTERED, swaps the "Event Name" label with a cross-fade
 *    and builds the QR code with a scan-line + cell-by-cell reveal
 *  - hover / press / focus transitions on every control, toast messages
 *
 * THE LOGO IS NOT REDRAWN: it is loaded from your own "ustp_logo.png" and only scaled down if too big.
 *
 * Posters: pass the image path of each event in the EventData constructor (file path or classpath resource).
 * Events without an image get a generated placeholder poster.
 *
 * QR codes: add the ZXing "core" jar (com.google.zxing:core) for real, scannable codes; without it a
 * decorative placeholder pattern is shown. The QR text is  USTP-JASAAN|<studentId>|<eventName>.
 */
public class StudentEventRegistrationCardFrame1 extends JFrame {

    // ------------------------------------------------------------------ theme
    static final Color NAVY = new Color(0, 0, 59);
    static final Color NAVY_HOVER = new Color(35, 35, 120);
    static final Color GOLD = new Color(240, 192, 48);
    static final Color GOLD_HOVER = new Color(255, 212, 75);
    static final Color LINE = new Color(208, 208, 208);
    static final String SERIF = "Times New Roman";
    static final String SANS = "Segoe UI";

    // ------------------------------------------------------------------- data
    /** Session-backed student identity. */
    private String MY_PROGRAM = Session.user == null ? "" : Session.user.program;
    private String STUDENT_ID = Session.user == null ? "" : Session.user.studentId;
    private static final String ALL_PROGRAMS = "All Programs";

    static class EventData {
        final int id;
        final String name, date, venue, program, desc;
        final BufferedImage poster;
        int registrationId;

        EventData(int id, String name, String date, String venue, String program, String desc, String posterPath) {
            this(id,name,date,venue,program,desc,loadImage(posterPath));
        }
        EventData(int id,String name,String date,String venue,String program,String desc,BufferedImage poster) {
            this.id = id;
            this.name = name;
            this.date = date;
            this.venue = venue;
            this.program = program;
            this.desc = desc;
            this.poster = poster;
        }
    }

    static BufferedImage loadImage(String path) {
        return ImageAssets.load(path);
    }

    // Approved events are populated from MySQL during construction.
    private final List<EventData> events = new ArrayList<>();
    private final Set<Integer> registered = new HashSet<>();
    private int filterMode = 0; // 0 all events, 1 my program only, 2 all program
    private boolean generating = false;
    private boolean zxingAvailable = false;

    // ------------------------------------------------------------- components
    private final Sidebar sidebar = new Sidebar();
    private final HeaderPanel header = new HeaderPanel();
    private final AccentTitle pageTitle = new AccentTitle("Event Registration", 34, 60);
    private final AccentTitle qrTitle = new AccentTitle("My QR Code", 24, 46);
    private final FilterToggle[] tabs = {new FilterToggle("All Events"), new FilterToggle("My Program Only"),
            new FilterToggle("All Program")};
    private final RoundedField searchField = new RoundedField();
    private final TextLinkButton searchBtn = new TextLinkButton("Search");
    private final Floaty searchRow = new Floaty(new BorderLayout(10, 0));
    private final Floaty leftBox = new Floaty(new BorderLayout());
    private final Floaty rightBox = new Floaty();
    private final CardGrid grid = new CardGrid();
    private final QrPanel qr = new QrPanel();
    private final EventNameLabel eventLabel = new EventNameLabel("Event Name");
    private final FlatButton saveBtn = new FlatButton("Save QR code", NAVY, NAVY_HOVER, Color.WHITE, GOLD);
    private DetailOverlay overlay;
    private JLabel toastLabel;
    private int toastId = 0;
    private JPanel curtain;
    private float curtainAlpha = 1f;

    // ============================================================ constructor
    public StudentEventRegistrationCardFrame1() {
        super("Event Management System - Student Event Registration");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 680));

        loadApprovedEvents();
        buildUI();
        wireEvents();
        buildOverlay();
        buildToast();
        buildCurtain();
        searchRow.intro = 0;
        leftBox.intro = 0;
        rightBox.intro = 0;

        pack();
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) { playIntro(); }
        });
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (overlay != null && overlay.isVisible()) overlay.fitToFrame();
            }
        });
            setExtendedState(MAXIMIZED_BOTH);
    }

    // ============================================================ UI building
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setPreferredSize(new Dimension(1180, 700));
        root.add(sidebar, BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Color.WHITE);
        main.add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);

        // ---- top: title + tabs + search
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(0, 6, 0, 0));
        top.add(pageTitle, BorderLayout.NORTH);

        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        JPanel tabPanel = new JPanel(new GridLayout(1, 3, 12, 0));
        tabPanel.setOpaque(false);
        tabPanel.setPreferredSize(new Dimension(513, 32));
        for (FilterToggle t : tabs) tabPanel.add(t);
        tabs[0].sel.v = 1f;
        tabs[0].sel.target = 1f;
        row.add(tabPanel, BorderLayout.WEST);

        searchRow.setOpaque(false);
        searchRow.setBorder(new EmptyBorder(0, 28, 0, 12));
        searchRow.add(searchField, BorderLayout.CENTER);
        searchRow.add(searchBtn, BorderLayout.EAST);
        searchRow.setPreferredSize(new Dimension(100, 24));
        JPanel searchHolder = new JPanel(new BorderLayout());
        searchHolder.setOpaque(false);
        searchHolder.add(searchRow, BorderLayout.NORTH);
        row.add(searchHolder, BorderLayout.CENTER);
        top.add(row, BorderLayout.CENTER);
        top.setPreferredSize(new Dimension(100, 95));
        content.add(top, BorderLayout.NORTH);

        // ---- body: cards on the left, QR on the right
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(7, 6, 8, 0));
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1;
        gc.gridx = 0;
        gc.weightx = 0.62;
        gc.insets = new Insets(0, 0, 0, 8);
        JComponent leftPanel = buildLeft();
        leftPanel.setMinimumSize(new Dimension(660, 420));
        body.add(leftPanel, gc);
        gc.gridx = 1;
        gc.weightx = 0.38;
        gc.insets = new Insets(0, 8, 0, 0);
        JComponent rightPanel = buildRight();
        rightPanel.setMinimumSize(new Dimension(330, 420));
        body.add(rightPanel, gc);
        content.add(body, BorderLayout.CENTER);

        main.add(content, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JComponent buildLeft() {
        JScrollPane sp = new JScrollPane(grid);
        // Keep enough horizontal room for all three event cards. The details overlay
        // is painted in the layered pane and must never cause this panel to reflow.
        sp.setMinimumSize(new Dimension(660, 420));
        sp.setBorder(new LineBorder(LINE));
        sp.getViewport().setBackground(Color.WHITE);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        leftBox.setMinimumSize(new Dimension(660, 420));
        leftBox.add(sp, BorderLayout.CENTER);
        return leftBox;
    }

    private JComponent buildRight() {
        rightBox.setMinimumSize(new Dimension(330, 420));
        rightBox.setLayout(new BoxLayout(rightBox, BoxLayout.Y_AXIS));
        rightBox.setBorder(new EmptyBorder(0, 30, 0, 20));

        qrTitle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        qrTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        rightBox.add(qrTitle);
        rightBox.add(Box.createVerticalStrut(18));

        qr.setPreferredSize(new Dimension(277, 227));
        qr.setMaximumSize(new Dimension(277, 227));
        qr.setAlignmentX(Component.CENTER_ALIGNMENT);
        rightBox.add(qr);
        rightBox.add(Box.createVerticalStrut(10));

        eventLabel.setPreferredSize(new Dimension(277, 30));
        eventLabel.setMaximumSize(new Dimension(277, 30));
        eventLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        rightBox.add(eventLabel);
        rightBox.add(Box.createVerticalStrut(14));

        saveBtn.setPreferredSize(new Dimension(127, 34));
        saveBtn.setMaximumSize(new Dimension(127, 34));
        saveBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        rightBox.add(saveBtn);
        rightBox.add(Box.createVerticalGlue());
        return rightBox;
    }

    // ================================================================== logic
    private void wireEvents() {
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            tabs[i].addActionListener(e -> {
                filterMode = idx;
                for (int k = 0; k < tabs.length; k++) tabs[k].sel.to(k == idx ? 1f : 0f);
                loadCards(true);
            });
        }
        searchBtn.addActionListener(e -> loadCards(true));
        searchField.addActionListener(e -> loadCards(true));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { loadCards(false); }
            public void removeUpdate(DocumentEvent e) { loadCards(false); }
            public void changedUpdate(DocumentEvent e) { loadCards(false); }
        });
        saveBtn.addActionListener(e -> saveQr());
        sidebar.setNavListener(this::onNavigate);
    }

    /** Hook: connect these to your other frames. */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    private static BufferedImage imageFromBytes(byte[] b){try{return ImageIO.read(new java.io.ByteArrayInputStream(b));}catch(Exception ex){return null;}}
    private void loadApprovedEvents() {
        events.clear(); registered.clear();
        if(Session.user==null || !Session.isRole("STUDENT")) return;
        try {
            DefaultTableModel db=DB.studentApprovedEvents(Session.user.id);
            for(int i=0;i<db.getRowCount();i++) {
                int id=Integer.parseInt(String.valueOf(db.getValueAt(i,0)));
                String prog=String.valueOf(db.getValueAt(i,4));
                EventData ev=new EventData(id,String.valueOf(db.getValueAt(i,1)),String.valueOf(db.getValueAt(i,2)),String.valueOf(db.getValueAt(i,3)),prog,String.valueOf(db.getValueAt(i,5)),db.getValueAt(i,6) instanceof byte[] ? imageFromBytes((byte[])db.getValueAt(i,6)) : null);
                if("1".equals(String.valueOf(db.getValueAt(i,7)))) registered.add(id);
                events.add(ev);
            }
        } catch(Exception ex) { DB.error(ex); }
    }

    private boolean matches(EventData ev) {
        if (filterMode == 1 && !ev.program.equalsIgnoreCase(MY_PROGRAM)) return false;
        if (filterMode == 2 && !ev.program.equalsIgnoreCase(ALL_PROGRAMS)) return false;
        String q = searchField.getText().trim().toLowerCase();
        if (q.isEmpty()) return true;
        return (ev.name + " " + ev.date + " " + ev.venue + " " + ev.program + " " + ev.desc).toLowerCase().contains(q);
    }

    /** Rebuilds the card grid; animate=true makes the cards float in one after another. */
    private void loadCards(boolean animate) {
        grid.removeAll();
        int n = 0;
        for (EventData ev : events) {
            if (!matches(ev)) continue;
            final EventCard c = new EventCard(ev);
            grid.add(c);
            if (animate) {
                c.intro = 0f;
                animate(550, n * 90, p -> { c.intro = (float) easeOut(p); c.repaint(); }, () -> { c.intro = 1f; c.repaint(); });
            }
            n++;
        }
        grid.revalidate();
        grid.repaint();
    }

    private void openDetails(EventData ev) {
        overlay.open(ev);
    }

    private void register(EventData ev) {
        try { ev.registrationId=DB.registerApprovedEvent(ev.id,Session.user.id); registered.add(ev.id); }
        catch(Exception ex) { DB.error(ex); return; }
        eventLabel.setText(ev.name);
        for (Component c : grid.getComponents()) c.repaint();
        generateQr(ev);
    }

    private void generateQr(EventData ev) {
        if (generating) return;
        qr.setMatrix(null);
        boolean[][] generated=buildMatrix(DB.registrationQrPayload(ev.registrationId));
        if(generated==null){showToast("Registration saved, but QR generation needs the ZXing libraries. Add ZXing core/javase to NetBeans Libraries.");return;}
        generating = true;
        qr.setMatrix(generated);
        showToast("Registered for " + ev.name);
        animate(1700, 150, p -> {
            qr.reveal = easeInOut(p) * 1.25;
            qr.repaint();
        }, () -> {
            qr.reveal = 1.25;
            animate(700, 0, p -> { qr.flash = (float) (1 - p); qr.repaint(); },
                    () -> { qr.flash = 0; qr.repaint(); generating = false; });
        });
    }

    private void saveQr() {
        if (qr.matrix == null || generating) {
            saveBtn.shake();
            showToast(generating ? "Please wait..." : "Open an event and register first");
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("MyQRCode_" + STUDENT_ID + ".png"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".png")) f = new File(f.getParentFile(), f.getName() + ".png");
        try {
            ImageIO.write(renderQrImage(12), "png", f);
            showToast("QR code saved");
        } catch (Exception ex) {
            saveBtn.shake();
            showToast("Could not save the file");
        }
    }

    private BufferedImage renderQrImage(int cell) {
        int n = qr.matrix.length;
        BufferedImage img = new BufferedImage(n * cell, n * cell, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, n * cell, n * cell);
        g.setColor(NAVY);
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++)
                if (qr.matrix[y][x]) g.fillRect(x * cell, y * cell, cell, cell);
        g.dispose();
        return img;
    }

    /** Generates a real, scannable QR code with ZXing; never substitutes a decorative fake. */
    private boolean[][] buildMatrix(String text) {
        try {
            Class<?> fmtC = Class.forName("com.google.zxing.BarcodeFormat");
            Object qrFmt = fmtC.getField("QR_CODE").get(null);
            Class<?> wC = Class.forName("com.google.zxing.qrcode.QRCodeWriter");
            Object writer = wC.getDeclaredConstructor().newInstance();
            Method enc = wC.getMethod("encode", String.class, fmtC, int.class, int.class);
            Object bm = enc.invoke(writer, text, qrFmt, 0, 0);
            Class<?> bmC = bm.getClass();
            int w = (Integer) bmC.getMethod("getWidth").invoke(bm);
            int h = (Integer) bmC.getMethod("getHeight").invoke(bm);
            Method get = bmC.getMethod("get", int.class, int.class);
            boolean[][] m = new boolean[h][w];
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) m[y][x] = (Boolean) get.invoke(bm, x, y);
            zxingAvailable = true;
            return m;
        } catch (Throwable t) {
            zxingAvailable = false;
            return null;
        }
    }

    private boolean[][] fallbackMatrix(String text) {
        int n = 33;
        boolean[][] m = new boolean[n][n];
        Random rnd = new Random(text.hashCode());
        for (int y = 4; y < n - 4; y++)
            for (int x = 4; x < n - 4; x++) m[y][x] = rnd.nextBoolean();
        finder(m, 4, 4);
        finder(m, n - 11, 4);
        finder(m, 4, n - 11);
        return m;
    }

    private void finder(boolean[][] m, int ox, int oy) {
        for (int dy = -1; dy <= 7; dy++)
            for (int dx = -1; dx <= 7; dx++) {
                int x = ox + dx, y = oy + dy;
                if (x < 0 || y < 0 || x >= m.length || y >= m.length) continue;
                boolean in = dx >= 0 && dx < 7 && dy >= 0 && dy < 7;
                m[y][x] = in && (dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4));
            }
    }

    // ===================================================== intro / toast / misc
    private void playIntro() {
        animate(550, 0, p -> { curtainAlpha = (float) (1 - p); curtain.repaint(); }, () -> curtain.setVisible(false));
        for (int i = 0; i < 5; i++) {
            final int k = i;
            animate(450, 150 + i * 90, p -> {
                sidebar.slide[k] = (float) easeOut(p);
                sidebar.doLayout();
                sidebar.repaint();
            }, null);
        }
        animate(600, 100, p -> { header.intro = (float) easeOut(p); header.repaint(); }, null);
        animate(600, 250, p -> { pageTitle.progress = (float) easeOut(p); pageTitle.repaint(); }, null);
        for (int i = 0; i < 3; i++) {
            final FilterToggle t = tabs[i];
            animate(450, 450 + i * 100, p -> { t.alpha = (float) p; t.repaint(); }, null);
        }
        animate(600, 650, p -> { searchRow.intro = (float) easeOut(p); searchRow.repaint(); }, () -> { searchRow.intro = 1f; searchRow.repaint(); });
        animate(650, 500, p -> { leftBox.intro = (float) easeOut(p); leftBox.repaint(); }, () -> { leftBox.intro = 1f; leftBox.repaint(); });
        animate(650, 650, p -> { rightBox.intro = (float) easeOut(p); rightBox.repaint(); }, () -> { rightBox.intro = 1f; rightBox.repaint(); });
        animate(600, 750, p -> { qrTitle.progress = (float) easeOut(p); qrTitle.repaint(); }, null);
        later(1000, () -> loadCards(true));
    }

    private void buildOverlay() {
        overlay = new DetailOverlay();
        overlay.setVisible(false);
        getLayeredPane().add(overlay, JLayeredPane.MODAL_LAYER);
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

    static double easeInOut(double t) { return t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2; }

    static double easeOutBack(double t) {
        double c1 = 1.4, c3 = c1 + 1;
        return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
    }

    static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }

    static double clampD(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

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
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g2;
    }

    static void centerText(Graphics2D g, String s, int x, int y, int w, int h) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, x + (w - fm.stringWidth(s)) / 2, y + (h - fm.getHeight()) / 2 + fm.getAscent());
    }

    static String fit(FontMetrics fm, String s, int maxW) {
        if (fm.stringWidth(s) <= maxW) return s;
        while (s.length() > 1 && fm.stringWidth(s + "...") > maxW) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    static int drawWrapped(Graphics2D g, String text, int x, int y, int maxW, int lineH, int maxLines) {
        FontMetrics fm = g.getFontMetrics();
        StringBuilder line = new StringBuilder();
        int lines = 0;
        for (String w : text.split(" ")) {
            String t = line.length() == 0 ? w : line + " " + w;
            if (fm.stringWidth(t) > maxW && line.length() > 0) {
                g.drawString(line.toString(), x, y);
                y += lineH;
                if (++lines >= maxLines) return y;
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(t);
            }
        }
        if (line.length() > 0) { g.drawString(line.toString(), x, y); y += lineH; }
        return y;
    }

    /** Poster image (cover-fit, optional zoom) or a generated placeholder poster. */
    static void paintPoster(Graphics2D g, EventData ev, int x, int y, int w, int h, float zoom) {
        Shape old = g.getClip();
        g.clipRect(x, y, w, h);
        if (ev.poster != null) {
            double s = Math.max((double) w / ev.poster.getWidth(), (double) h / ev.poster.getHeight()) * zoom;
            int iw = (int) (ev.poster.getWidth() * s), ih = (int) (ev.poster.getHeight() * s);
            g.drawImage(ev.poster, x + (w - iw) / 2, y + (h - ih) / 2, iw, ih, null);
        } else {
            float hue = (ev.id * 0.17f) % 1f;
            Color c1 = Color.getHSBColor(hue, 0.75f, 0.30f), c2 = Color.getHSBColor((hue + 0.08f) % 1f, 0.85f, 0.80f);
            g.setPaint(new GradientPaint(x, y, c1, x + w, y + h, c2));
            g.fillRect(x, y, w, h);
            g.setPaint(null);
            g.setColor(new Color(255, 255, 255, 30));
            double cx = x + w * 0.75, cy = y + h * 0.35, r = h * 0.55 * zoom;
            g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
            g.setColor(new Color(240, 192, 48, 60));
            r = h * 0.3 * zoom;
            g.fill(new Ellipse2D.Double(x + w * 0.2 - r, y + h * 0.8 - r, 2 * r, 2 * r));
            g.setColor(Color.WHITE);
            g.setFont(new Font(SERIF, Font.BOLD, Math.round(18 * zoom)));
            FontMetrics fm = g.getFontMetrics();
            String t = fit(fm, ev.name, w - 16);
            g.drawString(t, x + (w - fm.stringWidth(t)) / 2, y + h / 2 + fm.getAscent() / 2 - 2);
        }
        g.setClip(old);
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
        final SideButton[] nav = {
                new SideButton("DASHBOARD", false), new SideButton("PROFILE", false),
                new SideButton("EVENT &REGISTRATION", true), new SideButton("REPORTS", false)};
        final SideButton logout = new SideButton("LOGOUT", false);
        final float[] slide = new float[5];

        Sidebar() {
            setLayout(null);
            setBackground(NAVY);
            setPreferredSize(new Dimension(186, 0));
            add(logo);
            for (SideButton b : nav) add(b);
            add(logout);
        }

        void setNavListener(java.util.function.Consumer<String> l) {
            for (SideButton b : nav) b.addActionListener(e -> l.accept(b.getText()));
            logout.addActionListener(e -> l.accept("LOGOUT"));
        }

        @Override public void doLayout() {
            logo.setBounds(0, 6, getWidth(), 140);
            for (int i = 0; i < 4; i++)
                nav[i].setBounds(21 - Math.round((1 - slide[i]) * 220), 160 + i * 40, 142, 32);
            logout.setBounds(21 - Math.round((1 - slide[4]) * 220), getHeight() - 44, 142, 32);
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
            g.setFont(active ? getFont().deriveFont(11f) : getFont());
            g.setColor(active ? NAVY : Color.WHITE);
            centerText(g, getText(), 0, 0, w, h);
            g.dispose();
        }
    }

    /** Your USTP logo: loaded from ustp_logo.png and drawn as-is (only scaled DOWN if it does not fit). */
    static class Logo extends JComponent {
        static final BufferedImage IMG = load();

        static BufferedImage load() { return ImageAssets.loadLogo(); }
        double intro;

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
            g.setFont(new Font(SERIF, Font.BOLD, 18));
            fm = g.getFontMetrics();
            g.drawString("STUDENT", w - 12 - fm.stringWidth("STUDENT") + Math.round((1 - intro) * 60), y - 3);

            g.setComposite(AlphaComposite.SrcOver);
            float x0 = phase * (w + 300) - 300;
            g.setPaint(new LinearGradientPaint(x0, 0, x0 + 300, 0, new float[]{0f, 0.5f, 1f},
                    new Color[]{new Color(240, 192, 48, 0), new Color(240, 192, 48, 230), new Color(240, 192, 48, 0)}));
            g.fillRect(0, h - 3, w, 3);
            g.dispose();
        }
    }

    static class AccentTitle extends JComponent {
        final String text;
        final int fontSize;
        float progress;

        AccentTitle(String text, int fontSize, int height) {
            this.text = text;
            this.fontSize = fontSize;
            setPreferredSize(new Dimension(300, height));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int h = getHeight();
            int barH = Math.round((h - 14) * progress);
            g.setColor(GOLD);
            g.fillRect(0, (h - barH) / 2, 10, barH);
            g.setComposite(al(progress));
            g.setColor(NAVY);
            g.setFont(new Font(SERIF, Font.BOLD, fontSize));
            FontMetrics fm = g.getFontMetrics();
            int x = 28 - Math.round((1 - progress) * 30);
            g.drawString(text, x, (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    /** Panel that fades in and floats up (intro animation). */
    static class Floaty extends JPanel {
        float intro = 1f;

        Floaty() { super(); }

        Floaty(LayoutManager lm) { super(lm); }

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
    /** Tab button: white, turns navy when active. */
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
            g.setColor(mix(new Color(150, 150, 150), NAVY, sel.v));
            g.drawRect(0, 0, w - 1, h - 1);
            g.setColor(GOLD);
            int bw = Math.round(w * hover.v);
            g.fillRect((w - bw) / 2, h - 3, bw, 3);
            g.setFont(getFont());
            g.setColor(mix(new Color(20, 20, 20), Color.WHITE, sel.v));
            centerText(g, getText(), 0, 0, w, h);
            g.dispose();
        }
    }

    static class RoundedField extends JTextField {
        final Tween focus = new Tween(this);

        RoundedField() {
            setOpaque(false);
            setBorder(new EmptyBorder(2, 8, 2, 8));
            setFont(new Font(SANS, Font.PLAIN, 12));
            setCaretColor(NAVY);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focus.to(1f); }
                @Override public void focusLost(FocusEvent e) { focus.to(0f); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.setColor(mix(new Color(185, 185, 185), GOLD, focus.v));
            g.setStroke(new BasicStroke(1f + focus.v * 1.5f));
            g.drawRect(0, 0, w - 1, h - 1);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    static class TextLinkButton extends JButton {
        final Tween hover = new Tween(this);

        TextLinkButton(String text) {
            super(text);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(new Font(SANS, Font.BOLD, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(60, 24));
            hoverOn(this, hover);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setFont(getFont());
            g.setColor(mix(Color.BLACK, new Color(60, 60, 160), hover.v));
            centerText(g, getText(), 0, 0, w, h);
            FontMetrics fm = g.getFontMetrics();
            int uw = Math.round(fm.stringWidth(getText()) * hover.v);
            g.setColor(GOLD);
            g.fillRect((w - uw) / 2, h / 2 + fm.getHeight() / 2, uw, 2);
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

    /** "Event Name" label: the old text fades up and out while the new one fades up and in. */
    static class EventNameLabel extends JComponent {
        String text, prev = "";
        float t = 1f;

        EventNameLabel(String text) { this.text = text; }

        void setText(String s) {
            prev = text;
            text = s;
            animate(450, 0, p -> { t = (float) easeOut(p); repaint(); }, () -> { t = 1f; repaint(); });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setFont(new Font(SANS, Font.BOLD, 13));
            g.setColor(new Color(20, 20, 20));
            if (t < 1f) {
                g.setComposite(al(1 - t));
                centerText(g, fit(g.getFontMetrics(), prev, w), 0, Math.round(-12 * t), w, h);
            }
            g.setComposite(al(t));
            centerText(g, fit(g.getFontMetrics(), text, w), 0, Math.round(12 * (1 - t)), w, h);
            g.dispose();
        }
    }

    // ============================================================= QR panel
    static class QrPanel extends JComponent {
        boolean[][] matrix;
        double[][] thr;
        double reveal = 0;
        float flash = 0;

        void setMatrix(boolean[][] m) {
            matrix = m;
            if(m==null){thr=null;reveal=0;repaint();return;}
            int n = m.length;
            thr = new double[n][n];
            Random r = new Random();
            for (int y = 0; y < n; y++)
                for (int x = 0; x < n; x++) thr[y][x] = (y / (double) n) * 0.75 + r.nextDouble() * 0.25;
            reveal = 0;
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(new Color(0xF2F2F2));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0xDADADA));
            g.drawRect(0, 0, w - 1, h - 1);

            if (matrix == null) {
                g.setFont(new Font(SANS, Font.PLAIN, 11));
                g.setColor(new Color(0xA0A0A0));
                centerText(g, "generate here the QR code.....", 0, 0, w, h);
            } else {
                int size = Math.min(w, h) - 36;
                int x0 = (w - size) / 2, y0 = (h - size) / 2;
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Double(x0 - 8, y0 - 8, size + 16, size + 16, 12, 12));
                int n = matrix.length;
                double cell = (double) size / n;
                g.setColor(NAVY);
                for (int y = 0; y < n; y++)
                    for (int x = 0; x < n; x++) {
                        if (!matrix[y][x]) continue;
                        double t = clampD((reveal - thr[y][x]) * 5, 0, 1);
                        if (t <= 0) continue;
                        double cs = cell * easeOutBack(t);
                        double cx = x0 + x * cell + cell / 2, cy = y0 + y * cell + cell / 2;
                        g.fill(new Rectangle2D.Double(cx - cs / 2, cy - cs / 2, cs, cs));
                    }
                if (reveal > 0 && reveal < 1.2) {
                    double sy = y0 + Math.min(reveal, 1.0) * size;
                    g.setPaint(new GradientPaint(0, (float) sy - 14, new Color(240, 192, 48, 0),
                            0, (float) sy, new Color(240, 192, 48, 190)));
                    g.fill(new Rectangle2D.Double(x0 - 8, sy - 14, size + 16, 14));
                    g.setPaint(null);
                    g.setColor(GOLD);
                    g.fill(new Rectangle2D.Double(x0 - 8, sy, size + 16, 2));
                }
                if (flash > 0) {
                    g.setColor(new Color(242, 193, 46, (int) (255 * Math.min(1f, flash))));
                    g.setStroke(new BasicStroke(4f));
                    g.draw(new RoundRectangle2D.Double(x0 - 8, y0 - 8, size + 16, size + 16, 12, 12));
                }
            }
            g.dispose();
        }
    }

    // ============================================================== card grid
    /** Scrollable panel that lays the event cards out in as many columns as fit. */
    static class CardGrid extends JPanel implements Scrollable {
        static final int GAP_X = 8, GAP_Y = 14, LEFT = 10, TOP = 8;

        CardGrid() {
            super(null);
            setBackground(Color.WHITE);
        }

        // Keep the Event Registration layout stable: four event cards per row.
        // A fixed four-column layout prevents cards from jumping when details open.
        private int colsFor(int w) {
            return 4;
        }

        @Override public void doLayout() {
            int cols = colsFor(getWidth());
            int pad = 8, cw = 145, ch = 265;
            Component[] cs = getComponents();
            for (int i = 0; i < cs.length; i++) {
                int r = i / cols, c = i % cols;
                cs[i].setBounds(LEFT - pad + c * (cw + GAP_X), TOP - pad + r * (ch + GAP_Y), cw + 2 * pad, ch + 2 * pad);
            }
        }

        @Override public Dimension getPreferredSize() {
            Container p = getParent();
            int w = p instanceof JViewport ? p.getWidth() : 454;
            int cols = colsFor(w);
            int rows = (getComponentCount() + cols - 1) / cols;
            return new Dimension(w, Math.max(40, rows * (265 + GAP_Y) + TOP + 8));
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (getComponentCount() == 0) {
                Graphics2D g = g2(g0);
                g.setFont(new Font(SANS, Font.PLAIN, 13));
                g.setColor(new Color(150, 150, 150));
                centerText(g, "No events found", 0, 0, getWidth(), 120);
                g.dispose();
            }
        }

        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 28; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 200; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** One event card: poster, texts and a "View Details" button. Lifts and zooms its poster on hover. */
    private class EventCard extends JPanel {
        static final int PAD = 8, CW = 145, CH = 265;
        final EventData ev;
        float intro = 1f;
        final Tween hover = new Tween(this);

        EventCard(EventData ev) {
            super(null);
            this.ev = ev;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(CW + 2 * PAD, CH + 2 * PAD));

            FlatButton btn = new FlatButton("View Details", GOLD, GOLD_HOVER, NAVY, NAVY);
            btn.setBounds(PAD + 10, PAD + 235, 125, 23);
            btn.addActionListener(e -> openDetails(ev));
            add(btn);

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover.to(1f); }
                @Override public void mouseExited(MouseEvent e) { if (!contains(e.getPoint())) hover.to(0f); }
                @Override public void mouseClicked(MouseEvent e) { openDetails(ev); }
            });
        }

        @Override public void paint(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(al(intro));
            g2.translate(0, (1 - intro) * 34 - 4 * hover.v);
            super.paint(g2);
            g2.dispose();
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            float h = hover.v;
            // shadow
            for (int i = 0; i < 6; i++) {
                g.setColor(new Color(0, 0, 0, Math.round((5 + 13 * h) * (6 - i) / 6f)));
                g.fill(new RoundRectangle2D.Float(PAD - i, PAD - i + 2 + 3 * h, CW + 2 * i, CH + 2 * i, 4 + i, 4 + i));
            }
            g.setColor(new Color(242, 242, 242));
            g.fillRect(PAD, PAD, CW, CH);
            paintPoster(g, ev, PAD + 1, PAD + 1, CW - 2, 102, 1f + 0.08f * h);

            boolean reg = registered.contains(ev.id);
            g.setStroke(new BasicStroke(reg ? 2.5f : 1f));
            g.setColor(reg ? GOLD : mix(new Color(205, 205, 205), NAVY, h * 0.6f));
            g.drawRect(PAD, PAD, CW - 1, CH - 1);

            int x = PAD + 7, maxW = CW - 16;
            g.setFont(new Font(SERIF, Font.BOLD, 17));
            g.setColor(NAVY);
            g.drawString(fit(g.getFontMetrics(), ev.name, maxW), x, PAD + 124);
            // Keep the complete schedule on one line and emphasize it as requested.
            g.setColor(new Color(30, 30, 30));
            Font scheduleFont = new Font(SANS, Font.BOLD, 9);
            while (scheduleFont.getSize() > 7 && g.getFontMetrics(scheduleFont).stringWidth(ev.date) > maxW) {
                scheduleFont = scheduleFont.deriveFont((float) (scheduleFont.getSize() - 1));
            }
            g.setFont(scheduleFont);
            g.drawString(ev.date, x, PAD + 147);
            g.setFont(new Font(SANS, Font.PLAIN, 12));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(fit(fm, ev.venue, maxW), x, PAD + 170);
            g.drawString(fit(fm, ev.program, maxW), x, PAD + 192);
            g.drawString(fit(fm, ev.desc, maxW), x, PAD + 214);

            if (reg) {
                g.setColor(GOLD);
                g.fillRect(PAD + CW - 84, PAD + 7, 78, 17);
                g.setColor(NAVY);
                g.setFont(new Font(SANS, Font.BOLD, 9));
                centerText(g, "REGISTERED", PAD + CW - 84, PAD + 7, 78, 17);
            }
            g.dispose();
        }
    }

    // ============================================================== details
    /** Dimmed backdrop + a box that slides up with the event's details. */
    private class DetailOverlay extends JPanel {
        static final int BW = 560, BH = 330;
        EventData ev;
        float p = 0f;
        final JPanel box = new DetailBox();
        final FlatButton closeBtn = new FlatButton("Close", Color.WHITE, new Color(235, 235, 246), NAVY, GOLD);
        final FlatButton regBtn = new FlatButton("Register & Get QR", GOLD, GOLD_HOVER, NAVY, NAVY);

        DetailOverlay() {
            super(null);
            setOpaque(false);
            box.setSize(BW, BH);
            closeBtn.setBounds(BW - 20 - 190 - 12 - 100, BH - 54, 100, 34);
            regBtn.setBounds(BW - 20 - 190, BH - 54, 190, 34);
            box.add(closeBtn);
            box.add(regBtn);
            add(box);

            closeBtn.addActionListener(e -> close());
            regBtn.addActionListener(e -> {
                final EventData chosen = ev;
                close();
                later(250, () -> register(chosen));
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (!box.getBounds().contains(e.getPoint())) close();
                }
            });
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
            getActionMap().put("close", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { if (isVisible()) close(); }
            });
        }

        void fitToFrame() {
            JLayeredPane lp = getLayeredPane();
            setBounds(0, 0, lp.getWidth(), lp.getHeight());
            doLayout();
        }

        void open(EventData e) {
            ev = e;
            regBtn.setText(registered.contains(e.id) ? "Show My QR Code" : "Register & Get QR");
            fitToFrame();
            p = 0f;
            setVisible(true);
            box.repaint();
            animate(380, 0, v -> { p = (float) easeOut(v); doLayout(); repaint(); }, null);
        }

        void close() {
            final float start = p;
            animate(250, 0, v -> { p = start * (float) (1 - v); doLayout(); repaint(); }, () -> setVisible(false));
        }

        @Override public void doLayout() {
            box.setLocation((getWidth() - BW) / 2, (getHeight() - BH) / 2 + Math.round((1 - p) * 60));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            g.setColor(new Color(0, 0, 0, Math.round(150 * p)));
            g.fillRect(0, 0, getWidth(), getHeight());
            Rectangle b = box.getBounds();
            for (int i = 0; i < 8; i++) {
                g.setColor(new Color(0, 0, 0, Math.round(p * (10 - i))));
                g.fill(new RoundRectangle2D.Float(b.x - i, b.y - i + 4, b.width + 2 * i, b.height + 2 * i, 8, 8));
            }
            g.dispose();
        }

        private class DetailBox extends JPanel {
            DetailBox() {
                super(null);
                setBackground(Color.WHITE);
            }

            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                if (ev == null) return;
                Graphics2D g = g2(g0);
                g.setColor(GOLD);
                g.fillRect(0, 0, getWidth(), 6);
                paintPoster(g, ev, 20, 26, 210, 270, 1f);
                g.setColor(new Color(205, 205, 205));
                g.drawRect(20, 26, 209, 269);

                int x = 250;
                g.setColor(NAVY);
                g.setFont(new Font(SERIF, Font.BOLD, 26));
                g.drawString(fit(g.getFontMetrics(), ev.name, 290), x, 58);

                String[] labels = {"Date:", "Venue:", "Program:"};
                String[] vals = {ev.date, ev.venue, ev.program};
                for (int i = 0; i < 3; i++) {
                    int y = 94 + i * 26;
                    g.setFont(new Font(SANS, Font.BOLD, 12));
                    g.setColor(NAVY);
                    g.drawString(labels[i], x, y);
                    g.setFont(new Font(SANS, Font.PLAIN, 12));
                    g.setColor(new Color(30, 30, 30));
                    g.drawString(fit(g.getFontMetrics(), vals[i], 215), x + 70, y);
                }
                g.setColor(GOLD);
                g.fillRect(x, 178, 40, 3);
                g.setFont(new Font(SANS, Font.BOLD, 12));
                g.setColor(NAVY);
                g.drawString("About this event", x, 202);
                g.setFont(new Font(SANS, Font.PLAIN, 12));
                g.setColor(new Color(40, 40, 40));
                drawWrapped(g, ev.desc, x, 224, 290, 18, 4);
                g.dispose();
            }
        }
    }

    // ================================================================== main
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new StudentEventRegistrationCardFrame1().setVisible(true));
    }
}