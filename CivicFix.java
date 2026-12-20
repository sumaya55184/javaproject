/*
 * CivicFix - Smart Civic Issue Reporting
 * Online-compiler version: pure Java (no JDBC / no external library) + console menu.
 * The 7 tables are kept in memory; JOIN / GROUP BY work is done in Java.
 *
 * Registration needs a valid NID number (10, 13 or 17 digits, unique).
 * Login is by email. "View all database tables" is now in the ADMIN menu (option 9).
 *
 * Demo logins:
 *   admin@civicfix.com    (admin)
 *   officer@civicfix.com  (department)
 *   rahim@mail.com        (citizen)
 *   sumaya@mail.com       (citizen, has a Resolved complaint waiting for feedback)
 *
 * If the compiler has no input box, the program runs an automatic demo.
 */
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Predicate;

public class CivicFix {
    static final String[] STATUSES = {"Pending", "In Progress", "Resolved"};

    // ---------------------------------------------------------------- tables
    static final String[] TABLE_NAMES = {"users", "categories", "departments", "complaints",
            "assignments", "complaint_status", "feedback"};
    static final String[][] TABLE_COLS = {
            {"user_id", "full_name", "email", "role", "nid"},
            {"category_id", "category_name", "description"},
            {"dept_id", "dept_name", "contact_email"},
            {"complaint_id", "user_id", "category_id", "title", "submitted_at"},
            {"assignment_id", "complaint_id", "dept_id", "assigned_at"},
            {"complaint_id", "status", "updated_at"},
            {"feedback_id", "complaint_id", "user_id", "rating", "comments"}};

    final List<String[]> users = new ArrayList<>();
    final List<String[]> categories = new ArrayList<>();
    final List<String[]> departments = new ArrayList<>();
    final List<String[]> complaints = new ArrayList<>();
    final List<String[]> assignments = new ArrayList<>();
    final List<String[]> statuses = new ArrayList<>();
    final List<String[]> feedback = new ArrayList<>();
    final List<List<String[]>> allTables = Arrays.asList(users, categories, departments,
            complaints, assignments, statuses, feedback);

    final Scanner in = new Scanner(System.in);
    String[] user = null; // {id, name, role}

    static class Res {
        boolean ok; String msg; int id;
        Res(boolean ok, String msg, int id) { this.ok = ok; this.msg = msg; this.id = id; }
    }

