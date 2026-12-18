package forms;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static forms.StudentEventRegistrationCardFrame1.*;
import static forms.AdminUi.*;

/**
 * Animated "Approved Event" screen for the ADMIN role.
 *
 * Built on StudentEventRegistrationCardFrame1 (colours, animate(...), Tween, Logo, SideButton,
 * RoundedField, Floaty) and AdminUi (admin sidebar/header/title/combo), so it matches the student
 * screen. Keep those two files in the "forms" package.
 *
 * Animations: white curtain fade, sidebar buttons slide in, header drops in with a gold shimmer,
 * title bar grows, filter row and table float up, rows cascade in whenever a filter changes.
 */
public class AdminApprovedEventFrame extends JFrame {

    // ------------------------------------------------------------------- data
    private static final String ANY_PROGRAM = "Any Program";
    private static final String ALL_PROGRAMS = "All Programs"; // events open to everyone
    private static final String[] PROGRAMS = {ANY_PROGRAM, "BSIT", "BSNAME", "BSTCM", "BSESM", "BSMET"};
    private static final String[] COLS = {"EventName", "Date & Time", "Venue", "Program", "Attendees", "Status"};
    private static final int COL_DATE = 1, COL_PROGRAM = 3, COL_STATUS = 5;
    /** Same date style as the student screen (MM/dd/yyyy). Time text after the date is ignored when filtering. */
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("M/d/yyyy");

    // No hard-coded sample events. The list remains empty until database records are loaded.
    private final List<String[]> events = new ArrayList<>();

    // ------------------------------------------------------------- components
    private final AdminSidebar sidebar = new AdminSidebar(2);
    private final AdminHeader header = new AdminHeader("ADMIN");
    private final TitleBlock title = new TitleBlock("Approved Event", "All approved events by the School Admin.");
    private final FlatCombo programBox = new FlatCombo(PROGRAMS, 230);
    private final RoundedField dateField = new RoundedField() {
        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (getText().isEmpty() && !isFocusOwner()) {
                Graphics2D g = g2(g0);
                g.setFont(getFont());
                g.setColor(new Color(170, 170, 170));
                FontMetrics fm = g.getFontMetrics();
                g.drawString("mm/dd/yyyy to mm/dd/yyyy", 8, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g.dispose();
            }
        }
    };
    private final RoundedField searchField = new RoundedField();
    private final Floaty filterRow = new Floaty(new GridBagLayout());
    private final Floaty tableBox = new Floaty(new BorderLayout());
    private final Curtain curtain = new Curtain();
    private final DefaultTableModel model;
    private final JTable table;
    private float[] rowProgress = new float[0];
    private int rowGen = 0;
    private int hoverRow = -1;
    private boolean introPlayed = false;

