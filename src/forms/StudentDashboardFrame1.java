package forms;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.List;

import static forms.StudentEventRegistrationCardFrame1.*;

/**
 * Animated Student Dashboard (USTP Jasaan).
 *
 * Built on StudentEventRegistrationCardFrame1 (colours, animate(...), Tween, Logo, SideButton,
 * HeaderPanel, AccentTitle, FlatButton, Floaty, EventData, paintPoster ...). Keep that file in the
 * "forms" package.
 *
 * Animations: white curtain fade, sidebar buttons slide in, header drops in with a gold shimmer,
 * banner text slides in, panels float up, profile photo zooms in, upcoming-event cards cascade in
 * (and lift on hover), stat numbers count up from 0.
 *
 * Images (all optional, picked up from the project folder or classpath root):
 *   ustp_logo.png      - the sidebar logo (same file the other screens use)
 *   banner.jpg / .png  - the campus photo behind "Welcome back" (a blue + gold banner is drawn without it)
 *   student_photo.png  - the student's picture (initials in a circle are shown without it)
 * Use setStudent(...) to pass the logged-in student's real data and photo.
 */
public class StudentDashboardFrame1 extends JFrame {

    // ------------------------------------------------------------------- data
    /** Session-backed profile data. */
    private String studentName = "Student";
    private String studentId = "";
    private String program = "";
    private String section = "";
    private BufferedImage photo = loadImage("student_photo.png");

    /** Upcoming approved events loaded from MySQL. */
    private final List<EventData> upcoming = new ArrayList<>();

    // ------------------------------------------------------------- components
    private final StudentSidebar sidebar = new StudentSidebar();
    private final HeaderPanel header = new HeaderPanel();
    private final Banner banner = new Banner();
    private final AccentTitle profileTitle = new AccentTitle("Profile Overview", 24, 50);
    private final ProfileBody profileBody = new ProfileBody();
    private final Floaty profilePanel = new Floaty(new BorderLayout());
    private final UpcomingHeader upHeader = new UpcomingHeader();
    private final ViewAllLink viewAll = new ViewAllLink("View All");
    private final Floaty upPanel = new Floaty(new BorderLayout());
    private final MiniGrid grid = new MiniGrid();
    private final StatCard[] stats = {
            new StatCard("Registered Events", Icons.CALENDAR),
            new StatCard("Report Sent", Icons.CLIPBOARD),
            new StatCard("Active Events", Icons.STAR)};
    private JPanel curtain;
    private float curtainAlpha = 1f;
    private boolean introPlayed = false;