    // ---------------------------------------------------------------- seed data
    static final String[][] USERS = {
            {"CivicFix Admin", "admin@civicfix.com", "admin", "1000000001"},
            {"Department Officer", "officer@civicfix.com", "department", "1000000002"},
            {"Rahim Ahmed", "rahim@mail.com", "citizen", "1990000003"},
            {"Karim Hossain", "karim@mail.com", "citizen", "1990000004"},
            {"Nusrat Jahan", "nusrat@mail.com", "citizen", "1990000005"},
            {"Sumaya Akter", "sumaya@mail.com", "citizen", "1990000006"},
            {"Tanvir Ahmed", "tanvir@mail.com", "citizen", "1990000007"},
            {"Farhana Islam", "farhana@mail.com", "citizen", "1990000008"}};
    static final String[][] CATEGORIES = {
            {"Road Damage", "Broken roads, potholes and damaged streets"},
            {"Water Supply", "Water leakage or supply problems"},
            {"Drainage Issues", "Blocked drains and flooding"},
            {"Garbage Pileups", "Uncollected waste and bins"},
            {"Streetlights", "Broken poles and dark zones"}};
    static final String[][] DEPARTMENTS = {
            {"Roads & Highways", "roads@city.gov"},
            {"Water Authority", "water@city.gov"},
            {"Drainage Authority", "drain@city.gov"},
            {"Waste Management", "waste@city.gov"},
            {"Electricity Board", "power@city.gov"}};
    // {citizen email, category, title, status, department (or null), submitted_at}
    static final String[][] SAMPLE_COMPLAINTS = {
            {"rahim@mail.com", "Road Damage", "Large pothole on Mirpur Road near bus stop", "Resolved", "Roads & Highways", "2026-12-01 09:15:00"},
            {"karim@mail.com", "Drainage Issues", "Blocked drain causing waterlogging in Block C", "In Progress", "Drainage Authority", "2026-12-02 11:30:00"},
            {"nusrat@mail.com", "Garbage Pileups", "Garbage not collected for one week at Sector 7", "Resolved", "Waste Management", "2026-12-02 16:45:00"},
            {"sumaya@mail.com", "Streetlights", "Streetlight not working on Lane 12", "In Progress", "Electricity Board", "2026-12-03 19:10:00"},
            {"tanvir@mail.com", "Water Supply", "Water pipe leakage in front of the market", "Resolved", "Water Authority", "2026-12-04 08:20:00"},
            {"rahim@mail.com", "Garbage Pileups", "Overflowing dustbin near the school gate", "Pending", null, "2026-12-05 10:00:00"},
            {"farhana@mail.com", "Road Damage", "Broken road surface after recent rain", "In Progress", "Roads & Highways", "2026-12-06 13:25:00"},
            {"karim@mail.com", "Streetlights", "Dark zone near the park, three poles broken", "Pending", null, "2026-12-07 20:05:00"},
            {"nusrat@mail.com", "Drainage Issues", "Open drain without cover near the mosque", "In Progress", "Drainage Authority", "2026-12-08 09:40:00"},
            {"sumaya@mail.com", "Water Supply", "Low water pressure for three days", "Resolved", "Water Authority", "2026-12-09 07:55:00"},
            {"tanvir@mail.com", "Road Damage", "Pothole on the highway service lane", "Pending", null, "2026-12-10 15:30:00"},
            {"farhana@mail.com", "Garbage Pileups", "Illegal waste dumping at the corner plot", "Pending", null, "2026-12-11 12:15:00"}};
    // {index in SAMPLE_COMPLAINTS, rating, comment} - only for Resolved complaints
    static final String[][] SAMPLE_FEEDBACK = {
            {"0", "5", "Pothole fixed within three days. Excellent work!"},
            {"2", "4", "Garbage was cleared, but it took a few days."},
            {"4", "3", "Leak repaired, road is still wet and needs cleaning."}};

    CivicFix() { seed(); }

    static String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    static String[] find(List<String[]> t, int col, String val) {
        for (String[] r : t) if (r[col].equals(val)) return r;
        return null;
    }

    void seed() {
        for (String[] u : USERS) users.add(new String[]{"" + (users.size() + 1), u[0], u[1], u[2], u[3]});
        for (String[] c : CATEGORIES) categories.add(new String[]{"" + (categories.size() + 1), c[0], c[1]});
        for (String[] d : DEPARTMENTS) departments.add(new String[]{"" + (departments.size() + 1), d[0], d[1]});

        List<String[]> ids = new ArrayList<>(); // {complaint id, user id}
        for (String[] s : SAMPLE_COMPLAINTS) {
            String uid = find(users, 2, s[0])[0];
            String catId = find(categories, 1, s[1])[0];
            String cid = "" + (complaints.size() + 1);
            complaints.add(new String[]{cid, uid, catId, s[2], s[5]});
            statuses.add(new String[]{cid, s[3], s[5]});
            if (s[4] != null) {
                String did = find(departments, 1, s[4])[0];
                assignments.add(new String[]{"" + (assignments.size() + 1), cid, did, s[5]});
            }
            ids.add(new String[]{cid, uid});
        }
        for (String[] f : SAMPLE_FEEDBACK) {
            String[] ref = ids.get(Integer.parseInt(f[0]));
            feedback.add(new String[]{"" + (feedback.size() + 1), ref[0], ref[1], f[1], f[2]});
        }
    }

