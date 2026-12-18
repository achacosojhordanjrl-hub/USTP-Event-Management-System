package forms;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleConsumer;

/**
 * Animated version of the Manager "Scan QR / Attendance" screen (USTP Jasaan).
 *
 * Animations included:
 *  - white curtain fade, sidebar buttons slide in, header drops in with a gold shimmer
 *  - gold title bar grows, the three cards float up one after another
 *  - webcam area: pulsing viewfinder corners + sweeping scan line, flash + check mark on detection
 *  - "Scanning......" dots animate
 *  - scan result: avatar ring draws itself, fields are typed in, status badge pops in
 *  - attendance table: rows cascade in, new scans flash in at the top, live search / filters
 *  - hover / press / focus transitions on every control, toast messages
 *
 * THE LOGO IS NOT REDRAWN: it is loaded from your own "ustp_logo.png" and only scaled down if too big.
 *
 * HOW TO CONNECT A REAL SCANNER
 *  - Feed webcam frames with  setCameraFrame(BufferedImage)  (e.g. sarxos webcam-capture).
 *  - When ZXing decodes a QR code, call  handleScan(decodedText).
 *    The text format is "USTP-JASAAN|<studentId>" (what the student's QR frame generates) or just the ID.
 *  - DEMO: click the camera area to simulate a scan.
 */
public class ManagerScanQrAttendanceForm1 extends JFrame {

    // ------------------------------------------------------------------ theme
    static final Color NAVY = new Color(0, 0, 59);
    static final Color NAVY_HOVER = new Color(35, 35, 120);
    static final Color GOLD = new Color(240, 192, 48);
    static final Color GOLD_HOVER = new Color(255, 212, 75);
    static final Color PAGE_BG = new Color(221, 221, 221);
    static final Color LINE = new Color(208, 208, 208);
    static final Color OK_GREEN = new Color(0, 204, 0);
    static final Color OK_TEXT = new Color(20, 140, 60);
    static final Color WARN = new Color(255, 170, 0);
    static final Color BAD = new Color(220, 50, 50);
    static final String SERIF = "Times New Roman";
    static final String SANS = "Segoe UI";

    // ------------------------------------------------------------------- data
    private String currentEventName = "Selected Event";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy hh:mm a", Locale.ENGLISH);
    private static final String[] COLS = {"Student ID", "Name", "Program", "Section", "Event", "Date & Time", "Status"};
    private final List<String[]> records = new ArrayList<>();
    private final Set<String> recorded = new HashSet<>();
    private boolean scanBusy = false;

    // ------------------------------------------------------------- components
    private final Sidebar sidebar = new Sidebar();
    private final HeaderPanel header = new HeaderPanel();
    private final TitleBand titleBand = new TitleBand("Scan QR/ Attendance",
            "Scan the QR code of the student to record the attendance.");
    private final Card scanCard = new Card(new BorderLayout());
    private final Card resultCard = new Card(new BorderLayout());
    private final Card recordCard = new Card(new BorderLayout());
    private final CameraView camera = new CameraView();
    private final ScanStatus status = new ScanStatus();
    private final AvatarPanel avatar = new AvatarPanel();
    private final RoundedField[] resultFields = new RoundedField[6];
    private final JComboBox<String> eventBox = new JComboBox<>(new String[]{"All Events"});
    private final JComboBox<String> programBox = new JComboBox<>(new String[]{"BSIT", "BSNAME", "BSTCM", "BSESM", "BSMET", "All"});
    private final JComboBox<String> sectionBox =
            new JComboBox<>(new String[]{"1A", "1B", "1C", "2A", "2B", "2C", "3A", "3B", "3C", "4A", "4B", "4C", "All"});
    private final RoundedField searchField = new RoundedField(true);
    private final FlatButton downloadBtn = new FlatButton("Download", GOLD, GOLD_HOVER, NAVY);
    private final DefaultTableModel model;
    private final JTable table;
    private final Map<Integer, Float> rowFlash = new HashMap<>();
    private int hoverRow = -1;
    private Timer loadTimer;
    private final Timer decayTimer;
    private JLabel toastLabel;
    private int toastId = 0;
    private JPanel curtain;
    private float curtainAlpha = 1f;

