package forms;

import forms.LoginFrame1.AnimatedPanel;
import forms.LoginFrame1.BrandPanel;
import forms.LoginFrame1.GoldButton;
import forms.LoginFrame1.Tween;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.sql.SQLIntegrityConstraintViolationException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import static forms.LoginFrame1.*;

/**
 * USTP Event Management System - animated registration design (matches LoginFrame1).
 *
 * USAGE - in your existing RegisterFrame constructor:
 *
 *     public RegisterFrame() {
 *         initComponents();
 *         RegisterFrame1.apply(this);   // replaces wireRegistration() + setLocationRelativeTo(null)
 *     }
 *
 * Registration (DB.registerStudent), Back / Reset and navigation to LoginFrame are already wired in.
 * Override with setOnBack / setOnRegistered only if you need to.
 *
 * Requires LoginFrame1 in the same package (it reuses its animated left panel, button and helpers).
 */
public class RegisterFrame1 {

    // ------------------------------------------------------------------ assets
    private static final String BACKGROUND_IMAGE = "/images/FINAL BG.png";
    private static final String LOGO_IMAGE = "/images/Ustp final big logo.png";

    private static final String[] SEX = {"MALE", "FEMALE"};
    private static final String[] PROGRAMS = {"BSIT", "BSNAME", "BSTCM", "BSMET", "BSESM"};
    private static final String[] SECTIONS = {"1A", "1B", "1C", "2A", "2B", "2C", "3A", "3B", "3C", "4A", "4B", "4C"};

    // ------------------------------------------------------------ public hooks
    private Runnable onBack;
    private Runnable onRegistered;

    /** Applies the animated registration design to the given frame (call after initComponents()).
     * @param frame
     * @return  */
    public static RegisterFrame1 apply(JFrame frame) {
        return new RegisterFrame1(frame);
    }

    /** Called when BACK is clicked (default: opens LoginFrame and closes this frame).
     * @param r */
    public void setOnBack(Runnable r) { this.onBack = r; }
    /** Called after a successful registration (default: opens LoginFrame and closes this frame).
     * @param r */
    public void setOnRegistered(Runnable r) { this.onRegistered = r; }

    // ------------------------------------------------------------ UI references
    private final JFrame frame;
    private final BrandPanel brand;
    private FormHolder holder;
    private Row errorRow;
    private final List<Row> introRows = new ArrayList<>();
    private JLabel errorLabel;
    private GoldButton registerBtn;
    private OutlineButton resetBtn;
    private boolean busy;

    private JTextField idIn, firstIn, middleIn, lastIn, extIn, ageIn, bdIn, addrIn;
    private JPasswordField pwIn, pw2In;
    private RField idF, firstF, middleF, lastF, extF, ageF, bdF, addrF, pwF, pw2F;
    private RField[] allFields;
    private RCombo sexC, programC, sectionC;

