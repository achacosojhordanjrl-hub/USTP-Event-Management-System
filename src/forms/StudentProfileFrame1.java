package forms;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Random;

/**
 * Animated version of the USTP Jasaan "My Profile" student screen.
 *
 * Animations included:
 *  - Sidebar slide-in, header drop-in + gold shimmer, logo fade-in, growing gold accent bar
 *  - Avatar pops in, gold ring spins (and extends on hover), "Change photo" overlay,
 *    cross-fade when a new picture is chosen
 *  - Cards fade in and every form row slides/fades in one after another
 *  - Input fields get an animated gold focus ring
 *  - Age updates live while typing the birthdate (MM/dd/yyyy)
 *  - Buttons: hover underline sweep, press shrink, spinner -> green "Done" state
 *  - Invalid input shakes the row; toast notifications slide in from the top-right
 *
 * Profile fields, profile image, and password changes are persisted in MySQL.
 */
public class StudentProfileFrame1 extends JFrame {

    // ------------------------------------------------------------------ theme
    static final Color NAVY = new Color(0, 0, 59);
    static final Color NAVY_HOVER = new Color(35, 35, 120);
    static final Color GOLD = new Color(240, 192, 48);
    static final Color PAGE_GREY = new Color(221, 221, 221);
    static final Color LABEL = new Color(25, 25, 45);

    // ------------------------------------------------------------- components
    private final Sidebar sidebar = new Sidebar(1);
    private final HeaderPanel header = new HeaderPanel();
    private final AccentTitle pageTitle = new AccentTitle("My Profile", 34, 46);
    private final AvatarPanel avatar = new AvatarPanel();
    private final Toast toast = new Toast();
    private boolean introPlayed = false;
    private int toastToken = 0;

    // account
    private final Field tfEmail = new Field("", true);
    private final PassField pfNew = new PassField();
    private final PassField pfConfirm = new PassField();
    private final PillButton btnChangePassword = new PillButton("Change Password", false, 245, 30);
    private final PillButton btnChangePicture = new PillButton("Change Picture", false, 136, 34);
    private FadeRow rowNew, rowConfirm;

    // personal
    private final Field tfFirst = new Field("");
    private final Field tfMiddle = new Field("");
    private final Field tfLast = new Field("");
    private final Field tfExt = new Field("");
    private final Field tfAge = new Field("", true);
    private final Field tfBirth = new Field("");
    private final Field tfAddress = new Field("");
    private final JComboBox<String> cbSex = combo("MALE", "FEMALE");
    private final JComboBox<String> cbProgram = combo("BSIT", "BSNAME", "BSTCM", "BSESM", "BSMET");
    private final JComboBox<String> cbSection = combo("1A", "1B", "1C", "2A", "2B", "2C", "3A", "3B", "3C", "4A", "4B", "4C");
    private final PillButton btnUpdate = new PillButton("Update", true, 112, 26);
    private FadeRow rowFirst, rowLast, rowBirth;

    private final List<FadeRow> personalRows = new ArrayList<>();
    private final List<FadeRow> accountRows = new ArrayList<>();
    private FadeRow personalCard, accountCard;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MM/dd/yyyy");

