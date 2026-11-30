package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Database connection helper.
 *
 * Credentials are NEVER hardcoded here. They come from environment
 * variables, so the same code works on any machine without leaking
 * a password into git:
 *
 *   DB_URL       - e.g. jdbc:mysql://localhost:3306/lms
 *   DB_USER      - e.g. lms_app  (use a least-privilege user, not root)
 *   DB_PASSWORD  - the password for DB_USER (required, no default)
 *
 * For local development in Tomcat, set them in your environment
 * before starting Tomcat, or in $CATALINA_BASE/bin/setenv.sh:
 *   export DB_URL="jdbc:mysql://localhost:3306/lms"
 *   export DB_USER="lms_app"
 *   export DB_PASSWORD="your-strong-password"
 *
 * See .env.example in the repo root.
 */
public class DBConnection {

    private static final String URL = env("DB_URL",
            "jdbc:mysql://localhost:3306/lms?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true");

    private static final String USER = env("DB_USER", "lms_app");

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        if (value != null && !value.isBlank()) {
            return value;
        }
        return fallback;
    }

    private static String requirePassword() {
        String password = System.getenv("DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "DB_PASSWORD environment variable is not set. "
                    + "Set DB_PASSWORD (and DB_USER / DB_URL if needed) "
                    + "before starting the app. See .env.example.");
        }
        return password;
    }

    public static Connection getConnection() {
        String password = requirePassword();
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(URL, USER, password);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL Driver Not Found!", e);
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Database Connection Failed! Check DB_URL / DB_USER / DB_PASSWORD.", e);
        }
    }
}
