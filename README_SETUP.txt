USTP JASAAN EVENT MANAGER SYSTEM
================================

THIS UPDATE
-----------
The existing JFrame layouts, colors, animations, and USTP image assets were kept.
The following existing screens are now connected to the MySQL data layer:

ADMIN
- Registered students loaded from MySQL, filterable by program, year level, or section.
- Enable/disable student accounts.
- Reset a student's password to the student's school ID/email.
- Approved events and registration counts.
- Create, list, enable, and disable event manager accounts.

EVENT MANAGER
- Post events with an uploaded image; new events are PENDING approval.
- My Posted Events is scoped to the signed-in manager and displays approval status/message.
- Attendance table is scoped to the signed-in manager's events and lists all registrations,
  including students whose attendance has not yet been recorded.
- QR attendance validates that the registration belongs to an approved event posted by
  the currently signed-in manager. Duplicate scans are rejected.
- Attendance export supports XLSX, PDF, and CSV.
- Reports are scoped to the signed-in manager's events. The manager view does not show
  the student's name or school ID. Manager replies are saved to MySQL.

SCHOOL ADMIN
- Loads posted events from MySQL.
- Approves or disapproves events and stores the disapproval reason for the manager.

STUDENT
- Registration uses the 10-digit school ID as both login email and unique student ID.
- Approved events for ALL programs or the student's own program are shown.
- Registration is stored once per student/event. QR code payload contains the registration
  reference, which the manager scanner resolves securely to the student and event.
- Student profile details, profile picture, and password changes are saved to MySQL.
- Dashboard totals and event cards are loaded from MySQL.
- Anonymous report submission is available only for events the student registered for.
  The database retains the student reference so the student can see their own submissions;
  manager report queries intentionally omit all student identity fields.

DATABASE SETUP
--------------
1. Back up your current eventmanagement2 database first.
2. Start MySQL Server 8.x.
3. Open MySQL Workbench and execute database/eventmanagement2.sql.
   This creates the database/tables and ensures the default Admin and School Admin rows exist.
4. If you already had an older Events table and saw "Unknown column event_image", execute
   database/migrate_event_image.sql. The application also attempts to add the compatibility
   columns on its first database connection, but running the migration explicitly is advised.
5. The app's default connection is:
      jdbc:mysql://localhost:3306/eventmanagement2?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Manila
      user: root
      password: (blank)
   If your MySQL root account has a password, set EMS_DB_PASSWORD. You can also set
   EMS_DB_URL and EMS_DB_USER, or edit the constants at the top of forms/DB.java.

DEFAULT ACCOUNTS
----------------
Admin:        admin@ustp.edu.ph / admin123
School Admin: schooladmin@ustp.edu.ph / school123
The default passwords are changed into salted PBKDF2 hashes after first successful login.
New student and manager passwords are also stored as PBKDF2 hashes.

CLEAR EXISTING DATA
-------------------
- To clear ONLY all existing complaints/reports while keeping students, events, registrations,
  attendance, and manager accounts, execute database/clear_reports.sql.
- To clear ALL student accounts and ALL posted events (including linked registrations,
  attendance, and reports) while preserving Admin, SchoolAdmin, and EventManager accounts,
  execute database/reset_student_accounts_and_events.sql.
Both actions are permanent. Back up first.

OPEN / RUN IN NETBEANS
----------------------
1. Extract the ZIP.
2. Open the eventmanagement2A folder as an existing NetBeans project.
3. Use JDK 21 or newer.
4. Check Libraries / nbproject/project.properties. The original project references some
   dependency JARs by an absolute Windows path from the original computer. If that path does
   not exist on your PC, re-add the libraries from your own JAR folder:
      - MySQL Connector/J 8.x (database connection)
      - ZXing core + javase (real QR generation and decoding)
      - webcam-capture 0.3.12 + BridJ + SLF4J API (webcam access)
   Keep only one compatible ZXing core/javase version on the runtime classpath.
5. Run forms.LoginFrame1.

BUILD CHECK
-----------
`ant clean jar` completed successfully with OpenJDK 21 in the preparation environment.
The XLSX archive structure and generated PDF file were also smoke-tested.

IMPORTANT TESTING LIMIT
-----------------------
This environment did not have your MySQL Server, webcam hardware, or your Windows dependency
folder, so I could not perform a live database login, physical camera scan, or end-to-end test
against your local machine. The Java source compiles, but you must run the SQL setup/migration,
verify the JDBC/JAR paths, and test with your local MySQL and camera. The webcam scan requires
the webcam-capture and ZXing JARs listed above at runtime.

SCHOOL ADMIN EVENT PANEL FIX (December 2026)
- The School Admin panel now loads all event records from MySQL as soon as the window opens.
- The panel automatically checks for new or updated events every 4 seconds while it is open.
- Returning focus to the School Admin window also refreshes the event list.
- The event query uses a LEFT JOIN to the EventManager table so an event row is not hidden if its manager account lookup is missing.
- Newly posted events remain PENDING until the School Admin approves or disapproves them.
