package forms;

import java.sql.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.util.Base64;
import javax.swing.table.DefaultTableModel;

public final class DB {
    private static final String URL=System.getenv().getOrDefault("EMS_DB_URL","jdbc:mysql://localhost:3306/eventmanagement2?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Manila");
    private static final String USER=System.getenv().getOrDefault("EMS_DB_USER","root");
    private static final String PASS=System.getenv().getOrDefault("EMS_DB_PASSWORD","");

    static void logout(javax.swing.JFrame frame) {
        Session.clear();
        frame.dispose();
        javax.swing.JFrame login = new javax.swing.JFrame("Event Management System");
        LoginFrame1.apply(login);
        login.setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        login.setVisible(true);
    }

    static void error(Exception ex) {
        ex.printStackTrace();
        javax.swing.JOptionPane.showMessageDialog(null, ex.getMessage(), "Event Manager System", javax.swing.JOptionPane.ERROR_MESSAGE);
    }
    private DB(){}
    private static volatile boolean schemaChecked = false;
    public static Connection getConnection() throws SQLException {
        Connection c = DriverManager.getConnection(URL, USER, PASS);
        if (!schemaChecked) {
            synchronized (DB.class) {
                if (!schemaChecked) {
                    try { ensureCompatibility(c); schemaChecked = true; }
                    catch (SQLException ex) { try { c.close(); } catch (SQLException ignored) {} throw ex; }
                }
            }
        }
        return c;
    }
    private static void ensureCompatibility(Connection c) throws SQLException {
        // Existing installations may have an older Events table. Add columns used by current code.
        ensureColumn(c, "Events", "event_image", "LONGBLOB NULL");
        ensureColumn(c, "Events", "event_end_datetime", "DATETIME NULL");
        ensureColumn(c, "Events", "approval_status", "VARCHAR(20) NOT NULL DEFAULT 'PENDING'");
        ensureColumn(c, "Events", "school_admin_message", "TEXT NULL");
        ensureColumn(c, "Events", "target_program", "VARCHAR(20) NOT NULL DEFAULT 'ALL'");
        ensureColumn(c, "Student", "profile_picture", "LONGBLOB NULL");
        ensureColumn(c, "Student", "is_enabled", "TINYINT(1) NOT NULL DEFAULT 1");
        ensureColumn(c, "EventManager", "is_enabled", "TINYINT(1) NOT NULL DEFAULT 1");
        ensureColumn(c, "Admin", "is_enabled", "TINYINT(1) NOT NULL DEFAULT 1");
        ensureColumn(c, "SchoolAdmin", "is_enabled", "TINYINT(1) NOT NULL DEFAULT 1");
        ensureColumn(c, "Reports", "manager_reply", "TEXT NULL");
        ensureColumn(c, "Reports", "report_status", "VARCHAR(20) NOT NULL DEFAULT 'PENDING'");
        ensureColumn(c, "Reports", "replied_at", "TIMESTAMP NULL");
        try (Statement st = c.createStatement()) { st.executeUpdate("UPDATE Reports SET report_status=CASE WHEN manager_reply IS NOT NULL AND TRIM(manager_reply)<>'' THEN 'REPLIED' ELSE 'PENDING' END"); }
    }
    private static void ensureColumn(Connection c, String table, String column, String definition) throws SQLException {
        try (PreparedStatement q = c.prepareStatement("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=? AND column_name=?")) {
            q.setString(1, table); q.setString(2, column);
            try (ResultSet r = q.executeQuery()) { r.next(); if (r.getInt(1) == 0) try (Statement st = c.createStatement()) { st.executeUpdate("ALTER TABLE `"+table+"` ADD COLUMN `"+column+"` "+definition); } }
        }
    }
    private static byte[] pbkdf2(String password,byte[] salt,int iterations)throws Exception { PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,iterations,256); try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}finally{spec.clearPassword();} }
    public static String hashPassword(String p){try{byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);int iterations=160000;byte[] h=pbkdf2(p,salt,iterations);return "PBKDF2$"+iterations+"$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(h);}catch(Exception e){throw new IllegalStateException(e);}}
    public static boolean verifyPassword(String p,String stored){try{if(stored==null)return false;if(stored.startsWith("PBKDF2$")){String[] a=stored.split("\\$");byte[] h=pbkdf2(p,Base64.getDecoder().decode(a[2]),Integer.parseInt(a[1]));return MessageDigest.isEqual(h,Base64.getDecoder().decode(a[3]));}if(stored.startsWith("SHA256$")){String[] a=stored.split("\\$");byte[] salt=Base64.getDecoder().decode(a[1]);byte[] joined=new byte[salt.length+p.getBytes(StandardCharsets.UTF_8).length];System.arraycopy(salt,0,joined,0,salt.length);System.arraycopy(p.getBytes(StandardCharsets.UTF_8),0,joined,salt.length,p.getBytes(StandardCharsets.UTF_8).length);byte[] h=MessageDigest.getInstance("SHA-256").digest(joined);return MessageDigest.isEqual(h,Base64.getDecoder().decode(a[2]));}return p.equals(stored);}catch(Exception e){return false;}}
    public static User login(String email,String password)throws SQLException{
        String[][] ts={{"Admin","ADMIN"},{"SchoolAdmin","SCHOOL_ADMIN"},{"EventManager","EVENT_MANAGER"},{"Student","STUDENT"}};
        try(Connection c=getConnection()){for(String[] t:ts){String q="SELECT * FROM "+t[0]+" WHERE email=? LIMIT 1";try(PreparedStatement p=c.prepareStatement(q)){p.setString(1,email);try(ResultSet r=p.executeQuery()){if(r.next()){if(!r.getBoolean("is_enabled"))throw new SQLException("This account is disabled. Contact the administrator.");String stored=r.getString("password");if(!verifyPassword(password,stored))return null;if(stored!=null&&!stored.startsWith("SHA256$")&&!stored.startsWith("PBKDF2$")){try(PreparedStatement upgrade=c.prepareStatement("UPDATE "+t[0]+" SET password=? WHERE id=?")){upgrade.setString(1,hashPassword(password));upgrade.setInt(2,r.getInt("id"));upgrade.executeUpdate();}}User u=new User();u.id=r.getInt("id");u.email=email;u.role=t[1];if(t[1].equals("STUDENT")){u.studentId=r.getString("student_id");u.firstName=r.getString("first_name");u.lastName=r.getString("last_name");u.program=r.getString("program");u.section=r.getString("section");}if(t[1].equals("EVENT_MANAGER"))u.department=r.getString("department");return u;}}}}}return null;
    }
    public static boolean registerStudent(String id,String pw,String first,String last,String middle,String ext,int age,String birth,String sex,String address,String program,String section)throws SQLException{
        String q="INSERT INTO Student(student_id,email,password,first_name,last_name,middle_name,extension,age,birthdate,sex,address,program,section,is_enabled) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,1)";
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(q)){int i=1;p.setString(i++,id);p.setString(i++,id);p.setString(i++,hashPassword(pw));p.setString(i++,first);p.setString(i++,last);p.setString(i++,blankNull(middle));p.setString(i++,blankNull(ext));p.setInt(i++,age);p.setDate(i++,Date.valueOf(birth));p.setString(i++,sex);p.setString(i++,address);p.setString(i++,program);p.setString(i,section);p.executeUpdate();return true;}
    }
    private static String blankNull(String s){return s==null||s.trim().isEmpty()?null:s.trim();}
    public static void changePassword(int studentId,String pw)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE Student SET password=? WHERE id=?")){p.setString(1,hashPassword(pw));p.setInt(2,studentId);p.executeUpdate();}}
    public static void updateProfile(int id,String first,String middle,String last,String ext,int age,String address,String sex,String birth,String section,String program)throws SQLException{String q="UPDATE Student SET first_name=?,middle_name=?,last_name=?,extension=?,age=?,address=?,sex=?,birthdate=?,section=?,program=? WHERE id=?";try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(q)){p.setString(1,first);p.setString(2,blankNull(middle));p.setString(3,last);p.setString(4,blankNull(ext));p.setInt(5,age);p.setString(6,address);p.setString(7,sex);p.setDate(8,Date.valueOf(birth));p.setString(9,section);p.setString(10,program);p.setInt(11,id);p.executeUpdate();}}
    public static void savePicture(int id,byte[] bytes)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE Student SET profile_picture=? WHERE id=?")){p.setBytes(1,bytes);p.setInt(2,id);p.executeUpdate();}}
    public static byte[] getPicture(int id)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("SELECT profile_picture FROM Student WHERE id=?")){p.setInt(1,id);try(ResultSet r=p.executeQuery()){return r.next()?r.getBytes(1):null;}}}
    public static DefaultTableModel managerAccounts()throws SQLException{return query("SELECT email,department,IF(is_enabled=1,'Active','Disabled') FROM EventManager ORDER BY department,email",new String[]{"Email","Department","Status"});}
    public static void setManagerEnabled(String email,boolean enabled)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE EventManager SET is_enabled=? WHERE email=?")){p.setBoolean(1,enabled);p.setString(2,email);p.executeUpdate();}}
    public static void createManager(String email,String password,String dept)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO EventManager(email,password,department,is_enabled) VALUES(?,?,?,1)")){p.setString(1,email);p.setString(2,hashPassword(password));p.setString(3,dept);p.executeUpdate();}}
    public static void resetManagerPassword(String email,String password)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE EventManager SET password=? WHERE email=?")){p.setString(1,hashPassword(password));p.setString(2,email);if(p.executeUpdate()!=1)throw new SQLException("Manager account was not found.");}}
    public static void setEnabled(String table,int id,boolean enabled)throws SQLException{if(!table.equals("Student")&&!table.equals("EventManager"))throw new IllegalArgumentException();try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE "+table+" SET is_enabled=? WHERE id=?")){p.setBoolean(1,enabled);p.setInt(2,id);p.executeUpdate();}}
    public static void resetStudentPassword(int id,String email)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE Student SET password=? WHERE id=?")){p.setString(1,hashPassword(email));p.setInt(2,id);p.executeUpdate();}}
    public static int postEvent(int manager,String name,String target,String date,String venue,String desc)throws SQLException{String q="INSERT INTO Events(manager_id,event_name,target_program,event_datetime,venue,description) VALUES(?,?,?,?,?,?)";try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(q,Statement.RETURN_GENERATED_KEYS)){p.setInt(1,manager);p.setString(2,name);p.setString(3,target);p.setTimestamp(4,Timestamp.valueOf(date));p.setString(5,venue);p.setString(6,desc);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();return r.getInt(1);}}}
    public static int postEvent(int manager,String name,String target,String date,String venue,String desc,byte[] image)throws SQLException {
        String q="INSERT INTO Events(manager_id,event_name,target_program,event_datetime,venue,description,event_image,approval_status) VALUES(?,?,?,?,?,?,?,'PENDING')";
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(q,Statement.RETURN_GENERATED_KEYS)) {
            p.setInt(1,manager); p.setString(2,name); p.setString(3,target);
            p.setTimestamp(4,Timestamp.valueOf(date)); p.setString(5,venue); p.setString(6,desc);
            p.setBytes(7,image); p.executeUpdate();
            try(ResultSet r=p.getGeneratedKeys()){r.next();return r.getInt(1);}
        }
    }
    public static int postEvent(int manager,String name,String target,String start,String end,String venue,String desc,byte[] image)throws SQLException {
        String q="INSERT INTO Events(manager_id,event_name,target_program,event_datetime,event_end_datetime,venue,description,event_image,approval_status) VALUES(?,?,?,?,?,?,?,?,'PENDING')";
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(q,Statement.RETURN_GENERATED_KEYS)) {
            p.setInt(1,manager); p.setString(2,name); p.setString(3,target);
            p.setTimestamp(4,Timestamp.valueOf(start)); p.setTimestamp(5,Timestamp.valueOf(end));
            p.setString(6,venue); p.setString(7,desc); p.setBytes(8,image); p.executeUpdate();
            try(ResultSet r=p.getGeneratedKeys()){r.next();return r.getInt(1);}
        }
    }
    public static DefaultTableModel managerEvents(int manager)throws SQLException {
        return query("SELECT id,event_name,target_program,CONCAT(DATE_FORMAT(event_datetime,'%Y-%m-%d %h:%i %p'),' to ',DATE_FORMAT(COALESCE(event_end_datetime,event_datetime),'%Y-%m-%d %h:%i %p')),venue,approval_status,COALESCE(school_admin_message,'') FROM Events WHERE manager_id=? ORDER BY created_at DESC",
          new String[]{"ID","Event","Program","Date & Time","Venue","Status","School Admin Message"},manager);
    }
    public static void approveEvent(int id,String status,String message)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE Events SET approval_status=?,school_admin_message=? WHERE id=?")){p.setString(1,status);p.setString(2,message);p.setInt(3,id);p.executeUpdate();}}
    public static int registerEvent(int event,int student)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO Registrations(event_id,student_id) VALUES(?,?)",Statement.RETURN_GENERATED_KEYS)){p.setInt(1,event);p.setInt(2,student);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();return r.getInt(1);}}}
    public static int getOrRegisterEvent(int event,int student)throws SQLException{
        try(Connection c=getConnection();PreparedStatement q=c.prepareStatement("SELECT id FROM Registrations WHERE event_id=? AND student_id=?")){q.setInt(1,event);q.setInt(2,student);try(ResultSet r=q.executeQuery()){if(r.next())return r.getInt(1);}}
        try{return registerEvent(event,student);}catch(SQLIntegrityConstraintViolationException ex){try(Connection c=getConnection();PreparedStatement q=c.prepareStatement("SELECT id FROM Registrations WHERE event_id=? AND student_id=?")){q.setInt(1,event);q.setInt(2,student);try(ResultSet r=q.executeQuery()){if(r.next())return r.getInt(1);} }throw ex;}
    }
    public static void recordAttendance(int registration,int manager)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("INSERT IGNORE INTO Attendance(registration_id,scanned_by) VALUES(?,?)")){p.setInt(1,registration);p.setInt(2,manager);p.executeUpdate();}}
    public static void sendReport(int event,int student,String text)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO Reports(event_id,student_id,report_text) VALUES(?,?,?)")){p.setInt(1,event);p.setInt(2,student);p.setString(3,text);p.executeUpdate();}}
    public static void replyReport(int report,String reply)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE Reports SET manager_reply=?,report_status='REPLIED',replied_at=NOW() WHERE id=?")){p.setString(1,reply);p.setInt(2,report);p.executeUpdate();}}
    public static DefaultTableModel model(String[] cols){return new DefaultTableModel(cols,0){public boolean isCellEditable(int r,int c){return false;}};}
    public static DefaultTableModel query(String sql,String[] cols,Object... args)throws SQLException{DefaultTableModel m=model(cols);try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);try(ResultSet r=p.executeQuery()){while(r.next()){Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++)row[i]=r.getObject(i+1);m.addRow(row);}}}return m;}
    public static int scalar(String sql,Object... args)throws SQLException{try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);try(ResultSet r=p.executeQuery()){return r.next()?r.getInt(1):0;}}}
    // ------------------------- role-specific live data operations -------------------------
    public static DefaultTableModel adminStudents(String program, String section, String search) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT student_id,first_name,last_name,COALESCE(middle_name,''),COALESCE(extension,''),age,birthdate,sex,address,section,program,IF(is_enabled=1,'Active','Disabled') FROM Student WHERE 1=1");
        java.util.List<Object> args = new java.util.ArrayList<>();
        if (program != null && !program.equals("All Programs")) { sql.append(" AND program=?"); args.add(program); }
        if (section != null && !section.equals("All Sections")) {
            if(section.equals("1st Year")||section.equals("2nd Year")||section.equals("3rd Year")||section.equals("4th Year")){sql.append(" AND section LIKE ?");args.add(section.substring(0,1)+"%");}
            else { sql.append(" AND section=?"); args.add(section); }
        }
        if (search != null && !search.isBlank()) { sql.append(" AND (student_id LIKE ? OR first_name LIKE ? OR last_name LIKE ?)"); String x="%"+search.trim()+"%"; args.add(x);args.add(x);args.add(x); }
        sql.append(" ORDER BY program,section,last_name,first_name");
        return query(sql.toString(), new String[]{"StudentID","FirstName","LastName","MiddleName","Ext.","Age","BirthDate","Sex","Address","Section","Program","Status"}, args.toArray());
    }
    public static DefaultTableModel adminApprovedEvents() throws SQLException {
        return query("SELECT e.id,e.event_name,e.target_program,CONCAT(DATE_FORMAT(e.event_datetime,'%Y-%m-%d %h:%i %p'),' to ',DATE_FORMAT(COALESCE(e.event_end_datetime,e.event_datetime),'%Y-%m-%d %h:%i %p')),e.venue,em.department,(SELECT COUNT(*) FROM Registrations r WHERE r.event_id=e.id) AS attendees FROM Events e JOIN EventManager em ON em.id=e.manager_id WHERE e.approval_status='APPROVED' ORDER BY e.event_datetime DESC",
            new String[]{"ID","Event","Program","Date & Time","Venue","Department","Attendees"});
    }
    public static DefaultTableModel schoolEvents(String status) throws SQLException {
        String sql="SELECT e.id,e.event_name,e.target_program,CONCAT(DATE_FORMAT(e.event_datetime,'%Y-%m-%d %h:%i %p'),' to ',DATE_FORMAT(COALESCE(e.event_end_datetime,e.event_datetime),'%Y-%m-%d %h:%i %p')),e.venue,e.description,COALESCE(e.school_admin_message,''),e.approval_status,COALESCE(em.email,'Unknown Manager') FROM Events e LEFT JOIN EventManager em ON em.id=e.manager_id";
        if (status != null && !status.equalsIgnoreCase("ALL")) sql += " WHERE e.approval_status=?";
        sql += " ORDER BY e.created_at DESC";
        String[] cols={"ID","Event","Program","Date & Time","Venue","Description","Message","Status","Manager"};
        return status == null || status.equalsIgnoreCase("ALL") ? query(sql,cols) : query(sql,cols,status.toUpperCase());
    }
    public static DefaultTableModel managerReports(int managerId) throws SQLException {
        return query("SELECT r.id,e.event_name,r.report_text,r.created_at,COALESCE(r.manager_reply,'') FROM Reports r JOIN Events e ON e.id=r.event_id WHERE e.manager_id=? ORDER BY r.created_at DESC",
            new String[]{"ID","Event","Report Message","Date Submitted","Manager Reply"},managerId);
    }
    public static void replyReport(int reportId,int managerId,String reply) throws SQLException {
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE Reports r JOIN Events e ON e.id=r.event_id SET r.manager_reply=?,r.report_status='REPLIED',r.replied_at=NOW() WHERE r.id=? AND e.manager_id=?")) {
            p.setString(1,reply);p.setInt(2,reportId);p.setInt(3,managerId);
            if(p.executeUpdate()!=1) throw new SQLException("Report not found or it does not belong to your events.");
        }
    }
    public static DefaultTableModel studentReportEvents(int studentId) throws SQLException {
        return query("SELECT e.id,e.event_name FROM Registrations r JOIN Events e ON e.id=r.event_id WHERE r.student_id=? AND e.approval_status='APPROVED' ORDER BY e.event_datetime DESC",
            new String[]{"ID","Event"},studentId);
    }
    public static void sendStudentReport(int studentId,int eventId,String text)throws SQLException {
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO Reports(event_id,student_id,report_text) SELECT e.id,?,? FROM Events e JOIN Registrations r ON r.event_id=e.id AND r.student_id=? WHERE e.id=? AND e.approval_status='APPROVED' LIMIT 1")) {
            p.setInt(1,studentId);p.setString(2,text);p.setInt(3,studentId);p.setInt(4,eventId);
            if(p.executeUpdate()!=1) throw new SQLException("Choose an event you have registered for.");
        }
    }
    public static void sendStudentReport(int studentId,String eventName,String text)throws SQLException {
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO Reports(event_id,student_id,report_text) SELECT e.id,?,? FROM Events e JOIN Registrations r ON r.event_id=e.id AND r.student_id=? WHERE e.event_name=? AND e.approval_status='APPROVED' LIMIT 1")) {
            p.setInt(1,studentId);p.setString(2,text);p.setInt(3,studentId);p.setString(4,eventName);
            if(p.executeUpdate()!=1) throw new SQLException("Choose an event you have registered for.");
        }
    }
    public static DefaultTableModel studentReports(int studentId) throws SQLException {
        return query("SELECT e.event_name,r.report_text,DATE_FORMAT(r.created_at,'%b %d, %Y'),COALESCE(r.manager_reply,''),COALESCE(r.report_status,'PENDING') FROM Reports r JOIN Events e ON e.id=r.event_id WHERE r.student_id=? ORDER BY r.created_at DESC",
            new String[]{"Event","Report","Date","ManagerReply","Status"},studentId);
    }
    public static DefaultTableModel studentApprovedEvents(int studentId) throws SQLException {
        // Keep showing every approved event available to this student's program,
        // whether or not the student has registered. The Registered column is informational only.
        return query("SELECT e.id,e.event_name,CONCAT("+
            "CASE WHEN DATE(COALESCE(e.event_end_datetime,e.event_datetime))=DATE(e.event_datetime) "+
            "THEN TRIM(DATE_FORMAT(e.event_datetime,'%b %e, %Y')) "+
            "WHEN YEAR(e.event_datetime)=YEAR(COALESCE(e.event_end_datetime,e.event_datetime)) AND MONTH(e.event_datetime)=MONTH(COALESCE(e.event_end_datetime,e.event_datetime)) "+
            "THEN CONCAT(TRIM(DATE_FORMAT(e.event_datetime,'%b %e')),'–',TRIM(DATE_FORMAT(COALESCE(e.event_end_datetime,e.event_datetime),'%e')) ,', ',DATE_FORMAT(e.event_datetime,'%Y')) "+
            "ELSE CONCAT(TRIM(DATE_FORMAT(e.event_datetime,'%b %e, %Y')),'–',TRIM(DATE_FORMAT(COALESCE(e.event_end_datetime,e.event_datetime),'%b %e, %Y'))) END, "+
            "' | ',DATE_FORMAT(e.event_datetime,'%l:%i %p'),'–',DATE_FORMAT(COALESCE(e.event_end_datetime,e.event_datetime),'%l:%i %p')),e.venue,IF(e.target_program='ALL','All Programs',e.target_program),e.description,e.event_image,IF(r.id IS NULL,0,1) FROM Events e JOIN Student s ON s.id=? LEFT JOIN Registrations r ON r.event_id=e.id AND r.student_id=s.id WHERE e.approval_status='APPROVED' AND (e.target_program='ALL' OR e.target_program=s.program) ORDER BY e.event_datetime ASC",
            new String[]{"ID","Event","Date","Venue","Program","Description","Image","Registered"},studentId);
    }
    public static int registerApprovedEvent(int eventId,int studentId) throws SQLException {
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("SELECT e.target_program,e.approval_status,s.program FROM Events e JOIN Student s ON s.id=? WHERE e.id=?")) {
            p.setInt(1,studentId);p.setInt(2,eventId);
            try(ResultSet r=p.executeQuery()) { if(!r.next()) throw new SQLException("Event or student was not found."); if(!"APPROVED".equalsIgnoreCase(r.getString(2))) throw new SQLException("Only approved events can be registered."); String target=r.getString(1); if(!"ALL".equalsIgnoreCase(target)&&!target.equalsIgnoreCase(r.getString(3))) throw new SQLException("This event is not available for your program."); }
        }
        return getOrRegisterEvent(eventId,studentId);
    }
    public static String registrationQrPayload(int registrationId) { return "USTP-JASAAN|REG|"+registrationId; }
    /** Loads the profile photo for a QR registration only when it belongs to this manager's event. */
    public static byte[] studentPictureForRegistrationQr(String payload,int managerId) throws SQLException {
        String token=payload==null?"":payload.trim();
        if(token.startsWith("USTP-JASAAN|REG|")) token=token.substring("USTP-JASAAN|REG|".length());
        final int registrationId;
        try { registrationId=Integer.parseInt(token); }
        catch(NumberFormatException ex) { throw new SQLException("Invalid event registration QR code."); }
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement(
                "SELECT s.profile_picture FROM Registrations r JOIN Student s ON s.id=r.student_id JOIN Events e ON e.id=r.event_id WHERE r.id=? AND e.manager_id=? AND e.approval_status='APPROVED'")) {
            p.setInt(1,registrationId);
            p.setInt(2,managerId);
            try(ResultSet r=p.executeQuery()) { return r.next()?r.getBytes(1):null; }
        }
    }

    public static String[] recordAttendanceQr(String payload,int managerId) throws SQLException {
        String token=payload==null?"":payload.trim();
        if(token.startsWith("USTP-JASAAN|REG|")) token=token.substring("USTP-JASAAN|REG|".length());
        final int registrationId; try { registrationId=Integer.parseInt(token); } catch(NumberFormatException ex) { throw new SQLException("Invalid event registration QR code."); }
        try(Connection c=getConnection()) {
            String[] data;
            try(PreparedStatement p=c.prepareStatement("SELECT s.student_id,CONCAT(s.first_name,' ',s.last_name),s.program,s.section,e.event_name FROM Registrations r JOIN Student s ON s.id=r.student_id JOIN Events e ON e.id=r.event_id WHERE r.id=? AND e.manager_id=? AND e.approval_status='APPROVED'")) {
                p.setInt(1,registrationId);p.setInt(2,managerId);
                try(ResultSet r=p.executeQuery()) { if(!r.next()) throw new SQLException("This QR is not for an approved event owned by your manager account."); data=new String[]{r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),""}; }
            }
            try(PreparedStatement ins=c.prepareStatement("INSERT IGNORE INTO Attendance(registration_id,scanned_by) VALUES(?,?)")){ins.setInt(1,registrationId);ins.setInt(2,managerId);int n=ins.executeUpdate();if(n==0)throw new SQLException("Attendance was already recorded for this registration.");}
            return data;
        }
    }
    public static DefaultTableModel managerAttendance(int managerId) throws SQLException {
        return query("SELECT s.student_id,CONCAT(s.first_name,' ',s.last_name),s.program,s.section,e.event_name,COALESCE(DATE_FORMAT(a.attended_at,'%b %d, %Y %h:%i %p'),''),IF(a.id IS NULL,'Not Yet Recorded','Present') FROM Registrations r JOIN Student s ON s.id=r.student_id JOIN Events e ON e.id=r.event_id LEFT JOIN Attendance a ON a.registration_id=r.id WHERE e.manager_id=? ORDER BY e.event_datetime DESC,s.last_name,s.first_name",
            new String[]{"Student ID","Name","Program","Section","Event","Date & Time","Status"},managerId);
    }
    public static int studentRegisteredCount(int studentId)throws SQLException{return scalar("SELECT COUNT(*) FROM Registrations WHERE student_id=?",studentId);}
    public static int studentReportCount(int studentId)throws SQLException{return scalar("SELECT COUNT(*) FROM Reports WHERE student_id=?",studentId);}
    public static int studentActiveEventCount(int studentId)throws SQLException{
        // Active Events means all upcoming approved events available to this student,
        // not only the events they have registered for.
        return scalar("SELECT COUNT(*) FROM Events e JOIN Student s ON s.id=? WHERE e.approval_status='APPROVED' AND COALESCE(e.event_end_datetime,e.event_datetime)>=NOW() AND (e.target_program='ALL' OR e.target_program=s.program)",studentId);
    }
    public static String[] studentProfile(int studentId)throws SQLException {
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("SELECT first_name,last_name,COALESCE(middle_name,''),COALESCE(extension,''),age,address,sex,birthdate,section,program FROM Student WHERE id=?")){p.setInt(1,studentId);try(ResultSet r=p.executeQuery()){if(!r.next())return null;String[] a=new String[10];for(int i=0;i<10;i++)a[i]=String.valueOf(r.getObject(i+1));return a;}}
    }
    public static void approveEvent(int id,int schoolAdminId,String status,String message)throws SQLException {
        if(!status.equals("APPROVED")&&!status.equals("DISAPPROVED"))throw new IllegalArgumentException("Invalid status");
        try(Connection c=getConnection();PreparedStatement p=c.prepareStatement("UPDATE Events SET approval_status=?,school_admin_message=? WHERE id=?")){p.setString(1,status);p.setString(2,blankNull(message));p.setInt(3,id);if(p.executeUpdate()!=1)throw new SQLException("Event not found.");}
    }
    public static final class User{public int id;public String email,role,studentId,firstName,lastName,program,section,department;}
}
