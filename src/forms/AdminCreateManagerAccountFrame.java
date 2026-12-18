package forms;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import static forms.StudentEventRegistrationCardFrame1.*;
import static forms.AdminUi.*;

/**
 * Animated "Create Manager Account" screen for the ADMIN role.
 *
 * Built on StudentEventRegistrationCardFrame1 (colours, animate(...), Tween, Logo, SideButton,
 * FlatButton, Floaty) and AdminUi (admin sidebar/header/title/combo). Keep those files in the
 * "forms" package.
 *
 * SECURITY NOTE: this screen never keeps or shows the typed password. The table's Password column
 * shows dots only, and the password is handed to onCreateAccount(...) once, then wiped from memory.
 * In onCreateAccount, store a salted hash (BCrypt / PBKDF2), never the plain password.
 */
public class AdminCreateManagerAccountFrame extends JFrame {

    // ------------------------------------------------------------------- data
    private static final String[] PROGRAMS = {"BSIT", "BSNAME", "BSTCM", "BSESM", "BSMET", "Registrar", "Guidance", "Student Affairs", "Library", "Other"};
    private static final String[] COLS = {"EmailAddress", "Password", "Program", "Status"};
    private static final int COL_EMAIL = 0, COL_PASSWORD = 1, COL_PROGRAM = 2, COL_STATUS = 3;
    private static final String ACTIVE = "Active", DISABLED = "Disabled";
    private static final String MASK = "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022";
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final int MIN_PASSWORD = 8;

    /** Live manager accounts loaded from MySQL. */
    private final List<String[]> managers = new ArrayList<>();

    // ------------------------------------------------------------- components
    private final AdminSidebar sidebar = new AdminSidebar(1);
    private final AdminHeader header = new AdminHeader("ADMIN");
    private final TitleBlock title = new TitleBlock("Create Manager Account", "Create manager account from different programs.");
    private final RoundedField emailField = new RoundedField();
    private final PasswordField passField = new PasswordField();
    private final FlatCombo programBox = new FlatCombo(PROGRAMS, 183);
    private final FlatButton btnCreate = new FlatButton("Create Account", GOLD, GOLD_HOVER, NAVY, NAVY);
    private final FlatButton btnDisable = new FlatButton("Disable", RED, RED_HOVER, Color.WHITE, NAVY);
    private final FlatButton btnEnable = new FlatButton("Enable", GREEN, GREEN_HOVER, Color.WHITE, NAVY);
    private final FlatButton btnChangePassword = new FlatButton("Change Password", GOLD, GOLD_HOVER, NAVY, NAVY);
    private final Floaty formRow = new Floaty(new GridBagLayout());
    private final Floaty tableBox = new Floaty(new BorderLayout());
    private final Floaty bottomRow = new Floaty(new BorderLayout());
    private final Curtain curtain = new Curtain();
    private final DefaultTableModel model;
    private final JTable table;
    private float[] rowProgress = new float[0];
    private int rowGen = 0;
    private int hoverRow = -1;
    private boolean introPlayed = false;