    private RegisterFrame1(JFrame frame) {
        this.frame = frame;
        frame.setTitle("Event Management System - Register");

        JPanel root = new JPanel(new GridBagLayout());
        brand = new BrandPanel(load(BACKGROUND_IMAGE), load(LOGO_IMAGE));
        brand.setLayout(null);
        BackButton back = new BackButton();
        back.addActionListener(e -> goBack());
        back.setBounds(18, 16, 96, 34);
        brand.add(back);

        JPanel right = buildRightPanel();
        brand.setPreferredSize(new Dimension(10, 10));
        right.setPreferredSize(new Dimension(10, 10));

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridy = 0;
        c.gridx = 0;
        c.weightx = 0.40;
        root.add(brand, c);
        c.gridx = 1;
        c.weightx = 0.60;
        root.add(right, c);

        frame.setContentPane(root);
        frame.setSize(1180, 720);
        frame.setMinimumSize(new Dimension(980, 640));
        frame.setLocationRelativeTo(null);
        frame.getRootPane().setDefaultButton(registerBtn);
        frame.revalidate();
        frame.repaint();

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
        RightBg panel = new RightBg();

        holder = new FormHolder();
        holder.setLayout(new BoxLayout(holder, BoxLayout.Y_AXIS));
        holder.setBorder(new EmptyBorder(10, 36, 10, 36));

        // inputs
        idIn = new JTextField();
        limitDigits(idIn, 10);
        firstIn = new JTextField();
        middleIn = new JTextField();
        lastIn = new JTextField();
        extIn = new JTextField();
        ageIn = new JTextField();
        limitDigits(ageIn, 3);
        bdIn = new JTextField();
        addrIn = new JTextField();
        pwIn = new JPasswordField();
        pw2In = new JPasswordField();

        idF = new RField(idIn, "School ID (e.g. 2025300058)", false);
        firstF = new RField(firstIn, "Enter your firstname", false);
        middleF = new RField(middleIn, "Enter your middlename", false);
        lastF = new RField(lastIn, "Enter your lastname", false);
        extF = new RField(extIn, "e.g. JR., SR.", false);
        ageF = new RField(ageIn, "Enter your age", false);
        bdF = new RField(bdIn, "MM/DD/YYYY", false);
        addrF = new RField(addrIn, "Enter your address", false);
        pwF = new RField(pwIn, "Enter your password", true);
        pw2F = new RField(pw2In, "Re-enter your password", true);
        pwF.setOnReveal(pw2F::setReveal);   // one eye toggles both (replaces the old "Show Password" checkbox)
        pw2F.setOnReveal(pwF::setReveal);
        allFields = new RField[]{idF, firstF, middleF, lastF, extF, ageF, bdF, addrF, pwF, pw2F};
        for (RField f : allFields) f.onChange(() -> { if (!busy) hideError(); });

        sexC = new RCombo(SEX);
        programC = new RCombo(PROGRAMS);
        sectionC = new RCombo(SECTIONS);

        // header + banner
        introRows.add(new Row(8, new TitleHeader()));
        introRows.add(new Row(14, new Banner()));

        // form rows
        introRows.add(new Row(6, pair(cell("School ID", idF), cell("Password", pwF))));
        introRows.add(new Row(6, pair(cell("Firstname", firstF), cell("Check Password", pw2F))));
        introRows.add(new Row(6, pair(cell("Middle Name", middleF), cell("Last Name", lastF))));
        introRows.add(new Row(6, pair(cell("Ext. (JR, SR, etc.)", extF), cell("Birthdate", bdF))));
        introRows.add(new Row(6, pair(cell("Age", ageF), cell("Sex", sexC))));
        introRows.add(new Row(6, cell("Address", addrF)));
        introRows.add(new Row(6, pair(cell("Program", programC), cell("Section", sectionC))));

        // error message (hidden until needed)
        errorLabel = new JLabel(" ");
        errorLabel.setFont(FONT.deriveFont(Font.PLAIN, 12.5f));
        errorLabel.setForeground(ERROR_RED);
        errorRow = new Row(4, errorLabel);
        errorRow.alpha = 0f;

        // buttons
        resetBtn = new OutlineButton("Reset");
        resetBtn.addActionListener(e -> resetForm());
        registerBtn = new GoldButton("Register Account");
        registerBtn.addActionListener(e -> attemptRegister());
        JPanel btns = new JPanel(new GridLayout(1, 2, 14, 0));
        btns.setOpaque(false);
        btns.add(resetBtn);
        btns.add(registerBtn);
        introRows.add(new Row(0, btns));

        // assemble (errorRow sits just before the buttons row)
        holder.add(glue());
        for (int i = 0; i < introRows.size(); i++) {
            if (i == introRows.size() - 1) holder.add(errorRow);
            holder.add(introRows.get(i));
        }
        holder.add(glue());
        for (Row r : introRows) r.alpha = 0f;

        JScrollPane sp = new JScrollPane(holder,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        panel.add(sp, BorderLayout.CENTER);
        return panel;
    }

    private static JComponent glue() {
        JComponent g = (JComponent) Box.createVerticalGlue();
        g.setAlignmentX(Component.LEFT_ALIGNMENT);
        return g;
    }

    private JPanel pair(JComponent left, JComponent right) {
        JPanel p = new JPanel(new GridLayout(1, 2, 18, 0));
        p.setOpaque(false);
        p.add(left);
        p.add(right);
        return p;
    }

    private JPanel cell(String label, JComponent comp) {
        JPanel c = new JPanel();
        c.setOpaque(false);
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        JLabel l = new JLabel(label);
        l.setFont(FONT.deriveFont(Font.BOLD, 12.5f));
        l.setForeground(NAVY);
        l.setBorder(new EmptyBorder(0, 2, 4, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        comp.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.add(l);
        c.add(comp);
        return c;
    }

    // ---------------------------------------------------------- intro animation
    private void playIntro() {
        for (int i = 0; i < introRows.size(); i++) {
            Row r = introRows.get(i);
            Timer delay = new Timer(150 + i * 70, e -> animate(600, EASE_OUT, v -> {
                r.alpha = v;
                r.offsetY = Math.round((1 - v) * 14);
                r.repaint();
            }, null));
            delay.setRepeats(false);
            delay.start();
        }
    }

    // ------------------------------------------------------------ register logic
    private void attemptRegister() {
        if (busy) return;
        final String id = idIn.getText().trim();
        final String first = firstIn.getText().trim();
        final String middle = middleIn.getText().trim();
        final String last = lastIn.getText().trim();
        final String ext = extIn.getText().trim();
        final String ageText = ageIn.getText().trim();
        final String bd = bdIn.getText().trim();
        final String address = addrIn.getText().trim();
        final String pw = new String(pwIn.getPassword());
        final String confirm = new String(pw2In.getPassword());

        if (!id.matches("\\d{10}")) {
            fail("School ID must contain exactly 10 digits.", idF);
            return;
        }

        List<RField> missing = new ArrayList<>();
        if (first.isEmpty()) missing.add(firstF);
        if (last.isEmpty()) missing.add(lastF);
        if (ageText.isEmpty()) missing.add(ageF);
        if (bd.isEmpty()) missing.add(bdF);
        if (address.isEmpty()) missing.add(addrF);
        if (pw.isEmpty()) missing.add(pwF);
        if (!missing.isEmpty()) {
            fail("Please complete all required fields.", missing.toArray(new RField[0]));
            return;
        }

        if (!pw.equals(confirm)) {
            fail("Passwords do not match.", pwF, pw2F);
            return;
        }

        final int age;
        try {
            age = Integer.parseInt(ageText);
        } catch (NumberFormatException ex) {
            fail("Age must be a valid number.", ageF);
            return;
        }
        if (age < 15 || age > 100) {
            fail("Age must be between 15 and 100.", ageF);
            return;
        }

        final String date;
        try {
            SimpleDateFormat in = new SimpleDateFormat("MM/dd/yyyy");
            in.setLenient(false);
            date = new SimpleDateFormat("yyyy-MM-dd").format(in.parse(bd));
        } catch (ParseException ex) {
            fail("Birthdate must use MM/DD/YYYY.", bdF);
            return;
        }

        final String sex = String.valueOf(sexC.box.getSelectedItem());
        final String program = String.valueOf(programC.box.getSelectedItem());
        final String section = String.valueOf(sectionC.box.getSelectedItem());

        busy = true;
        hideError();
        registerBtn.setLoading(true);

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                long t0 = System.nanoTime();
                DB.registerStudent(id, pw, first, last, middle, ext, age, date, sex, address, program, section);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                if (ms < 500) Thread.sleep(500 - ms); // keep the spinner visible briefly
                return null;
            }

            @Override
            protected void done() {
                registerBtn.setLoading(false);
                busy = false;
                try {
                    get();
                    registrationSucceeded();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    fail("Registration was interrupted.");
                } catch (ExecutionException ex) {
                    Throwable t = ex.getCause() != null ? ex.getCause() : ex;
                    if (t instanceof SQLIntegrityConstraintViolationException) {
                        fail("This School ID is already registered.", idF);
                    } else {
                        String m = String.valueOf(t.getMessage());
                        if (m.length() > 70) m = m.substring(0, 70) + "...";
                        fail("Registration failed: " + m);
                    }
                }
            }
        }.execute();
    }

    private void registrationSucceeded() {
        registerBtn.showSuccess();
        Timer t = new Timer(900, e -> {
            JOptionPane.showMessageDialog(frame,
                    "Registration successful. You can now log in using your School ID and password.");
            animate(400, LINEAR, v -> {
                holder.alpha = 1f - v;
                holder.repaint();
            }, this::goToLogin);
        });
        t.setRepeats(false);
        t.start();
    }

    private void goToLogin() {
        if (onRegistered != null) onRegistered.run();
        else openLogin();
    }

    private void goBack() {
        if (onBack != null) onBack.run();
        else openLogin();
    }

    /** Opens the animated login screen (LoginFrame1) in a fresh window and closes this one. */
    private void openLogin() {
        JFrame login = new JFrame();
        login.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        LoginFrame1.apply(login);
        login.setVisible(true);
        frame.dispose();
    }

    private void resetForm() {
        if (busy) return;
        for (RField f : allFields) f.clear();
        sexC.box.setSelectedIndex(0);
        programC.box.setSelectedIndex(0);
        sectionC.box.setSelectedIndex(0);
        hideError();
        registerBtn.reset();
        idF.focusInput();
    }

    private void fail(String message, RField... fields) {
        showError(message);
        for (RField f : fields) f.setError(true);
        shake();
        if (fields.length > 0) {
            fields[0].focusInput();
            fields[0].scrollRectToVisible(new Rectangle(0, -24, fields[0].getWidth(), fields[0].getHeight() + 48));
        }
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
            holder.offsetX = (int) Math.round(Math.sin(v * Math.PI * 7) * (1 - v) * 12);
            holder.repaint();
        }, () -> {
            holder.offsetX = 0;
            holder.repaint();
        });
    }

    // =====================================================================
    //  HELPERS
    // =====================================================================

    /** Restricts a text field to digits only, with a max length. */
    static void limitDigits(JTextComponent c, int max) {
        ((AbstractDocument) c.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int off, String s, AttributeSet a) throws BadLocationException {
                replace(fb, off, 0, s, a);
            }

            @Override
            public void replace(FilterBypass fb, int off, int len, String s, AttributeSet a) throws BadLocationException {
                if (s == null) {
                    super.replace(fb, off, len, s, a);
                    return;
                }
                String digits = s.replaceAll("\\D", "");
                int room = max - (fb.getDocument().getLength() - len);
                if (room <= 0) return;
                if (digits.length() > room) digits = digits.substring(0, room);
                if (!digits.isEmpty() || s.isEmpty()) super.replace(fb, off, len, digits, a);
            }
        });
    }

    /** Shared rounded box with animated focus / error glow. */
    static void paintBox(Graphics2D g2, int w, int h, float f, float er) {
        RoundRectangle2D box = new RoundRectangle2D.Float(4, 4, w - 8, h - 8, 14, 14);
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
    }

    // =====================================================================
    //  Row : an animated, fixed-height row of the form
    // =====================================================================
    static final class Row extends AnimatedPanel {
        Row(int bottomPad, JComponent... comps) {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(0, 0, Math.max(bottomPad, 4), 0));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            for (JComponent c : comps) {
                c.setAlignmentX(Component.LEFT_ALIGNMENT);
                add(c);
            }
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    // =====================================================================
    //  FormHolder : scrollable content (fills the viewport width, centres vertically)
    // =====================================================================
    static final class FormHolder extends AnimatedPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(48, r.height - 48); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport vp && vp.getHeight() > getPreferredSize().height;
        }
    }

    // =====================================================================
    //  RightBg : white background + soft decoration
    // =====================================================================
    static final class RightBg extends JPanel {
        RightBg() {
            super(new BorderLayout());
            setOpaque(true);
            setBackground(Color.WHITE);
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
    //  TitleHeader : "Create Your Account" with a breathing gold bar
    // =====================================================================
    static final class TitleHeader extends JComponent {
        private float t;
        private final Timer timer = new Timer(33, e -> {
            t += 0.08f;
            repaint();
        });

        TitleHeader() {
            setPreferredSize(new Dimension(420, 58));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        }

        @Override public void addNotify() { super.addNotify(); timer.start(); }
        @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            float bh = 46 + 4 * (float) Math.sin(t);
            float by = (58 - bh) / 2f;
            g2.setPaint(new GradientPaint(0, by, GOLD_LIGHT, 0, by + bh, GOLD_DARK));
            g2.fill(new RoundRectangle2D.Float(0, by, 5, bh, 5, 5));

            g2.setFont(SERIF.deriveFont(Font.BOLD, 30f));
            g2.setColor(NAVY);
            g2.drawString("Create Your Account", 18, 33);
            g2.setFont(FONT.deriveFont(Font.PLAIN, 13f));
            g2.setColor(MUTED);
            g2.drawString("Join the USTP JASAAN Event Management System", 19, 52);
            g2.dispose();
        }
    }

    // =====================================================================
    //  Banner : navy "Registration Form" bar with a light sweep
    // =====================================================================
    static final class Banner extends JComponent {
        private float phase;
        private final Timer timer = new Timer(33, e -> {
            phase += 0.009f;
            if (phase > 1.5f) phase = 0f;
            repaint();
        });

        Banner() {
            setPreferredSize(new Dimension(420, 38));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        }

        @Override public void addNotify() { super.addNotify(); timer.start(); }
        @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, w, h, 14, 14);
            g2.setPaint(new GradientPaint(0, 0, NAVY, w, 0, new Color(0x1A2A9A)));
            g2.fill(shape);

            Shape old = g2.getClip();
            g2.clip(shape);
            float sx = (phase - 0.25f) * (w + 200) - 100;
            g2.setPaint(new LinearGradientPaint(sx, 0, sx + 140, 0,
                    new float[]{0f, 0.5f, 1f},
                    new Color[]{alpha(Color.WHITE, 0), alpha(Color.WHITE, 48), alpha(Color.WHITE, 0)}));
            g2.fillRect(0, 0, w, h);
            g2.setPaint(GOLD);
            g2.fillRect(0, h - 3, w, 3);
            g2.setClip(old);

            drawUserPlus(g2, 16, h / 2f - 1);
            g2.setFont(SERIF.deriveFont(Font.BOLD, 17f));
            g2.setColor(Color.WHITE);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString("Registration Form", 52, (h - fm.getHeight()) / 2f + fm.getAscent() - 1);
            g2.dispose();
        }

        private static void drawUserPlus(Graphics2D g, float x, float cy) {
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Float(x + 4, cy - 9, 9, 9));
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Arc2D.Float(x, cy + 2, 17, 14, 0, 180, Arc2D.OPEN));
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Float(x + 19, cy + 5, x + 27, cy + 5));
            g.draw(new Line2D.Float(x + 23, cy + 1, x + 23, cy + 9));
        }
    }

    // =====================================================================
    //  RField : rounded input with animated focus glow (+ optional eye toggle)
    // =====================================================================
    static final class RField extends JPanel {
        private final JTextComponent input;
        private final boolean eye;
        private final String hint;
        private final Tween focus, error;
        private boolean revealed;
        private char echo;
        private Consumer<Boolean> onReveal;

        RField(JTextComponent input, String hint, boolean eye) {
            super(new BorderLayout());
            this.input = input;
            this.eye = eye;
            this.hint = hint;
            setOpaque(false);
            setBorder(new EmptyBorder(4, 4 + 12, 4, 4 + (eye ? 42 : 12)));

            input.setOpaque(false);
            input.setBorder(null);
            input.setFont(FONT.deriveFont(Font.PLAIN, 14f));
            input.setForeground(INK);
            input.setCaretColor(NAVY);
            input.setSelectionColor(new Color(0xFFE58A));
            input.setSelectedTextColor(INK);
            if (input instanceof JPasswordField pf) echo = pf.getEchoChar();
            add(input, BorderLayout.CENTER);

            focus = new Tween(0, 0.22f, this::repaint);
            error = new Tween(0, 0.25f, this::repaint);

            input.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { focus.to(1); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { focus.to(0); }
            });
            onTextChange(input, () -> {
                error.to(0);
                repaint();
            });

            MouseAdapter ma = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (eye && eyeRect().contains(e.getPoint())) toggleReveal();
                    else input.requestFocusInWindow();
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    boolean onEye = eye && eyeRect().contains(e.getPoint());
                    setCursor(Cursor.getPredefinedCursor(onEye ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }

        void setError(boolean e) { error.to(e ? 1 : 0); }
        void focusInput() { input.requestFocusInWindow(); }
        void onChange(Runnable r) { onTextChange(input, r); }
        void setOnReveal(Consumer<Boolean> c) { this.onReveal = c; }

        void clear() {
            input.setText("");
            error.to(0);
            if (eye) setReveal(false);
        }

        void setReveal(boolean r) {
            revealed = r;
            if (input instanceof JPasswordField pf) pf.setEchoChar(r ? (char) 0 : echo);
            repaint();
        }

        private void toggleReveal() {
            setReveal(!revealed);
            if (onReveal != null) onReveal.accept(revealed);
        }

        private Rectangle eyeRect() {
            return new Rectangle(getWidth() - 4 - 42, 4, 42, getHeight() - 8);
        }

        @Override public Dimension getPreferredSize() { return new Dimension(220, 42); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 42); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), h = getHeight();
            float f = focus.get(), er = error.get();
            paintBox(g2, w, h, f, er);

            if (eye) {
                drawEye(g2, w - 4 - 32, h / 2f, lerp(new Color(0x9CA3AF), NAVY, f),
                        lerp(FIELD_BG, Color.WHITE, f), !revealed);
            }

            if (input.getDocument().getLength() == 0) {
                g2.setFont(input.getFont());
                g2.setColor(new Color(0xA0A6B3));
                FontMetrics fm = g2.getFontMetrics();
                int y = input.getY() + (input.getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(hint, input.getX() + input.getInsets().left, y);
            }
            g2.dispose();
        }

        private static void drawEye(Graphics2D g, float x, float cy, Color c, Color bg, boolean slashed) {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(x, cy);
            p.quadTo(x + 11, cy - 12, x + 22, cy);
            p.quadTo(x + 11, cy + 12, x, cy);
            g.draw(p);
            g.fill(new Ellipse2D.Float(x + 7.5f, cy - 3.5f, 7, 7));
            if (slashed) {
                g.setColor(bg);
                g.setStroke(new BasicStroke(4.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine((int) x + 3, (int) cy + 9, (int) x + 19, (int) cy - 9);
                g.setColor(c);
                g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine((int) x + 3, (int) cy + 9, (int) x + 19, (int) cy - 9);
            }
        }
    }

    // =====================================================================
    //  RCombo : rounded drop-down matching RField
    // =====================================================================
    static final class RCombo extends JPanel {
        final JComboBox<String> box;
        private final Tween focus;

        RCombo(String[] items) {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(new EmptyBorder(4, 4 + 12, 4, 4));

            box = new JComboBox<>(items);
            box.setUI(new BasicComboBoxUI() {
                @Override
                protected JButton createArrowButton() {
                    JButton b = new JButton();
                    b.setOpaque(false);
                    b.setContentAreaFilled(false);
                    b.setBorderPainted(false);
                    b.setFocusPainted(false);
                    b.setBorder(null);
                    return b;
                }

                @Override
                public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) { }

                @Override
                public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
                    @SuppressWarnings("unchecked")
                    ListCellRenderer<Object> r = (ListCellRenderer<Object>) comboBox.getRenderer();
                    Component c = r.getListCellRendererComponent(listBox, comboBox.getSelectedItem(), -1, false, false);
                    currentValuePane.paintComponent(g, c, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, false);
                }
            });
            box.setOpaque(false);
            box.setBorder(null);
            box.setFont(FONT.deriveFont(Font.PLAIN, 14f));
            box.setForeground(INK);
            box.setBackground(Color.WHITE);
            box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            box.setRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                              boolean sel, boolean foc) {
                    JLabel c = (JLabel) super.getListCellRendererComponent(list, value, index, sel, foc);
                    c.setBorder(new EmptyBorder(6, index < 0 ? 0 : 10, 6, 10));
                    c.setFont(FONT.deriveFont(Font.PLAIN, 14f));
                    c.setForeground(INK);
                    c.setOpaque(index >= 0);
                    c.setBackground(sel ? new Color(0xFFF1BF) : Color.WHITE);
                    return c;
                }
            });
            add(box, BorderLayout.CENTER);

            focus = new Tween(0, 0.22f, this::repaint);
            box.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { focus.to(1); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { focus.to(0); }
            });
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    box.requestFocusInWindow();
                    box.setPopupVisible(!box.isPopupVisible());
                }
            });
        }

        @Override public Dimension getPreferredSize() { return new Dimension(220, 42); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 42); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), h = getHeight();
            float f = focus.get();
            paintBox(g2, w, h, f, 0f);

            float cx = w - 4 - 18, cy = h / 2f;
            g2.setColor(lerp(new Color(0x9CA3AF), NAVY, f));
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(cx - 5, cy - 2);
            p.lineTo(cx, cy + 3);
            p.lineTo(cx + 5, cy - 2);
            g2.draw(p);
            g2.dispose();
        }
    }

    // =====================================================================
    //  OutlineButton : white "Reset" button (same size / motion as GoldButton)
    // =====================================================================
    static final class OutlineButton extends JButton {
        private final Tween hover, press;

        OutlineButton(String text) {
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

        @Override public Dimension getPreferredSize() { return new Dimension(200, 58); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 58); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), bh = getHeight() - 8;
            float hv = hover.get(), pr = press.get();

            g2.translate(w / 2.0, bh / 2.0);
            double sc = 1 - 0.025 * pr;
            g2.scale(sc, sc);
            g2.translate(-w / 2.0 + 1, -bh / 2.0 - 1.5 * hv + 1);
            int bw = w - 2;

            for (int i = 0; i < 4; i++) {
                g2.setColor(alpha(NAVY, (int) ((10 + 22 * hv) / (i + 1))));
                g2.fill(new RoundRectangle2D.Float(3 - i, 4 + i * 1.6f, bw - 6 + 2 * i, bh - 2, 18 + i, 18 + i));
            }
            RoundRectangle2D r = new RoundRectangle2D.Float(0, 0, bw, bh - 2, 16, 16);
            g2.setColor(lerp(Color.WHITE, FIELD_BG, hv));
            g2.fill(r);
            g2.setColor(lerp(BORDER, NAVY, hv));
            g2.setStroke(new BasicStroke(1.6f));
            g2.draw(r);

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            String label = getText();
            g2.setColor(NAVY);
            g2.drawString(label, (bw - fm.stringWidth(label)) / 2f, (bh - 2 - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    // =====================================================================
    //  BackButton : gold pill on the left panel
    // =====================================================================
    static final class BackButton extends JButton {
        private final Tween hover;

        BackButton() {
            super("CANCEL");
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(FONT.deriveFont(Font.BOLD, 12f));
            hover = new Tween(0, 0.25f, this::repaint);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover.to(1); }
                @Override public void mouseExited(MouseEvent e) { hover.to(0); }
            });
        }

        @Override public Dimension getPreferredSize() { return new Dimension(96, 34); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = quality(g);
            int w = getWidth(), h = getHeight();
            float hv = hover.get();
            RoundRectangle2D pill = new RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h);
            g2.setPaint(new GradientPaint(0, 0, lerp(GOLD, GOLD_LIGHT, hv), 0, h, lerp(GOLD_DARK, GOLD, hv)));
            g2.fill(pill);
            g2.setColor(new Color(255, 255, 255, 90));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(pill);

            // chevron slides left on hover
            float cx = 22 - 3 * hv, cy = h / 2f;
            g2.setColor(NAVY);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(cx + 4, cy - 5);
            p.lineTo(cx - 1, cy);
            p.lineTo(cx + 4, cy + 5);
            g2.draw(p);

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), 34 - 2 * hv, (h - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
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