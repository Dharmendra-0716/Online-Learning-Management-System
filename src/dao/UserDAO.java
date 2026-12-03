
package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Timestamp;

import dao.DAOException;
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

        // C2: check-then-insert in one transaction, so two concurrent
        // registrations with the same email cannot both insert; the
        // UNIQUE key is the backstop and maps to 409, not 500.
        Connection connection = null;
        try {
            connection = DBConnection.getConnection();
            connection.setAutoCommit(false);

            try (PreparedStatement checkStatement =
                         connection.prepareStatement(checkQuery)) {

                checkStatement.setString(1, email);

                try (ResultSet result =
                             checkStatement.executeQuery()) {

                    if (result.next()) {
                        connection.rollback();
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
            }

            connection.commit();
            return RegistrationResult.SUCCESS;

        } catch (SQLIntegrityConstraintViolationException exception) {
            rollbackQuietly(connection);
            return RegistrationResult.EMAIL_ALREADY_EXISTS;
        } catch (SQLException | IllegalStateException exception) {
            rollbackQuietly(connection);
            exception.printStackTrace();
            return RegistrationResult.DATABASE_ERROR;
        } finally {
            closeQuietly(connection);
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

            try (PreparedStatement statement =
                         connection.prepareStatement(query)) {

                statement.setString(1, email);

                try (ResultSet result =
                             statement.executeQuery()) {

                    if (!result.next()) {
                        // M1: run a dummy PBKDF2 verify against a
                        // fixed hash so an unknown email costs the
                        // same time as a known one (no timing oracle).
                        PasswordHasher.dummyVerify(password);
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
                            status,
                            storedPassword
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
        /** Stored hash, so login can re-hash when iterations are stale (L2). */
        private final String passwordHash;

        public LoginResult(
                int userId,
                String name,
                String role,
                String status) {
            this(userId, name, role, status, null);
        }

        public LoginResult(
                int userId,
                String name,
                String role,
                String status,
                String passwordHash) {

            this.userId = userId;
            this.name = name;
            this.role = role;
            this.status = status;
            this.passwordHash = passwordHash;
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

        public String getPasswordHash() {
            return passwordHash;
        }
    }

    // =========================
    // LOGIN LOCKOUT, PERSISTED (M2)
    // =========================

    /**
     * Per-email lockout in the login_attempts table: 5 failed
     * attempts per email lock the email for 15 minutes, no matter
     * which IP the guesses come from. Throws DAOException on DB
     * errors so callers can fall back to the in-memory limiter.
     */
    public boolean isEmailLocked(String email) {
        String sql = "SELECT locked_until FROM login_attempts WHERE email = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return false;
                }
                Timestamp lockedUntil = result.getTimestamp("locked_until");
                return lockedUntil != null
                        && lockedUntil.getTime() > System.currentTimeMillis();
            }
        } catch (SQLException | IllegalStateException e) {
            throw new DAOException("Unable to check login lockout.", e);
        }
    }

    public void recordLoginFailure(String email) {
        String selectSql = "SELECT attempts, locked_until FROM login_attempts "
                + "WHERE email = ? FOR UPDATE";
        String insertSql = "INSERT INTO login_attempts (email, attempts, locked_until) "
                + "VALUES (?, 1, NULL)";
        String updateSql = "UPDATE login_attempts SET attempts = ?, "
                + "locked_until = ? WHERE email = ?";
        Connection connection = null;
        try {
            connection = DBConnection.getConnection();
            connection.setAutoCommit(false);
            int attempts = 0;
            boolean locked = false;
            try (PreparedStatement select = connection.prepareStatement(selectSql)) {
                select.setString(1, email);
                try (ResultSet result = select.executeQuery()) {
                    if (result.next()) {
                        attempts = result.getInt("attempts");
                        Timestamp lockedUntil = result.getTimestamp("locked_until");
                        locked = lockedUntil != null
                                && lockedUntil.getTime() > System.currentTimeMillis();
                        if (!locked && lockedUntil != null) {
                            // Previous lock expired: start a fresh count.
                            attempts = 0;
                        }
                    } else {
                        try (PreparedStatement insert =
                                     connection.prepareStatement(insertSql)) {
                            insert.setString(1, email);
                            insert.executeUpdate();
                        }
                        connection.commit();
                        return;
                    }
                }
            }
            if (locked) {
                connection.commit();
                return;
            }
            int newAttempts = attempts + 1;
            Timestamp lockedUntil = null;
            if (newAttempts >= 5) {
                lockedUntil = new Timestamp(
                        System.currentTimeMillis() + 15 * 60 * 1000L);
            }
            try (PreparedStatement update = connection.prepareStatement(updateSql)) {
                update.setInt(1, newAttempts);
                if (lockedUntil == null) {
                    update.setNull(2, java.sql.Types.TIMESTAMP);
                } else {
                    update.setTimestamp(2, lockedUntil);
                }
                update.setString(3, email);
                update.executeUpdate();
            }
            connection.commit();
        } catch (SQLException | IllegalStateException e) {
            rollbackQuietly(connection);
            throw new DAOException("Unable to record login failure.", e);
        } finally {
            closeQuietly(connection);
        }
    }

    /** Successful login clears the counter for the email. */
    public void resetLoginFailures(String email) {
        String sql = "DELETE FROM login_attempts WHERE email = ?";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            statement.executeUpdate();
        } catch (SQLException | IllegalStateException e) {
            throw new DAOException("Unable to reset login failures.", e);
        }
    }

    /** M7: how many ACTIVE admins exist (last-admin guard). */
    public int countActiveAdmins() {
        String sql = "SELECT COUNT(*) FROM users "
                + "WHERE UPPER(role) = 'ADMIN' AND UPPER(status) = 'ACTIVE'";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            result.next();
            return result.getInt(1);
        } catch (SQLException | IllegalStateException e) {
            throw new DAOException("Unable to count active admins.", e);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        if (connection != null) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
                // Nothing more to do.
            }
        }
    }

    private static void closeQuietly(Connection connection) {
        if (connection != null) {
            try {
                connection.setAutoCommit(true);
                connection.close();
            } catch (SQLException ignored) {
                // Nothing more to do.
            }
        }
    }
}
