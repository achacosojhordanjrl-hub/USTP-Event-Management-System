package forms;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.function.DoubleConsumer;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Small Swing animation toolkit (no external libraries).
 * Everything runs on the EDT using javax.swing.Timer.
 */
public final class UIAnim {

    static void reveal(StudentDashboardFrame1 aThis, int i, int i0, JPanel jPanel2, JPanel jPanel3, JPanel jPanel4, JPanel jPanel5, JPanel jPanel6, JPanel jPanel7, JPanel jPanel8, JPanel jPanel9, JPanel jPanel10, JPanel jPanel11) {
        throw new UnsupportedOperationException("Not supported yet."); // Generated from nbfs://nbhost/SystemFileSystem/Templates/Classes/Code/GeneratedMethodBody
    }

    private UIAnim() {}

    /* ------------------------------------------------------------------ */
    /*  Core tween                                                         */
    /* ------------------------------------------------------------------ */

    public static double easeOutCubic(double t) {
        double u = 1 - t;
        return 1 - u * u * u;
    }

    /**
     * Runs step(t) with t eased from 0 to 1. step(0) is applied immediately
     * so the "start state" is visible during the delay.
     */
    public static Timer animate(int delayMs, int durationMs, DoubleConsumer step, Runnable done) {
        step.accept(0);
        Timer timer = new Timer(15, null);
        timer.setInitialDelay(Math.max(0, delayMs));
        long[] t0 = {-1};
        timer.addActionListener(e -> {
            long now = System.nanoTime();
            if (t0[0] < 0) t0[0] = now;
            double p = Math.min(1.0, (now - t0[0]) / 1_000_000.0 / durationMs);
            step.accept(easeOutCubic(p));
            if (p >= 1.0) {
                timer.stop();
                if (done != null) done.run();
            }
        });
        timer.start();
        return timer;
    }

    /* ------------------------------------------------------------------ */
    /*  1. Panels fade in one after another (glass-pane curtain)           */
    /* ------------------------------------------------------------------ */

    public static void reveal(JFrame frame, Color cover, int staggerMs, int durationMs, Component... targets) {
        float[] alpha = new float[targets.length];
        Arrays.fill(alpha, 1f);

        JComponent glass = new JComponent() {
            @Override public boolean contains(int x, int y) { return false; } // let clicks pass through
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                for (int i = 0; i < targets.length; i++) {
                    if (alpha[i] <= 0f) continue;
                    Component c = targets[i];
                    Rectangle r = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), this);
                    g2.setColor(new Color(cover.getRed(), cover.getGreen(), cover.getBlue(),
                            Math.round(alpha[i] * 255)));
                    g2.fillRect(r.x, r.y, r.width, r.height);
                }
                g2.dispose();
            }
        };
        frame.setGlassPane(glass);
        glass.setVisible(true);

        int[] remaining = {targets.length};
        for (int i = 0; i < targets.length; i++) {
            final int idx = i;
            animate(i * staggerMs, durationMs,
                    p -> { alpha[idx] = (float) (1 - p); glass.repaint(); },
                    () -> { if (--remaining[0] == 0) glass.setVisible(false); });
        }
    }

    /* ------------------------------------------------------------------ */
    /*  2. Text slides in from the side while fading in                    */
    /* ------------------------------------------------------------------ */

    public static void slideFadeIn(JComponent c, int dx, int delayMs, int durationMs) {
        Point end = c.getLocation();
        Color fg = c.getForeground();
        animate(delayMs, durationMs, t -> {
            c.setLocation(end.x + (int) Math.round(dx * (1 - t)), end.y);
            c.setForeground(new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), (int) Math.round(255 * t)));
        }, () -> {
            c.setLocation(end);
            c.setForeground(fg);
        });
    }

    /* ------------------------------------------------------------------ */
    /*  3. Number counter (0 -> value). Re-animates if the text changes    */
    /*     later, e.g. when EMSController loads data after the window opens*/
    /* ------------------------------------------------------------------ */

    public static void animatedCounter(JLabel label, int delayMs, int durationMs) {
        boolean[] internal = {false};
        label.addPropertyChangeListener("text", e -> {
            if (!internal[0]) countTo(label, 0, durationMs, internal);
        });
        countTo(label, delayMs, durationMs, internal);
    }

    private static void countTo(JLabel label, int delayMs, int durationMs, boolean[] internal) {
        Object old = label.getClientProperty("uianim.timer");
        if (old instanceof Timer) ((Timer) old).stop();

        int parsed;
        try {
            parsed = Integer.parseInt(label.getText().trim());
        } catch (NumberFormatException ex) {
            return;
        }
        final int target = parsed;
        if (target <= 0) return;

        Timer t = animate(delayMs, durationMs,
                p -> setText(label, internal, String.valueOf(Math.round(target * p))),
                () -> setText(label, internal, String.valueOf(target)));
        label.putClientProperty("uianim.timer", t);
    }

    private static void setText(JLabel label, boolean[] internal, String text) {
        internal[0] = true;
        try {
            label.setText(text);
        } finally {
            internal[0] = false;
        }
    }

    /* ------------------------------------------------------------------ */
    /*  4. Smooth hover colour on buttons                                  */
    /* ------------------------------------------------------------------ */

    public static void hoverColor(AbstractButton b, Color hover) {
        Color normal = b.getBackground();
        float[] p = {0f, 0f}; // {current, target}
        Timer timer = new Timer(15, null);
        timer.addActionListener(e -> {
            p[0] += (p[1] - p[0]) * 0.3f;
            if (Math.abs(p[1] - p[0]) < 0.02f) {
                p[0] = p[1];
                timer.stop();
            }
            b.setBackground(lerp(normal, hover, p[0]));
        });
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { p[1] = 1f; timer.start(); }
            @Override public void mouseExited(MouseEvent e)  { p[1] = 0f; timer.start(); }
        });
    }

    private static Color lerp(Color a, Color b, float t) {
        return new Color(
                Math.round(a.getRed()   + (b.getRed()   - a.getRed())   * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue()  + (b.getBlue()  - a.getBlue())  * t));
    }
}