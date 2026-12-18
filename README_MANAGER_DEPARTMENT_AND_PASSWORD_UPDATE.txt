Manager department and password update

1. Program-department Event Manager accounts (BSIT, BSNAME, BSTCM, BSESM, BSMET)
   now have their event audience fixed to their own program in Manager Post Event.
   The audience combo box is disabled for those accounts, and the submit logic also
   enforces the department so the target program cannot be changed through the UI.
2. Non-program departments (for example Registrar, Guidance, Student Affairs, Library,
   or Other) retain the existing audience selection behavior.
3. Admin > Create Manager Account now has a Change Password button below the account
   table, beside Enable/Disable. Select a manager row, enter and confirm the new password,
   then save. Passwords are stored using the existing PBKDF2 password hashing method.
4. No database schema migration is required. Existing manager accounts and events remain.

Build check: ant clean jar completed successfully.