    // ============================================================ constructor
    public ManagerScanQrAttendanceForm1() {
        super("Event Management System - Scan QR / Attendance");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 600));

        for (String[] r : records) recorded.add(r[0] + "|" + r[4]);

        model = new DefaultTableModel(COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        decayTimer = new Timer(15, e -> {
            Iterator<Map.Entry<Integer, Float>> it = rowFlash.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, Float> en = it.next();
                float v = en.getValue() - 0.04f;
                if (v <= 0) it.remove(); else en.setValue(v);
            }
            table.repaint();
            if (rowFlash.isEmpty()) ((Timer) e.getSource()).stop();
        });

        programBox.setSelectedItem("All"); sectionBox.setSelectedItem("All");
        loadManagerEventChoices();
        setupTable();
        buildUI();
        wireEvents();
        buildToast();
        buildCurtain();

        scanCard.intro = 0;
        resultCard.intro = 0;
        recordCard.intro = 0;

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
        root.setPreferredSize(new Dimension(1028, 652));
        root.add(sidebar, BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(PAGE_BG);
        main.add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(0, 6, 6, 6));
        body.add(titleBand, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);

        JPanel top = new JPanel(new GridBagLayout());
        top.setOpaque(false);
        top.setPreferredSize(new Dimension(100, 322));
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1;
        gc.gridx = 0;
        gc.weightx = 337;
        gc.insets = new Insets(0, 0, 0, 12);
        top.add(buildScanCard(), gc);
        gc.gridx = 1;
        gc.weightx = 479;
        gc.insets = new Insets(0, 0, 0, 0);
        top.add(buildResultCard(), gc);

        center.add(top, BorderLayout.NORTH);
        center.add(buildRecordCard(), BorderLayout.CENTER);
        body.add(center, BorderLayout.CENTER);
        main.add(body, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
    }

    private Card buildScanCard() {
        scanCard.add(new CardTitle("Webcam Scanner", 17), BorderLayout.NORTH);
        JPanel mid = new JPanel(new BorderLayout());
        mid.setOpaque(false);
        mid.setBorder(new EmptyBorder(2, 6, 0, 6));
        mid.add(camera, BorderLayout.CENTER);
        scanCard.add(mid, BorderLayout.CENTER);
        status.setPreferredSize(new Dimension(100, 40));
        scanCard.add(status, BorderLayout.SOUTH);
        return scanCard;
    }

    private Card buildResultCard() {
        JPanel west = new JPanel(new BorderLayout());
        west.setOpaque(false);
        west.setPreferredSize(new Dimension(178, 0));
        west.add(new CardTitle("Scan Result", 17), BorderLayout.NORTH);
        west.add(avatar, BorderLayout.CENTER);
        resultCard.add(west, BorderLayout.WEST);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setBorder(new EmptyBorder(2, 0, 6, 14));
        String[] labels = {"Name:", "Student ID:", "Program:", "Section:", "Event:", "Date & Time"};
        for (int i = 0; i < labels.length; i++) {
            JLabel l = new JLabel(labels[i]);
            l.setFont(new Font(SANS, Font.BOLD, 12));
            l.setForeground(NAVY);
            GridBagConstraints c = new GridBagConstraints();
            c.gridy = i;
            c.gridx = 0;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(7, 0, 7, 10);
            form.add(l, c);

            resultFields[i] = new RoundedField(false);
            resultFields[i].setPreferredSize(new Dimension(100, 26));
            c = new GridBagConstraints();
            c.gridy = i;
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets = new Insets(7, 0, 7, 0);
            form.add(resultFields[i], c);
        }
        GridBagConstraints filler = new GridBagConstraints();
        filler.gridy = labels.length;
        filler.weighty = 1;
        form.add(Box.createGlue(), filler);
        resultCard.add(form, BorderLayout.CENTER);
        return resultCard;
    }

    private Card buildRecordCard() {
        JPanel bar = new JPanel(new GridBagLayout());
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(2, 0, 4, 10));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.anchor = GridBagConstraints.CENTER;
        g.insets = new Insets(0, 0, 0, 8);

        bar.add(new CardTitle("Attendance Record", 15), g);
        g.insets = new Insets(0, 8, 0, 6);
        bar.add(barLabel("Event"), g);
        styleCombo(eventBox, 125); bar.add(eventBox,g);
        bar.add(barLabel("Program"), g);
        styleCombo(programBox, 78);
        g.insets = new Insets(0, 0, 0, 8);
        bar.add(programBox, g);
        bar.add(barLabel("Section"), g);
        styleCombo(sectionBox, 54);
        bar.add(sectionBox, g);
        bar.add(barLabel("Search"), g);
        searchField.setPreferredSize(new Dimension(160, 26));
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 0, 22);
        bar.add(searchField, g);
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;
        g.insets = new Insets(0, 0, 0, 0);
        downloadBtn.setPreferredSize(new Dimension(114, 28));
        bar.add(downloadBtn, g);
        recordCard.add(bar, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(LINE));
        sp.getViewport().setBackground(Color.WHITE);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(new EmptyBorder(2, 6, 6, 6));
        wrap.add(sp, BorderLayout.CENTER);
        recordCard.add(wrap, BorderLayout.CENTER);
        return recordCard;
    }

    private JLabel barLabel(String s) {
        JLabel l = new JLabel(s);
        l.setFont(new Font(SANS, Font.BOLD, 12));
        l.setForeground(NAVY);
        return l;
    }

    private void styleCombo(JComboBox<String> box, int w) {
        box.setFont(new Font(SANS, Font.PLAIN, 12));
        box.setBackground(Color.WHITE);
        box.setPreferredSize(new Dimension(w, 26));
        box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
        eventBox.addActionListener(e -> loadRows(true));
        programBox.addActionListener(e -> loadRows(true));
        sectionBox.addActionListener(e -> loadRows(true));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { loadRows(false); }
            public void removeUpdate(DocumentEvent e) { loadRows(false); }
            public void changedUpdate(DocumentEvent e) { loadRows(false); }
        });
        downloadBtn.addActionListener(e -> exportCsv());
        sidebar.setNavListener(this::onNavigate);

        camera.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { if(!scanBusy && Session.user!=null && Session.isRole("EVENT_MANAGER")) CameraQRScanner.open(ManagerScanQrAttendanceForm1.this, ManagerScanQrAttendanceForm1.this::handleScan); } });
    }

    /** Hook: connect these to your other frames. */
    protected void onNavigate(String page) {
        AppNavigation.open(this, page);
    }

    /** Lets you plug in a real webcam: call this with each captured frame. */
    public void setCameraFrame(BufferedImage img) {
        camera.frame = img;
        camera.repaint();
    }

    /** Call this with the decoded QR text. */
    public void handleScan(String qrText) {
        if (scanBusy) return;
        if (Session.user == null || !Session.isRole("EVENT_MANAGER")) {
            scanBusy = false;
            camera.reject();
            status.set("Manager session expired", BAD);
            showToast("Your manager session is no longer active. Please log in again.");
            return;
        }
        scanBusy = true;
        try {
            int managerId = Session.user.id;
            byte[] studentPhoto=DB.studentPictureForRegistrationQr(qrText,managerId);
            String[] st=DB.recordAttendanceQr(qrText,managerId);
            currentEventName=st[4];
            camera.detect(); status.set("QR code detected!", OK_TEXT);
            later(450, () -> showStudent(st,studentPhoto));
        } catch(Exception ex) {
            camera.reject(); status.set("QR scan rejected", BAD); showToast(ex.getMessage());
            later(1800,this::resumeScanning);
        }
    }

    private void showStudent(String[] st, byte[] studentPhoto) {
        avatar.setPhoto(studentPhoto);
        final String key = st[0] + "|" + currentEventName;
        final boolean dup = recorded.contains(key);
        String when = LocalDateTime.now().format(FMT);
        if (dup) for (String[] r : records) if ((r[0] + "|" + r[4]).equals(key)) { when = r[5]; break; }

        final String[] vals = {st[1], st[0], st[2], st[3], currentEventName, when};
        for (int i = 0; i < resultFields.length; i++) {
            final RoundedField f = resultFields[i];
            final String v = vals[i];
            animate(650, i * 70, p -> f.setText(v.substring(0, (int) Math.round(v.length() * p))), () -> f.setText(v));
        }

        if (dup) {
            avatar.play(WARN, "Already Recorded");
            avatar.shake();
            showToast("Already recorded for this event");
        } else {
            avatar.play(OK_GREEN, "Attendance Recorded");
            String[] rec = {st[0], st[1], st[2], st[3], currentEventName, when, "Present"};
            recorded.add(key);
            records.add(0, rec);
            if (matches(rec)) {
                model.insertRow(0, rec);
                rowFlash.clear();
                rowFlash.put(0, 1f);
                decayTimer.start();
            }
            showToast("Attendance recorded: " + st[1]);
        }
        later(3500, this::resumeScanning);
    }

    private void resumeScanning() {
        camera.reset();
        status.set(null, null);
        scanBusy = false;
    }

    private void loadManagerEventChoices() {
        if(Session.user==null || !Session.isRole("EVENT_MANAGER")) return;
        try { DefaultTableModel db=DB.managerEvents(Session.user.id); eventBox.removeAllItems(); eventBox.addItem("All Events"); for(int i=0;i<db.getRowCount();i++) eventBox.addItem(String.valueOf(db.getValueAt(i,1))); }
        catch(Exception ex){DB.error(ex);}
    }

    private boolean matches(String[] r) {
        String chosen=String.valueOf(eventBox.getSelectedItem()); if(!"All Events".equals(chosen) && !chosen.equals(r[4])) return false;
        String prog = (String) programBox.getSelectedItem();
        String sec = (String) sectionBox.getSelectedItem();
        if (prog != null && !prog.equals("All") && !r[2].equals(prog)) return false;
        if (sec != null && !sec.equals("All") && !r[3].equals(sec)) return false;
        String q = searchField.getText().trim().toLowerCase();
        if (q.isEmpty()) return true;
        for (String s : r) if (s.toLowerCase().contains(q)) return true;
        return false;
    }

    private List<String[]> currentRows() {
        if (Session.user == null || !Session.isRole("EVENT_MANAGER")) {
            records.clear();
            recorded.clear();
            return new ArrayList<>();
        }
        try {
            DefaultTableModel db=DB.managerAttendance(Session.user.id); records.clear(); recorded.clear();
            for(int i=0;i<db.getRowCount();i++){String[] r=new String[7];for(int j=0;j<7;j++)r[j]=String.valueOf(db.getValueAt(i,j));records.add(r);recorded.add(r[0]+"|"+r[4]);}
        } catch(Exception ex) { DB.error(ex); }
        List<String[]> out = new ArrayList<>(); for (String[] r : records) if (matches(r)) out.add(r); return out;
    }

    /** Fills the table; animate=true makes rows drop in one after another with a gold flash. */
    private void loadRows(boolean animate) {
        if (loadTimer != null) loadTimer.stop();
        model.setRowCount(0);
        rowFlash.clear();
        final List<String[]> rows = currentRows();
        if (!animate) {
            for (String[] r : rows) model.addRow(r);
            return;
        }
        final int[] next = {0};
        final int[] tick = {0};
        loadTimer = new Timer(15, e -> {
            tick[0]++;
            if (next[0] < rows.size() && tick[0] % 4 == 0) {
                model.addRow(rows.get(next[0]));
                rowFlash.put(next[0], 1f);
                next[0]++;
                decayTimer.start();
            }
            if (next[0] >= rows.size()) ((Timer) e.getSource()).stop();
        });
        loadTimer.start();
    }

    private void exportCsv() {
        List<String[]> rows=currentRows();
        String[] choices={"Excel Workbook (.xlsx)","PDF Document (.pdf)","CSV (.csv)"};
        int choice=JOptionPane.showOptionDialog(this,"Choose attendance export format:","Export Attendance",JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,choices,choices[0]);
        if(choice<0)return;
        String ext=choice==0?"xlsx":choice==1?"pdf":"csv";
        JFileChooser fc=new JFileChooser();fc.setSelectedFile(new File("Attendance_"+currentEventName.replace(' ','_')+"."+ext));
        if(fc.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        File f=fc.getSelectedFile();if(!f.getName().toLowerCase().endsWith("."+ext))f=new File(f.getParentFile(),f.getName()+"."+ext);
        try {
            if(choice==0) AttendanceExporter.xlsx(f,COLS,rows);
            else if(choice==1) {
                List<String[]> presentRows = new ArrayList<>();
                // Export the actual attendance records currently shown, preserving the student list.
                // Status is the final column (index 6); normalize spaces/case before matching.
                for (int i=0; i<model.getRowCount(); i++) {
                    String[] row = new String[COLS.length];
                    for (int c=0; c<COLS.length; c++) row[c] = String.valueOf(model.getValueAt(i,c));
                    if (row[6] != null && row[6].trim().equalsIgnoreCase("Present")) presentRows.add(row);
                }
                // If the table is still loading/empty, re-read the manager's filtered records once.
                if (presentRows.isEmpty()) {
                    for (String[] row : currentRows()) {
                        if (row.length > 6 && row[6] != null && row[6].trim().equalsIgnoreCase("Present")) presentRows.add(row);
                    }
                }
                AttendanceExporter.pdf(f,COLS,presentRows);
            }
            else try(PrintWriter pw=new PrintWriter(f,"UTF-8")){pw.print('\uFEFF');pw.println(String.join(",",COLS));for(String[] r:rows){StringBuilder b=new StringBuilder();for(int i=0;i<r.length;i++){if(i>0)b.append(',');b.append('"').append(r[i].replace("\"","\"\"")).append('"');}pw.println(b);}}
            showToast("Downloaded "+(choice==1?rows.stream().filter(r -> r.length>6 && "Present".equalsIgnoreCase(r[6].trim())).count():rows.size())+" record(s)");
        } catch(IOException ex){showToast("Could not save the file: "+ex.getMessage());}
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
        animate(600, 300, p -> { titleBand.progress = (float) easeOut(p); titleBand.repaint(); }, null);
        Card[] cards = {scanCard, resultCard, recordCard};
        for (int i = 0; i < cards.length; i++) {
            final Card c = cards[i];
            animate(650, 400 + i * 150, p -> { c.intro = (float) easeOut(p); c.repaint(); }, () -> { c.intro = 1f; c.repaint(); });
        }
        later(1000, () -> loadRows(true));
    }

    private void buildToast() {
        toastLabel = new JLabel("", SwingConstants.CENTER);
        toastLabel.setOpaque(true);
        toastLabel.setBackground(NAVY);
        toastLabel.setForeground(GOLD);
        toastLabel.setFont(new Font(SANS, Font.BOLD, 12));
        toastLabel.setBorder(new MatteBorder(0, 4, 0, 0, GOLD));
        toastLabel.setBounds(0, -100, 300, 34);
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

    static double easeOutBack(double t) {
        double c1 = 1.4, c3 = c1 + 1;
        return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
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

    // =============================================================== sidebar
    static class Sidebar extends JPanel {
        final Logo logo = new Logo();
        final SideButton[] nav = {
                new SideButton("POST EVENT", false),
                new SideButton("SCAN QR/ATTENDANCE", true),
                new SideButton("REPORTS", false),
                new SideButton("MY POSTED EVENT", false)};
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
                nav[i].setBounds(23 - Math.round((1 - slide[i]) * 220), 159 + i * 38, 142, 32);
            logout.setBounds(23 - Math.round((1 - slide[4]) * 220), getHeight() - 42, 142, 32);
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
            g.drawString("MANAGER", w - 12 - fm.stringWidth("MANAGER") + Math.round((1 - intro) * 60), y - 3);

            g.setComposite(AlphaComposite.SrcOver);
            float x0 = phase * (w + 300) - 300;
            g.setPaint(new LinearGradientPaint(x0, 0, x0 + 300, 0, new float[]{0f, 0.5f, 1f},
                    new Color[]{new Color(240, 192, 48, 0), new Color(240, 192, 48, 230), new Color(240, 192, 48, 0)}));
            g.fillRect(0, h - 3, w, 3);
            g.dispose();
        }
    }

    static class TitleBand extends JComponent {
        final String title, sub;
        float progress;

        TitleBand(String title, String sub) {
            this.title = title;
            this.sub = sub;
            setPreferredSize(new Dimension(0, 52));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int h = getHeight();
            int barH = Math.round((h - 8) * progress);
            g.setColor(GOLD);
            g.fillRect(0, (h - barH) / 2, 10, barH);
            g.setComposite(al(progress));
            int x = 28 - Math.round((1 - progress) * 30);
            g.setColor(NAVY);
            g.setFont(new Font(SERIF, Font.BOLD, 24));
            g.drawString(title, x, 28);
            g.setFont(new Font(SANS, Font.PLAIN, 11));
            g.setColor(new Color(30, 30, 30));
            g.drawString(sub, x + 1, 44);
            g.dispose();
        }
    }

    // ================================================================== cards
    static class Card extends JPanel {
        float intro = 1f;

        Card(LayoutManager lm) {
            super(lm);
            setBackground(Color.WHITE);
            setBorder(new LineBorder(LINE));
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

    static class CardTitle extends JComponent {
        final String text;
        final int size;

        CardTitle(String text, int size) {
            this.text = text;
            this.size = size;
            Font f = new Font(SERIF, Font.BOLD, size);
            setPreferredSize(new Dimension(34 + getFontMetrics(f).stringWidth(text) + 6, 36));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int h = getHeight();
            paintCamIcon(g, 8, (h - 18) / 2);
            g.setColor(NAVY);
            g.setFont(new Font(SERIF, Font.BOLD, size));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, 34, (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    static void paintCamIcon(Graphics2D g, int x, int y) {
        g.setColor(NAVY);
        g.fill(new RoundRectangle2D.Float(x + 5, y, 9, 5, 2, 2));
        g.fill(new RoundRectangle2D.Float(x, y + 3, 20, 14, 5, 5));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(x + 5, y + 5, 10, 10));
        g.setColor(NAVY);
        g.fill(new Ellipse2D.Float(x + 7.5f, y + 7.5f, 5, 5));
    }

    // ============================================================ camera view
    static class CameraView extends JComponent {
        BufferedImage frame;
        float t, detect, flash, rejectP;

        CameraView() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Click to open your webcam and scan a registered event QR code");
            loopWhileShowing(this, 30, () -> { t += 0.07f; repaint(); });
        }

        void detect() {
            animate(350, 0, p -> { detect = (float) p; }, null);
            animate(500, 0, p -> { flash = (float) (1 - p); }, null);
        }

        void reject() {
            animate(300, 0, p -> { rejectP = (float) p; }, null);
        }

        void reset() {
            final float d0 = detect, r0 = rejectP;
            animate(300, 0, p -> { detect = d0 * (float) (1 - p); rejectP = r0 * (float) (1 - p); }, null);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            g.setColor(new Color(242, 242, 242));
            g.fillRect(0, 0, w, h);

            if (frame != null) {
                double s = Math.max((double) w / frame.getWidth(), (double) h / frame.getHeight());
                int iw = (int) (frame.getWidth() * s), ih = (int) (frame.getHeight() * s);
                Shape old = g.getClip();
                g.clipRect(0, 0, w, h);
                g.drawImage(frame, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
                g.setClip(old);
            } else {
                g.setFont(new Font(SANS, Font.PLAIN, 12));
                g.setColor(new Color(40, 40, 40));
                centerText(g, "My camera", 0, 0, w, h);
            }

            // viewfinder
            float breathe = 1 + 0.02f * (float) Math.sin(t * 2);
            int size = Math.round(Math.min(w, h) * 0.62f * breathe * (1 - 0.08f * detect));
            int x = (w - size) / 2, y = (h - size) / 2;
            Color c = mix(mix(GOLD, OK_GREEN, detect), BAD, rejectP);
            g.setColor(c);
            g.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int L = Math.max(18, size / 5);
            g.drawLine(x, y, x + L, y);               g.drawLine(x, y, x, y + L);
            g.drawLine(x + size, y, x + size - L, y); g.drawLine(x + size, y, x + size, y + L);
            g.drawLine(x, y + size, x + L, y + size); g.drawLine(x, y + size, x, y + size - L);
            g.drawLine(x + size, y + size, x + size - L, y + size);
            g.drawLine(x + size, y + size, x + size, y + size - L);

            // scan line
            float sa = 1 - Math.max(detect, rejectP);
            if (sa > 0.01f) {
                float ly = y + (0.5f + 0.5f * (float) Math.sin(t)) * size;
                g.setComposite(al(sa));
                g.setPaint(new GradientPaint(0, ly - 18, new Color(240, 192, 48, 0), 0, ly, new Color(240, 192, 48, 130)));
                g.fillRect(x + 4, (int) ly - 18, size - 8, 18);
                g.setPaint(null);
                g.setColor(GOLD);
                g.fillRect(x + 4, (int) ly, size - 8, 2);
                g.setComposite(AlphaComposite.SrcOver);
            }

            // check mark
            if (detect > 0.5f) {
                float k = (detect - 0.5f) * 2f;
                float s = (float) easeOutBack(k);
                g.translate(w / 2.0, h / 2.0);
                g.scale(s, s);
                g.setComposite(al(k));
                g.setColor(OK_GREEN);
                g.fill(new Ellipse2D.Float(-28, -28, 56, 56));
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D.Float p = new Path2D.Float();
                p.moveTo(-13, 0);
                p.lineTo(-4, 10);
                p.lineTo(14, -10);
                g.draw(p);
                g.setComposite(AlphaComposite.SrcOver);
                g.setTransform(new AffineTransform());
            }
            g.dispose();

            if (flash > 0) {
                Graphics2D f = (Graphics2D) g0.create();
                f.setColor(new Color(255, 255, 255, (int) (200 * Math.min(1f, flash))));
                f.fillRect(0, 0, w, h);
                f.dispose();
            }
        }
    }

    static class ScanStatus extends JComponent {
        String msg;
        Color color;
        int tick;

        ScanStatus() {
            loopWhileShowing(this, 130, () -> { tick++; repaint(); });
        }

        void set(String m, Color c) { msg = m; color = c; repaint(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), h = getHeight();
            if (msg != null) {
                g.setFont(new Font(SANS, Font.BOLD, 12));
                g.setColor(color);
                centerText(g, msg, 0, 0, w, h);
            } else {
                g.setFont(new Font(SANS, Font.PLAIN, 12));
                FontMetrics fm = g.getFontMetrics();
                String a = "Scanning", b = "Please show the Student's QR Code.";
                int dw = fm.stringWidth(".");
                int dots = 1 + tick % 6;
                int total = fm.stringWidth(a) + 6 * dw + fm.stringWidth(b);
                int x = (w - total) / 2;
                int base = (h - fm.getHeight()) / 2 + fm.getAscent();
                g.setColor(new Color(20, 20, 20));
                g.drawString(a, x, base);
                x += fm.stringWidth(a);
                for (int i = 0; i < dots; i++) g.drawString(".", x + i * dw, base);
                x += 6 * dw;
                g.drawString(b, x, base);
            }
            g.dispose();
        }
    }

    // ============================================================ avatar panel
    static class AvatarPanel extends JComponent {
        float ring, pop, badgeP, shakeX;
        Color badgeColor = OK_GREEN;
        String badgeText = "Attendance Recorded";
        BufferedImage photo;

        void setPhoto(byte[] bytes) {
            photo = null;
            if (bytes != null && bytes.length > 0) {
                try { photo = ImageIO.read(new ByteArrayInputStream(bytes)); }
                catch (IOException ignored) { photo = null; }
            }
            repaint();
        }

        void play(Color c, String text) {
            badgeColor = c;
            badgeText = text;
            ring = 0; pop = 0; badgeP = 0;
            animate(800, 0, p -> { ring = (float) easeOut(p); repaint(); }, null);
            animate(550, 0, p -> { pop = (float) p; repaint(); }, null);
            animate(450, 350, p -> { badgeP = (float) p; repaint(); }, null);
        }

        void shake() {
            animate(450, 0, p -> { shakeX = (float) (Math.sin(p * Math.PI * 8) * 8 * (1 - p)); repaint(); },
                    () -> { shakeX = 0; repaint(); });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = g2(g0);
            int w = getWidth(), d = 164, ay = 6;
            int cx = Math.round(w / 2f + shakeX);

            AffineTransform old = g.getTransform();
            float s = 1 + 0.06f * (float) Math.sin(Math.PI * pop);
            g.translate(cx, ay + d / 2.0);
            g.scale(s, s);
            g.translate(-cx, -(ay + d / 2.0));

            Ellipse2D circle = new Ellipse2D.Float(cx - d / 2f, ay, d, d);
            g.setColor(new Color(236, 232, 226));
            g.fill(circle);
            Shape oldClip = g.getClip();
            g.clip(circle);
            if (photo != null) {
                // Crop the student's saved profile photo to fill the circular avatar.
                double scale = Math.max((double)d / photo.getWidth(), (double)d / photo.getHeight());
                int drawW = (int)Math.ceil(photo.getWidth() * scale);
                int drawH = (int)Math.ceil(photo.getHeight() * scale);
                int drawX = cx - drawW / 2;
                int drawY = ay + d / 2 - drawH / 2;
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(photo, drawX, drawY, drawW, drawH, null);
            } else {
                // Keep the original placeholder when the student has not uploaded a photo.
                g.setColor(new Color(197, 194, 188));
                g.fill(new Ellipse2D.Float(cx - 28, ay + 40, 56, 56));
                g.fill(new Ellipse2D.Float(cx - 62, ay + 104, 124, 120));
            }
            g.setClip(oldClip);

            if (ring > 0) {
                g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(mix(GOLD, badgeColor, ring));
                g.draw(new Arc2D.Float(cx - d / 2f - 4, ay - 4, d + 8, d + 8, 90, -360 * ring, Arc2D.OPEN));
            }
            g.setTransform(old);

            if (badgeP > 0) {
                int bw = 163, bh = 22, by = ay + d + 34;
                float bs = (float) easeOutBack(badgeP);
                g.translate(cx, by + bh / 2.0);
                g.scale(bs, bs);
                g.translate(-cx, -(by + bh / 2.0));
                g.setComposite(al(badgeP * 2));
                g.setColor(badgeColor);
                g.fillRect(cx - bw / 2, by, bw, bh);
                g.setColor(NAVY);
                g.setFont(new Font(SANS, Font.PLAIN, 12));
                centerText(g, badgeText, cx - bw / 2, by, bw, bh);
            }
            g.dispose();
        }
    }

    // ============================================================== controls
    static class RoundedField extends JTextField {
        final Tween focus = new Tween(this);

        RoundedField(boolean editable) {
            setEditable(editable);
            setOpaque(false);
            setBorder(new EmptyBorder(3, 8, 3, 8));
            setFont(new Font(SANS, Font.PLAIN, 12));
            setForeground(new Color(30, 30, 30));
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

    static class FlatButton extends JButton {
        final Tween hover = new Tween(this);
        final Color bg, bgHover, fg;

        FlatButton(String text, Color bg, Color bgHover, Color fg) {
            super(text);
            this.bg = bg;
            this.bgHover = bgHover;
            this.fg = fg;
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
                g.scale(0.95, 0.95);
                g.translate(-w / 2.0, -h / 2.0);
            }
            g.setColor(mix(bg, bgHover, hover.v));
            g.fillRect(0, 0, w, h);
            g.setColor(NAVY);
            g.fillRect(0, h - 2, Math.round(w * hover.v), 2);
            g.setFont(getFont());
            g.setColor(fg);
            centerText(g, getText(), 0, 0, w, h);
            g.dispose();
        }
    }

    // ================================================================= table
    private class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, false, row, col);
            float f = rowFlash.getOrDefault(row, 0f);
            f = f * f;
            Color base = sel ? new Color(255, 236, 170)
                    : row == hoverRow ? new Color(255, 247, 220)
                    : (row % 2 == 0 ? Color.WHITE : new Color(249, 249, 253));
            setBackground(mix(base, new Color(255, 237, 176), f));
            Color fg = col == 6 ? OK_TEXT : new Color(35, 35, 35);
            setForeground(mix(fg, base, f));
            setFont(new Font(SANS, col == 6 ? Font.BOLD : Font.PLAIN, 12));
            setBorder(new EmptyBorder(0, 8 + Math.round(36 * f), 0, 8));
            setHorizontalAlignment(CENTER);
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
            setFont(new Font(SANS, Font.PLAIN, 12));
            setBorder(new MatteBorder(0, 0, 1, 1, new Color(215, 215, 215)));
            return this;
        }
    }

    // ================================================================== main
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ManagerScanQrAttendanceForm1().setVisible(true));
    }
}