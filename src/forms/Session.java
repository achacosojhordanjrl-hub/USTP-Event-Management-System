package forms;
public final class Session {

    static String name;
    static Object[] email;
private Session(){} public static DB.User user; public static void clear(){user=null;} public static boolean isRole(String role){return user!=null && role.equals(user.role);} }
