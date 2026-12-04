import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.h2.api.ErrorCode;

/** Disposable SQL test worker, run ONLY inside the offline resource-limited container. */
public final class SqlWorker {
    private SqlWorker() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !(args[0].equals("A") || args[0].equals("B"))) {
            throw new IllegalArgumentException("Unknown fixture");
        }
        byte[] source = System.in.readNBytes(5001);
        if (source.length == 0 || source.length > 5000) {
            throw new IllegalArgumentException("SQL source size must be 1..5000 bytes");
        }
        String query = new String(source, StandardCharsets.UTF_8).strip();
        if (query.isBlank()) throw new IllegalArgumentException("Empty query");
        // Keep the fixture database alive through the admin connection. DB_CLOSE_DELAY is
        // an administrative URL setting, so never pass it on the restricted login.
        String url = "jdbc:h2:mem:grader";
        try (Connection admin = DriverManager.getConnection(url + ";DB_CLOSE_DELAY=-1", "sa", "")) {
            try (Statement statement = admin.createStatement()) {
                statement.execute("CREATE TABLE employees (id INT PRIMARY KEY, name VARCHAR(30), department VARCHAR(30), salary INT)");
                statement.execute("CREATE USER STUDENT PASSWORD 'local-judge-only'");
                statement.execute("GRANT SELECT ON employees TO STUDENT");
            }
            String[][] rows = args[0].equals("A") ? new String[][]{
                    {"1", "Ari", "Backend", "5000"}, {"2", "Bo", "Backend", "6000"},
                    {"3", "Chae", "Data", "5500"}, {"4", "Do", "Frontend", "5300"}
            } : new String[][]{
                    {"10", "Eun", "Backend", "6500"}, {"11", "Finn", "Data", "5800"},
                    {"12", "Gyu", "Data", "6100"}, {"13", "Ha", "Frontend", "5400"},
                    {"14", "Ian", "Frontend", "5600"}
            };
            try (PreparedStatement insert = admin.prepareStatement(
                    "INSERT INTO employees(id, name, department, salary) VALUES (?, ?, ?, ?)")) {
                for (String[] row : rows) {
                    insert.setInt(1, Integer.parseInt(row[0]));
                    insert.setString(2, row[1]);
                    insert.setString(3, row[2]);
                    insert.setInt(4, Integer.parseInt(row[3]));
                    insert.executeUpdate();
                }
            }
            try (Connection student = DriverManager.getConnection(url, "STUDENT", "local-judge-only")) {
                // Verify the actual database privilege, not just executeQuery rejecting DML.
                // The WHERE clause changes no data even if the privilege is accidentally granted.
                try (Statement probe = student.createStatement()) {
                    try {
                        probe.executeUpdate("UPDATE employees SET salary = salary + 1 WHERE id = -1");
                        throw new SecurityException("SQL worker account unexpectedly has write access");
                    } catch (SQLException denied) {
                        if (denied.getErrorCode() != ErrorCode.NOT_ENOUGH_RIGHTS_FOR_1) throw denied;
                    }
                }
                // STUDENT has only SELECT on employees; do not invoke admin-only settings.
                try (Statement statement = student.createStatement()) {
                    statement.setQueryTimeout(2);
                    statement.setMaxRows(51);
                    try (ResultSet results = statement.executeQuery(query)) {
                        ResultSetMetaData columns = results.getMetaData();
                        if (columns.getColumnCount() != 2) throw new IllegalArgumentException("Return exactly two columns");
                        List<String> lines = new ArrayList<>();
                        while (results.next()) {
                            if (lines.size() == 50) throw new IllegalArgumentException("Too many rows");
                            String department = results.getString(1);
                            String count = results.getString(2);
                            if (department == null || count == null || department.contains("\t") || count.contains("\t")) {
                                throw new IllegalArgumentException("Invalid value");
                            }
                            lines.add(department + "\t" + count);
                        }
                        Collections.sort(lines);
                        System.out.print(String.join("\n", lines));
                    }
                }
            }
        }
    }
}
