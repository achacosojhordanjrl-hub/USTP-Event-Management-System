package forms;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.*;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Base64;
import java.util.List;

/**
 * Animated version of the USTP Jasaan "Submit a Report" student screen.
 *
 * Animations included:
 *  - Sidebar slide-in, header drop-in + gold shimmer, original USTP logo fade-in, growing gold accent bar
 *  - Every section (subtitle, labels, event picker, table, text box, button) fades/slides in one after another
 *  - "Anonymous" card: shield pops in with a pulsing ring, text fades up, megaphone sways and its
 *    sound lines pulse outward; the card "bursts" when a report is sent
 *  - Text box with animated gold focus ring, hint text and a live character counter
 *  - Send Report: validation shake + toast on errors, spinner -> green "Done" on success
 *  - New reports slide into the table with a gold highlight that fades out
 *
 * Registered-event choices and anonymous report submission are connected to MySQL.
 */
public class StudentReportFrame1 extends JFrame {

    // ------------------------------------------------------------------ theme
    static final Color NAVY = new Color(0, 0, 59);
    static final Color NAVY_HOVER = new Color(35, 35, 120);
    static final Color GOLD = new Color(240, 192, 48);
    static final Color CARD_YELLOW = new Color(255, 255, 204);
    static final int MAX_CHARS = 500;

    // ------------------------------------------------------------- components
    private final Sidebar sidebar = new Sidebar(3);
    private final HeaderPanel header = new HeaderPanel();
    private final AccentTitle pageTitle = new AccentTitle("Submit a Report", 34, 46);
    private final JComboBox<String> cbEvent = new JComboBox<>();
    private final Map<String,Integer> eventIds = new LinkedHashMap<>();
    private final Map<String,String> eventNamesByChoice = new LinkedHashMap<>();
    private final DefaultTableModel model;
    private final ReportTable table;
    private final List<RowState> rowStates = new ArrayList<>();
    private int hoverRow = -1;
    private final HintArea area = new HintArea("Write your report or complaint here.........");
    private final BoxPanel areaBox = new BoxPanel();
    private final JLabel counter = new JLabel("0 / " + MAX_CHARS);
    private final PillButton btnSend = new PillButton("Send Report", true, 141, 32);
    private final AnonCard anon = new AnonCard();
    private final Toast toast = new Toast();
    private final List<FadeRow> introRows = new ArrayList<>();
    private FadeRow rowArea;
    private boolean introPlayed = false;
    private int toastToken = 0;

    public StudentReportFrame1() {
        super("Event Management System - Student Report");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1043, 696);
        setMinimumSize(new Dimension(900, 620));
        setLocationRelativeTo(null);