    // ============================================================ constructor
    public AdminCreateManagerAccountFrame() {
        super("Event Management System - Admin | Create Manager Account");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 560));

        model = new DefaultTableModel(COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getRowCount() == 0) {
                    Graphics2D g2d = g2(g);
                    g2d.setFont(new Font(SANS, Font.PLAIN, 12));
                    g2d.setColor(new Color(160, 160, 160));
                    FontMetrics fm = g2d.getFontMetrics();
                    String s = "No manager accounts yet.";
                    g2d.drawString(s, (getWidth() - fm.stringWidth(s)) / 2, 40);
                    g2d.dispose();
                }
            }
        };
        setupTable();

        buildUI();
        wireEvents();
        loadManagers();

        setGlassPane(curtain);
        curtain.setVisible(true);
        formRow.intro = 0;
        tableBox.intro = 0;
        bottomRow.intro = 0;

        pack();
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) { playIntro(); }
        });
            setExtendedState(MAXIMIZED_BOTH);
    }

    // ============================================================ UI building
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setPreferredSize(new Dimension(1038, 672));
        root.setBackground(PAGE_BG);
        root.add(sidebar, BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(PAGE_BG);
        main.add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(6, 6, 10, 8));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(title);

        // form row: labels on top, inputs below, button at the end
        formRow.setOpaque(false);
        formRow.setBorder(new EmptyBorder(8, 0, 14, 0));
        formRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        emailField.setPreferredSize(new Dimension(194, 28));
        passField.setPreferredSize(new Dimension(194, 28));
        programBox.setPreferredSize(new Dimension(183, 28));
        btnCreate.setPreferredSize(new Dimension(155, 28));

        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridy = 0;
        c.insets = new Insets(0, 0, 4, 38);
        c.gridx = 0; c.weightx = 1; formRow.add(boldLabel("Email Address:"), c);
        c.gridx = 1; c.weightx = 1; formRow.add(boldLabel("Password:"), c);
        c.gridx = 2; c.weightx = 0.9; formRow.add(boldLabel("Department/Program"), c);
        c.gridy = 1;
        c.insets = new Insets(0, 0, 0, 38);
        c.gridx = 0; c.weightx = 1; formRow.add(emailField, c);
        c.gridx = 1; c.weightx = 1; formRow.add(passField, c);
        c.gridx = 2; c.weightx = 0.9; formRow.add(programBox, c);
        c.gridx = 3; c.weightx = 0.8; c.insets = new Insets(0, 0, 0, 0); formRow.add(btnCreate, c);
        formRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        top.add(formRow);
        body.add(top, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(new Color(200, 200, 200)));
        sp.getViewport().setBackground(Color.WHITE);
        tableBox.setOpaque(false);
        tableBox.add(sp, BorderLayout.CENTER);
        body.add(tableBox, BorderLayout.CENTER);

        bottomRow.setOpaque(false);
        bottomRow.setBorder(new EmptyBorder(12, 0, 0, 0));
        btnDisable.setPreferredSize(new Dimension(106, 26));
        btnEnable.setPreferredSize(new Dimension(106, 26));
        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBtns.setOpaque(false);
        btnChangePassword.setPreferredSize(new Dimension(142, 26));
        rightBtns.add(btnChangePassword);
        rightBtns.add(btnDisable);
        rightBtns.add(btnEnable);
        bottomRow.add(rightBtns, BorderLayout.EAST);
        body.add(bottomRow, BorderLayout.SOUTH);

        main.add(body, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void setupTable() {
        table.setRowHeight(28);
        table.setFont(new Font(SANS, Font.PLAIN, 12));
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(232, 232, 232));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class, new RowRenderer());
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);

        JTableHeader th = table.getTableHeader();
        th.setReorderingAllowed(false);
        th.setDefaultRenderer(new TableHeaderRenderer());
        th.setPreferredSize(new Dimension(0, 26));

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
        emailField.addActionListener(e -> passField.requestFocusInWindow());
        passField.addActionListener(e -> createAccount());
        btnCreate.addActionListener(e -> createAccount());
        btnDisable.addActionListener(e -> changeStatus(DISABLED));
        btnEnable.addActionListener(e -> changeStatus(ACTIVE));
        btnChangePassword.addActionListener(e -> changeSelectedManagerPassword());
        sidebar.setNavListener(this::onNavigate);
    }

    /** Hook: receives "STUDENT", "CREATE_MANAGER", "EVENTS_APPROVED" or "LOGOUT". Connect these to your other frames. */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    /**
     * Hook: save the new manager account (hash the password first!). Return true when it was saved.
     * The password array is wiped right after this method returns.
     */
    protected boolean onCreateAccount(String email, char[] password, String program) {
        try { DB.createManager(email, new String(password), program); return true; }
        catch(Exception ex) { DB.error(ex); return false; }
    }

    /** Hook: called after an account is enabled/disabled. Save it to your database here. */
    protected void onStatusChanged(String[] manager) {
        try { DB.setManagerEnabled(manager[0], ACTIVE.equals(manager[2])); }
        catch(Exception ex) { DB.error(ex); }
    }

    /** Load real data (e.g. from your database). Each row is {email, program, status}. */
    public void setManagers(List<String[]> rows) {
        managers.clear();
        managers.addAll(rows);
        reload();
        playRows(0);
    }

    private void loadManagers() {
        try { DefaultTableModel db=DB.managerAccounts(); managers.clear(); for(int i=0;i<db.getRowCount();i++) managers.add(new String[]{String.valueOf(db.getValueAt(i,0)),String.valueOf(db.getValueAt(i,1)),String.valueOf(db.getValueAt(i,2))}); reload(); }
        catch(Exception ex){DB.error(ex);}
    }

    private void reload() {
        model.setRowCount(0);
        for (String[] m : managers) model.addRow(new Object[]{m[0], MASK, m[1], m[2]});
        rowProgress = new float[model.getRowCount()]; // hidden until playRows()
    }

    private boolean emailExists(String email) {
        for (String[] m : managers) if (m[0].equalsIgnoreCase(email)) return true;
        return false;
    }

    private void createAccount() {
        String email = emailField.getText().trim();
        char[] pw = passField.getPassword();
        String program = (String) programBox.getSelectedItem();

        String error = null;
        if (!EMAIL.matcher(email).matches()) error = "Enter a valid email address.";
        else if (pw.length < MIN_PASSWORD) error = "The password must be at least " + MIN_PASSWORD + " characters.";
        else if (emailExists(email)) error = "A manager account with this email already exists.";
        if (error != null) {
            Arrays.fill(pw, '\0');
            btnCreate.shake();
            JOptionPane.showMessageDialog(this, error, "Create account", JOptionPane.WARNING_MESSAGE);
            return;
        }

        boolean saved = onCreateAccount(email, pw, program);
        Arrays.fill(pw, '\0');
        if (!saved) {
            btnCreate.shake();
            JOptionPane.showMessageDialog(this, "The account could not be created.", "Create account",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        emailField.setText("");
        passField.setText("");
        loadManagers();

        // everything already visible, only the new row animates in
        Arrays.fill(rowProgress, 1f);
        final int last = model.getRowCount() - 1;
        rowProgress[last] = 0f;
        table.setRowSelectionInterval(last, last);
        table.scrollRectToVisible(table.getCellRect(last, 0, true));
        animate(450, 0, p -> {
            if (last < rowProgress.length) { rowProgress[last] = (float) easeOut(p); table.repaint(); }
        }, null);
        emailField.requestFocusInWindow();
    }

    /** Allows the administrator to set a new password for the selected manager account. */
    private void changeSelectedManagerPassword() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= managers.size()) {
            JOptionPane.showMessageDialog(this, "Select a manager account in the table first.",
                    "No account selected", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String email = managers.get(row)[0];
        PasswordChangeDialog dialog = new PasswordChangeDialog(this, email);
        dialog.setVisible(true);
        if (!dialog.isSaved()) return;
        char[] first = dialog.takePassword();
        try {
            DB.resetManagerPassword(email, new String(first));
            JOptionPane.showMessageDialog(this, "Password changed successfully for " + email + ".",
                    "Password updated", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            DB.error(ex);
        } finally {
            Arrays.fill(first, '\0');
            dialog.dispose();
        }
    }

    /** A custom, branded dialog that matches the existing navy-and-gold Admin interface. */
    private static final class PasswordChangeDialog extends JDialog {
        private final JPasswordField password = new JPasswordField(22);
        private final JPasswordField confirm = new JPasswordField(22);
        private final JLabel strength = new JLabel("Use at least 8 characters");
        private boolean saved;

        PasswordChangeDialog(JFrame owner, String email) {
            super(owner, "Change Manager Password", true);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            setUndecorated(true);
            setBackground(new Color(0, 0, 0, 0));

            JPanel shell = new JPanel(new BorderLayout(0, 0));
            shell.setBackground(Color.WHITE);
            shell.setBorder(new CompoundBorder(new LineBorder(new Color(218, 184, 92), 2, true),
                    new EmptyBorder(0, 0, 0, 0)));

            JPanel banner = new JPanel(new BorderLayout(12, 0));
            banner.setBackground(NAVY);
            banner.setBorder(new EmptyBorder(22, 26, 20, 26));
            JLabel emblem = new JLabel("🔒", SwingConstants.CENTER);
            emblem.setPreferredSize(new Dimension(48, 48));
            emblem.setOpaque(true);
            emblem.setBackground(new Color(255, 255, 255, 24));
            emblem.setForeground(GOLD);
            emblem.setFont(new Font(SANS, Font.BOLD, 23));
            emblem.setBorder(new LineBorder(new Color(255, 255, 255, 70), 1, true));
            JPanel heading = new JPanel();
            heading.setOpaque(false);
            heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
            JLabel title = new JLabel("Change Password");
            title.setForeground(Color.WHITE);
            title.setFont(new Font(SANS, Font.BOLD, 20));
            JLabel subtitle = new JLabel("Set a new secure password for this manager account");
            subtitle.setForeground(new Color(220, 226, 238));
            subtitle.setFont(new Font(SANS, Font.PLAIN, 11));
            heading.add(title);
            heading.add(Box.createVerticalStrut(5));
            heading.add(subtitle);
            banner.add(emblem, BorderLayout.WEST);
            banner.add(heading, BorderLayout.CENTER);

            JPanel content = new JPanel(new GridBagLayout());
            content.setBackground(Color.WHITE);
            content.setBorder(new EmptyBorder(22, 28, 12, 28));
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0; c.gridy = 0; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
            c.anchor = GridBagConstraints.WEST;
            JLabel account = new JLabel("MANAGER ACCOUNT");
            account.setFont(new Font(SANS, Font.BOLD, 10));
            account.setForeground(new Color(135, 140, 150));
            content.add(account, c);
            c.gridy++;
            JLabel emailLabel = new JLabel(email);
            emailLabel.setFont(new Font(SANS, Font.BOLD, 13));
            emailLabel.setForeground(NAVY);
            c.insets = new Insets(5, 0, 17, 0);
            content.add(emailLabel, c);
            c.insets = new Insets(0, 0, 6, 0); c.gridy++;
            content.add(fieldLabel("NEW PASSWORD"), c);
            c.gridy++;
            stylePassword(password);
            content.add(password, c);
            c.gridy++; c.insets = new Insets(5, 0, 14, 0);
            strength.setFont(new Font(SANS, Font.PLAIN, 10));
            strength.setForeground(new Color(130, 135, 145));
            content.add(strength, c);
            c.gridy++; c.insets = new Insets(0, 0, 6, 0);
            content.add(fieldLabel("CONFIRM NEW PASSWORD"), c);
            c.gridy++; c.insets = new Insets(0, 0, 0, 0);
            stylePassword(confirm);
            content.add(confirm, c);
            password.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                private void update() {
                    int n = password.getPassword().length;
                    if (n == 0) { strength.setText("Use at least 8 characters"); strength.setForeground(new Color(130,135,145)); }
                    else if (n < MIN_PASSWORD) { strength.setText("Password is too short • " + n + "/8"); strength.setForeground(new Color(190,75,65)); }
                    else { strength.setText("Password length looks good"); strength.setForeground(new Color(25,145,85)); }
                }
                public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
                public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
                public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
            });

            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            footer.setBackground(Color.WHITE);
            footer.setBorder(new EmptyBorder(12, 22, 22, 24));
            JButton cancel = dialogButton("Cancel", new Color(241, 243, 247), NAVY, new Color(225,228,234));
            JButton save = dialogButton("Save New Password", GOLD, NAVY, GOLD_HOVER);
            cancel.addActionListener(e -> dispose());
            save.addActionListener(e -> savePassword());
            confirm.addActionListener(e -> savePassword());
            footer.add(cancel);
            footer.add(save);

            shell.add(banner, BorderLayout.NORTH);
            shell.add(content, BorderLayout.CENTER);
            shell.add(footer, BorderLayout.SOUTH);
            setContentPane(shell);
            getRootPane().setDefaultButton(save);
            pack();
            setSize(510, getHeight());
            setLocationRelativeTo(owner);
        }

        private static JLabel fieldLabel(String text) {
            JLabel label = new JLabel(text);
            label.setFont(new Font(SANS, Font.BOLD, 10));
            label.setForeground(new Color(92, 98, 110));
            return label;
        }

        private static void stylePassword(JPasswordField field) {
            field.setFont(new Font(SANS, Font.PLAIN, 13));
            field.setForeground(NAVY);
            field.setCaretColor(NAVY);
            field.setBackground(new Color(249, 250, 252));
            field.setBorder(new CompoundBorder(new LineBorder(new Color(213, 217, 225), 1, true),
                    new EmptyBorder(10, 12, 10, 12)));
            field.setPreferredSize(new Dimension(440, 42));
        }

        private static JButton dialogButton(String text, Color bg, Color fg, Color hover) {
            JButton b = new JButton(text) {
                private boolean over;
                { addMouseListener(new MouseAdapter() {
                    public void mouseEntered(MouseEvent e) { over = true; repaint(); }
                    public void mouseExited(MouseEvent e) { over = false; repaint(); }
                }); }
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(over ? hover : bg);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            b.setFont(new Font(SANS, Font.BOLD, 11));
            b.setForeground(fg);
            b.setPreferredSize(new Dimension(text.startsWith("Save") ? 165 : 92, 38));
            b.setBorder(new EmptyBorder(8, 14, 8, 14));
            b.setContentAreaFilled(false);
            b.setFocusPainted(false);
            b.setOpaque(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            return b;
        }

        private void savePassword() {
            char[] first = password.getPassword();
            char[] second = confirm.getPassword();
            try {
                if (first.length < MIN_PASSWORD) {
                    JOptionPane.showMessageDialog(this, "The password must be at least " + MIN_PASSWORD + " characters.",
                            "Password too short", JOptionPane.WARNING_MESSAGE);
                    password.requestFocusInWindow();
                    return;
                }
                if (!Arrays.equals(first, second)) {
                    JOptionPane.showMessageDialog(this, "The passwords do not match. Please check both fields.",
                            "Password mismatch", JOptionPane.WARNING_MESSAGE);
                    confirm.requestFocusInWindow();
                    return;
                }
                saved = true;
                setVisible(false);
            } finally {
                Arrays.fill(first, '\0');
                Arrays.fill(second, '\0');
            }
        }

        boolean isSaved() { return saved; }
        char[] takePassword() { return password.getPassword(); }
    }

    private void changeStatus(String newStatus) {
        int row = table.getSelectedRow();
        if (row < 0 || row >= managers.size()) {
            JOptionPane.showMessageDialog(this, "Select a manager account in the table first.", "No account selected",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String[] m = managers.get(row);
        if (m[2].equals(newStatus)) {
            JOptionPane.showMessageDialog(this, m[0] + " is already " + newStatus.toLowerCase() + ".", "Status",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String verb = newStatus.equals(DISABLED) ? "Disable" : "Enable";
        int ok = JOptionPane.showConfirmDialog(this, verb + " the manager account " + m[0] + "?",
                verb + " account", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        m[2] = newStatus;
        model.setValueAt(newStatus, row, COL_STATUS);
        onStatusChanged(m);
    }

    private void playRows(int baseDelay) {
        final int gen = ++rowGen;
        int n = model.getRowCount();
        rowProgress = new float[n];
        for (int i = 0; i < n; i++) {
            final int row = i;
            animate(380, baseDelay + i * 55, p -> {
                if (gen != rowGen || row >= rowProgress.length) return;
                rowProgress[row] = (float) easeOut(p);
                table.repaint();
            }, null);
        }
    }

    // ============================================================ intro anim
    private void playIntro() {
        if (introPlayed) return;
        introPlayed = true;

        curtain.fadeOut();
        for (int i = 0; i < 4; i++) {
            final int k = i;
            animate(450, 150 + i * 90, p -> {
                sidebar.slide[k] = (float) easeOut(p);
                sidebar.doLayout();
                sidebar.repaint();
            }, null);
        }
        animate(600, 100, p -> { header.intro = (float) easeOut(p); header.repaint(); }, null);
        animate(600, 250, p -> { title.progress = (float) easeOut(p); title.repaint(); }, null);
        animate(650, 450, p -> { formRow.intro = (float) easeOut(p); formRow.repaint(); },
                () -> { formRow.intro = 1f; formRow.repaint(); });
        animate(650, 600, p -> { tableBox.intro = (float) easeOut(p); tableBox.repaint(); },
                () -> { tableBox.intro = 1f; tableBox.repaint(); });
        animate(650, 750, p -> { bottomRow.intro = (float) easeOut(p); bottomRow.repaint(); },
                () -> { bottomRow.intro = 1f; bottomRow.repaint(); });
        later(900, () -> playRows(0));
    }

    // ================================================================= table
    private class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, false, row, col);
            float p = row < rowProgress.length ? rowProgress[row] : 1f;
            Color base = row == hoverRow ? new Color(255, 247, 220)
                    : (row % 2 == 0 ? Color.WHITE : new Color(249, 249, 253));
            if (sel) base = new Color(255, 236, 170);
            Color text = new Color(35, 35, 35);
            setFont(table.getFont());
            if (col == COL_STATUS && v != null) {
                text = DISABLED.equals(v.toString()) ? new Color(200, 30, 30) : new Color(20, 140, 40);
                setFont(table.getFont().deriveFont(Font.BOLD));
            }
            setBackground(mix(Color.WHITE, base, p));
            setForeground(mix(Color.WHITE, text, p));
            setBorder(new EmptyBorder(0, 8 + Math.round((1 - p) * 36), 0, 8));
            setHorizontalAlignment(col == COL_EMAIL ? LEFT : CENTER);
            setToolTipText(col == COL_PASSWORD || v == null ? null : v.toString());
            return this;
        }
    }

    /** Password input styled like RoundedField (flat white box, gold focus ring). */
    static class PasswordField extends JPasswordField {
        final Tween focus = new Tween(this);

        PasswordField() {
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

    // ================================================================== main
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AdminCreateManagerAccountFrame().setVisible(true));
    }
}