    // ---------------------------------------------------------------- display helpers
    static void show(String title, String[] cols, List<String[]> data) {
        int n = cols.length;
        int[] w = new int[n];
        for (int i = 0; i < n; i++) {
            w[i] = cols[i].length();
            for (String[] r : data) w[i] = Math.max(w[i], r[i].length());
            w[i] = Math.min(34, w[i]);
        }
        System.out.println("\n[" + title + "]");
        System.out.println(fmt(cols, w));
        StringBuilder sep = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i > 0) sep.append("-+-");
            for (int k = 0; k < w[i]; k++) sep.append('-');
        }
        System.out.println(sep);
        for (String[] r : data) System.out.println(fmt(r, w));
        System.out.println("(" + data.size() + " row" + (data.size() != 1 ? "s" : "") + ")");
    }

    static String fmt(String[] vals, int[] w) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < vals.length; i++) {
            String v = vals[i];
            if (v.length() > w[i]) v = v.substring(0, w[i] - 1) + "~";
            if (i > 0) sb.append(" | ");
            sb.append(v);
            for (int k = v.length(); k < w[i]; k++) sb.append(' ');
        }
        return sb.toString();
    }

    String statusOf(String cid) { return find(statuses, 0, cid)[1]; }

    /** Complaints with citizen, category, department and status (the JOIN query). */
    void tracking(String title, Predicate<String[]> where) {
        List<String[]> rows = new ArrayList<>();
        for (String[] c : complaints) {
            if (where != null && !where.test(c)) continue;
            String dept = "Not assigned";
            String[] a = find(assignments, 1, c[0]);
            if (a != null) dept = find(departments, 0, a[2])[1];
            rows.add(new String[]{c[0], find(users, 0, c[1])[1], c[3],
                    find(categories, 0, c[2])[1], dept, statusOf(c[0]), c[4]});
        }
        show(title, new String[]{"ID", "Citizen", "Title", "Category", "Department", "Status", "Submitted"}, rows);
    }

    boolean unresolved(String[] c) { return !statusOf(c[0]).equals("Resolved"); }

    void viewAllTables() {
        for (int i = 0; i < TABLE_NAMES.length; i++)
            show("TABLE: " + TABLE_NAMES[i], TABLE_COLS[i], allTables.get(i));
    }

    void listCategories() {
        show("Categories", new String[]{"ID", "Name", "Description"}, categories);
    }

    void listDepartments() {
        show("Departments", new String[]{"ID", "Name", "Email"}, departments);
    }

    void report() {
        // complaints by category (JOIN + GROUP BY)
        List<String[]> cats = new ArrayList<>(categories);
        cats.sort(Comparator.comparing((String[] r) -> r[1]));
        List<int[]> counts = new ArrayList<>();
        List<String[]> catRows = new ArrayList<>();
        for (String[] cat : cats) {
            int[] k = new int[4]; // total, pending, inprogress, resolved
            for (String[] c : complaints) {
                if (!c[2].equals(cat[0])) continue;
                k[0]++;
                String s = statusOf(c[0]);
                if (s.equals("Pending")) k[1]++;
                else if (s.equals("In Progress")) k[2]++;
                else k[3]++;
            }
            if (k[0] == 0) continue;
            counts.add(k);
            catRows.add(new String[]{cat[1], "" + k[0], "" + k[1], "" + k[2], "" + k[3]});
        }
        catRows.sort((a, b) -> Integer.parseInt(b[1]) - Integer.parseInt(a[1]));
        show("Complaints by category (JOIN + GROUP BY)",
                new String[]{"Category", "Total", "Pending", "InProgress", "Resolved"}, catRows);

        // department workload & average rating
        List<String[]> depts = new ArrayList<>(departments);
        depts.sort(Comparator.comparing((String[] r) -> r[1]));
        List<String[]> depRows = new ArrayList<>();
        for (String[] d : depts) {
            int assigned = 0, n = 0, sum = 0;
            for (String[] a : assignments) {
                if (!a[2].equals(d[0])) continue;
                assigned++;
                for (String[] f : feedback)
                    if (f[1].equals(a[1])) { n++; sum += Integer.parseInt(f[3]); }
            }
            String avg = n == 0 ? "" : "" + Math.round(sum * 100.0 / n) / 100.0;
            depRows.add(new String[]{d[1], "" + assigned, avg});
        }
        depRows.sort((a, b) -> Integer.parseInt(b[1]) - Integer.parseInt(a[1]));
        show("Department workload & average rating",
                new String[]{"Department", "Assigned", "AvgRating"}, depRows);
    }

    void showFeedback() {
        List<String[]> rows = new ArrayList<>();
        for (String[] f : feedback)
            rows.add(new String[]{f[0], f[1], find(users, 0, f[2])[1], f[3], f[4]});
        show("All feedback", new String[]{"ID", "Complaint", "Citizen", "Rating", "Comments"}, rows);
    }

    // ---------------------------------------------------------------- data operations
    Res addUser(String name, String email, String nid) {
        if (!nid.matches("\\d{10}|\\d{13}|\\d{17}"))
            return new Res(false, "Invalid NID. It must be 10, 13 or 17 digits.", 0);
        if (find(users, 4, nid) != null) return new Res(false, "That NID is already registered.", 0);
        if (find(users, 2, email) != null) return new Res(false, "That email is already registered.", 0);
        String id = "" + (users.size() + 1);
        users.add(new String[]{id, name, email, "citizen", nid});
        return new Res(true, "", Integer.parseInt(id));
    }

    Res addComplaint(int userId, int categoryId, String title) {
        if (find(categories, 0, "" + categoryId) == null)
            return new Res(false, "Could not submit: invalid category id.", 0);
        String cid = "" + (complaints.size() + 1);
        String t = now();
        complaints.add(new String[]{cid, "" + userId, "" + categoryId, title, t});
        statuses.add(new String[]{cid, "Pending", t});
        return new Res(true, "", Integer.parseInt(cid));
    }

    Res assignComplaint(int cid, int deptId) {
        if (find(complaints, 0, "" + cid) == null) return new Res(false, "Complaint not found.", 0);
        if (find(departments, 0, "" + deptId) == null) return new Res(false, "Department not found.", 0);
        String[] a = find(assignments, 1, "" + cid);
        if (a != null) { a[2] = "" + deptId; a[3] = now(); }
        else assignments.add(new String[]{"" + (assignments.size() + 1), "" + cid, "" + deptId, now()});
        String[] s = find(statuses, 0, "" + cid);
        if (s[1].equals("Pending")) { s[1] = "In Progress"; s[2] = now(); }
        return new Res(true, "Assigned. Status is now In Progress.", 0);
    }

    Res setStatus(int cid, String status) {
        if (!Arrays.asList(STATUSES).contains(status)) return new Res(false, "Invalid status.", 0);
        String[] s = find(statuses, 0, "" + cid);
        if (s == null) return new Res(false, "Complaint not found.", 0);
        s[1] = status; s[2] = now();
        return new Res(true, "Status updated to " + status + ".", 0);
    }

    Res addFeedback(int cid, int userId, int rating, String comments) {
        String[] c = find(complaints, 0, "" + cid);
        if (c == null || !c[1].equals("" + userId) || !statusOf("" + cid).equals("Resolved"))
            return new Res(false, "You can rate only your own RESOLVED complaints.", 0);
        for (String[] f : feedback)
            if (f[1].equals("" + cid) && f[2].equals("" + userId))
                return new Res(false, "You already gave feedback for this complaint.", 0);
        if (rating < 1 || rating > 5) return new Res(false, "Rating must be between 1 and 5.", 0);
        feedback.add(new String[]{"" + (feedback.size() + 1), "" + cid, "" + userId, "" + rating, comments});
        return new Res(true, "Thanks for your feedback!", 0);
    }

    // ---------------------------------------------------------------- input helpers
    String ask(String label) {
        System.out.print(label + ": ");
        return in.nextLine().trim(); // throws NoSuchElementException when input ends
    }

    int askInt(String label) {
        while (true) {
            try { return Integer.parseInt(ask(label)); }
            catch (NumberFormatException e) { System.out.println("Please enter a number."); }
        }
    }

    // ---------------------------------------------------------------- menus
    void register() {
        String name = ask("Full name");
        String email = ask("Email");
        String nid = ask("NID number (10, 13 or 17 digits)");
        if (name.isEmpty() || !email.contains("@")) {
            System.out.println("Enter a name and a valid email.");
            return;
        }
        Res r = addUser(name, email, nid);
        System.out.println(r.ok ? "Registered! Now login with your email." : r.msg);
    }

    boolean login() {
        String email = ask("Email");
        String[] row = null;
        for (String[] u : users) if (u[2].equalsIgnoreCase(email)) { row = u; break; }
        if (row == null) { System.out.println("No user found with that email."); return false; }
        user = new String[]{row[0], row[1], row[3]};
        System.out.println("Welcome, " + row[1] + " (" + row[3] + ")");
        return true;
    }

    void citizenMenu() {
        int uid = Integer.parseInt(user[0]);
        while (true) {
            System.out.println("\n--- CITIZEN ---");
            System.out.println("1) Submit complaint  2) My complaints & status  3) Give feedback  0) Logout");
            String ch = ask("Choice");
            if (ch.equals("1")) {
                listCategories();
                int cat = askInt("Category id");
                String title = ask("Complaint title");
                if (title.isEmpty()) { System.out.println("Title cannot be empty."); continue; }
                Res r = addComplaint(uid, cat, title);
                System.out.println(r.ok ? "Complaint submitted. Your complaint ID: " + r.id : r.msg);
            } else if (ch.equals("2")) {
                tracking("My complaints", c -> c[1].equals(user[0]));
            } else if (ch.equals("3")) {
                int cid = askInt("Complaint id");
                int rating = askInt("Rating (1-5)");
                String comments = ask("Comments");
                System.out.println(addFeedback(cid, uid, rating, comments).msg);
            } else if (ch.equals("0")) return;
            else System.out.println("Invalid choice.");
        }
    }

    void updateStatusFlow() {
        tracking("Unresolved complaints", this::unresolved);
        int cid = askInt("Complaint id");
        System.out.println("1) Pending  2) In Progress  3) Resolved");
        String idx = ask("New status");
        if (idx.equals("1") || idx.equals("2") || idx.equals("3"))
            System.out.println(setStatus(cid, STATUSES[Integer.parseInt(idx) - 1]).msg);
        else System.out.println("Invalid status.");
    }

    void departmentMenu() {
        while (true) {
            System.out.println("\n--- DEPARTMENT ---");
            System.out.println("1) Unresolved complaints  2) Update status  0) Logout");
            String ch = ask("Choice");
            if (ch.equals("1")) tracking("Unresolved complaints", this::unresolved);
            else if (ch.equals("2")) updateStatusFlow();
            else if (ch.equals("0")) return;
            else System.out.println("Invalid choice.");
        }
    }

    void adminMenu() {
        while (true) {
            System.out.println("\n--- ADMIN ---");
            System.out.println("1) Unresolved complaints  2) All complaints  3) Assign to department  4) Update status");
            System.out.println("5) Add category  6) Add department  7) Reports  8) Feedback");
            System.out.println("9) View all database tables  0) Logout");
            String ch = ask("Choice");
            if (ch.equals("1")) tracking("Unresolved complaints", this::unresolved);
            else if (ch.equals("2")) tracking("All complaints", null);
            else if (ch.equals("3")) {
                tracking("Unresolved complaints", this::unresolved);
                listDepartments();
                int cid = askInt("Complaint id");
                int did = askInt("Department id");
                System.out.println(assignComplaint(cid, did).msg);
            } else if (ch.equals("4")) updateStatusFlow();
            else if (ch.equals("5")) {
                String name = ask("Category name"), desc = ask("Description");
                if (name.isEmpty() || find(categories, 1, name) != null)
                    System.out.println("Category name is empty or already exists.");
                else {
                    categories.add(new String[]{"" + (categories.size() + 1), name, desc});
                    System.out.println("Category added.");
                }
            } else if (ch.equals("6")) {
                String name = ask("Department name"), mail = ask("Contact email");
                if (name.isEmpty() || find(departments, 1, name) != null)
                    System.out.println("Department name is empty or already exists.");
                else {
                    departments.add(new String[]{"" + (departments.size() + 1), name, mail});
                    System.out.println("Department added.");
                }
            } else if (ch.equals("7")) report();
            else if (ch.equals("8")) showFeedback();
            else if (ch.equals("9")) viewAllTables();
            else if (ch.equals("0")) return;
            else System.out.println("Invalid choice.");
        }
    }

    // ---------------------------------------------------------------- automatic demo
    static void step(String text) {
        String line = "======================================================================";
        System.out.println("\n" + line + "\n" + text + "\n" + line);
    }

    void runDemo() {
        step("CIVICFIX AUTOMATIC DEMO - the 7 tables with sample data");
        viewAllTables();

        step("STEP 1: A new citizen registers");
        Res r = addUser("Demo Citizen", "demo@mail.com", "1234567890123");
        int uid = r.ok ? r.id : Integer.parseInt(find(users, 2, "demo@mail.com")[0]);
        System.out.println("Citizen user_id = " + uid);

        step("STEP 2: Citizen submits a complaint (status starts as Pending)");
        final int cid = addComplaint(uid, 1, "Deep pothole near the campus gate").id;
        System.out.println("Complaint ID: " + cid);
        tracking("Tracking", c -> c[0].equals("" + cid));

        step("STEP 3: Admin assigns it to 'Roads & Highways' -> In Progress");
        System.out.println(assignComplaint(cid, 1).msg);
        tracking("Tracking", c -> c[0].equals("" + cid));

        step("STEP 4: Department marks the complaint Resolved");
        System.out.println(setStatus(cid, "Resolved").msg);
        tracking("Tracking", c -> c[0].equals("" + cid));

        step("STEP 5: Citizen rates the fix");
        System.out.println(addFeedback(cid, uid, 5, "Fixed quickly, thank you!").msg);

        step("STEP 6: Reports (JOIN + GROUP BY)");
        tracking("Unresolved complaints", this::unresolved);
        report();
        showFeedback();
        System.out.println("\nDemo finished.");
    }

    // ---------------------------------------------------------------- main loop
    void run() {
        System.out.println("=== CivicFix: Report. Track. Resolve. ===");
        System.out.println("Demo logins: admin@civicfix.com | officer@civicfix.com | rahim@mail.com | sumaya@mail.com");
        boolean started = false;
        try {
            while (true) {
                System.out.println("\n1) Register  2) Login  0) Exit");
                String ch = ask("Choice");
                started = true;
                if (ch.equals("1")) register();
                else if (ch.equals("2")) {
                    if (login()) {
                        String role = user[2];
                        if (role.equals("admin")) adminMenu();
                        else if (role.equals("department")) departmentMenu();
                        else citizenMenu();
                        user = null;
                    }
                } else if (ch.equals("0")) { System.out.println("Bye!"); break; }
                else System.out.println("Invalid choice.");
            }
        } catch (NoSuchElementException e) {
            if (!started) {
                System.out.println("\n\n(No keyboard input available on this compiler -> running the automatic demo.)");
                runDemo();
            } else System.out.println("\nInput ended. Bye!");
        }
    }

    public static void main(String[] args) {
        new CivicFix().run();
    }
}
