package forms;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

import static forms.StudentEventRegistrationCardFrame1.*;
import static forms.AdminUi.*;

/**
 * Animated "Registered Student" screen for the ADMIN role.
 *
 * Built on StudentEventRegistrationCardFrame1 (colours, animate(...), Tween, Logo, SideButton,
 * RoundedField, TextLinkButton, FlatButton, Floaty) and AdminUi (admin sidebar/header/title/combo),
 * so it matches the student screen. Keep those two files in the "forms" package.
 *
 * Animations: white curtain fade, sidebar buttons slide in, header drops in with a gold shimmer,
 * title bar grows, filter row / table / buttons float up, table rows cascade in whenever the filters
 * or search change, hover/press effects on every button.
 */
public class AdminRegisteredStudentFrame extends JFrame {

    // ------------------------------------------------------------------- data
    private static final String ANY_PROGRAM = "All Programs";
    private static final String ANY_SECTION = "All Sections";
    private static final String[] PROGRAMS = {ANY_PROGRAM, "BSIT", "BSNAME", "BSTCM", "BSESM", "BSMET"};
    private static final String[] SECTIONS = {ANY_SECTION, "1st Year", "2nd Year", "3rd Year", "4th Year", "1A", "1B", "1C", "2A", "2B", "2C", "3A", "3B", "3C", "4A", "4B", "4C"};

    private static final int COL_ID = 0, COL_FIRST = 1, COL_LAST = 2, COL_SECTION = 9, COL_PROGRAM = 10, COL_STATUS = 11;
    private static final String ACTIVE = "Active", DISABLED = "Disabled";
    private static final String[] COLS = {"StudentID", "FirstName", "LastName", "MiddleName", "Ext.", "Age",
            "BirthDate", "Sex", "Address", "Section", "Program", "Status"};

    // Student rows are loaded from MySQL; no sample accounts are inserted into the screen.
    private final List<String[]> students = new ArrayList<>();
    private final List<String[]> visible = new ArrayList<>();

