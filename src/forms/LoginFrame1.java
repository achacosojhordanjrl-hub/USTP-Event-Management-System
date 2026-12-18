package forms;

import forms.AdminRegisteredStudentFrame;
import forms.DB;
import forms.ManagerPostEventFrame1;
import forms.SchoolAdminFrame1;
import forms.Session;
import forms.StudentDashboardFrame1;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import java.util.regex.Pattern;

/**
 * USTP Event Management System - animated login design.
 *
 * USAGE (inside your existing LoginFrame JFrame, after initComponents() / EMSController.bind(this)):
 *
 *     LoginFrame1.apply(this);
 *
 * Login (DB.login + Session + role-based frame) and Register are already wired in below.
 * Override with setAuthenticator / setOnLoginSuccess / setOnRegister only if you need to.
 *
 * The first field accepts EITHER an email address OR an ID number (e.g. 2025307204).
 * Make sure DB.login(identifier, password) checks both the email and the ID columns.
 *
 * apply(...) replaces the frame's content with the new animated design.
 *
 * OPTIONAL IMAGES (classpath, e.g. src/images/):
 *   /images/FINAL BG.png               -> left panel background ustp
 *   /images/Ustp final big logo.png    -> USTP logo
 *   /images/icons8-streak-50.png       -> header icon (falls back to a drawn calendar)
 */
public class LoginFrame1 {

    // ------------------------------------------------------------------ assets
    private static final String BACKGROUND_IMAGE = "/images/FINAL BG.png";
    private static final String LOGO_IMAGE = "/images/Ustp final big logo.png";
    private static final String HEADER_ICON = "/images/icons8-streak-50.png";

    // ----------------------------------------------------------------- palette
    static final Color NAVY = new Color(0x0A1450);
    static final Color NAVY_DARK = new Color(0x050A30);
    static final Color FOCUS_BLUE = new Color(0x2F4BCB);
    static final Color GOLD = new Color(0xFFCC12);
    static final Color GOLD_LIGHT = new Color(0xFFDD55);
    static final Color GOLD_DARK = new Color(0xF2B400);
    static final Color INK = new Color(0x111827);
    static final Color MUTED = new Color(0x6B7280);
    static final Color BORDER = new Color(0xD5D9E2);
    static final Color FIELD_BG = new Color(0xF6F7FB);
    static final Color ERROR_RED = new Color(0xDC2626);
    static final Color SUCCESS = new Color(0x16A34A);
    static final Color SUCCESS_LIGHT = new Color(0x34C468);

    static final Font FONT = pickFont(
            new String[]{"Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Arial"}, Font.SANS_SERIF);
    static final Font SERIF = pickFont(new String[]{"Georgia", "Times New Roman"}, Font.SERIF);

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    /** ID number login, e.g. 2025307204 (digits only, 4-15 long). Adjust the length range to your ID format. */
    private static final Pattern ID_NUMBER = Pattern.compile("^\\d{4,15}$");

    // ------------------------------------------------------------------ easing
    static final DoubleUnaryOperator LINEAR = t -> t;
    static final DoubleUnaryOperator EASE_OUT = t -> 1 - Math.pow(1 - t, 3);
    // ------------------------------------------------------------ public hooks
    private BiPredicate<String, String> authenticator;
    private Consumer<String> onLoginSuccess;
    private Runnable onRegister;
    private Runnable onForgotPassword;

    /** Applies the animated login design to the given frame (call after initComponents()).
     * @param frame
     * @return  */
    public static LoginFrame1 apply(JFrame frame) {
        return new LoginFrame1(frame);
    }

    /** Runs on a background thread - safe to do blocking DB / network work. Return true if credentials are valid.
     * The first argument is the email OR the ID number, exactly as typed (trimmed).
     * @param a */
    public void setAuthenticator(BiPredicate<String, String> a) { this.authenticator = a; }
    /** Called after the success animation.
     * @param c */
    public void setOnLoginSuccess(Consumer<String> c) { this.onLoginSuccess = c; }
    public void setOnRegister(Runnable r) { this.onRegister = r; }
    public void setOnForgotPassword(Runnable r) { this.onForgotPassword = r; }
    public JTextField getEmailField() { return emailInput; }
    public JPasswordField getPasswordField() { return passInput; }

    // ------------------------------------------------------------ UI references
    private final JFrame frame;
    private final BrandPanel brand;
    private AnimatedPanel holder;
    private AnimatedPanel errorRow;
    private final List<AnimatedPanel> introRows = new ArrayList<>();
    private JTextField emailInput;
    private JPasswordField passInput;
    private FieldBox emailBox;
    private FieldBox passBox;
    private JLabel errorLabel;
    private GoldButton loginBtn;
    private boolean busy;