    public StudentProfileFrame1() {
        super("Event Management System - Student Profile");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1046, 700);
        setMinimumSize(new Dimension(900, 640));
        setLocationRelativeTo(null);
        buildUI();
        wireEvents();
        loadProfile();
        getLayeredPane().add(toast, JLayeredPane.POPUP_LAYER);
        toast.setVisible(false);
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) { playIntro(); }
        });
            setExtendedState(MAXIMIZED_BOTH);
    }

    // ============================================================ UI building
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.add(sidebar, BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(PAGE_GREY);
        main.add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.setBorder(new EmptyBorder(0, 0, 8, 0));

        JPanel titleWrap = new JPanel(new BorderLayout());
        titleWrap.setOpaque(false);
        titleWrap.setBorder(new EmptyBorder(12, 6, 6, 0));
        titleWrap.add(pageTitle, BorderLayout.CENTER);
        center.add(titleWrap, BorderLayout.NORTH);

        JPanel white = new JPanel(new GridBagLayout());
        white.setBackground(Color.WHITE);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridx = 0; c.weightx = 0.44; c.insets = new Insets(18, 14, 12, 6);
        white.add(buildLeft(), c);
        c.gridx = 1; c.weightx = 0.56; c.insets = new Insets(18, 6, 12, 10);
        white.add(buildRight(), c);
        center.add(white, BorderLayout.CENTER);

        main.add(center, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildLeft() {
        JPanel left = new JPanel(new BorderLayout(0, 6));
        left.setOpaque(false);

        JPanel topPart = new JPanel();
        topPart.setOpaque(false);
        topPart.setLayout(new BoxLayout(topPart, BoxLayout.Y_AXIS));
        avatar.setAlignmentX(Component.CENTER_ALIGNMENT);
        topPart.add(avatar);
        FadeRow picRow = new FadeRow(new FlowLayout(FlowLayout.CENTER, 0, 0));
        picRow.slideFrom = 0;
        picRow.add(btnChangePicture);
        picRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        picRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        topPart.add(picRow);
        accountRows.add(picRow);
        left.add(topPart, BorderLayout.NORTH);

        // ---- Account Information card
        accountCard = new FadeRow();
        accountCard.slideFrom = 0;
        accountCard.setLayout(new BoxLayout(accountCard, BoxLayout.Y_AXIS));
        accountCard.setBorder(new CompoundBorder(new LineBorder(new Color(200, 200, 200)), new EmptyBorder(8, 0, 14, 0)));

        addRow(accountCard, accountRows, titleRow(new Icon(false, 22), "Account Information", 15));
        accountCard.add(Box.createVerticalStrut(14));
        addRow(accountCard, accountRows, formRow("Email (Student ID):", tfEmail, 126, 12));
        accountCard.add(Box.createVerticalStrut(22));
        rowNew = formRow("Change Password:", pfNew, 126, 12);
        addRow(accountCard, accountRows, rowNew);
        accountCard.add(Box.createVerticalStrut(6));
        rowConfirm = formRow("Confirm Password:", pfConfirm, 126, 12);
        addRow(accountCard, accountRows, rowConfirm);
        accountCard.add(Box.createVerticalGlue());
        accountCard.add(Box.createVerticalStrut(14));
        FadeRow btnRow = new FadeRow(new FlowLayout(FlowLayout.CENTER, 0, 0));
        btnRow.add(btnChangePassword);
        btnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        addRow(accountCard, accountRows, btnRow);
        left.add(accountCard, BorderLayout.CENTER);
        return left;
    }

    private JPanel buildRight() {
        personalCard = new FadeRow();
        personalCard.slideFrom = 0;
        personalCard.setLayout(new BoxLayout(personalCard, BoxLayout.Y_AXIS));
        personalCard.setBorder(new CompoundBorder(new LineBorder(new Color(200, 200, 200)), new EmptyBorder(4, 0, 10, 44)));

        addRow(personalCard, personalRows, titleRow(new Icon(true, 40), "Personal Information", 17));
        personalCard.add(Box.createVerticalStrut(8));

        rowFirst = formRow("First Name:", tfFirst, 118, 13);
        rowLast = formRow("Last Name:", tfLast, 118, 13);
        rowBirth = formRow("Birthdate:", tfBirth, 118, 13);
        FadeRow[] rows = {
                rowFirst,
                formRow("Middle Name:", tfMiddle, 118, 13),
                rowLast,
                formRow("Ext. :", tfExt, 118, 13),
                formRow("Age:", tfAge, 118, 13),
                rowBirth,
                formRow("Sex :", cbSex, 118, 13),
                formRow("Address:", tfAddress, 118, 13),
                formRow("Program :", cbProgram, 118, 13),
                formRow("Section :", cbSection, 118, 13)};
        for (FadeRow r : rows) {
            addRow(personalCard, personalRows, r);
            personalCard.add(Box.createVerticalStrut(10));
        }
        personalCard.add(Box.createVerticalGlue());
        FadeRow bottom = new FadeRow(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottom.add(btnUpdate);
        bottom.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        addRow(personalCard, personalRows, bottom);
        return personalCard;
    }

    private static void addRow(JPanel parent, List<FadeRow> list, FadeRow row) {
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        parent.add(row);
        list.add(row);
    }

    private static JLabel label(String text, int size) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Times New Roman", Font.BOLD, size));
        l.setForeground(LABEL);
        return l;
    }

    private FadeRow formRow(String text, JComponent field, int labelW, int fontSize) {
        FadeRow r = new FadeRow(new BorderLayout(8, 0));
        r.setBorder(new EmptyBorder(0, 12, 0, 12));
        JLabel l = label(text, fontSize);
        l.setPreferredSize(new Dimension(labelW, 26));
        r.add(l, BorderLayout.WEST);
        r.add(field, BorderLayout.CENTER);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        return r;
    }

    private FadeRow titleRow(Icon icon, String text, int fontSize) {
        FadeRow r = new FadeRow(new FlowLayout(FlowLayout.LEFT, 8, 4));
        r.add(icon);
        r.add(label(text, fontSize));
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, icon.getPreferredSize().height + 12));
        return r;
    }

    private static JComboBox<String> combo(String... items) {
        JComboBox<String> cb = new JComboBox<>(items);
        cb.setBackground(Color.WHITE);
        cb.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cb.setPreferredSize(new Dimension(100, 26));
        return cb;
    }

    // ================================================================== logic
    private void loadProfile() {
        if(Session.user==null || !Session.isRole("STUDENT")) return;
        tfEmail.setText(Session.user.studentId);
        try {
            String[] a=DB.studentProfile(Session.user.id);
            if(a!=null){tfFirst.setText(a[0]);tfLast.setText(a[1]);tfMiddle.setText(a[2]);tfExt.setText(a[3]);tfAge.setText(a[4]);tfAddress.setText(a[5]);cbSex.setSelectedItem(a[6]);try{tfBirth.setText(LocalDate.parse(a[7].substring(0,10)).format(DATE_FMT));}catch(Exception ignored){}cbSection.setSelectedItem(a[8]);cbProgram.setSelectedItem(a[9]);}
            byte[] bytes=DB.getPicture(Session.user.id); if(bytes!=null) avatar.setImage(bytes);
        } catch(Exception ex){DB.error(ex);}
    }

    private void wireEvents() {
        avatar.onClick = this::choosePicture;
        btnChangePicture.addActionListener(e -> choosePicture());
        tfBirth.addKeyListener(new KeyAdapter() {
            @Override public void keyReleased(KeyEvent e) {
                try {
                    LocalDate d = LocalDate.parse(tfBirth.getText().trim(), DATE_FMT);
                    tfAge.setText(String.valueOf(Period.between(d, LocalDate.now()).getYears()));
                } catch (DateTimeParseException ignored) { }
            }
        });
        btnUpdate.addActionListener(e -> updateProfile());
        btnChangePassword.addActionListener(e -> changePassword());
        sidebar.setNavListener(this::onNavigate);
    }

    /** Hook: connect these to your other frames (Dashboard, Event & Registration, Reports, Login). */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    private void choosePicture() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Images", "png", "jpg", "jpeg", "gif", "bmp"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                avatar.setImage(fc.getSelectedFile());
                DB.savePicture(Session.user.id, java.nio.file.Files.readAllBytes(fc.getSelectedFile().toPath()));
            } catch (Exception ex) {
                showToast("Could not save that image: " + ex.getMessage(), false);
            }
        }
    }

    private void updateProfile() {
        if (btnUpdate.busy || btnUpdate.ok) return;
        if (tfFirst.getText().trim().isEmpty()) { fail(rowFirst, tfFirst, "First name is required"); return; }
        if (tfLast.getText().trim().isEmpty()) { fail(rowLast, tfLast, "Last name is required"); return; }
        try {
            LocalDate.parse(tfBirth.getText().trim(), DATE_FMT);
        } catch (DateTimeParseException ex) {
            fail(rowBirth, tfBirth, "Birthdate must be MM/dd/yyyy");
            return;
        }
        btnUpdate.play(() -> {
            try {
                LocalDate birth=LocalDate.parse(tfBirth.getText().trim(),DATE_FMT);
                DB.updateProfile(Session.user.id,tfFirst.getText().trim(),tfMiddle.getText().trim(),tfLast.getText().trim(),tfExt.getText().trim(),Integer.parseInt(tfAge.getText().trim()),tfAddress.getText().trim(),String.valueOf(cbSex.getSelectedItem()),birth.toString(),String.valueOf(cbSection.getSelectedItem()),String.valueOf(cbProgram.getSelectedItem()));
                Session.user.firstName=tfFirst.getText().trim();Session.user.lastName=tfLast.getText().trim();Session.user.program=String.valueOf(cbProgram.getSelectedItem());Session.user.section=String.valueOf(cbSection.getSelectedItem());
                showToast("Profile updated successfully", true);
            } catch(Exception ex){DB.error(ex);btnUpdate.resetState();}
        });
    }

    private void changePassword() {
        if (btnChangePassword.busy || btnChangePassword.ok) return;
        String a = new String(pfNew.getPassword()), b = new String(pfConfirm.getPassword());
        if (a.isEmpty()) { fail(rowNew, pfNew, "Enter a new password"); return; }
        if (a.length() < 6) { fail(rowNew, pfNew, "Password must be at least 6 characters"); return; }
        if (!a.equals(b)) {
            shake(rowNew);
            fail(rowConfirm, pfConfirm, "Passwords do not match");
            return;
        }
        btnChangePassword.play(() -> {
            try { DB.changePassword(Session.user.id,a); } catch(Exception ex){DB.error(ex);btnChangePassword.resetState();return;}
            pfNew.setText("");
            pfConfirm.setText("");
            showToast("Password changed successfully", true);
        });
    }

    private void fail(FadeRow row, JComponent field, String msg) {
        shake(row);
        showToast(msg, false);
        field.requestFocusInWindow();
    }

    static void shake(FadeRow r) {
        animate(0, 450, t -> {
            r.dx = (int) Math.round(Math.sin(t * Math.PI * 6) * (1 - t) * 9);
            r.repaint();
        }, () -> { r.dx = 0; r.repaint(); });
    }

    // ================================================================= toast
    private void showToast(String msg, boolean ok) {
        final int tok = ++toastToken;
        toast.msg = msg;
        toast.ok = ok;
        toast.setVisible(true);
        animate(0, 350, t -> { if (tok == toastToken) placeToast(t); }, () -> {
            Timer hold = new Timer(2200, e -> {
                if (tok != toastToken) return;
                animate(0, 300, t -> { if (tok == toastToken) placeToast(1 - t); },
                        () -> { if (tok == toastToken) toast.setVisible(false); });
            });
            hold.setRepeats(false);
            hold.start();
        });
    }

    private void placeToast(float p) {
        JLayeredPane lp = getLayeredPane();
        toast.p = p;
        toast.setBounds(lp.getWidth() - 350, Math.round(-50 + p * 66), 330, 40);
        toast.repaint();
    }

    static class Toast extends JComponent {
        String msg = "";
        boolean ok = true;
        float p;

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            g.setComposite(al(p));
            g.setColor(ok ? new Color(40, 140, 70) : new Color(190, 50, 50));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g.setColor(GOLD);
            g.fillRect(0, getHeight() - 3, Math.round(getWidth() * p), 3);
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, 12));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(msg, 16, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    // ============================================================ intro anim
    private void playIntro() {
        if (introPlayed) return;
        introPlayed = true;

        for (int i = 0; i < 5; i++) {
            final int k = i;
            animate(120 + i * 90, 500, t -> {
                sidebar.slide[k] = t;
                sidebar.doLayout();
                sidebar.repaint();
            }, null);
        }
        animate(0, 700, t -> { header.intro = t; header.repaint(); }, null);
        animate(100, 700, t -> { sidebar.logo.intro = t; sidebar.logo.repaint(); }, null);
        animate(250, 600, t -> { pageTitle.progress = t; pageTitle.repaint(); }, null);
        animate(350, 650, t -> { avatar.intro = t; avatar.repaint(); }, null);

        fadeIn(personalCard, 300, 500);
        fadeIn(accountCard, 450, 500);
        int d = 450;
        for (FadeRow r : personalRows) { fadeIn(r, d, 450); d += 60; }
        d = 500;
        for (FadeRow r : accountRows) { fadeIn(r, d, 450); d += 70; }
    }

    static void fadeIn(FadeRow r, int delay, int dur) {
        animate(delay, dur, t -> { r.p = t; r.repaint(); }, null);
    }

    // ========================================================= anim helpers
    interface Step { void apply(float t); }

    static float ease(float t) { float u = 1 - t; return 1 - u * u * u; }

    static Timer animate(int delayMs, int durationMs, Step step, Runnable done) {
        final long[] start = {0};
        final Timer[] tm = new Timer[1];
        tm[0] = new Timer(15, null);
        tm[0].setInitialDelay(delayMs);
        tm[0].addActionListener(e -> {
            long now = System.nanoTime();
            if (start[0] == 0) start[0] = now;
            float t = Math.min(1f, (now - start[0]) / 1e6f / durationMs);
            step.apply(ease(t));
            if (t >= 1f) {
                tm[0].stop();
                if (done != null) done.run();
            }
        });
        tm[0].start();
        return tm[0];
    }

    /** Smooth "chase the target" tween used for hover / focus states. */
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

    static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }

    static Color mix(Color a, Color b, float t) {
        t = clamp(t);
        return new Color(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    static AlphaComposite al(float a) { return AlphaComposite.SrcOver.derive(clamp(a)); }

    static Graphics2D hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    static Graphics2D g2(Graphics g) { return hints((Graphics2D) g.create()); }

    static void centerText(Graphics2D g, String s, int w, int h) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, (w - fm.stringWidth(s)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
    }

    // ================================================== fade / slide container
    /** Panel whose whole contents fade + slide in (and can shake) as a unit. */
    static class FadeRow extends JPanel {
        float p = 0f;
        int dx = 0;
        int slideFrom = 30;

        FadeRow() { setOpaque(false); }
        FadeRow(LayoutManager lm) { super(lm); setOpaque(false); }

        @Override public void paint(Graphics g) {
            if (p <= 0f) return;
            if (p >= 1f && dx == 0) { super.paint(g); return; }
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D ig = img.createGraphics();
            super.paint(ig);
            ig.dispose();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(al(p));
            g2.drawImage(img, Math.round((1 - p) * slideFrom) + dx, 0, null);
            g2.dispose();
        }
    }

    // =============================================================== sidebar
    static class Sidebar extends JPanel {
        final Logo logo = new Logo();
        final SideButton[] nav;
        final SideButton logout = new SideButton("LOGOUT", false);
        final float[] slide = new float[5];

        Sidebar(int activeIndex) {
            setLayout(null);
            setBackground(NAVY);
            setPreferredSize(new Dimension(189, 0));
            String[] names = {"DASHBOARD", "PROFILE", "EVENT &REGISTRATION", "REPORTS"};
            nav = new SideButton[4];
            add(logo);
            for (int i = 0; i < 4; i++) { nav[i] = new SideButton(names[i], i == activeIndex); add(nav[i]); }
            add(logout);
        }

        void setNavListener(java.util.function.Consumer<String> l) {
            for (SideButton b : nav) b.addActionListener(e -> l.accept(b.getText()));
            logout.addActionListener(e -> l.accept("LOGOUT"));
        }

        @Override public void doLayout() {
            logo.setBounds(0, 6, getWidth(), 138);
            for (int i = 0; i < 4; i++)
                nav[i].setBounds(23 - Math.round((1 - slide[i]) * 220), 160 + i * 40, 142, 32);
            logout.setBounds(23 - Math.round((1 - slide[4]) * 220), getHeight() - 40, 142, 32);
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
            setFont(new Font("SansSerif", Font.PLAIN, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            hoverOn(this, hover);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(active ? GOLD : mix(NAVY, NAVY_HOVER, hover.v));
            g.fillRect(0, 0, w, h);
            g.setColor(active ? GOLD : mix(new Color(200, 200, 230), Color.WHITE, hover.v));
            g.drawRect(0, 0, w - 1, h - 1);
            if (!active) {
                g.setColor(GOLD);
                g.fillRect(0, h - 3, Math.round(w * hover.v), 3);
            }
            g.setFont(getText().contains("&") ? getFont().deriveFont(11f) : getFont());
            g.setColor(active ? NAVY : Color.WHITE);
            centerText(g, getText(), w, h);
            g.dispose();
        }
    }

    /**
     * The original USTP logo, drawn unchanged. It is loaded from "ustp_logo.png" (project folder or
     * classpath root) if that file exists, so you can drop in your own copy; otherwise the embedded copy is used.
     */
    static class Logo extends JComponent {
        static final BufferedImage IMG = loadLogo();
        float intro;

        static BufferedImage loadLogo() {
            try {
                File f = new File("ustp_logo.png");
                if (f.exists()) return ImageIO.read(f);
            } catch (Exception ignored) { }
            try {
                java.net.URL u = Logo.class.getResource("/ustp_logo.png");
                if (u != null) return ImageIO.read(u);
            } catch (Exception ignored) { }
            try {
                return ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(LogoData.B64)));
            } catch (Exception e) {
                return null;
            }
        }

        @Override protected void paintComponent(Graphics g0) {
            if (IMG == null) return;
            Graphics2D g = g2(g0);
            g.setComposite(al(intro));
            g.drawImage(IMG, (getWidth() - IMG.getWidth()) / 2, Math.round((1 - intro) * 14), null);
            g.dispose();
        }
    }

    // ================================================================ header
    static class HeaderPanel extends JComponent {
        float intro, phase;

        HeaderPanel() {
            setPreferredSize(new Dimension(0, 51));
            new Timer(25, e -> { phase = (phase + 0.008f) % 1f; repaint(); }).start();
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(NAVY);
            g.fillRect(0, 0, w, h);
            g.setComposite(al(intro));
            g.setColor(Color.WHITE);
            g.setFont(new Font("Times New Roman", Font.BOLD, 24));
            FontMetrics fm = g.getFontMetrics();
            int y = (h - fm.getHeight()) / 2 + fm.getAscent() + 2;
            g.drawString("EVENT MANAGEMENT SYSTEM USTP JASAAN", 8, y - Math.round((1 - intro) * 30));
            g.setFont(new Font("Times New Roman", Font.BOLD, 18));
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
            setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int h = getHeight();
            int barH = Math.round(h * progress);
            g.setColor(GOLD);
            g.fillRect(0, (h - barH) / 2, 10, barH);
            g.setComposite(al(progress));
            g.setColor(NAVY);
            g.setFont(new Font("Times New Roman", Font.BOLD, fontSize));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, 28 - Math.round((1 - progress) * 30), (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    // ================================================================= icons
    static class Icon extends JComponent {
        final boolean person;

        Icon(boolean person, int size) {
            this.person = person;
            setPreferredSize(new Dimension(size, size));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(NAVY);
            if (person) {
                g.fill(new Ellipse2D.Float(w * 0.3f, h * 0.04f, w * 0.4f, h * 0.4f));
                g.fill(new Arc2D.Float(w * 0.06f, h * 0.5f, w * 0.88f, h * 0.9f, 0, 180, Arc2D.PIE));
            } else {
                g.fillOval(1, 1, w - 2, h - 2);
                g.setColor(Color.WHITE);
                g.setFont(new Font("Serif", Font.BOLD, Math.round(h * 0.7f)));
                centerText(g, "i", w, h);
            }
            g.dispose();
        }
    }

    // ============================================================= avatar
    static class AvatarPanel extends JComponent {
        static final int D = 180;
        BufferedImage cur = placeholder(D), prev;
        float fade = 1f, intro, spin;
        Runnable onClick;
        final Tween hover = new Tween(this);

        AvatarPanel() {
            Dimension d = new Dimension(200, 200);
            setPreferredSize(d);
            setMaximumSize(d);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            hoverOn(this, hover);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { if (onClick != null) onClick.run(); }
            });
            new Timer(30, e -> { spin += 2.5f + 6f * hover.v; repaint(); }).start();
        }

        void setImage(byte[] bytes) throws IOException { BufferedImage src=ImageIO.read(new ByteArrayInputStream(bytes)); if(src==null) throw new IOException("Unsupported image"); prev=cur;cur=circle(src,D);fade=0f;animate(0,600,t->{fade=t;repaint();},()->{prev=null;repaint();}); }

        void setImage(File f) throws IOException {
            BufferedImage src = ImageIO.read(f);
            if (src == null) throw new IOException("Unsupported image");
            prev = cur;
            cur = circle(src, D);
            fade = 0f;
            animate(0, 600, t -> { fade = t; repaint(); }, () -> { prev = null; repaint(); });
        }

        static BufferedImage circle(BufferedImage src, int d) {
            BufferedImage out = new BufferedImage(d, d, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = hints(out.createGraphics());
            g.fill(new Ellipse2D.Float(0, 0, d, d));
            g.setComposite(AlphaComposite.SrcIn);
            int w = src.getWidth(), h = src.getHeight(), s = Math.min(w, h);
            g.drawImage(src, 0, 0, d, d, (w - s) / 2, (h - s) / 2, (w + s) / 2, (h + s) / 2, null);
            g.dispose();
            return out;
        }

        static BufferedImage placeholder(int d) {
            BufferedImage s = new BufferedImage(d, d, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = hints(s.createGraphics());
            g.setPaint(new GradientPaint(0, 0, new Color(95, 95, 130), 0, d, new Color(30, 30, 70)));
            g.fillRect(0, 0, d, d);
            g.setColor(new Color(190, 190, 215));
            g.fillOval(Math.round(d * 0.33f), Math.round(d * 0.2f), Math.round(d * 0.34f), Math.round(d * 0.34f));
            g.fillOval(Math.round(d * 0.15f), Math.round(d * 0.62f), Math.round(d * 0.7f), Math.round(d * 0.7f));
            g.dispose();
            return circle(s, d);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            float s = (0.8f + 0.2f * intro) * (1f + 0.03f * hover.v);
            g.translate(w / 2.0, h / 2.0);
            g.scale(s, s);
            g.translate(-w / 2.0, -h / 2.0);
            int x = (w - D) / 2, y = (h - D) / 2;

            if (prev != null) { g.setComposite(al(intro)); g.drawImage(prev, x, y, null); }
            g.setComposite(al(intro * fade));
            g.drawImage(cur, x, y, null);

            g.setComposite(al(intro));
            g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(240, 192, 48, 70));
            g.drawOval(x - 7, y - 7, D + 13, D + 13);
            g.setColor(GOLD);
            g.drawArc(x - 7, y - 7, D + 13, D + 13, -Math.round(spin), 60 + Math.round(240 * hover.v));

            if (hover.v > 0.01f) {
                g.setComposite(al(intro * hover.v * 0.5f));
                g.setColor(Color.BLACK);
                g.fillOval(x, y, D, D);
                g.setComposite(al(intro * hover.v));
                g.setColor(Color.WHITE);
                g.setFont(new Font("SansSerif", Font.BOLD, 13));
                centerText(g, "Change photo", w, h);
            }
            g.dispose();
        }
    }

    // ============================================================== controls
    static void paintBox(Graphics2D g, int w, int h, float focus, boolean readOnly) {
        g.setColor(readOnly ? new Color(246, 246, 246) : Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setColor(mix(new Color(185, 185, 185), GOLD, focus));
        g.setStroke(new BasicStroke(1f + focus));
        g.drawRect(0, 0, w - 1, h - 1);
    }

    static class Field extends JTextField {
        final Tween focus = new Tween(this);

        Field(String text) { this(text, false); }

        Field(String text, boolean readOnly) {
            super(text);
            setEditable(!readOnly);
            setOpaque(false);
            setBorder(new EmptyBorder(2, 6, 2, 6));
            setFont(new Font("SansSerif", Font.PLAIN, 12));
            setPreferredSize(new Dimension(100, 26));
            setCaretColor(NAVY);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focus.to(1f); }
                @Override public void focusLost(FocusEvent e) { focus.to(0f); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            paintBox(g, getWidth(), getHeight(), focus.v, !isEditable());
            g.dispose();
            super.paintComponent(g0);
        }
    }

    static class PassField extends JPasswordField {
        final Tween focus = new Tween(this);

        PassField() {
            setOpaque(false);
            setBorder(new EmptyBorder(2, 6, 2, 6));
            setPreferredSize(new Dimension(100, 26));
            setCaretColor(NAVY);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focus.to(1f); }
                @Override public void focusLost(FocusEvent e) { focus.to(0f); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            paintBox(g, getWidth(), getHeight(), focus.v, false);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** Navy (or gold) button with hover sweep, press shrink, and spinner -> "Done" states. */
    static class PillButton extends JButton {
        final Tween hover = new Tween(this);
        final boolean gold;
        boolean busy, ok;
        float spin;
        final Timer spinTimer = new Timer(25, e -> { spin += 14; repaint(); });

        PillButton(String text, boolean gold, int w, int h) {
            super(text);
            this.gold = gold;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(new Font("SansSerif", Font.PLAIN, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            Dimension d = new Dimension(w, h);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
            hoverOn(this, hover);
        }

        /** Shows a spinner, then a green "Done" state; runs onSuccess when the spinner finishes. */
        void play(Runnable onSuccess) {
            if (busy || ok) return;
            busy = true;
            spinTimer.start();
            Timer t = new Timer(900, e -> {
                busy = false;
                ok = true;
                spinTimer.stop();
                if (onSuccess != null) onSuccess.run();
                repaint();
                Timer t2 = new Timer(1200, e2 -> { ok = false; repaint(); });
                t2.setRepeats(false);
                t2.start();
            });
            t.setRepeats(false);
            t.start();
            repaint();
        }

        void resetState(){busy=false;ok=false;spinTimer.stop();repaint();}

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            if (getModel().isPressed()) {
                g.translate(w / 2.0, h / 2.0);
                g.scale(0.95, 0.95);
                g.translate(-w / 2.0, -h / 2.0);
            }
            Color fill = ok ? new Color(46, 160, 67)
                    : gold ? mix(GOLD, new Color(255, 215, 90), hover.v)
                    : mix(NAVY, NAVY_HOVER, hover.v);
            g.setColor(fill);
            g.fillRect(0, 0, w, h);
            g.setColor(gold ? NAVY : GOLD);
            g.fillRect(0, h - 3, Math.round(w * hover.v), 3);
            Color fg = (gold && !ok) ? NAVY : Color.WHITE;
            g.setColor(fg);
            if (busy) {
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawArc(w / 2 - 8, h / 2 - 8, 16, 16, -Math.round(spin), 270);
            } else {
                g.setFont(getFont());
                centerText(g, ok ? "Done" : getText(), w, h);
            }
            g.dispose();
        }
    }

    // ================================================================== main
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> new StudentProfileFrame1().setVisible(true));
    }

    /** Embedded copy of the original USTP logo (PNG, base64). */
    static final class LogoData {
        static final String B64 =
            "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"
          + "AAAAAElFTkSuQmCC";
    }
}