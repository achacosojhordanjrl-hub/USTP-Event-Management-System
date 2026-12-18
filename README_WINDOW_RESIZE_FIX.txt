WINDOW RESIZE FIX

Updated AppNavigation.java so navigation preserves the current JFrame bounds and
maximized state. When a student opens the event-registration screen from the
Dashboard's View Details action, the new screen remains maximized instead of
showing at its packed/preferred size. The existing UI design and event-card
layout were not changed.

Build verification: ant clean jar completed successfully.
Runtime behavior should be verified on the user's Windows/NetBeans/MySQL setup.
