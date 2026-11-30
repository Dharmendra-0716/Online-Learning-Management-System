package util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Fix 7: shared reader for system_settings.
 * Previously only AdminDashboardServlet could read settings,
 * so the registration / course-creation toggles were displayed
 * in the admin UI but never enforced anywhere.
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
        } catch (Exception ignored) {
            // Fall through to the default.
        }
        return defaultValue;
    }
}
