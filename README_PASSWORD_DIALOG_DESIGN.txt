CHANGE PASSWORD DIALOG DESIGN UPDATE

- Replaced the plain Swing password prompt with a custom modal dialog styled to match the existing Admin navy-and-gold interface.
- Added a navy header with lock icon, manager email/account identity, labeled password fields, live password-length feedback, and styled Cancel / Save New Password buttons.
- Retained the existing minimum 8-character validation, confirmation matching, and DB.resetManagerPassword(...) update flow.
- No database schema changes are required.
- Existing logo and image assets were not modified.

Build verification: ant clean jar completed successfully.
