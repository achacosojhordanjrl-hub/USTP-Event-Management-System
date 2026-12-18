package forms;

import java.awt.*;
import java.sql.SQLException;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/** Manager-owned event list. The query is scoped to the signed-in manager ID. */
public class ManageMyPostedEventFrame1 extends JFrame {
    private final JTable table = new JTable();
    private final JLabel status = new JLabel(" ");
    private final Timer refreshTimer = new Timer(4000, e -> load());
    private final ManagerPostEventFrame1.Sidebar sidebar = new ManagerPostEventFrame1.Sidebar(3);
    public ManageMyPostedEventFrame1() {
        super("Event Manager - My Posted Events");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1050, 650); setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(245,246,250));
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(new Color(245,246,250));
        java.util.Arrays.fill(sidebar.slide,1f); sidebar.setNavListener(page->AppNavigation.open(this,page)); root.add(sidebar,BorderLayout.WEST);
        JPanel content = new JPanel(new BorderLayout(12,12)); content.setBorder(BorderFactory.createEmptyBorder(22,24,22,24)); content.setOpaque(false);
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
        JLabel title = new JLabel("MY POSTED EVENTS"); title.setFont(new Font("SansSerif",Font.BOLD,23)); title.setForeground(new Color(8,18,74));
        JLabel sub = new JLabel("Track approval status and School Admin feedback"); sub.setForeground(new Color(100,105,120));
        JPanel words = new JPanel(new GridLayout(2,1,0,4)); words.setOpaque(false); words.add(title); words.add(sub); head.add(words,BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT)); actions.setOpaque(false);
        JButton refresh = new JButton("Refresh"); JButton back = new JButton("Post Event");
        style(refresh); style(back); actions.add(refresh); actions.add(back); head.add(actions,BorderLayout.EAST);
        table.setRowHeight(30); table.setFillsViewportHeight(true); table.setAutoCreateRowSorter(true);
        table.getTableHeader().setFont(new Font("SansSerif",Font.BOLD,12));
        JScrollPane scroll = new JScrollPane(table); scroll.setBorder(BorderFactory.createLineBorder(new Color(220,223,230)));
        status.setForeground(new Color(70,75,90));
        content.add(head,BorderLayout.NORTH); content.add(scroll,BorderLayout.CENTER); content.add(status,BorderLayout.SOUTH); root.add(content,BorderLayout.CENTER); setContentPane(root);
        refresh.addActionListener(e->load()); back.addActionListener(e->{new ManagerPostEventFrame1().setVisible(true);dispose();});
        load();
        refreshTimer.start();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowActivated(java.awt.event.WindowEvent e) { load(); }
            @Override public void windowClosed(java.awt.event.WindowEvent e) { refreshTimer.stop(); }
        });
            setExtendedState(MAXIMIZED_BOTH);
    }
    private void style(JButton b){b.setFocusPainted(false);b.setBackground(new Color(8,18,74));b.setForeground(Color.WHITE);b.setBorder(BorderFactory.createEmptyBorder(9,16,9,16));}
    private void load(){
        if(Session.user==null || !Session.isRole("EVENT_MANAGER")){status.setText("Please log in with an Event Manager account.");table.setModel(new DefaultTableModel());return;}
        try {
            DefaultTableModel m=DB.managerEvents(Session.user.id); table.setModel(m);
            if(table.getColumnModel().getColumnCount()>0){table.getColumnModel().getColumn(0).setMinWidth(0);table.getColumnModel().getColumn(0).setMaxWidth(0);table.getColumnModel().getColumn(0).setWidth(0);}
            status.setText(m.getRowCount()+" event(s) posted by your account. Other managers' events are not displayed.");
        } catch(SQLException ex){status.setText("Unable to load events: "+ex.getMessage());}
    }
}