    // ------------------------------------------------------------- components
    private final AdminSidebar sidebar = new AdminSidebar(0);
    private final AdminHeader header = new AdminHeader("ADMIN");
    private final TitleBlock title = new TitleBlock("Registered Student", "All registered students from different programs.");
    private final FlatCombo programBox = new FlatCombo(PROGRAMS, 178);
    private final FlatCombo sectionBox = new FlatCombo(SECTIONS, 100);
    private final RoundedField searchField = new RoundedField();
    private final TextLinkButton searchBtn = new TextLinkButton("Search");
    private final FlatButton btnReset = new FlatButton("RESET PASSWORD", GOLD, GOLD_HOVER, NAVY, NAVY);
    private final FlatButton btnDisable = new FlatButton("Disable", RED, RED_HOVER, Color.WHITE, NAVY);
    private final FlatButton btnEnable = new FlatButton("Enable", GREEN, GREEN_HOVER, Color.WHITE, NAVY);
    private final Floaty filterRow = new Floaty(new BorderLayout());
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
    public AdminRegisteredStudentFrame() {
        super("Event Management System - Admin | Registered Students");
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
                    String s = "No students found.";
                    g2d.drawString(s, (getWidth() - fm.stringWidth(s)) / 2, 40);
                    g2d.dispose();
                }
            }
        };
        setupTable();
        searchField.setPreferredSize(new Dimension(265, 24));
        programBox.setSelectedItem(ANY_PROGRAM);
        sectionBox.setSelectedItem(ANY_SECTION);

        buildUI();
        wireEvents();
        loadStudents(false);

        setGlassPane(curtain);
        curtain.setVisible(true);
        filterRow.intro = 0;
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

        // title + filter row
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(title);

        filterRow.setOpaque(false);
        filterRow.setBorder(new EmptyBorder(12, 0, 10, 0));
        filterRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel leftGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftGroup.setOpaque(false);
        leftGroup.add(boldLabel("Program"));
        leftGroup.add(programBox);
        leftGroup.add(Box.createHorizontalStrut(10));
        leftGroup.add(boldLabel("Section"));
        leftGroup.add(sectionBox);

        JPanel rightGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightGroup.setOpaque(false);
        rightGroup.add(searchField);
        rightGroup.add(searchBtn);

        filterRow.add(leftGroup, BorderLayout.WEST);
        filterRow.add(rightGroup, BorderLayout.EAST);
        top.add(filterRow);
        body.add(top, BorderLayout.NORTH);

        // table
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(new Color(200, 200, 200)));
        sp.getViewport().setBackground(Color.WHITE);
        tableBox.setOpaque(false);
        tableBox.add(sp, BorderLayout.CENTER);
        body.add(tableBox, BorderLayout.CENTER);

        // bottom buttons
        bottomRow.setOpaque(false);
        bottomRow.setBorder(new EmptyBorder(8, 0, 0, 0));
        btnReset.setPreferredSize(new Dimension(143, 26));
        btnDisable.setPreferredSize(new Dimension(106, 26));
        btnEnable.setPreferredSize(new Dimension(106, 26));
        bottomRow.add(btnReset, BorderLayout.WEST);
        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBtns.setOpaque(false);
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

        int[] widths = {85, 80, 80, 80, 40, 40, 85, 55, 130, 60, 65, 70};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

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
        programBox.addActionListener(e -> loadStudents(true));
        sectionBox.addActionListener(e -> loadStudents(true));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { loadStudents(true); }
            @Override public void removeUpdate(DocumentEvent e) { loadStudents(true); }
            @Override public void changedUpdate(DocumentEvent e) { }
        });
        searchBtn.addActionListener(e -> loadStudents(true));
        btnReset.addActionListener(e -> resetPassword());
        btnDisable.addActionListener(e -> changeStatus(DISABLED));
        btnEnable.addActionListener(e -> changeStatus(ACTIVE));
        sidebar.setNavListener(this::onNavigate);
    }

    /** Hook: receives "STUDENT", "MANAGER", "EVENTS_APPROVED" or "LOGOUT". Connect these to your other frames. */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    /** Hook: called after an account is enabled/disabled in the table. Save it to your database here. */
    protected void onStatusChanged(String[] student) {
        try { DB.setEnabled("Student", DB.scalar("SELECT id FROM Student WHERE student_id=?", student[COL_ID]), ACTIVE.equals(student[COL_STATUS])); }
        catch (Exception ex) { DB.error(ex); loadStudents(false); }
    }

    /** Hook: called after the admin confirms a password reset. Do the real reset in your database here. */
    protected void onResetPassword(String[] student) {
        try { int id=DB.scalar("SELECT id FROM Student WHERE student_id=?", student[COL_ID]); DB.resetStudentPassword(id, student[COL_ID]); }
        catch (Exception ex) { DB.error(ex); }
    }

    /** Load real data (e.g. from your database). Each row needs the same 12 columns as COLS. */
    public void setStudents(List<String[]> rows) {
        students.clear();
        students.addAll(rows);
        applyFilter(true);
    }

    private void loadStudents(boolean animate) {
        try {
            DefaultTableModel db = DB.adminStudents(String.valueOf(programBox.getSelectedItem()), String.valueOf(sectionBox.getSelectedItem()), searchField.getText());
            students.clear();
            for (int i=0;i<db.getRowCount();i++) { String[] row=new String[db.getColumnCount()]; for(int j=0;j<row.length;j++) row[j]=String.valueOf(db.getValueAt(i,j)); students.add(row); }
            applyFilter(animate);
        } catch (Exception ex) { DB.error(ex); }
    }

    private void applyFilter(boolean animate) {
        String prog = (String) programBox.getSelectedItem();
        String sec = (String) sectionBox.getSelectedItem();
        String q = searchField.getText().trim().toLowerCase();

        model.setRowCount(0);
        visible.clear();
        for (String[] s : students) {
            if (!ANY_PROGRAM.equals(prog) && !s[COL_PROGRAM].equals(prog)) continue;
            if (!ANY_SECTION.equals(sec)) {
                boolean year=sec.equals("1st Year")||sec.equals("2nd Year")||sec.equals("3rd Year")||sec.equals("4th Year");
                if(year ? !s[COL_SECTION].startsWith(sec.substring(0,1)) : !s[COL_SECTION].equals(sec)) continue;
            }
            if (!q.isEmpty() && !matches(s, q)) continue;
            visible.add(s);
            model.addRow(s);
        }
        if (animate) playRows(0);
        else rowProgress = new float[model.getRowCount()]; // hidden until the intro plays
    }

    private static boolean matches(String[] s, String q) {
        for (String f : s) if (f.toLowerCase().contains(q)) return true;
        return false;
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

    private String[] selectedStudent() {
        int r = table.getSelectedRow();
        if (r < 0 || r >= visible.size()) {
            JOptionPane.showMessageDialog(this, "Select a student in the table first.", "No student selected",
                    JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return visible.get(r);
    }

    private void changeStatus(String newStatus) {
        String[] s = selectedStudent();
        if (s == null) return;
        if (s[COL_STATUS].equals(newStatus)) {
            JOptionPane.showMessageDialog(this, s[COL_FIRST] + " " + s[COL_LAST] + " is already " + newStatus.toLowerCase() + ".",
                    "Status", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String verb = newStatus.equals(DISABLED) ? "Disable" : "Enable";
        int ok = JOptionPane.showConfirmDialog(this,
                verb + " the account of " + s[COL_FIRST] + " " + s[COL_LAST] + " (" + s[COL_ID] + ")?",
                verb + " account", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        int row = table.getSelectedRow();
        s[COL_STATUS] = newStatus;
        model.setValueAt(newStatus, row, COL_STATUS);
        onStatusChanged(s);
    }

    private void resetPassword() {
        String[] s = selectedStudent();
        if (s == null) return;
        int ok = JOptionPane.showConfirmDialog(this,
                "Reset the password of " + s[COL_FIRST] + " " + s[COL_LAST] + " (" + s[COL_ID] + ")?",
                "Reset password", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        onResetPassword(s);
        JOptionPane.showMessageDialog(this, "Password reset requested for " + s[COL_ID] + ".",
                "Reset password", JOptionPane.INFORMATION_MESSAGE);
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
        animate(650, 500, p -> { filterRow.intro = (float) easeOut(p); filterRow.repaint(); },
                () -> { filterRow.intro = 1f; filterRow.repaint(); });
        animate(650, 600, p -> { tableBox.intro = (float) easeOut(p); tableBox.repaint(); },
                () -> { tableBox.intro = 1f; tableBox.repaint(); });
        animate(650, 750, p -> { bottomRow.intro = (float) easeOut(p); bottomRow.repaint(); },
                () -> { bottomRow.intro = 1f; bottomRow.repaint(); });
        later(900, () -> playRows(0));
    }

    // ================================================================= table
    private static boolean centered(int col) {
        return col == 4 || col == 5 || col == 7 || col == COL_SECTION || col == COL_PROGRAM || col == COL_STATUS;
    }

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
            setHorizontalAlignment(centered(col) ? CENTER : LEFT);
            setToolTipText(v == null || v.toString().isEmpty() ? null : v.toString());
            return this;
        }
    }

    // ================================================================== main
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AdminRegisteredStudentFrame().setVisible(true));
    }
}