    // ============================================================ constructor
    public AdminApprovedEventFrame() {
        super("Event Management System - Admin | Approved Events");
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
                    String s = "No events found.";
                    g2d.drawString(s, (getWidth() - fm.stringWidth(s)) / 2, 40);
                    g2d.dispose();
                }
            }
        };
        setupTable();
        dateField.setToolTipText("One date or a range, e.g. 12/14/2026 or 12/12/2026 to 12/20/2026");
        programBox.setSelectedItem(ANY_PROGRAM);

        buildUI();
        wireEvents();
        loadApprovedEvents(false);

        setGlassPane(curtain);
        curtain.setVisible(true);
        filterRow.intro = 0;
        tableBox.intro = 0;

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

        // filter row: Program [combo]  Date Range [field]  Search [field]
        filterRow.setOpaque(false);
        filterRow.setBorder(new EmptyBorder(12, 0, 14, 0));
        filterRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        dateField.setPreferredSize(new Dimension(158, 30));
        searchField.setPreferredSize(new Dimension(210, 30));
        programBox.setPreferredSize(new Dimension(230, 30));

        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 0, 6);
        c.gridx = 0; c.weightx = 0; filterRow.add(boldLabel("Program:"), c);
        c.gridx = 1; c.weightx = 1; c.insets = new Insets(0, 0, 0, 32); filterRow.add(programBox, c);
        c.gridx = 2; c.weightx = 0; c.insets = new Insets(0, 0, 0, 6); filterRow.add(boldLabel("Date Range:"), c);
        c.gridx = 3; c.weightx = 1; c.insets = new Insets(0, 0, 0, 32); filterRow.add(dateField, c);
        c.gridx = 4; c.weightx = 0; c.insets = new Insets(0, 0, 0, 6); filterRow.add(boldLabel("Search:"), c);
        c.gridx = 5; c.weightx = 1; c.insets = new Insets(0, 0, 0, 0); filterRow.add(searchField, c);
        filterRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        top.add(filterRow);
        body.add(top, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(new Color(200, 200, 200)));
        sp.getViewport().setBackground(Color.WHITE);
        tableBox.setOpaque(false);
        tableBox.add(sp, BorderLayout.CENTER);
        body.add(tableBox, BorderLayout.CENTER);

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

        int[] widths = {200, 150, 170, 100, 80, 90};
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
        programBox.addActionListener(e -> applyFilter(true));
        DocumentListener dl = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(true); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(true); }
            @Override public void changedUpdate(DocumentEvent e) { }
        };
        dateField.getDocument().addDocumentListener(dl);
        searchField.getDocument().addDocumentListener(dl);
        sidebar.setNavListener(this::onNavigate);
    }

    /** Hook: receives "STUDENT", "MANAGER", "EVENTS_APPROVED" or "LOGOUT". Connect these to your other frames. */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    /** Load real data (e.g. from your database). Each row needs the same 6 columns as COLS. */
    public void setEvents(List<String[]> rows) {
        events.clear();
        events.addAll(rows);
        applyFilter(true);
    }

    /** Reads the Date Range field. Returns {start, end}, or null when empty or invalid (invalid turns the text red). */
    private LocalDate[] dateRange() {
        String s = dateField.getText().trim();
        dateField.setForeground(new Color(20, 20, 20));
        if (s.isEmpty()) return null;
        try {
            String[] p = s.split("\\s+to\\s+");
            LocalDate a = LocalDate.parse(p[0].trim(), DATE_FMT);
            LocalDate b = p.length > 1 ? LocalDate.parse(p[1].trim(), DATE_FMT) : a;
            if (b.isBefore(a)) { LocalDate x = a; a = b; b = x; }
            return new LocalDate[]{a, b};
        } catch (Exception ex) {
            dateField.setForeground(new Color(200, 30, 30));
            return null;
        }
    }

    private void loadApprovedEvents(boolean animate) {
        try {
            DefaultTableModel db=DB.adminApprovedEvents(); events.clear();
            for(int i=0;i<db.getRowCount();i++) {
                String id=String.valueOf(db.getValueAt(i,0));
                String name=String.valueOf(db.getValueAt(i,1)); String program="ALL".equalsIgnoreCase(String.valueOf(db.getValueAt(i,2)))?ALL_PROGRAMS:String.valueOf(db.getValueAt(i,2));
                String date=String.valueOf(db.getValueAt(i,3));
                try { java.time.LocalDateTime dt=java.time.LocalDateTime.parse(date.replace(' ','T')); date=dt.format(DateTimeFormatter.ofPattern("M/d/yyyy h:mm a")); } catch(Exception ignored) { }
                String venue=String.valueOf(db.getValueAt(i,4)); String attendees=String.valueOf(db.getValueAt(i,6));
                events.add(new String[]{name,date,venue,program,attendees,"Approved",id});
            }
            applyFilter(animate);
        } catch(Exception ex) { DB.error(ex); }
    }

    private void applyFilter(boolean animate) {
        String prog = (String) programBox.getSelectedItem();
        String q = searchField.getText().trim().toLowerCase();
        LocalDate[] range = dateRange();

        model.setRowCount(0);
        for (String[] ev : events) {
            // an event for "All Programs" is shown under every program
            if (!ANY_PROGRAM.equals(prog) && !ev[COL_PROGRAM].equals(prog) && !ev[COL_PROGRAM].equals(ALL_PROGRAMS)) continue;
            if (range != null && !inRange(ev[COL_DATE], range)) continue;
            if (!q.isEmpty() && !matches(ev, q)) continue;
            model.addRow(ev);
        }
        if (animate) playRows(0);
        else rowProgress = new float[model.getRowCount()]; // hidden until the intro plays
    }

    private static boolean inRange(String dateText, LocalDate[] range) {
        try {
            LocalDate d = LocalDate.parse(dateText.trim().split("\\s+")[0], DATE_FMT);
            return !d.isBefore(range[0]) && !d.isAfter(range[1]);
        } catch (Exception ex) {
            return true; // unreadable date: don't hide the row
        }
    }

    private static boolean matches(String[] row, String q) {
        for (String f : row) if (f.toLowerCase().contains(q)) return true;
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
        later(900, () -> playRows(0));
    }

    // ================================================================= table
    private static boolean centered(int col) {
        return col == COL_PROGRAM || col == 4 || col == COL_STATUS;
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
                String s = v.toString();
                text = s.equals("Ongoing") ? new Color(20, 140, 40)
                        : s.equals("Completed") ? new Color(120, 120, 120)
                        : new Color(30, 80, 170);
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
        SwingUtilities.invokeLater(() -> new AdminApprovedEventFrame().setVisible(true));
    }
}