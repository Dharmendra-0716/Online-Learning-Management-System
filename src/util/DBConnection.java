package util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Database connection helper (C4: HikariCP pool, timeouts).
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
 *
 * Pool: HikariCP, max 20 connections (MySQL default max_connections
 * is 151, so the app can no longer exhaust it by itself). The JDBC
 * URL carries connectTimeout=10s and socketTimeout=30s so a hung
 * database fails fast instead of hanging Tomcat threads forever.
 * The pool is created lazily on first use so a missing DB_PASSWORD
 * still fails at first getConnection() with a clear message,
 * exactly as before.
 */
public class DBConnection {

    private static final String URL = withTimeouts(env("DB_URL",
            "jdbc:mysql://localhost:3306/lms?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"));

    private static final String USER = env("DB_USER", "lms_app");

    private static volatile HikariDataSource dataSource;

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        if (value != null && !value.isBlank()) {
            return value;
        }
        return fallback;
    }

    private static String withTimeouts(String url) {
        if (url.contains("connectTimeout=") || url.contains("socketTimeout=")) {
            return url;
        }
        String separator = url.contains("?") ? "&" : "?";
        return url + separator + "connectTimeout=10000&socketTimeout=30000";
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

    private static HikariDataSource dataSource() {
        HikariDataSource ds = dataSource;
        if (ds == null) {
            synchronized (DBConnection.class) {
                ds = dataSource;
                if (ds == null) {
                    // Register the MySQL driver explicitly. The old
                    // DriverManager code did Class.forName(...); the
                    // HikariCP switch dropped it and relied on
                    // DriverManager auto-registration, which does NOT
                    // happen reliably in Tomcat: DriverManager loads
                    // its drivers once per JVM, usually before this
                    // webapp's jar is visible to it, so HikariCP
                    // failed with "No suitable driver" on 4 Dec 2026
                    // even though mysql-connector-j IS in WEB-INF/lib.
                    try {
                        Class.forName("com.mysql.cj.jdbc.Driver");
                    } catch (ClassNotFoundException e) {
                        throw new IllegalStateException(
                                "MySQL JDBC driver (mysql-connector-j) "
                                + "is missing from WEB-INF/lib.", e);
                    }
                    HikariConfig config = new HikariConfig();
                    config.setDriverClassName(
                            "com.mysql.cj.jdbc.Driver");
                    config.setJdbcUrl(URL);
                    config.setUsername(USER);
                    config.setPassword(requirePassword());
                    config.setMaximumPoolSize(20);
                    config.setMinimumIdle(2);
                    config.setConnectionTimeout(10_000);
                    config.setValidationTimeout(5_000);
                    config.setLeakDetectionThreshold(30_000);
                    config.setPoolName("lms-pool");
                    ds = new HikariDataSource(config);
                    dataSource = ds;
                }
            }
        }
        return ds;
    }

    public static Connection getConnection() {
        try {
            return dataSource().getConnection();
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Database Connection Failed! Check DB_URL / DB_USER / DB_PASSWORD.", e);
        }
    }
}
