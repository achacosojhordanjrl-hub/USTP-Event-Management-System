package forms;

import javax.swing.JFrame;
import javax.swing.JOptionPane;

/** Central navigation for the existing role-specific Swing screens. */
public final class AppNavigation {
    private AppNavigation() {}

    public static void open(JFrame current, String page) {
        if (page == null) return;
        String key = page.trim().toUpperCase().replace('&', ' ').replace('/', ' ').replaceAll("\\s+", "_");
        if (key.equals("LOGOUT")) {
            int answer = JOptionPane.showConfirmDialog(current, "Are you sure you want to log out?",
                    "Logout", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (answer == JOptionPane.YES_OPTION) DB.logout(current);
            return;
        }

        JFrame next = null;
        switch (key) {
            case "DASHBOARD": next = new StudentDashboardFrame1(); break;
            case "PROFILE": next = new StudentProfileFrame1(); break;
            case "EVENT_REGISTRATION":
            case "EVENT__REGISTRATION": next = new StudentEventRegistrationCardFrame1(); break;
            case "REPORTS":
                if (Session.isRole("EVENT_MANAGER")) next = new ManagerReplyReportFrame1();
                else if (Session.isRole("STUDENT")) next = new StudentReportFrame1();
                break;
            case "POST_EVENT": next = new ManagerPostEventFrame1(); break;
            case "SCAN_QR_ATTENDANCE":
                if (!Session.isRole("EVENT_MANAGER")) {
                    JOptionPane.showMessageDialog(current, "Please log in with an Event Manager account before opening Scan QR / Attendance.", "Session Required", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                next = new ManagerScanQrAttendanceForm1(); break;
            case "MY_POSTED_EVENT":
            case "POSTED_EVENT": next = new ManageMyPostedEventFrame1(); break;
            case "STUDENT": next = new AdminRegisteredStudentFrame(); break;
            case "CREATE_MANAGER": next = new AdminCreateManagerAccountFrame(); break;
            case "EVENTS_APPROVED": next = new AdminApprovedEventFrame(); break;
            case "SCHOOL_ADMIN": next = new SchoolAdminFrame1(); break;
            default: return;
        }
        if (next != null) {
            // Keep the same window state when navigating between screens.
            // In particular, opening an event/details screen must not restore a
            // maximized application window to its packed/preferred size.
            boolean keepMaximized = current != null
                    && (current.getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
            if (current != null && !keepMaximized) {
                next.setBounds(current.getBounds());
                next.setLocation(current.getLocation());
            }
            if (keepMaximized) {
                next.setExtendedState(JFrame.MAXIMIZED_BOTH);
            }
            next.setVisible(true);
            if (keepMaximized) {
                // Apply once more after showing to override any constructor/pack sizing.
                next.setExtendedState(JFrame.MAXIMIZED_BOTH);
            }
            if (current != null) current.dispose();
        }
    }
}
