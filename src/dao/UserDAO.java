
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import util.DBConnection;
import util.PasswordHasher;

import java.util.HashMap;
import java.util.Map;

/**
 * Handles database operations related to users.
 */
public class UserDAO {

    // =========================
    // REGISTER STUDENT
    // =========================

    public RegistrationResult registerStudent(
            String name,
            String email,
            String password) {

        String checkQuery =
                "SELECT 1 FROM users WHERE email = ? LIMIT 1";

        String insertQuery = """
                INSERT INTO users
                (name, email, password_hash, role)
                VALUES (?, ?, ?, 'STUDENT')
                """;

        try (Connection connection = DBConnection.getConnection()) {

            if (connection == null) {
                return RegistrationResult.DATABASE_ERROR;
            }

            try (PreparedStatement checkStatement =
                         connection.prepareStatement(checkQuery)) {

                checkStatement.setString(1, email);

                try (ResultSet result =
                             checkStatement.executeQuery()) {

                    if (result.next()) {
                        return RegistrationResult.EMAIL_ALREADY_EXISTS;
                    }
                }
            }

            try (PreparedStatement insertStatement =
                         connection.prepareStatement(insertQuery)) {

                insertStatement.setString(1, name);
                insertStatement.setString(2, email);
                insertStatement.setString(
                        3,
                        PasswordHasher.hash(password)
                );

                insertStatement.executeUpdate();

                return RegistrationResult.SUCCESS;
            }

        } catch (SQLException | IllegalStateException exception) {

            exception.printStackTrace();

            return RegistrationResult.DATABASE_ERROR;
        }
    }


    // =========================
    // LOGIN USER
    // =========================

    public LoginResult loginUser(
            String email,
            String password) {

        String query = """
                SELECT user_id, name, password_hash, role, status
                FROM users
                WHERE email = ?
                """;

        try (Connection connection = DBConnection.getConnection()) {

            if (connection == null) {
                return null;
            }

            try (PreparedStatement statement =
                         connection.prepareStatement(query)) {

                statement.setString(1, email);

                try (ResultSet result =
                             statement.executeQuery()) {

                    if (!result.next()) {
                        return null;
                    }

                    int userId = result.getInt("user_id");

                    String name =
                            result.getString("name");

                    String storedPassword =
                            result.getString("password_hash");

                    String role =
                            result.getString("role");

                    String status =
                            result.getString("status");

                    boolean passwordCorrect =
                            PasswordHasher.verify(
                                    password,
                                    storedPassword
                            );

                    if (!passwordCorrect) {
                        return null;
                    }

                    return new LoginResult(
                            userId,
                            name,
                            role,
                            status
                    );
                }
            }

        } catch (SQLException | IllegalStateException exception) {

            exception.printStackTrace();

            return null;
        }
    }


    // =========================
// GET LATEST USER NAME
// =========================

public String getUserNameById(int userId) {

    String query =
            "SELECT name FROM users WHERE user_id = ?";

    try (Connection connection = DBConnection.getConnection()) {

        if (connection == null) {
            return null;
        }

        try (PreparedStatement statement =
                     connection.prepareStatement(query)) {

            statement.setInt(1, userId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return result.getString("name");
                }
            }
        }

    } catch (SQLException exception) {

        exception.printStackTrace();
    }

    return null;
}


// =========================
// GET USER ACCOUNT DETAILS
// =========================

public Map<String, String> getUserDetailsById(int userId) {

    String query = """
            SELECT name, email, role, status
            FROM users
            WHERE user_id = ?
            """;

    try (Connection connection = DBConnection.getConnection()) {

        if (connection == null) {
            return null;
        }

        try (PreparedStatement statement =
                     connection.prepareStatement(query)) {

            statement.setInt(1, userId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    Map<String, String> details = new HashMap<>();

                    details.put("name", result.getString("name"));
                    details.put("email", result.getString("email"));
                    details.put("role", result.getString("role"));
                    details.put("status", result.getString("status"));

                    return details;
                }
            }
        }

    } catch (SQLException exception) {
        exception.printStackTrace();
    }

    return null;
}


    // =========================
    // SESSION REVALIDATION (C1) + PASSWORD CHANGE (H1)
    // =========================

    /** Status + role for one user, for the session-validation filter. */
    public static class StatusAndRole {
        public final String status;
        public final String role;

        public StatusAndRole(String status, String role) {
            this.status = status;
            this.role = role;
        }
    }

    /**
     * Returns the account status and role for the given user id,
     * or null when no such user exists. Throws on DB errors so the
     * caller can tell "user gone" apart from "DB down".
     */
    public StatusAndRole getStatusAndRoleById(int userId) throws SQLException {
        String query = "SELECT status, role FROM users WHERE user_id = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new StatusAndRole(
                        result.getString("status"),
                        result.getString("role"));
            }
        }
    }

    /** Stored password hash for one user, or null when no such user exists. */
    public String getPasswordHashById(int userId) throws SQLException {
        String query = "SELECT password_hash FROM users WHERE user_id = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return result.getString("password_hash");
            }
        }
    }

    /** Replaces the stored password hash for one user. */
    public boolean updatePasswordHash(int userId, String passwordHash) throws SQLException {
        String query = "UPDATE users SET password_hash = ? WHERE user_id = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setString(1, passwordHash);
            statement.setInt(2, userId);
            return statement.executeUpdate() > 0;
        }
    }


    // =========================
    // REGISTRATION RESULT
    // =========================

    public enum RegistrationResult {

        SUCCESS,
        EMAIL_ALREADY_EXISTS,
        DATABASE_ERROR
    }


    // =========================
    // LOGIN RESULT
    // =========================

    public static class LoginResult {

        private final int userId;
        private final String name;
        private final String role;
        private final String status;

        public LoginResult(
                int userId,
                String name,
                String role,
                String status) {

            this.userId = userId;
            this.name = name;
            this.role = role;
            this.status = status;
        }

        public int getUserId() {
            return userId;
        }

        public String getName() {
            return name;
        }

        public String getRole() {
            return role;
        }

        public String getStatus() {
            return status;
        }
    }
}
