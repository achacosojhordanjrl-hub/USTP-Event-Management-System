package forms;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;

import static forms.StudentEventRegistrationCardFrame1.*;

/**
 * Pieces shared by the admin screens (AdminRegisteredStudentFrame, AdminApprovedEventFrame).
 * Everything here is built on the helpers of StudentEventRegistrationCardFrame1
 * (theme colours, animate(...), Tween, Logo, SideButton ...), so the admin and student screens
 * look and move the same way.
 */
final class AdminUi {
    private AdminUi() { }

    static final Color PAGE_BG = new Color(221, 221, 221);
    static final Color RED = new Color(235, 28, 28);
    static final Color RED_HOVER = new Color(185, 15, 15);
    static final Color GREEN = new Color(0, 196, 0);
    static final Color GREEN_HOVER = new Color(0, 150, 0);

    static JLabel boldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font(SANS, Font.BOLD, 12));
        l.setForeground(NAVY);
        return l;
    }

    // =============================================================== sidebar
    /** Admin sidebar: STUDENT, CREATE MANAGER ACC., ALL EVENT APPROVED and LOGOUT. One of the three is shown in gold. */
    static class AdminSidebar extends JPanel {
        final Logo logo = new Logo();
        final SideButton[] nav = new SideButton[3];
        final String[] keys = {"STUDENT", "CREATE_MANAGER", "EVENTS_APPROVED"};
        final SideButton logout = new SideButton("LOGOUT", false);
        final float[] slide = new float[4];

        /** @param activeIndex 0 = STUDENT, 1 = CREATE MANAGER ACC., 2 = ALL EVENT APPROVED */
        AdminSidebar(int activeIndex) {
            String[] labels = {"STUDENT", "CREATE MANAGER ACC.", "ALL EVENT APPROVED"};
            for (int i = 0; i < 3; i++) nav[i] = new SideButton(labels[i], i == activeIndex);
            nav[1].setFont(new Font(SANS, Font.PLAIN, 10));
            nav[2].setFont(new Font(SANS, Font.PLAIN, 10));
            setLayout(null);
            setBackground(NAVY);
            setPreferredSize(new Dimension(186, 0));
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
            logout.setBounds(21 - Math.round((1 - slide[3]) * 220), getHeight() - 44, 142, 32);
        }
    }

    // ================================================================ header
    static class AdminHeader extends JComponent {
        float intro, phase;
        final String role;

        AdminHeader(String role) {
            this.role = role;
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
            g.setFont(new Font(SANS, Font.BOLD, 16));
            fm = g.getFontMetrics();
            g.drawString(role, w - 12 - fm.stringWidth(role) + Math.round((1 - intro) * 60), y - 3);

            g.setComposite(AlphaComposite.SrcOver);
            float x0 = phase * (w + 300) - 300;
            g.setPaint(new LinearGradientPaint(x0, 0, x0 + 300, 0, new float[]{0f, 0.5f, 1f},
                    new Color[]{new Color(240, 192, 48, 0), new Color(240, 192, 48, 230), new Color(240, 192, 48, 0)}));
            g.fillRect(0, h - 3, w, 3);
            g.dispose();
        }
    }

    /** Gold bar + title + one-line subtitle. */
    static class TitleBlock extends JComponent {
        final String title, subtitle;
        float progress;

        TitleBlock(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
            setPreferredSize(new Dimension(300, 52));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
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
            g.drawString(title, x, 27);
            g.setFont(new Font(SANS, Font.PLAIN, 11));
            g.setColor(new Color(30, 30, 30));
            g.drawString(subtitle, x, 44);
            g.dispose();
        }
    }

    // ============================================================== controls
    /** Combo box with a flat white look, navy chevron and gold highlight. */
    static class FlatCombo extends JComboBox<String> {
        FlatCombo(String[] items, int width) {
            super(items);
            setUI(new BasicComboBoxUI() {
                @Override protected JButton createArrowButton() {
                    JButton b = new JButton() {
                        @Override protected void paintComponent(Graphics g0) {
                            Graphics2D g = g2(g0);
                            int cx = getWidth() / 2, cy = getHeight() / 2;
                            g.setColor(NAVY);
                            g.setStroke(new BasicStroke(1.6f));
                            g.drawLine(cx - 4, cy - 2, cx, cy + 2);
                            g.drawLine(cx, cy + 2, cx + 4, cy - 2);
                            g.dispose();
                        }
                    };
                    b.setBorder(null);
                    b.setContentAreaFilled(false);
                    b.setFocusPainted(false);
                    return b;
                }
            });
            setBackground(Color.WHITE);
            setFont(new Font(SANS, Font.PLAIN, 12));
            setBorder(new LineBorder(new Color(150, 150, 150)));
            setPreferredSize(new Dimension(width, 24));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                        boolean sel, boolean focus) {
                    super.getListCellRendererComponent(list, value, index, sel, false);
                    setBorder(new EmptyBorder(2, 6, 2, 6));
                    boolean highlight = sel && index >= 0;
                    setBackground(highlight ? new Color(255, 236, 170) : Color.WHITE);
                    setForeground(NAVY);
                    return this;
                }
            });
        }
    }

    /** White table header with thin separators. */
    static class TableHeaderRenderer extends DefaultTableCellRenderer {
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

    /** White curtain that fades away when the window opens (use as the frame's glass pane). */
    static class Curtain extends JPanel {
        float alpha = 1f;

        Curtain() { setOpaque(false); }

        void fadeOut() {
            animate(550, 0, p -> { alpha = (float) (1 - p); repaint(); }, () -> setVisible(false));
        }

        @Override protected void paintComponent(Graphics g) {
            g.setColor(new Color(255, 255, 255, (int) (255 * clamp(alpha))));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}