        model = new DefaultTableModel(new String[]{"Event Name", "Report Message", "ManagerReply", "Status"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new ReportTable(model);
        setupTable();
        loadStudentReportData();
        buildUI();
        wireEvents();
        getLayeredPane().add(toast, JLayeredPane.POPUP_LAYER);
        toast.setVisible(false);

        new Timer(40, e -> {
            if (model.getRowCount() == 0) { table.phase += 0.08f; table.repaint(); }
        }).start();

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
        main.setBackground(Color.WHITE);
        main.add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(0, 0, 8, 0));

        // ---- title block
        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));
        titleBlock.setBorder(new EmptyBorder(8, 6, 4, 0));
        pageTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        titleBlock.add(pageTitle);
        FadeRow subtitle = new FadeRow(new BorderLayout());
        subtitle.setBorder(new EmptyBorder(6, 28, 0, 0));
        JLabel sub = new JLabel("Have a concern or feedback? Write a report anonymously and it will be sent to the Event Manager.");
        sub.setFont(new Font("SansSerif", Font.PLAIN, 11));
        sub.setForeground(NAVY);
        subtitle.add(sub, BorderLayout.CENTER);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        fixHeight(subtitle);
        titleBlock.add(subtitle);
        introRows.add(subtitle);
        body.add(titleBlock, BorderLayout.NORTH);

        // ---- centre: form (left) + anonymous card (right)
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.weightx = 1; c.weighty = 1; c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(4, 0, 0, 8);
        center.add(buildLeft(), c);
        c.gridx = 1; c.weightx = 0; c.fill = GridBagConstraints.NONE; c.anchor = GridBagConstraints.NORTH;
        c.insets = new Insets(14, 0, 0, 10);
        center.add(anon, c);
        body.add(center, BorderLayout.CENTER);

        main.add(body, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildLeft() {
        JPanel left = new JPanel(new BorderLayout());
        left.setOpaque(false);

        // north: labels + event picker
        JPanel north = new JPanel();
        north.setOpaque(false);
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        north.add(labelRow("Select Event:", 14));

        cbEvent.setBackground(Color.WHITE);
        cbEvent.setFont(new Font("SansSerif", Font.PLAIN, 12));
        cbEvent.setPreferredSize(new Dimension(100, 32));
        FadeRow comboRow = new FadeRow(new BorderLayout());
        comboRow.setBorder(new EmptyBorder(8, 28, 0, 10));
        comboRow.add(cbEvent, BorderLayout.CENTER);
        comboRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        fixHeight(comboRow);
        north.add(comboRow);
        introRows.add(comboRow);

        north.add(labelRow("Your Report:", 14));
        left.add(north, BorderLayout.NORTH);

        // centre: table
        FadeRow tableCard = new FadeRow(new BorderLayout());
        tableCard.slideFrom = 0;
        tableCard.setBorder(new EmptyBorder(8, 14, 10, 10));
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(new Color(200, 200, 200)));
        sp.getViewport().setBackground(Color.WHITE);
        tableCard.add(sp, BorderLayout.CENTER);
        left.add(tableCard, BorderLayout.CENTER);
        introRows.add(tableCard);

        // south: text box + send button
        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));

        JScrollPane areaScroll = new JScrollPane(area);
        areaScroll.setBorder(null);
        areaScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        areaBox.add(areaScroll, BorderLayout.CENTER);
        rowArea = new FadeRow(new BorderLayout());
        rowArea.setBorder(new EmptyBorder(0, 28, 0, 10));
        rowArea.add(areaBox, BorderLayout.CENTER);
        rowArea.setAlignmentX(Component.LEFT_ALIGNMENT);
        fixHeight(rowArea);
        south.add(rowArea);
        introRows.add(rowArea);

        counter.setFont(new Font("SansSerif", Font.PLAIN, 11));
        counter.setForeground(new Color(140, 140, 140));
        FadeRow rowSend = new FadeRow(new BorderLayout());
        rowSend.setBorder(new EmptyBorder(8, 28, 0, 10));
        rowSend.add(btnSend, BorderLayout.WEST);
        rowSend.add(counter, BorderLayout.EAST);
        rowSend.setAlignmentX(Component.LEFT_ALIGNMENT);
        fixHeight(rowSend);
        south.add(rowSend);
        introRows.add(rowSend);

        left.add(south, BorderLayout.SOUTH);
        return left;
    }

    private FadeRow labelRow(String text, int topGap) {
        FadeRow r = new FadeRow(new BorderLayout());
        r.setBorder(new EmptyBorder(topGap, 28, 0, 0));
        JLabel l = new JLabel(text);
        l.setFont(new Font("SansSerif", Font.BOLD, 13));
        l.setForeground(NAVY);
        r.add(l, BorderLayout.CENTER);
        r.setAlignmentX(Component.LEFT_ALIGNMENT);
        fixHeight(r);
        introRows.add(r);
        return r;
    }

    private static void fixHeight(JComponent c) {
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
    }

    private void setupTable() {
        table.setRowHeight(30);
        table.setFont(new Font("SansSerif", Font.PLAIN, 12));
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(232, 232, 232));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class, new RowRenderer());
        JTableHeader th = table.getTableHeader();
        th.setReorderingAllowed(false);
        th.setDefaultRenderer(new HeaderRenderer());
        th.setPreferredSize(new Dimension(0, 26));
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        TableColumnModel cm = table.getColumnModel();
        int[] widths = {125, 215, 135, 95};
        for (int i = 0; i < widths.length; i++) cm.getColumn(i).setPreferredWidth(widths[i]);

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
    private void loadStudentReportData() {
        cbEvent.removeAllItems(); eventIds.clear(); eventNamesByChoice.clear();
        if(Session.user==null || !Session.isRole("STUDENT")) return;
        try {
            DefaultTableModel choices=DB.studentReportEvents(Session.user.id);
            for(int i=0;i<choices.getRowCount();i++){String name=String.valueOf(choices.getValueAt(i,1));int id=Integer.parseInt(String.valueOf(choices.getValueAt(i,0)));String choice=name+" (#"+id+")";eventIds.put(choice,id);eventNamesByChoice.put(choice,name);cbEvent.addItem(choice);}
            DefaultTableModel existing=DB.studentReports(Session.user.id);
            for(int i=0;i<existing.getRowCount();i++) model.addRow(new Object[]{existing.getValueAt(i,0),existing.getValueAt(i,1),existing.getValueAt(i,3),String.valueOf(existing.getValueAt(i,4)).equalsIgnoreCase("REPLIED")?"Replied":"Pending"});
        } catch(Exception ex){DB.error(ex);}
    }

    private void wireEvents() {
        area.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { areaBox.focus.to(1f); }
            @Override public void focusLost(FocusEvent e) { areaBox.focus.to(0f); }
        });
        ((AbstractDocument) area.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override public void insertString(FilterBypass fb, int off, String s, AttributeSet a) throws BadLocationException {
                if (s == null) return;
                int room = MAX_CHARS - fb.getDocument().getLength();
                if (room <= 0) return;
                super.insertString(fb, off, s.length() > room ? s.substring(0, room) : s, a);
            }
            @Override public void replace(FilterBypass fb, int off, int len, String s, AttributeSet a) throws BadLocationException {
                if (s == null) { super.replace(fb, off, len, s, a); return; }
                int room = MAX_CHARS - (fb.getDocument().getLength() - len);
                if (room < 0) room = 0;
                super.replace(fb, off, len, s.length() > room ? s.substring(0, room) : s, a);
            }
        });
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateCounter(); }
            @Override public void removeUpdate(DocumentEvent e) { updateCounter(); }
            @Override public void changedUpdate(DocumentEvent e) { updateCounter(); }
        });
        btnSend.addActionListener(e -> sendReport());
        sidebar.setNavListener(this::onNavigate);
    }

    /** Hook: connect these to your other frames (Dashboard, Profile, Event & Registration, Login). */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    private void updateCounter() {
        int len = area.getText().length();
        counter.setText(len + " / " + MAX_CHARS);
        counter.setForeground(mix(new Color(140, 140, 140), new Color(190, 50, 50), (len / (float) MAX_CHARS - 0.8f) * 5f));
        area.repaint();
    }

    private void sendReport() {
        if (btnSend.busy || btnSend.ok) return;
        String msg = area.getText().trim();
        if (msg.length() < 10) {
            shake(rowArea);
            showToast(msg.isEmpty() ? "Please write your report first" : "Please write at least 10 characters", false);
            area.requestFocusInWindow();
            return;
        }
        final String eventChoice = String.valueOf(cbEvent.getSelectedItem());
        if(eventChoice==null || !eventIds.containsKey(eventChoice)){showToast("You must register for an approved event before submitting a report",false);return;}
        final String event=eventNamesByChoice.get(eventChoice);
        btnSend.play(() -> {
            try { DB.sendStudentReport(Session.user.id,eventIds.get(eventChoice),msg); }
            catch(Exception ex){ DB.error(ex); btnSend.resetState(); return; }
            insertReport(event, msg);
            area.setText("");
            anon.burst();
            showToast("Report sent anonymously", true);
        });
    }

    private void insertReport(String event, String msg) {
        RowState rs = new RowState();
        rs.p = 0f;
        rs.flash = 1f;
        rowStates.add(0, rs);
        model.insertRow(0, new Object[]{event, msg, "\u2014", "Pending"});
        animate(0, 450, t -> { rs.p = t; table.repaint(); },
                () -> animate(0, 1800, t -> { rs.flash = 1 - t; table.repaint(); }, null));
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

        int d = 400;
        for (FadeRow r : introRows) { fadeIn(r, d, 450); d += 90; }

        animate(450, 500, t -> { anon.intro = t; anon.repaint(); }, null);
        animate(700, 700, t -> { anon.shield = t; anon.repaint(); }, null);
        animate(950, 500, t -> { anon.text = t; anon.repaint(); }, null);
        animate(1150, 600, t -> { anon.mega = t; anon.repaint(); }, null);
    }

    static void fadeIn(FadeRow r, int delay, int dur) {
        animate(delay, dur, t -> { r.p = t; r.repaint(); }, null);
    }

    // ================================================================= table
    static class RowState { float p = 1f, flash = 0f; }

    static class ReportTable extends JTable {
        float phase;

        ReportTable(DefaultTableModel m) { super(m); }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (getRowCount() == 0) {
                Graphics2D g = g2(g0);
                g.setComposite(al(0.55f + 0.35f * (float) Math.sin(phase)));
                g.setColor(new Color(150, 150, 160));
                g.setFont(new Font("SansSerif", Font.ITALIC, 12));
                centerText(g, "No reports yet - your submitted reports will appear here.", getWidth(), getHeight());
                g.dispose();
            }
        }
    }

    private class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, false, row, col);
            RowState rs = row < rowStates.size() ? rowStates.get(row) : null;
            float p = rs == null ? 1f : rs.p;
            float fl = rs == null ? 0f : rs.flash;
            Color base = row == hoverRow ? new Color(255, 247, 220)
                    : (row % 2 == 0 ? Color.WHITE : new Color(249, 249, 253));
            if (sel) base = new Color(255, 236, 170);
            base = mix(base, new Color(255, 226, 120), fl);
            setBackground(mix(Color.WHITE, base, p));
            Color fg = new Color(35, 35, 35);
            setFont(t.getFont());
            if (col == 3 && v != null) {
                fg = "Replied".equals(v.toString()) ? new Color(30, 130, 60) : new Color(205, 120, 0);
                setFont(t.getFont().deriveFont(Font.BOLD));
            }
            setForeground(mix(Color.WHITE, fg, p));
            setBorder(new EmptyBorder(0, 8 + Math.round((1 - p) * 36), 0, 8));
            setHorizontalAlignment(col == 3 ? CENTER : LEFT);
            setToolTipText(v == null ? null : v.toString());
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
            setFont(new Font("SansSerif", Font.PLAIN, 12));
            setBorder(new MatteBorder(0, 0, 1, 1, new Color(215, 215, 215)));
            return this;
        }
    }

    // ============================================================ text input
    static class BoxPanel extends JPanel {
        final Tween focus = new Tween(this);

        BoxPanel() {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(new EmptyBorder(1, 1, 1, 1));
            setPreferredSize(new Dimension(100, 54));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.dispose();
        }

        @Override public void paint(Graphics g0) {
            super.paint(g0);
            Graphics2D g = g2(g0);
            g.setColor(mix(new Color(185, 185, 185), GOLD, focus.v));
            g.setStroke(new BasicStroke(1f + focus.v));
            g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            g.dispose();
        }
    }

    static class HintArea extends JTextArea {
        final String hint;

        HintArea(String hint) {
            this.hint = hint;
            setRows(3);
            setLineWrap(true);
            setWrapStyleWord(true);
            setFont(new Font("SansSerif", Font.PLAIN, 12));
            setBorder(new EmptyBorder(6, 6, 6, 6));
            setCaretColor(NAVY);
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (getText().isEmpty()) {
                Graphics2D g = g2(g0);
                g.setColor(new Color(150, 150, 150));
                g.setFont(getFont());
                FontMetrics fm = g.getFontMetrics();
                Insets in = getInsets();
                g.drawString(hint, in.left, in.top + fm.getAscent());
                g.dispose();
            }
        }
    }

    // ========================================================= anonymous card
    /** Yellow "Anonymous" card with the original shield + megaphone art, now animated. */
    static class AnonCard extends JComponent {
        static final BufferedImage SHIELD = dec(Assets.SHIELD), MEGA = dec(Assets.MEGA);
        static final BufferedImage[] TICKS = {dec(Assets.T0), dec(Assets.T1), dec(Assets.T2), dec(Assets.T3)};
        static final int[] TICK_Y = {144, 177, 208, 236};

        float intro, shield, text, mega, burst, phase;

        AnonCard() {
            Dimension d = new Dimension(278, 375);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
            new Timer(30, e -> { phase += 0.05f; repaint(); }).start();
        }

        void burst() {
            animate(0, 900, t -> { burst = t; repaint(); }, () -> { burst = 0; repaint(); });
        }

        static BufferedImage dec(String b64) {
            try {
                return ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(b64)));
            } catch (Exception e) {
                return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            }
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setComposite(al(intro));
            g.setColor(CARD_YELLOW);
            g.fillRect(0, 0, w, h);
            g.translate(Math.round((1 - intro) * 40) + (w - 278) / 2, 0);
            AffineTransform base = g.getTransform();

            // ---- shield with pulsing ring
            float cx = 148, cy = 31;
            float rp = (phase * 0.5f) % 1f;
            g.setStroke(new BasicStroke(2f));
            g.setColor(NAVY);
            g.setComposite(al(intro * shield * (1 - rp) * 0.3f));
            float r1 = 24 + rp * 26;
            g.drawOval(Math.round(cx - r1), Math.round(cy - r1), Math.round(r1 * 2), Math.round(r1 * 2));
            if (burst > 0f) {
                g.setComposite(al((1 - burst) * 0.6f));
                float r2 = 24 + burst * 70;
                g.drawOval(Math.round(cx - r2), Math.round(cy - r2), Math.round(r2 * 2), Math.round(r2 * 2));
            }
            float ss = (0.3f + 0.7f * shield + 0.18f * (float) Math.sin(Math.PI * shield))
                    * (1f + 0.03f * (float) Math.sin(phase * 1.6f))
                    * (1f + 0.25f * (float) Math.sin(Math.PI * burst));
            g.setComposite(al(intro * shield));
            g.translate(cx, cy);
            g.scale(ss, ss);
            g.drawImage(SHIELD, -SHIELD.getWidth() / 2, -SHIELD.getHeight() / 2, null);
            g.setTransform(base);

            // ---- text
            g.setComposite(al(intro * text));
            int ty = Math.round((1 - text) * 10);
            g.setColor(new Color(10, 10, 30));
            g.setFont(new Font("SansSerif", Font.BOLD, 17));
            drawCentered(g, "Anonymous", 148, 82 + ty);
            g.setColor(new Color(20, 20, 50));
            g.setFont(new Font("SansSerif", Font.PLAIN, 12));
            drawCentered(g, "Your Identity", 148, 105 + ty);
            drawCentered(g, "will be hidden.", 148, 127 + ty);

            // ---- megaphone: sway + shout
            float shout = Math.max(0f, (float) Math.sin(phase * 0.8f));
            double angle = Math.sin(phase * 0.8f) * 0.045;
            float ms = 1f + 0.04f * shout + 0.08f * (float) Math.sin(Math.PI * burst);
            g.setComposite(al(intro * mega));
            g.translate(67 + MEGA.getWidth() / 2.0, 145 + MEGA.getHeight() / 2.0 + (1 - mega) * 24);
            g.rotate(angle);
            g.scale(ms, ms);
            g.drawImage(MEGA, -MEGA.getWidth() / 2, -MEGA.getHeight() / 2, null);
            g.setTransform(base);

            // ---- sound lines pulse outward one after another
            for (int i = 0; i < TICKS.length; i++) {
                float s = (float) Math.sin(phase * 1.6f - i * 0.7f);
                float pulse = s > 0 ? s * s : 0f;
                g.setComposite(al(intro * mega * (0.35f + 0.65f * Math.max(pulse, burst > 0 ? 1f - burst : 0f))));
                g.drawImage(TICKS[i], 188 + Math.round(5 * pulse), TICK_Y[i], null);
            }
            g.dispose();
        }

        private static void drawCentered(Graphics2D g, String s, int cx, int baseline) {
            g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, baseline);
        }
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
        SwingUtilities.invokeLater(() -> new StudentReportFrame1().setVisible(true));
    }

    /** Illustration crops from the original design (PNG, base64). */
    static final class Assets {
        static final String SHIELD =
            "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";
        static final String MEGA =
            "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"
          + "cn2J4/8Dbaws30LdM1EAAAAASUVORK5CYII=";
        static final String T0 =
            "iVBORw0KGgoAAAANSUhEUgAAACAAAAATCAIAAAB+9pigAAABLElEQVR4nGP8//8MAy0BE01NJ9aCBw9erVp9lDwLWAiq+PjxW2vb"
          + "2s9ffnz7+jMhwYlUCwj44P37L5VVS798+cHIwLBz18VFiw5Q04IPH77W1C5/9/4LhMvOzqKnp0CqBTiD6P37L9U1y9+//8LIwMDA"
          + "wMDJwdrSEiUlJUQdC+CmQ7gcHGzNzZFkmI7dgg8fvlbXLH+H5PbW1ihJSUEyTMdiwfv3X6qql3348BVuenMz+aYzoEXyx4/fqmuW"
          + "v//wlQHJdGlpckIGDhA+QHc7J1sLueGODJjgptfUItzOwcHW3EQF0xkgPrh9+3lH5/qv335SJVaxWPDhw1e46ZAUSS3TGSBBZGqq"
          + "UlbqD+G3tkRSGKtogBFeHxw9dkNQgFtLS5aKpqNYQCNA8woHAPbLgfpsxlD5AAAAAElFTkSuQmCC";
        static final String T1 =
            "iVBORw0KGgoAAAANSUhEUgAAACAAAAANCAIAAABHKvtLAAABM0lEQVR4nNWUQU/CQBCFZ9bl5kFqgqUkClKDEWIpctGL9QfwJ7no"
          + "rwD1KjSlGIOYVjGpMeoBDMJKt64HkgYvpiocfMeXee/LJJNBIRqwSJGFts8f4DiPxyfn/f5b6NC59HauH0zTte27Xu+ZUirLq0dG"
          + "/q8A3+et1q1put2bJ897CX3Oea1mG4c7iPgbAGOT9uX9RcOxLHc84gDgT3wkODszGIw5D2Ix+gPAcMgsy2023auO9zoYIQAgCiEA"
          + "IGyXpGW9mCmX1VxOoXRpakYCVKtn9dM25yIIgmnphxAgBEEiQCiKpGnpopYuFNbJ11WiAhjjjL3PnhwSkt1c03Y3dD2jqslvspEA"
          + "lUqpVrcRAQBy26mSntkrZVMpKUo2EiCZjBtGPpFYOdjfkuV4lEgo/Pev4hPn9ng6cOPZQQAAAABJRU5ErkJggg==";
        static final String T2 =
            "iVBORw0KGgoAAAANSUhEUgAAACAAAAAKCAIAAABaL8vzAAABEUlEQVR4nNWTwU6DQBCG/1kwBVxoF0GiB/F5fApfwPgm+kQ968FE"
          + "E8PBi5cmIqlCl+6SpqGsh9aaeKKJPTjH/5/830wmQ8Y8YJ/F9poOwO7ZNx4/392/pGksRodC8DgOOHdFyF3n4G8Aj0+vWTbJsokB"
          + "6Fvk3PF9Rwg/irjP3SQZhSEPhl505HueMxjYOwDyt9IAjBhMtxWVWii1yPMZEQEwxmymtq0oCm5vLtH/BmfnSRRyyyIARLROBGAM"
          + "GGNE1HU/4LZdab3YwHoCrq8uVquurpu6bqbTeV3rj09VlUpK/V5INW+UNtsNAAxH7m4AAJbFhOBC8DQ9/mUtl62UTVVpKXVRzMpK"
          + "nZ6Ea4v+/R98AarjagHlUqhmAAAAAElFTkSuQmCC";
        static final String T3 =
            "iVBORw0KGgoAAAANSUhEUgAAACAAAAARCAIAAAAzPjmrAAABcElEQVR4nGP8//8MAy0BE01NJ2DBy5cfaGjB9++/8gvn19Ytf/P2"
          + "M/Ut+PXrT3f3RkYGxtu3X5SWLjpw4AqVLXj48NX1G48ZGP4zMjL8+PFr5qw9vb0b3rz5RIYFjFhT0d+//y5efLhg4YE3bz78/8/A"
          + "wMDAxMTExMSQmeFhZaVOBQsg4OfPP4sXH9i77zJUKSMjAwODgYF8UpKziDAfFSyAgPMX7s+btw8SPv///2djZWNm/h8ba+fkpE8d"
          + "CxgYGH7+/L1wwb79B68zMPxnYGBgYmJmZmYyNVWKj3Pk4+OkggUQcPbsvbnz9r5//wUuwsPDER/vYGOtSR0LGBgYfvz4NX/+vkOH"
          + "rzMyMP5n+A8RNDdXDQ2xkpYWwqqFtKKCg4MtM9MjP89bUJCbhYWVkYGRgYHh5Mnbr1/jTMHklEUWFmpdXbH6+lL//v////+/u7uh"
          + "gYECLsWkBREa2LP30qmTt6uqgvGoocgCYgDNi2sAFa2ZLlHbi8oAAAAASUVORK5CYII=";
    }

    /** Embedded copy of the original USTP logo (PNG, base64). */
    static final class LogoData {
        static final String B64 =
            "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"
          + "AAAAAElFTkSuQmCC";
    }
}