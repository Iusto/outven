import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class OracleConnectionTest {
    public static void main(String[] args) throws SQLException {
        String url = required("OUTVEN_DB_URL");
        String username = required("OUTVEN_DB_USERNAME");
        String password = required("OUTVEN_DB_PASSWORD");

        try (Connection connection = DriverManager.getConnection(url, username, password)) {
            if (!connection.isValid(5)) {
                throw new SQLException("Oracle connection validation failed");
            }
            System.out.println("Oracle connection validated.");
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing environment variable " + name);
        }
        return value;
    }
}
