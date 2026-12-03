package util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Fix 7: shared reader for system_settings.
 * Previously only AdminDashboardServlet could read settings,
 * so the registration / course-creation toggles were displayed
 * in the admin UI but never enforced anywhere.
 *
 * H7: fail CLOSED for security-relevant toggles. Only SQLException
 * is caught (and logged); an IllegalStateException from a missing
 * DB_PASSWORD / dead pool is NOT swallowed — it propagates so a
 * misconfiguration is visible instead of silently flipping an
 * admin kill-switch to its default.
 */
public final class Settings {

    private Settings() {}

    public static boolean getBoolean(String key, boolean defaultValue) {
        String sql = "SELECT setting_value FROM system_settings WHERE setting_key = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return "true".equalsIgnoreCase(result.getString(1));
                }
            }
        } catch (SQLException e) {
            // DB unreachable: a security toggle must fail CLOSED
            // (feature OFF) rather than silently fall back to a
            // permissive default. Non-security toggles keep their
            // caller default.
            System.err.println("[Settings] Unable to read setting '"
                    + key + "': " + e.getMessage());
            if (isSecurityToggle(key)) {
                return false;
            }
        }
        return defaultValue;
    }

    private static boolean isSecurityToggle(String key) {
        return "registration_enabled".equals(key)
                || "course_creation_enabled".equals(key)
                || "email_notifications_enabled".equals(key);
    }
}