    // ============================================================ constructor
    public StudentDashboardFrame1() {
        super("Event Management System - Student Dashboard");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 600));

        stats[0].target = 0;
        stats[1].target = 0;
        stats[2].target = 0;
        if (Session.user != null && "STUDENT".equals(Session.user.role)) {
            studentName = ((Session.user.firstName == null ? "" : Session.user.firstName) + " " +
                    (Session.user.lastName == null ? "" : Session.user.lastName)).trim();
            if (studentName.isEmpty()) studentName = "Student";
            studentId = Session.user.studentId == null ? "" : Session.user.studentId;
            program = Session.user.program == null ? "" : Session.user.program;
            section = Session.user.section == null ? "" : Session.user.section;
        }
        banner.name = studentName;
        loadDashboardData();

        buildUI();
        wireEvents();
        buildCurtain();
        profilePanel.intro = 0;
        upPanel.intro = 0;
        for (StatCard s : stats) s.intro = 0;

        pack();
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) { playIntro(); }
        });
            setExtendedState(MAXIMIZED_BOTH);
    }

    private void loadDashboardData() {
        if(Session.user==null || !Session.isRole("STUDENT")) return;
        try {
            setStats(DB.studentRegisteredCount(Session.user.id),DB.studentReportCount(Session.user.id),DB.studentActiveEventCount(Session.user.id));
            byte[] pic=DB.getPicture(Session.user.id); if(pic!=null) photo=ImageIO.read(new ByteArrayInputStream(pic));
            DefaultTableModel db=DB.studentApprovedEvents(Session.user.id); upcoming.clear();
            for(int i=0;i<Math.min(4,db.getRowCount());i++) upcoming.add(new EventData(Integer.parseInt(String.valueOf(db.getValueAt(i,0))),String.valueOf(db.getValueAt(i,1)),String.valueOf(db.getValueAt(i,2)),String.valueOf(db.getValueAt(i,3)),String.valueOf(db.getValueAt(i,4)),String.valueOf(db.getValueAt(i,5)),db.getValueAt(i,6) instanceof byte[] ? ImageIO.read(new ByteArrayInputStream((byte[])db.getValueAt(i,6))) : null));
        } catch(Exception ex){DB.error(ex);}
    }

    // ============================================================ UI building
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setPreferredSize(new Dimension(1038, 700));
        root.setBackground(Color.WHITE);
        root.add(sidebar, BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Color.WHITE);
        main.add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 6));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(6, 6, 6, 6));

        banner.setPreferredSize(new Dimension(100, 140));
        body.add(banner, BorderLayout.NORTH);

        // ---- middle: profile + upcoming events
        JPanel mid = new JPanel(new GridBagLayout());
        mid.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1;
        gc.gridx = 0;
        gc.weightx = 395;
        gc.insets = new Insets(0, 0, 0, 8);
        mid.add(buildProfile(), gc);
        gc.gridx = 1;
        gc.weightx = 405;
        gc.insets = new Insets(0, 0, 0, 0);
        mid.add(buildUpcoming(), gc);
        body.add(mid, BorderLayout.CENTER);

        // ---- bottom: three stat cards
        JPanel statsRow = new JPanel(new GridLayout(1, 3, 16, 0));
        statsRow.setOpaque(false);
        statsRow.setPreferredSize(new Dimension(100, 103));
        for (StatCard s : stats) statsRow.add(s);
        body.add(statsRow, BorderLayout.SOUTH);

        main.add(body, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JComponent buildProfile() {
        profilePanel.setBackground(Color.WHITE);
        profilePanel.setBorder(new LineBorder(LINE));
        JPanel titleWrap = new JPanel(new BorderLayout());
        titleWrap.setOpaque(false);
        titleWrap.setBorder(new EmptyBorder(6, 6, 0, 0));
        titleWrap.add(profileTitle, BorderLayout.CENTER);
        profilePanel.add(titleWrap, BorderLayout.NORTH);
        profilePanel.add(profileBody, BorderLayout.CENTER);
        return profilePanel;
    }

    private JComponent buildUpcoming() {
        upPanel.setBackground(Color.WHITE);
        upPanel.setBorder(new LineBorder(LINE));
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(6, 8, 0, 12));
        upHeader.setPreferredSize(new Dimension(260, 44));
        head.add(upHeader, BorderLayout.CENTER);
        head.add(viewAll, BorderLayout.EAST);
        upPanel.add(head, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(grid);
        sp.setBorder(new EmptyBorder(0, 0, 0, 0));
        sp.getViewport().setBackground(Color.WHITE);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        upPanel.add(sp, BorderLayout.CENTER);
        return upPanel;
    }

    // ================================================================== logic
    private void wireEvents() {
        viewAll.addActionListener(e -> onNavigate("EVENT_REGISTRATION"));
        sidebar.setNavListener(this::onNavigate);
    }

    /** Hook: receives "DASHBOARD", "PROFILE", "EVENT_REGISTRATION", "REPORTS" or "LOGOUT". */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    /** Hook: "View Details" on an upcoming event. By default opens the Event Registration screen. */
    protected void onViewDetails(EventData ev) {
        onNavigate("EVENT_REGISTRATION");
    }

    /** Show the logged-in student. photo may be null (initials are drawn instead). */
    public void setStudent(String name, String id, String program, String section, BufferedImage photo) {
        this.studentName = name;
        this.studentId = id;
        this.program = program;
        this.section = section;
        this.photo = photo;
        banner.name = name;
        profileBody.clearCache();
        banner.repaint();
        profileBody.repaint();
    }

    /** Update the three numbers at the bottom; they count up again. */
    public void setStats(int registeredEvents, int reportsSent, int activeEvents) {
        stats[0].target = registeredEvents;
        stats[1].target = reportsSent;
        stats[2].target = activeEvents;
        if (introPlayed) for (StatCard s : stats) s.countUp(0);
    }

    /** Replace the upcoming-events list. */
    public void setUpcomingEvents(List<EventData> events) {
        upcoming.clear();
        upcoming.addAll(events);
        if (introPlayed) loadCards(true);
    }

    private void loadCards(boolean animate) {
        grid.removeAll();
        int n = 0;
        for (EventData ev : upcoming) {
            final MiniEventCard c = new MiniEventCard(ev);
            grid.add(c);
            if (animate) {
                c.intro = 0f;
                animate(550, n * 110, p -> { c.intro = (float) easeOut(p); c.repaint(); }, () -> { c.intro = 1f; c.repaint(); });
            }
            n++;
        }
        grid.revalidate();
        grid.repaint();
    }

    // ============================================================ intro anim
    private void playIntro() {
        if (introPlayed) return;
        introPlayed = true;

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
        animate(800, 250, p -> { banner.intro = (float) easeOut(p); banner.repaint(); }, null);
        animate(650, 450, p -> { profilePanel.intro = (float) easeOut(p); profilePanel.repaint(); },
                () -> { profilePanel.intro = 1f; profilePanel.repaint(); });
        animate(650, 550, p -> { upPanel.intro = (float) easeOut(p); upPanel.repaint(); },
                () -> { upPanel.intro = 1f; upPanel.repaint(); });
        animate(600, 650, p -> { profileTitle.progress = (float) easeOut(p); profileTitle.repaint(); }, null);
        animate(700, 700, p -> { profileBody.intro = (float) easeOut(p); profileBody.repaint(); }, null);
        animate(600, 750, p -> { upHeader.progress = (float) easeOut(p); upHeader.repaint(); }, null);
        for (int i = 0; i < stats.length; i++) {
            final StatCard s = stats[i];
            animate(600, 800 + i * 120, p -> { s.intro = (float) easeOut(p); s.repaint(); },
                    () -> { s.intro = 1f; s.repaint(); });
            later(1100 + i * 120, () -> s.countUp(0));
        }
        later(1000, () -> loadCards(true));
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

    // =============================================================== sidebar
    static class StudentSidebar extends JPanel {
        final Logo logo = new Logo();
        final SideButton[] nav = {
                new SideButton("DASHBOARD", true), new SideButton("PROFILE", false),
                new SideButton("EVENT & REGISTRATION", false), new SideButton("REPORTS", false)};
        final String[] keys = {"DASHBOARD", "PROFILE", "EVENT_REGISTRATION", "REPORTS"};
        final SideButton logout = new SideButton("LOGOUT", false);
        final float[] slide = new float[5];

        StudentSidebar() {
            setLayout(null);
            setBackground(NAVY);
            setPreferredSize(new Dimension(186, 0));
            nav[2].setFont(new Font(SANS, Font.PLAIN, 10));
            add(logo);
            for (SideButton b : nav) add(b);
            add(logout);
        }

        void setNavListener(java.util.function.Consumer<String> l) {
            for (int i = 0; i < nav.length; i++) {
                final String key = keys[i];
                nav[i].addActionListener(e -> l.accept(key));
            }
            logout.addActionListener(e -> l.accept("LOGOUT"));
        }

        @Override public void doLayout() {
            logo.setBounds(0, 6, getWidth(), 140);
            for (int i = 0; i < nav.length; i++)
                nav[i].setBounds(21 - Math.round((1 - slide[i]) * 220), 160 + i * 40, 142, 32);
            logout.setBounds(21 - Math.round((1 - slide[4]) * 220), getHeight() - 44, 142, 32);
        }
    }

    // ================================================================ banner
    /** Welcome banner: your photo (banner.jpg/png) if present, otherwise a drawn blue + gold banner. */
    static class Banner extends JComponent {
        static final BufferedImage IMG = firstImage("banner.jpg", "banner.png", "/images/navbar-dashboard-bg.png", "/images/BG FOR ALL.png", "/images/FINAL BG.png");
        String name = "";
        float intro;

        static BufferedImage firstImage(String... paths) {
            for (String p : paths) {
                BufferedImage i = loadImage(p);
                if (i != null) return i;
            }
            return null;
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            if (IMG != null) {
                double s = Math.max((double) w / IMG.getWidth(), (double) h / IMG.getHeight());
                int iw = (int) (IMG.getWidth() * s), ih = (int) (IMG.getHeight() * s);
                g.drawImage(IMG, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
            } else {
                g.setPaint(new GradientPaint(0, 0, new Color(6, 22, 100), w, 0, new Color(40, 120, 215)));
                g.fillRect(0, 0, w, h);
                g.setPaint(null);
                g.setColor(new Color(255, 255, 255, 38));
                for (int i = 0; i < 6; i++)
                    for (int j = 0; j < 3; j++)
                        g.fill(new Rectangle2D.Float(w * 0.66f + i * w * 0.05f, 12 + j * 36, w * 0.035f, 28));
                Path2D swoosh = new Path2D.Float();
                swoosh.moveTo(0, h * 0.80);
                swoosh.curveTo(w * 0.30, h * 1.02, w * 0.55, h * 0.62, w, h * 0.88);
                swoosh.lineTo(w, h);
                swoosh.lineTo(0, h);
                swoosh.closePath();
                g.setColor(GOLD);
                g.fill(swoosh);
                Path2D line = new Path2D.Float();
                line.moveTo(0, h * 0.72);
                line.curveTo(w * 0.30, h * 0.95, w * 0.55, h * 0.55, w, h * 0.80);
                g.setColor(new Color(255, 255, 255, 210));
                g.setStroke(new BasicStroke(3f));
                g.draw(line);
                g.setStroke(new BasicStroke(1f));
            }
            // keep the text readable on any photo
            g.setPaint(new GradientPaint(0, 0, new Color(0, 0, 40, 150), w * 0.6f, 0, new Color(0, 0, 40, 0)));
            g.fillRect(0, 0, w, h);
            g.setPaint(null);

            g.setComposite(al(intro));
            int x = 50 - Math.round((1 - intro) * 40);
            g.setColor(Color.WHITE);
            g.setFont(new Font(SERIF, Font.BOLD, 23));
            g.drawString("Welcome back,", x, 42);
            g.drawString(fit(g.getFontMetrics(), name, w - x - 20), x, 72);
            g.setFont(new Font(SERIF, Font.BOLD, 14));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(GOLD);
            g.drawString("Together,", x, 102);
            g.setColor(Color.WHITE);
            g.drawString(" we built a better tomorrow.", x + fm.stringWidth("Together,"), 102);
            g.dispose();
        }
    }

    // ================================================================ profile
    private class ProfileBody extends JComponent {
        float intro;
        private BufferedImage cache;
        private int cacheSize;

        void clearCache() { cache = null; }

        private BufferedImage circlePhoto(int size) {
            if (cache != null && cacheSize == size) return cache;
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D o = out.createGraphics();
            o.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            o.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            o.fill(new Ellipse2D.Float(0, 0, size, size));
            o.setComposite(AlphaComposite.SrcIn);
            double s = Math.max((double) size / photo.getWidth(), (double) size / photo.getHeight());
            int iw = (int) (photo.getWidth() * s), ih = (int) (photo.getHeight() * s);
            o.drawImage(photo, (size - iw) / 2, (size - ih) / 2, iw, ih, null);
            o.dispose();
            cache = out;
            cacheSize = size;
            return out;
        }

        private String initials() {
            StringBuilder sb = new StringBuilder();
            for (String w : studentName.trim().split("\\s+"))
                if (!w.isEmpty() && sb.length() < 2) sb.append(Character.toUpperCase(w.charAt(0)));
            return sb.toString();
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            g.setComposite(al(intro));
            int h = getHeight();
            int size = Math.max(60, Math.min(180, h - 20));
            int px = 8, py = (h - size) / 2 + Math.round((1 - intro) * 20);

            if (photo != null) {
                g.drawImage(circlePhoto(size), px, py, null);
            } else {
                g.setPaint(new GradientPaint(px, py, NAVY_HOVER, px + size, py + size, NAVY));
                g.fill(new Ellipse2D.Float(px, py, size, size));
                g.setPaint(null);
                g.setColor(GOLD);
                g.setFont(new Font(SERIF, Font.BOLD, size / 3));
                centerText(g, initials(), px, py, size, size);
            }

            int tx = px + size + 12, maxW = getWidth() - tx - 6;
            int y = py + 30;
            g.setColor(new Color(20, 20, 20));
            g.setFont(new Font(SERIF, Font.BOLD, 15));
            y = drawWrapped(g, studentName, tx, y, maxW, 19, 2) + 4;

            g.setFont(new Font(SERIF, Font.PLAIN, 14));
            FontMetrics fm = g.getFontMetrics();
            String[][] rows = {{"Student ID:", studentId}, {"Program:", program}, {"Section:", section}};
            for (String[] r : rows) {
                g.drawString(r[0], tx, y);
                g.drawString(fit(fm, r[1], Math.max(20, maxW - 78)), tx + 78, y);
                y += 23;
            }
            g.dispose();
        }
    }

    // ============================================================== upcoming
    static class UpcomingHeader extends JComponent {
        float progress;

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            g.setComposite(al(progress));
            int h = getHeight();
            Icons.draw(g, Icons.CALENDAR, 0, (h - 30) / 2f, 30, NAVY);
            g.setColor(NAVY);
            g.setFont(new Font(SERIF, Font.BOLD, 24));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("Upcoming Events", 40 - Math.round((1 - progress) * 30), (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    static class ViewAllLink extends JButton {
        final Tween hover = new Tween(this);

        ViewAllLink(String text) {
            super(text);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(new Font(SANS, Font.PLAIN, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(70, 24));
            hoverOn(this, hover);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setFont(getFont());
            g.setColor(mix(new Color(60, 60, 210), NAVY, hover.v));
            centerText(g, getText(), 0, 0, w, h);
            FontMetrics fm = g.getFontMetrics();
            int uw = Math.round(fm.stringWidth(getText()) * hover.v);
            g.setColor(GOLD);
            g.fillRect((w - uw) / 2, h / 2 + fm.getHeight() / 2, uw, 2);
            g.dispose();
        }
    }

    /** Scrollable area that lays the mini event cards out in as many columns as fit. */
    static class MiniGrid extends JPanel implements Scrollable {
        static final int CW = 180, CH = 262, PAD = 6, GAP = 8, LEFT = 8;

        MiniGrid() {
            super(null);
            setBackground(Color.WHITE);
        }

        private int colsFor(int w) {
            return Math.max(1, (w - LEFT + GAP) / (CW + GAP));
        }

        @Override public void doLayout() {
            int cols = colsFor(getWidth());
            Component[] cs = getComponents();
            for (int i = 0; i < cs.length; i++) {
                int r = i / cols, c = i % cols;
                cs[i].setBounds(LEFT - PAD + c * (CW + GAP), 4 - PAD + r * (CH + GAP), CW + 2 * PAD, CH + 2 * PAD);
            }
        }

        @Override public Dimension getPreferredSize() {
            Container p = getParent();
            int w = p instanceof JViewport ? p.getWidth() : 400;
            int cols = colsFor(w);
            int rows = (getComponentCount() + cols - 1) / cols;
            return new Dimension(w, Math.max(40, rows * (CH + GAP) + 12));
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (getComponentCount() == 0) {
                Graphics2D g = g2(g0);
                g.setFont(new Font(SANS, Font.PLAIN, 13));
                g.setColor(new Color(150, 150, 150));
                centerText(g, "No upcoming events", 0, 0, getWidth(), 120);
                g.dispose();
            }
        }

        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 28; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 200; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Small event card: poster, texts, "View Details". Lifts and zooms its poster on hover. */
    private class MiniEventCard extends JPanel {
        static final int PAD = 6, CW = 180, CH = 262;
        final EventData ev;
        float intro = 1f;
        final Tween hover = new Tween(this);

        MiniEventCard(EventData ev) {
            super(null);
            this.ev = ev;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            FlatButton btn = new FlatButton("View Details", GOLD, GOLD_HOVER, NAVY, NAVY);
            btn.setBounds(PAD + 17, PAD + 228, 146, 24);
            btn.addActionListener(e -> onViewDetails(ev));
            add(btn);

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover.to(1f); }
                @Override public void mouseExited(MouseEvent e) { if (!contains(e.getPoint())) hover.to(0f); }
                @Override public void mouseClicked(MouseEvent e) { onViewDetails(ev); }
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
            for (int i = 0; i < 6; i++) {
                g.setColor(new Color(0, 0, 0, Math.round((5 + 13 * h) * (6 - i) / 6f)));
                g.fill(new RoundRectangle2D.Float(PAD - i, PAD - i + 2 + 3 * h, CW + 2 * i, CH + 2 * i, 4 + i, 4 + i));
            }
            g.setColor(new Color(242, 242, 242));
            g.fillRect(PAD, PAD, CW, CH);
            paintPoster(g, ev, PAD + 1, PAD + 1, CW - 2, 100, 1f + 0.08f * h);
            g.setColor(mix(new Color(205, 205, 205), NAVY, h * 0.6f));
            g.drawRect(PAD, PAD, CW - 1, CH - 1);

            int x = PAD + 7, maxW = CW - 16;
            g.setFont(new Font(SERIF, Font.BOLD, 17));
            g.setColor(NAVY);
            g.drawString(fit(g.getFontMetrics(), ev.name, maxW), x, PAD + 124);
            g.setColor(new Color(30, 30, 30));
            g.setFont(new Font(SANS, Font.PLAIN, 11));
            g.drawString(ev.date, x, PAD + 146);
            g.setFont(new Font(SANS, Font.PLAIN, 12));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(fit(fm, ev.venue, maxW), x, PAD + 168);
            g.drawString(fit(fm, ev.program, maxW), x, PAD + 190);
            g.drawString(fit(fm, ev.desc, maxW), x, PAD + 212);
            g.dispose();
        }
    }

    // ============================================================== stat card
    static class StatCard extends JComponent {
        final String label;
        final int icon;
        final Tween hover = new Tween(this);
        float intro = 1f;
        int target, shown;

        StatCard(String label, int icon) {
            this.label = label;
            this.icon = icon;
            hoverOn(this, hover);
        }

        void countUp(int delay) {
            final int end = target;
            animate(900, delay, p -> { shown = (int) Math.round(end * easeOut(p)); repaint(); },
                    () -> { shown = end; repaint(); });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setComposite(al(intro));
            g.translate(0, (1 - intro) * 30 - 3 * hover.v);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.setColor(mix(LINE, NAVY, hover.v * 0.5f));
            g.drawRect(0, 0, w - 1, h - 1);

            Icons.draw(g, icon, 12, 16, 46, NAVY);
            g.setColor(NAVY);
            g.setFont(new Font(SANS, Font.BOLD, 40));
            g.drawString(String.valueOf(shown), 76, 58);
            g.setFont(new Font(SERIF, Font.PLAIN, 14));
            g.setColor(new Color(20, 20, 20));
            centerText(g, label, 0, h - 36, w, 22);

            g.setColor(GOLD);
            int bw = Math.round(w * hover.v);
            g.fillRect((w - bw) / 2, h - 3, bw, 3);
            g.dispose();
        }
    }

    // ================================================================= icons
    static class Icons {
        static final int CALENDAR = 0, CLIPBOARD = 1, STAR = 2;

        static void draw(Graphics2D g, int type, float x, float y, float s, Color navy) {
            if (type == CALENDAR) calendar(g, x, y, s, navy);
            else if (type == CLIPBOARD) clipboard(g, x, y, s, navy);
            else star(g, x, y, s);
        }

        static void calendar(Graphics2D g, float x, float y, float s, Color c) {
            g.setColor(c);
            g.fill(new RoundRectangle2D.Float(x, y + s * 0.14f, s, s * 0.86f, s * 0.14f, s * 0.14f));
            g.fill(new RoundRectangle2D.Float(x + s * 0.2f, y, s * 0.11f, s * 0.28f, 3, 3));
            g.fill(new RoundRectangle2D.Float(x + s * 0.69f, y, s * 0.11f, s * 0.28f, 3, 3));
            g.setColor(Color.WHITE);
            float cell = s * 0.16f, gap = s * 0.07f;
            float gx = x + (s - (3 * cell + 2 * gap)) / 2f, gy = y + s * 0.42f;
            for (int r = 0; r < 3; r++)
                for (int k = 0; k < 3; k++)
                    g.fill(new Rectangle2D.Float(gx + k * (cell + gap), gy + r * (cell * 0.85f + gap), cell, cell * 0.8f));
        }

        static void clipboard(Graphics2D g, float x, float y, float s, Color c) {
            g.setColor(c);
            g.fill(new RoundRectangle2D.Float(x + s * 0.08f, y + s * 0.1f, s * 0.84f, s * 0.9f, s * 0.12f, s * 0.12f));
            g.fill(new RoundRectangle2D.Float(x + s * 0.28f, y, s * 0.44f, s * 0.2f, s * 0.08f, s * 0.08f));
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Float(x + s * 0.4f, y + s * 0.06f, s * 0.2f, s * 0.07f, 3, 3));
            for (int i = 0; i < 4; i++)
                g.fill(new Rectangle2D.Float(x + s * 0.22f, y + s * 0.32f + i * s * 0.16f, s * 0.56f, s * 0.07f));
        }

        static void star(Graphics2D g, float x, float y, float s) {
            Path2D p = new Path2D.Float();
            double cx = x + s / 2.0, cy = y + s / 2.0;
            for (int i = 0; i < 10; i++) {
                double ang = -Math.PI / 2 + i * Math.PI / 5;
                double r = (i % 2 == 0) ? s / 2.0 : s / 4.3;
                double px = cx + r * Math.cos(ang), py = cy + r * Math.sin(ang);
                if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
            }
            p.closePath();
            g.setColor(new Color(250, 175, 20));
            g.fill(p);
        }
    }

    // ================================================================== main
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new StudentDashboardFrame1().setVisible(true));
    }
}