    private LoginFrame1(JFrame frame) {
        this.authenticator = (identifier, pass) -> {
            // same logic as your old LoginBtnActionPerformed (runs on a background thread)
            // 'identifier' can be an email OR an ID number - DB.login must handle both.
            try {
                DB.User u = DB.login(identifier, pass);
                if (u == null) return false;          // -> "Incorrect email/ID number or password."
                Session.user = u;
                return true;
            } catch (SQLException ex) {
                throw new RuntimeException(ex);      // -> "Database/login error: ..."
            }
        };
        this.frame = frame;
        frame.setTitle("Event Management System - Login");

        JPanel root = new JPanel(new GridBagLayout());
        brand = new BrandPanel(load(BACKGROUND_IMAGE), load(LOGO_IMAGE));
        JPanel right = buildRightPanel();
        brand.setPreferredSize(new Dimension(10, 10));
        right.setPreferredSize(new Dimension(10, 10));

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridy = 0;
        c.gridx = 0;
        c.weightx = 0.54;
        root.add(brand, c);
        c.gridx = 1;
        c.weightx = 0.46;
        root.add(right, c);

        frame.setContentPane(root);
        frame.setSize(1100, 690);
        frame.setMinimumSize(new Dimension(900, 640));
        frame.setLocationRelativeTo(null);
        frame.getRootPane().setDefaultButton(loginBtn);
        frame.revalidate();
        frame.repaint();

        // play the intro when the window actually appears (or right now if it is already showing)
        if (frame.isShowing()) {
            playIntro();
        } else {
            frame.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override public void windowOpened(java.awt.event.WindowEvent e) { playIntro(); }
            });
        }
    }

    // =====================================================================
    //  RIGHT SIDE (form)
    // =====================================================================
    private JPanel buildRightPanel() {
        RightPanel panel = new RightPanel();

        holder = new AnimatedPanel();
        holder.setLayout(new BoxLayout(holder, BoxLayout.Y_AXIS));
        holder.setBorder(new EmptyBorder(0, 40, 0, 40));

        // header
        introRows.add(row(26, new HeaderPanel()));

        // email or ID number
        emailInput = new JTextField();
        emailBox = new FieldBox(emailInput, true, false, "Email or ID number");
        introRows.add(row(12, fieldLabel("Email or ID Number"), emailBox));

        // password
        passInput = new JPasswordField();
        passBox = new FieldBox(passInput, false, true, "Enter your password");
        JPanel passLabelRow = new JPanel(new BorderLayout());
        passLabelRow.setOpaque(false);
        passLabelRow.setBorder(new EmptyBorder(0, 0, 6, 0));
        JLabel pl = new JLabel("Password");
        pl.setFont(FONT.deriveFont(Font.BOLD, 13f));
        pl.setForeground(NAVY);
        LinkLabel forgot = new LinkLabel("Forgot password?", MUTED, NAVY, this::onForgotPassword);
        forgot.setFont(FONT.deriveFont(Font.PLAIN, 12f));
        passLabelRow.add(pl, BorderLayout.WEST);
        passLabelRow.add(forgot, BorderLayout.EAST);
        passLabelRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        introRows.add(row(6, passLabelRow, passBox));

        // error message (hidden until needed)
        errorLabel = new JLabel(" ");
        errorLabel.setFont(FONT.deriveFont(Font.PLAIN, 12.5f));
        errorLabel.setForeground(ERROR_RED);
        errorRow = row(8, errorLabel);
        errorRow.alpha = 0f;

        // login button
        loginBtn = new GoldButton("Login");
        loginBtn.addActionListener(e -> attemptLogin());
        introRows.add(row(8, loginBtn));

        // divider
        introRows.add(row(6, new Divider()));

        // register
        JPanel reg = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        reg.setOpaque(false);
        JLabel q = new JLabel("Don't have an account?");
        q.setFont(FONT.deriveFont(13f));
        q.setForeground(MUTED);
        reg.add(q);
        reg.add(new LinkLabel("Register here", NAVY, FOCUS_BLUE, this::onRegisterClicked));
        reg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        introRows.add(row(0, reg));

        // assemble in visual order (errorRow sits after the password row)
        holder.add(introRows.get(0));
        holder.add(introRows.get(1));
        holder.add(introRows.get(2));
        holder.add(errorRow);
        for (int i = 3; i < introRows.size(); i++) holder.add(introRows.get(i));

        for (AnimatedPanel r : introRows) r.alpha = 0f;

        // clear error state while typing
        onTextChange(emailInput, () -> {
            emailBox.setError(false);
            if (!busy) hideError();
        });
        onTextChange(passInput, () -> {
            passBox.setError(false);
            if (!busy) hideError();
        });

        panel.setHolder(holder);
        return panel;
    }

    private AnimatedPanel row(int bottomPad, JComponent... comps) {
        AnimatedPanel p = new AnimatedPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(0, 0, Math.max(bottomPad, 16), 0)); // >=16px so slide-in isn't clipped
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (JComponent c : comps) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            p.add(c);
        }
        return p;
    }

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(FONT.deriveFont(Font.BOLD, 13f));
        l.setForeground(NAVY);
        l.setBorder(new EmptyBorder(0, 0, 6, 0));
        return l;
    }

    // ---------------------------------------------------------- intro animation
    private void playIntro() {
        for (int i = 0; i < introRows.size(); i++) {
            AnimatedPanel r = introRows.get(i);
            Timer delay = new Timer(180 + i * 90, e -> animate(650, EASE_OUT, v -> {
                r.alpha = v;
                r.offsetY = Math.round((1 - v) * 16);
                r.repaint();
            }, null));
            delay.setRepeats(false);
            delay.start();
        }
    }

    // ------------------------------------------------------------- login logic
    private void attemptLogin() {
        if (busy) return;
        // keep as a String (never parse to int/long) so leading zeros in ID numbers are preserved
        String email = emailInput.getText().trim();
        String pass = new String(passInput.getPassword());

        boolean validIdentifier = EMAIL.matcher(email).matches() || ID_NUMBER.matcher(email).matches();
        if (email.isEmpty() || !validIdentifier) {
            fail("Please enter a valid email or ID number.", emailBox);
            return;
        }
        if (pass.isEmpty()) {
            fail("Please enter your password.", passBox);
            return;
        }

        busy = true;
        hideError();
        loginBtn.setLoading(true);

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                long t0 = System.nanoTime();
                boolean ok = authenticator.test(email, pass);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                if (ms < 500) Thread.sleep(500 - ms); // keep the spinner visible briefly
                return ok;
            }

            @Override
            protected void done() {
                loginBtn.setLoading(false);
                busy = false;
                try {
                    if (get()) onSuccess(email);
                    else fail("Incorrect email/ID number or password.", emailBox, passBox);
                } catch (InterruptedException | ExecutionException ex) {
                    Throwable t = ex;
                    while ((t instanceof java.util.concurrent.ExecutionException || t.getClass() == RuntimeException.class)
                            && t.getCause() != null) t = t.getCause();
                    String m = String.valueOf(t.getMessage());
                    if (m.length() > 60) m = m.substring(0, 60) + "...";
                    fail("Database/login error: " + m);
                }
            }
        }.execute();
    }

    private void onLoginSuccess(String email) {
        if (onLoginSuccess != null) {
            onLoginSuccess.accept(email);
            return;
        }
        // default: open the frame for the logged-in role (same as your old code)
        javax.swing.JFrame next;
        next = switch (Session.user.role) {
            case "ADMIN" -> new AdminRegisteredStudentFrame();
            case "SCHOOL_ADMIN" -> new SchoolAdminFrame1();
            case "EVENT_MANAGER" -> new ManagerPostEventFrame1();
            default -> new StudentDashboardFrame1();
        };
        next.setVisible(true);
        frame.dispose();
    }

    private void onRegisterClicked() {
        if (onRegister != null) {
            onRegister.run();
        } else {
            // open the animated registration screen (RegisterFrame1) in a fresh window
            JFrame register = new JFrame();
            register.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            RegisterFrame1.apply(register);
            register.setVisible(true);
            frame.dispose();
        }
    }

    private void onForgotPassword() {
        if (onForgotPassword != null) onForgotPassword.run();
        else JOptionPane.showMessageDialog(frame, "Visit your administrator to reset your password.");
    }

    private void onSuccess(String email) {
        loginBtn.showSuccess();
        Timer t = new Timer(950, e -> animate(450, LINEAR, v -> {
            holder.alpha = 1f - v;
            holder.repaint();
        }, () -> onLoginSuccess(email)));
        t.setRepeats(false);
        t.start();
    }

    private void resetForm() {
        holder.alpha = 1f;
        holder.repaint();
        loginBtn.reset();
        passInput.setText("");
    }

    private void fail(String message, FieldBox... boxes) {
        showError(message);
        for (FieldBox b : boxes) b.setError(true);
        shake();
        if (boxes.length > 0) boxes[0].focusInput();
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
        animate(300, EASE_OUT, v -> {
            errorRow.alpha = v;
            errorRow.offsetY = Math.round((1 - v) * 6);
            errorRow.repaint();
        }, null);
    }

    private void hideError() {
        if (errorRow.alpha <= 0.01f) return;
        final float a0 = errorRow.alpha;
        animate(200, LINEAR, v -> {
            errorRow.alpha = a0 * (1 - v);
            errorRow.repaint();
        }, null);
    }

    private void shake() {
        animate(500, LINEAR, v -> {
            holder.offsetX = (int) Math.round(Math.sin(v * Math.PI * 7) * (1 - v) * 14);
            holder.repaint();
        }, () -> {
            holder.offsetX = 0;
            holder.repaint();
        });
    }

    // =====================================================================
    //  HELPERS
    // =====================================================================
    static void animate(int ms, DoubleUnaryOperator easing, Consumer<Float> step, Runnable done) {
        final long start = System.nanoTime();
        Timer t = new Timer(15, null);
        t.addActionListener(e -> {
            float p = Math.min(1f, (System.nanoTime() - start) / (ms * 1_000_000f));
            step.accept((float) easing.applyAsDouble(p));
            if (p >= 1f) {
                t.stop();
                if (done != null) done.run();
            }
        });
        t.start();
    }

    static Font pickFont(String[] names, String fallback) {
        Set<String> avail = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String n : names) if (avail.contains(n)) return new Font(n, Font.PLAIN, 13);
        return new Font(fallback, Font.PLAIN, 13);
    }

    static BufferedImage load(String path) {
        try {
            URL u = LoginFrame1.class.getResource(path);
            if (u != null) return ImageIO.read(u);
        } catch (IOException ignored) {
        }
        return null;
    }

    static Color lerp(Color a, Color b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static Graphics2D quality(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g2;
    }

    static void onTextChange(JTextComponent c, Runnable r) {
        c.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { r.run(); }
            @Override
            public void removeUpdate(DocumentEvent e) { r.run(); }
            @Override
            public void changedUpdate(DocumentEvent e) { r.run(); }
        });
    }

    /** Smoothly eases a value towards a target (used for hover / focus effects). */
    static final class Tween {
        private float value, target;
        private final Timer timer;

        Tween(float initial, float speed, Runnable onChange) {
            value = target = initial;
            timer = new Timer(15, null);
            timer.addActionListener(e -> {
                value += (target - value) * speed;
                if (Math.abs(target - value) < 0.003f) {
                    value = target;
                    timer.stop();
                }
                onChange.run();
            });
        }

        void to(float t) {
            target = t;
            if (!timer.isRunning()) timer.start();
        }

        float get() {
            return value;
        }
    }

    // =====================================================================
    //  AnimatedPanel : a transparent panel that can fade and be offset
    // =====================================================================
    static class AnimatedPanel extends JPanel {
        float alpha = 1f;
        int offsetX, offsetY;

        AnimatedPanel() {
            setOpaque(false);
        }

        @Override
        public void paint(Graphics g) {
            if (alpha <= 0.01f) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(offsetX, offsetY);
            if (alpha < 1f) g2.setComposite(AlphaComposite.SrcOver.derive(Math.min(1f, alpha)));
            super.paint(g2);
            g2.dispose();
        }
    }

    // =====================================================================
    //  RightPanel : white background + soft decoration, centres the form
    // =====================================================================
    static final class RightPanel extends JPanel {
        private JComponent holder;

        RightPanel() {
            super(null);
            setOpaque(true);
            setBackground(Color.WHITE);
            setLayout(new LayoutManager() {
                @Override
                public void addLayoutComponent(String n, Component c) { }
                @Override
                public void removeLayoutComponent(Component c) { }
                @Override
                public Dimension preferredLayoutSize(Container p) { return new Dimension(540, 640); }
                @Override
                public Dimension minimumLayoutSize(Container p) { return new Dimension(400, 560); }
                @Override
                public void layoutContainer(Container p) {
                    if (holder == null) return;
                    int w = Math.min(520, p.getWidth() - 24);
                    int h = Math.min(holder.getPreferredSize().height, p.getHeight());
                    holder.setBounds((p.getWidth() - w) / 2, (p.getHeight() - h) / 2, w, h);
                }
            });
        }

        void setHolder(JComponent h) {
            holder = h;
            add(h);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, Color.WHITE, w, h, new Color(0xF3F5FC)));
            g2.fillRect(0, 0, w, h);
            g2.setColor(alpha(GOLD, 38));
            g2.fill(new Ellipse2D.Float(w - 170, -170, 340, 340));
            g2.setColor(alpha(NAVY, 14));
            g2.fill(new Ellipse2D.Float(-220, h - 200, 420, 420));
            g2.dispose();
        }
    }

    // =====================================================================
    //  HeaderPanel : floating calendar icon + "Welcome Back!"
    // =====================================================================
    static final class HeaderPanel extends JComponent {
        private float t;
        private final BufferedImage icon = load(HEADER_ICON);
        private final Timer timer = new Timer(33, e -> {
            t += 0.11f;
            repaint();
        });

        HeaderPanel() {
            setPreferredSize(new Dimension(420, 92));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 92));
        }

        @Override public void addNotify() { super.addNotify(); timer.start(); }
        @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            float bob = (float) Math.sin(t) * 2.6f;
            if (icon != null) g2.drawImage(icon, 2, (int) (18 + bob), 56, 56, null);
            else drawCalendar(g2, 0, 14 + bob, 60, t);

            g2.setPaint(new GradientPaint(0, 12, GOLD_LIGHT, 0, 80, GOLD_DARK));
            g2.fill(new RoundRectangle2D.Float(76, 14, 5, 64, 5, 5));

            g2.setFont(SERIF.deriveFont(Font.BOLD, 34f));
            g2.setColor(NAVY);
            g2.drawString("Welcome Back!", 98, 52);
            g2.setFont(FONT.deriveFont(Font.PLAIN, 14f));
            g2.setColor(MUTED);
            g2.drawString("Sign in to your account to continue", 99, 76);
            g2.dispose();
        }

        static void drawCalendar(Graphics2D g, float x, float y, float s, float t) {
            g.setColor(NAVY);
            g.fill(new RoundRectangle2D.Float(x, y + s * 0.12f, s, s * 0.88f, s * 0.2f, s * 0.2f));
            // rings
            for (float rx : new float[]{0.24f, 0.66f}) {
                RoundRectangle2D ring = new RoundRectangle2D.Float(x + s * rx, y, s * 0.1f, s * 0.26f, s * 0.1f, s * 0.1f);
                g.setColor(NAVY);
                g.fill(ring);
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(1.6f));
                g.draw(ring);
            }
            // header line
            g.setColor(alpha(Color.WHITE, 230));
            g.fill(new RoundRectangle2D.Float(x + s * 0.1f, y + s * 0.38f, s * 0.8f, 2f, 2f, 2f));
            // grid dots
            g.setColor(Color.WHITE);
            float cell = s * 0.18f, gx = x + s * 0.14f, gy = y + s * 0.48f;
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 4; c++) {
                    if (r == 2 && c == 3) continue; // flame goes here
                    g.fill(new RoundRectangle2D.Float(gx + c * cell, gy + r * cell, s * 0.11f, s * 0.11f, 3, 3));
                }
            }
            // flame
            float fx = gx + 3 * cell + s * 0.055f, fy = gy + 2 * cell + s * 0.07f;
            float fr = s * 0.15f * (1f + 0.07f * (float) Math.sin(t * 3.2f));
            Path2D f = new Path2D.Float();
            f.moveTo(0, -1);
            f.curveTo(0.2, -0.5, 0.9, -0.1, 0.9, 0.35);
            f.curveTo(0.9, 0.85, 0.4, 1, 0, 1);
            f.curveTo(-0.4, 1, -0.9, 0.85, -0.9, 0.35);
            f.curveTo(-0.9, -0.1, -0.2, -0.5, 0, -1);
            AffineTransform at = new AffineTransform();
            at.translate(fx, fy);
            at.scale(fr, fr * 1.15f);
            Shape flame = at.createTransformedShape(f);
            g.setColor(GOLD);
            g.fill(flame);
            AffineTransform in = new AffineTransform();
            in.translate(fx, fy + fr * 0.25f);
            in.scale(fr * 0.45f, fr * 0.55f);
            g.setColor(NAVY);
            g.fill(in.createTransformedShape(f));
        }
    }

    // =====================================================================
    //  FieldBox : rounded input with icon, animated focus glow, eye toggle
    // =====================================================================
    static final class FieldBox extends JPanel {
        private final JTextComponent input;
        private final boolean mail, toggle;
        private final String hint;
        private final Tween focus, error;
        private boolean revealed;
        private char echo;

        FieldBox(JTextComponent input, boolean mail, boolean toggle, String hint) {
            super(new BorderLayout());
            this.input = input;
            this.mail = mail;
            this.toggle = toggle;
            this.hint = hint;
            setOpaque(false);
            setBorder(new EmptyBorder(4, 4 + 46, 4, 4 + (toggle ? 46 : 14)));

            input.setOpaque(false);
            input.setBorder(null);
            input.setFont(FONT.deriveFont(Font.PLAIN, 15f));
            input.setForeground(INK);
            input.setCaretColor(NAVY);
            input.setSelectionColor(new Color(0xFFE58A));
            input.setSelectedTextColor(INK);
            if (input instanceof JPasswordField jPasswordField) echo = jPasswordField.getEchoChar();
            add(input, BorderLayout.CENTER);

            focus = new Tween(0, 0.22f, this::repaint);
            error = new Tween(0, 0.25f, this::repaint);

            input.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { focus.to(1); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { focus.to(0); }
            });
            onTextChange(input, this::repaint);

            MouseAdapter ma = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (toggle && eyeRect().contains(e.getPoint())) toggleReveal();
                    else input.requestFocusInWindow();
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    boolean onEye = toggle && eyeRect().contains(e.getPoint());
                    setCursor(Cursor.getPredefinedCursor(onEye ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }

        void setError(boolean e) { error.to(e ? 1 : 0); }
        void focusInput() { input.requestFocusInWindow(); }

        private Rectangle eyeRect() {
            return new Rectangle(getWidth() - 4 - 46, 4, 46, getHeight() - 8);
        }

        private void toggleReveal() {
            revealed = !revealed;
            ((JPasswordField) input).setEchoChar(revealed ? (char) 0 : echo);
            repaint();
        }

        @Override public Dimension getPreferredSize() { return new Dimension(420, 54); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 54); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), h = getHeight();
            float f = focus.get(), er = error.get();
            RoundRectangle2D box = new RoundRectangle2D.Float(4, 4, w - 8, h - 8, 16, 16);

            Color accent = lerp(FOCUS_BLUE, ERROR_RED, er);
            float glow = Math.max(f, er);
            for (int i = 3; i >= 1; i--) {
                g2.setColor(alpha(accent, (int) (46 * glow / i)));
                g2.setStroke(new BasicStroke(i * 2.4f));
                g2.draw(box);
            }
            g2.setColor(lerp(FIELD_BG, Color.WHITE, f));
            g2.fill(box);
            g2.setColor(lerp(lerp(BORDER, accent, f), ERROR_RED, er));
            g2.setStroke(new BasicStroke(1.4f));
            g2.draw(box);

            Color ic = lerp(lerp(new Color(0x9CA3AF), NAVY, f), ERROR_RED, er);
            if (mail) drawMail(g2, 22, h / 2f, ic);
            else drawLock(g2, 23, h / 2f, ic);
            if (toggle) drawEye(g2, w - 4 - 34, h / 2f, lerp(new Color(0x9CA3AF), NAVY, f), !revealed);

            if (input.getDocument().getLength() == 0) {
                g2.setFont(input.getFont());
                g2.setColor(new Color(0xA0A6B3));
                FontMetrics fm = g2.getFontMetrics();
                int y = input.getY() + (input.getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(hint, input.getX() + input.getInsets().left, y);
            }
            g2.dispose();
        }

        private static void drawMail(Graphics2D g, float x, float cy, Color c) {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new RoundRectangle2D.Float(x, cy - 7, 20, 14, 4, 4));
            Path2D p = new Path2D.Float();
            p.moveTo(x + 1.5, cy - 5);
            p.lineTo(x + 10, cy + 1);
            p.lineTo(x + 18.5, cy - 5);
            g.draw(p);
        }

        private static void drawLock(Graphics2D g, float x, float cy, Color c) {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Arc2D.Float(x + 2.5f, cy - 10, 11, 13, 0, 180, Arc2D.OPEN));
            g.fill(new RoundRectangle2D.Float(x, cy - 3, 16, 12, 4, 4));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(x + 6.5f, cy + 0.5f, 3, 3));
        }

        private static void drawEye(Graphics2D g, float x, float cy, Color c, boolean slashed) {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(x, cy);
            p.quadTo(x + 11, cy - 12, x + 22, cy);
            p.quadTo(x + 11, cy + 12, x, cy);
            g.draw(p);
            g.fill(new Ellipse2D.Float(x + 7.5f, cy - 3.5f, 7, 7));
            if (slashed) {
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(4.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine((int) x + 3, (int) cy + 9, (int) x + 19, (int) cy - 9);
                g.setColor(c);
                g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine((int) x + 3, (int) cy + 9, (int) x + 19, (int) cy - 9);
            }
        }
    }

    // =====================================================================
    //  GoldButton : hover lift, press squish, spinner, success check
    // =====================================================================
    static final class GoldButton extends JButton {
        private final Tween hover, press;
        private boolean loading, success;
        private float spin, successT;
        private final Timer spinTimer = new Timer(16, e -> {
            spin = (spin + 9) % 360;
            repaint();
        });

        GoldButton(String text) {
            super(text);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(FONT.deriveFont(Font.BOLD, 15f));
            hover = new Tween(0, 0.2f, this::repaint);
            press = new Tween(0, 0.35f, this::repaint);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover.to(1); }
                @Override public void mouseExited(MouseEvent e) { hover.to(0); press.to(0); }
                @Override public void mousePressed(MouseEvent e) { press.to(1); }
                @Override public void mouseReleased(MouseEvent e) { press.to(0); }
            });
        }

        void setLoading(boolean b) {
            loading = b;
            setEnabled(!b);
            if (b) spinTimer.start();
            else spinTimer.stop();
            repaint();
        }

        void showSuccess() {
            success = true;
            animate(450, EASE_OUT, v -> {
                successT = v;
                repaint();
            }, null);
        }

        void reset() {
            success = false;
            successT = 0;
            repaint();
        }

        @Override public Dimension getPreferredSize() { return new Dimension(420, 58); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 58); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), bh = getHeight() - 8;
            float hv = hover.get(), pr = press.get();

            g2.translate(w / 2.0, bh / 2.0);
            double sc = 1 - 0.025 * pr;
            g2.scale(sc, sc);
            g2.translate(-w / 2.0, -bh / 2.0 - 1.5 * hv);

            // soft shadow
            Color shadow = success ? SUCCESS : new Color(0xE6A800);
            for (int i = 0; i < 4; i++) {
                g2.setColor(alpha(shadow, (int) ((22 + 30 * hv) / (i + 1))));
                g2.fill(new RoundRectangle2D.Float(3 - i, 4 + i * 1.6f, w - 6 + 2 * i, bh, 18 + i, 18 + i));
            }

            Color top = lerp(GOLD, GOLD_LIGHT, hv);
            Color bot = lerp(GOLD_DARK, GOLD, hv);
            if (successT > 0) {
                top = lerp(top, SUCCESS_LIGHT, successT);
                bot = lerp(bot, SUCCESS, successT);
            }
            RoundRectangle2D r = new RoundRectangle2D.Float(0, 0, w, bh, 16, 16);
            g2.setPaint(new GradientPaint(0, 0, top, 0, bh, bot));
            g2.fill(r);
            g2.setColor(new Color(255, 255, 255, 70));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, bh - 1, 16, 16));

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            if (success) {
                drawCheck(g2, w / 2f, bh / 2f, successT);
            } else {
                String label = loading ? "Signing in..." : getText();
                int tw = fm.stringWidth(label);
                int spinW = loading ? 28 : 0;
                float tx = (w - tw - spinW) / 2f + spinW;
                float ty = (bh - fm.getHeight()) / 2f + fm.getAscent();
                g2.setColor(NAVY);
                g2.drawString(label, tx, ty);
                if (loading) {
                    g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(new Arc2D.Float(tx - 28, bh / 2f - 9, 18, 18, -spin, 270, Arc2D.OPEN));
                }
            }
            g2.dispose();
        }

        private static void drawCheck(Graphics2D g, float cx, float cy, float s) {
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float ax = cx - 9, ay = cy + 1, bx = cx - 3, by = cy + 7, qx = cx + 10, qy = cy - 7;
            s = Math.min(1f, s);
            Path2D p = new Path2D.Float();
            p.moveTo(ax, ay);
            if (s < 0.4f) {
                float k = s / 0.4f;
                p.lineTo(ax + (bx - ax) * k, ay + (by - ay) * k);
            } else {
                float k = (s - 0.4f) / 0.6f;
                p.lineTo(bx, by);
                p.lineTo(bx + (qx - bx) * k, by + (qy - by) * k);
            }
            g.draw(p);
        }
    }

    // =====================================================================
    //  LinkLabel / Divider
    // =====================================================================
    static final class LinkLabel extends JLabel {
        LinkLabel(String text, Color normal, Color hover, Runnable onClick) {
            super(text);
            setForeground(normal);
            setFont(FONT.deriveFont(Font.BOLD, 13f));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { setForeground(hover); setFont(underline(getFont(), true)); }
                @Override public void mouseExited(MouseEvent e) { setForeground(normal); setFont(underline(getFont(), false)); }
                @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
        }

        private static Font underline(Font f, boolean on) {
            Map<TextAttribute, Object> m = new HashMap<>(f.getAttributes());
            m.put(TextAttribute.UNDERLINE, on ? TextAttribute.UNDERLINE_ON : Integer.valueOf(-1));
            return f.deriveFont(m);
        }
    }

    static final class Divider extends JComponent {
        Divider() {
            setPreferredSize(new Dimension(420, 28));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), cy = getHeight() / 2;
            g2.setFont(FONT.deriveFont(13f));
            g2.setColor(MUTED);
            FontMetrics fm = g2.getFontMetrics();
            String s = "or";
            g2.drawString(s, (w - fm.stringWidth(s)) / 2, cy + fm.getAscent() / 2 - 1);
            g2.setColor(BORDER);
            g2.drawLine(0, cy, w / 2 - 20, cy);
            g2.drawLine(w / 2 + 20, cy, w, cy);
            g2.dispose();
        }
    }

    // =====================================================================
    //  BrandPanel : animated left side
    // =====================================================================
    static final class BrandPanel extends JPanel {
        private static final String[] STEPS = {"Plan", "Register", "Attend", "Report"};

        private static final class Particle { float x, y, vx, vy; }

        private final BufferedImage bg, logo;
        private final Particle[] ps = new Particle[46];
        private final Timer timer;
        private long t0 = System.nanoTime();
        private float time, introT;
        private Point mouse;

        BrandPanel(BufferedImage bg, BufferedImage logo) {
            this.bg = bg;
            this.logo = logo;
            setOpaque(true);
            setBackground(NAVY_DARK);

            Random r = new Random(11);
            for (int i = 0; i < ps.length; i++) {
                Particle p = new Particle();
                p.x = r.nextFloat();
                p.y = r.nextFloat();
                p.vx = (r.nextFloat() - .5f) * 0.0007f;
                p.vy = (r.nextFloat() - .5f) * 0.0007f;
                ps[i] = p;
            }
            timer = new Timer(16, e -> tick());
            MouseAdapter m = new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { mouse = e.getPoint(); }
                @Override public void mouseExited(MouseEvent e) { mouse = null; }
            };
            addMouseMotionListener(m);
            addMouseListener(m);
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                    t0 = System.nanoTime();
                    introT = 0;
                    animate(2300, LINEAR, v -> introT = v, null);
                }
            });
        }

        @Override
        public void addNotify() {
            super.addNotify();
            t0 = System.nanoTime();
            introT = 0;
            timer.start();
        }

        @Override
        public void removeNotify() {
            timer.stop();
            super.removeNotify();
        }

        private void tick() {
            time = (System.nanoTime() - t0) / 1e9f;
            for (Particle p : ps) {
                p.x += p.vx;
                p.y += p.vy;
                if (p.x < 0 || p.x > 1) p.vx = -p.vx;
                if (p.y < 0 || p.y > 1) p.vy = -p.vy;
            }
            repaint();
            Toolkit.getDefaultToolkit().sync();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), h = getHeight();
            float cx = w / 2f;

            // --- background
            if (bg != null) {
                double zoom = 1.04 + 0.03 * Math.sin(time * 0.15);
                double s = Math.max((double) w / bg.getWidth(), (double) h / bg.getHeight()) * zoom;
                AffineTransform at = new AffineTransform();
                at.translate((w - bg.getWidth() * s) / 2, (h - bg.getHeight() * s) / 2);
                at.scale(s, s);
                g2.drawImage(bg, at, null);
                g2.setPaint(new GradientPaint(0, 0, new Color(5, 12, 60, 120), 0, h, new Color(8, 20, 100, 70)));
                g2.fillRect(0, 0, w, h);
            } else {
                g2.setPaint(new GradientPaint(0, 0, new Color(0x0B1B6B), w, h, new Color(0x040A2E)));
                g2.fillRect(0, 0, w, h);
            }

            // --- constellation mesh USTP
            float maxD = Math.max(120f, w * 0.2f);
            g2.setStroke(new BasicStroke(1f));
            for (int i = 0; i < ps.length; i++) {
                float ax = ps[i].x * w, ay = ps[i].y * h;
                for (int j = i + 1; j < ps.length; j++) {
                    float dx = ax - ps[j].x * w, dy = ay - ps[j].y * h;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    if (d < maxD) {
                        g2.setColor(new Color(255, 204, 18, (int) (95 * (1 - d / maxD))));
                        g2.drawLine((int) ax, (int) ay, (int) (ps[j].x * w), (int) (ps[j].y * h));
                    }
                }
                if (mouse != null) {
                    float dx = ax - mouse.x, dy = ay - mouse.y;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    if (d < maxD * 1.4f) {
                        g2.setColor(new Color(255, 230, 120, (int) (170 * (1 - d / (maxD * 1.4f)))));
                        g2.drawLine((int) ax, (int) ay, mouse.x, mouse.y);
                    }
                }
                g2.setColor(new Color(255, 255, 255, 150));
                g2.fill(new Ellipse2D.Float(ax - 2, ay - 2, 4, 4));
            }

            // --- waves
            wave(g2, w, h, h * 0.875f, 15, w * 1.1f, -time * 0.6f + 1f,
                    new Color(255, 204, 18, 38), new Color(255, 204, 18, 90));
            wave(g2, w, h, h * 0.915f, 10, w * 0.8f, time * 0.8f,
                    new Color(8, 16, 70, 235), new Color(255, 204, 18, 210));

            // --- logo
            withIntro(g2, 0, gg -> {
                if (logo != null) {
                    float lh = clamp(h * 0.2f, 90, 150);
                    float lw = logo.getWidth() * lh / logo.getHeight();
                    gg.drawImage(logo, (int) (cx - lw / 2), (int) (h * 0.05f), (int) lw, (int) lh, null);
                } else {
                    gg.setFont(SERIF.deriveFont(Font.BOLD, 60f));
                    gg.setColor(GOLD);
                    centered(gg, "USTP", cx, h * 0.09f + 56);
                    gg.setFont(FONT.deriveFont(Font.PLAIN, 11f));
                    gg.setColor(new Color(255, 255, 255, 190));
                    centered(gg, "UNIVERSITY OF SCIENCE AND TECHNOLOGY OF SOUTHERN PHILIPPINES", cx, h * 0.09f + 78);
                }
            });

            // --- university name
            withIntro(g2, 1, gg -> {
                gg.setFont(FONT.deriveFont(Font.BOLD, clamp(w * 0.027f, 12, 19)));
                gg.setColor(Color.WHITE);
                float y = h * 0.325f;
                float lh = gg.getFontMetrics().getHeight() * 1.15f;
                shadowed(gg, "UNIVERSITY OF SCIENCE AND TECHNOLOGY", cx, y);
                shadowed(gg, "OF SOUTHERN PHILIPPINES", cx, y + lh);
                shadowed(gg, "JASAAN", cx, y + lh * 2);
                gg.setColor(GOLD);
                gg.fill(new RoundRectangle2D.Float(cx - 26, y + lh * 2 + 14, 52, 3, 3, 3));
            });

            // --- title
            withIntro(g2, 2, gg -> {
                float size = clamp(w * 0.068f, 30, 60);
                gg.setFont(FONT.deriveFont(Font.BOLD, size));
                FontMetrics fm = gg.getFontMetrics();
                String a = "EVENT ", b = "MANAGEMENT";
                float total = fm.stringWidth(a) + fm.stringWidth(b);
                float x = cx - total / 2f, y = h * 0.53f;
                gg.setColor(new Color(0, 0, 0, 110));
                gg.drawString(a + b, x + 2, y + 2);
                gg.setColor(GOLD);
                gg.drawString(a, x, y);
                gg.setColor(Color.WHITE);
                gg.drawString(b, x + fm.stringWidth(a), y);
                shadowed(gg, "SYSTEM", cx, y + size * 1.08f);
            });

            // --- steps with cycling highlight
            withIntro(g2, 3, gg -> {
                gg.setFont(FONT.deriveFont(Font.ITALIC, clamp(w * 0.034f, 15, 22)));
                FontMetrics fm = gg.getFontMetrics();
                int gap = (int) (w * 0.065f);
                float total = gap * (STEPS.length - 1);
                for (String s : STEPS) total += fm.stringWidth(s);
                float x = cx - total / 2f, y = h * 0.735f;

                float ms = time * 1000f;
                int active = ((int) (ms / 1100f)) % STEPS.length;
                float frac = (ms % 1100f) / 1100f;
                for (int i = 0; i < STEPS.length; i++) {
                    float pulse = i == active ? (float) Math.sin(Math.PI * frac) : 0f;
                    int sw = fm.stringWidth(STEPS[i]);
                    gg.setColor(lerp(new Color(255, 255, 255, 205), GOLD, pulse));
                    gg.drawString(STEPS[i], x, y - pulse * 3f);
                    if (pulse > 0.01f) {
                        gg.setColor(alpha(GOLD, (int) (255 * pulse)));
                        float bw = sw * pulse;
                        gg.fill(new RoundRectangle2D.Float(x + (sw - bw) / 2f, y + 7 - pulse * 3f, bw, 2.5f, 2, 2));
                    }
                    if (i < STEPS.length - 1) {
                        gg.setColor(new Color(255, 204, 18, 120));
                        gg.fill(new Ellipse2D.Float(x + sw + gap / 2f - 2, y - fm.getAscent() / 2f - 2, 4, 4));
                    }
                    x += sw + gap;
                }
            });

            // --- footer
            g2.setFont(FONT.deriveFont(Font.PLAIN, 11f));
            g2.setColor(new Color(255, 255, 255, 150));
            centered(g2, "\u00A9 2026 USTP Jasaan  \u2022  Event Management System", cx, h - 16);
            g2.dispose();
        }

        private void withIntro(Graphics2D g2, int idx, Consumer<Graphics2D> painter) {
            float p = (float) EASE_OUT.applyAsDouble(clamp((introT - idx * 0.12f) / 0.45f, 0f, 1f));
            Graphics2D g = (Graphics2D) g2.create();
            g.translate(0, (1 - p) * 28);
            g.setComposite(AlphaComposite.SrcOver.derive(clamp(p, 0f, 1f)));
            painter.accept(g);
            g.dispose();
        }

        private static void centered(Graphics2D g, String s, float cx, float y) {
            g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2f, y);
        }

        private static void shadowed(Graphics2D g, String s, float cx, float y) {
            Color c = g.getColor();
            g.setColor(new Color(0, 0, 0, 110));
            centered(g, s, cx + 1.5f, y + 1.5f);
            g.setColor(c);
            centered(g, s, cx, y);
        }

        private static void wave(Graphics2D g, int w, int h, float baseY, float amp, float len,
                                 float phase, Color fill, Color line) {
            Path2D top = new Path2D.Float();
            for (int x = 0; x <= w; x += 6) {
                float y = baseY + amp * (float) Math.sin(x * 2 * Math.PI / len + phase);
                if (x == 0) top.moveTo(x, y);
                else top.lineTo(x, y);
            }
            Path2D area = new Path2D.Float(top);
            area.lineTo(w, h);
            area.lineTo(0, h);
            area.closePath();
            g.setColor(fill);
            g.fill(area);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(line);
            g.draw(top);
        }
    }

    // =====================================================================
    /** Standalone preview (not needed when you use apply(this) from your own JFrame).
     * @param args */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame();
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            apply(f);
            f.setVisible(true);
        });
    }
}