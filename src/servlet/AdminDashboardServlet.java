
package servlet;

import dao.AdminDAO;
import dao.UserDAO;
import util.JsonUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.HashMap;
import java.util.Map;

import util.DBConnection;

/**
 * Returns all data required by the Admin Dashboard.
 * Also handles user activation and deactivation.
 */
@WebServlet("/admin/dashboard")
public class AdminDashboardServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final AdminDAO adminDAO = new AdminDAO();
    private final UserDAO userDAO = new UserDAO();


    // =========================
    // GET ADMIN DASHBOARD DATA
    // =========================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        if (!isAdmin(request, response)) {
            return;
        }

        HttpSession session = request.getSession(false);

        try {

            AdminDAO.Stats stats = adminDAO.getStats();

            // Fetch user statuses from database
            Map<Integer, String> userStatuses =
                    getUserStatuses();

            StringBuilder json = new StringBuilder("{");

            json.append("\"adminName\":\"")
                    .append(escape(String.valueOf(
                            session.getAttribute("userName"))))
                    .append("\",");


            // =========================
            // STATISTICS
            // =========================

            json.append("\"stats\":{");

            json.append("\"totalUsers\":")
                    .append(stats.totalUsers).append(",");

            json.append("\"totalStudents\":")
                    .append(stats.totalStudents).append(",");

            json.append("\"totalInstructors\":")
                    .append(stats.totalInstructors).append(",");

            json.append("\"totalCourses\":")
                    .append(stats.totalCourses).append(",");

            json.append("\"totalEnrollments\":")
                    .append(stats.totalEnrollments).append(",");

            json.append("\"totalSubmissions\":")
                    .append(stats.totalSubmissions).append(",");

            json.append("\"gradedSubmissions\":")
                    .append(stats.gradedSubmissions).append(",");

            json.append("\"averageMarks\":")
                    .append(stats.averageMarks).append(",");

            json.append("\"avgEnrollment\":")
                    .append(stats.avgEnrollment).append(",");

            json.append("\"recentRegistrations\":")
                    .append(stats.recentRegistrations);

            json.append("},");


            // =========================
            // USERS
            // =========================

            json.append("\"users\":[");

            boolean first = true;

            // M15: limit/offset params (default 50/0, max 100).
            int limit = JsonUtil.parseLimit(request.getParameter("limit"), 50);
            int offset = JsonUtil.parseOffset(request.getParameter("offset"));
            for (AdminDAO.UserRow u : adminDAO.getUsers(limit, offset)) {

                if (!first) {
                    json.append(",");
                }

                first = false;

                String status = userStatuses.getOrDefault(
                        u.userId,
                        "ACTIVE"
                );

                json.append("{");

                json.append("\"userId\":")
                        .append(u.userId).append(",");

                json.append("\"name\":\"")
                        .append(escape(u.name)).append("\",");

                json.append("\"email\":\"")
                        .append(escape(u.email)).append("\",");

                json.append("\"role\":\"")
                        .append(escape(u.role)).append("\",");

                json.append("\"status\":\"")
                        .append(escape(status)).append("\",");

                json.append("\"createdAt\":\"")
                        .append(escape(String.valueOf(u.createdAt)))
                        .append("\"");

                json.append("}");
            }

            json.append("],");


            // =========================
            // COURSES
            // =========================

            json.append("\"courses\":[");

            first = true;

            for (AdminDAO.CourseRow c : adminDAO.getCourses(limit, offset)) {

                if (!first) {
                    json.append(",");
                }

                first = false;

                json.append("{");

                json.append("\"courseId\":")
                        .append(c.courseId).append(",");

                json.append("\"title\":\"")
                        .append(escape(c.title)).append("\",");

                json.append("\"description\":\"")
                        .append(escape(c.description)).append("\",");

                json.append("\"syllabus\":\"")
                        .append(escape(c.syllabus)).append("\",");

                json.append("\"instructorId\":")
                        .append(c.instructorId).append(",");

                json.append("\"instructorName\":\"")
                        .append(escape(c.instructorName)).append("\",");

                json.append("\"studentCount\":")
                        .append(c.studentCount);

                json.append("}");
            }

            json.append("],");


            // =========================
            // RECENT ACTIVITY
            // =========================

            json.append("\"activity\":[");

            first = true;

            for (AdminDAO.ActivityRow a : adminDAO.getRecentActivity()) {

                if (!first) {
                    json.append(",");
                }

                first = false;

                json.append("{");

                json.append("\"icon\":\"")
                        .append(escape(a.icon)).append("\",");

                json.append("\"type\":\"")
                        .append(escape(a.type == null ? "" : a.type)).append("\",");

                json.append("\"title\":\"")
                        .append(escape(a.title)).append("\",");

                json.append("\"description\":\"")
                        .append(escape(a.description)).append("\",");

                json.append("\"time\":\"")
                        .append(escape(a.time)).append("\"");

                json.append("}");
            }

            json.append("],");


            // =========================
            // ACTIVITY STATS, TREND, LOCKED ACCOUNTS
            // =========================

            AdminDAO.ActivityStats actStats = adminDAO.getActivityStats();

            json.append("\"activityStats\":{");

            json.append("\"activityToday\":")
                    .append(actStats.activityToday).append(",");

            json.append("\"submissionsToday\":")
                    .append(actStats.submissionsToday).append(",");

            json.append("\"lockedAccounts\":")
                    .append(actStats.lockedAccounts).append(",");

            json.append("\"failedLoginsToday\":")
                    .append(actStats.failedLoginsToday);

            json.append("},");

            json.append("\"dailyActivity\":[");

            first = true;

            for (AdminDAO.DayCount day : adminDAO.getDailyActivity()) {

                if (!first) {
                    json.append(",");
                }

                first = false;

                json.append("{\"date\":\"")
                        .append(escape(day.date)).append("\",");

                json.append("\"count\":")
                        .append(day.count);

                json.append("}");
            }

            json.append("],");

            json.append("\"lockedAccounts\":[");

            first = true;

            for (AdminDAO.LockedAccount la : adminDAO.getLockedAccounts()) {

                if (!first) {
                    json.append(",");
                }

                first = false;

                json.append("{\"email\":\"")
                        .append(escape(la.email)).append("\",");

                json.append("\"attempts\":")
                        .append(la.attempts).append(",");

                json.append("\"lockedUntil\":\"")
                        .append(escape(la.lockedUntil)).append("\"}");
            }

            json.append("],");


            // =========================
            // SETTINGS
            // =========================

            json.append("\"settings\":{");

            json.append("\"registration_enabled\":")
                    .append(getSetting("registration_enabled", true))
                    .append(",");

            json.append("\"course_creation_enabled\":")
                    .append(getSetting("course_creation_enabled", true))
                    .append(",");

            json.append("\"email_notifications_enabled\":")
                    .append(getSetting("email_notifications_enabled", true));

            json.append("}");

            json.append("}");

            response.getWriter().write(json.toString());

        } catch (Exception e) {

            e.printStackTrace();

            sendJson(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load admin dashboard."
            );
        }
    }


    // =========================
    // ACTIVATE / DEACTIVATE USER
    // =========================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        request.setCharacterEncoding("UTF-8");

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        if (!isAdmin(request, response)) {
            return;
        }

        String userIdValue =
                request.getParameter("userId");

        String status =
                request.getParameter("status");

        if (userIdValue == null || status == null) {

            sendJson(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "User ID and status are required."
            );

            return;
        }

        int userId;

        try {

            userId = Integer.parseInt(userIdValue);

        } catch (NumberFormatException exception) {

            sendJson(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid user ID."
            );

            return;
        }

        status = status.trim().toUpperCase();

        if (!status.equals("ACTIVE")
                && !status.equals("INACTIVE")) {

            sendJson(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid status."
            );

            return;
        }

        HttpSession session =
                request.getSession(false);

        int currentAdminId =
                (Integer) session.getAttribute("userId");

        // Prevent admin from deactivating their own account
        if (userId == currentAdminId
                && status.equals("INACTIVE")) {

            sendJson(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "You cannot deactivate your own account."
            );

            return;
        }

        // M7: deactivating the last active admin leaves no admin.
        // L12: this status-toggle endpoint already exists, so no
        // new toggle is needed — only the guard was missing.
        if (status.equals("INACTIVE")) {
            try {
                UserDAO.StatusAndRole target =
                        userDAO.getStatusAndRoleById(userId);
                if (target != null
                        && "ADMIN".equalsIgnoreCase(target.role)
                        && userDAO.countActiveAdmins() <= 1) {
                    sendJson(
                            response,
                            HttpServletResponse.SC_CONFLICT,
                            "Cannot deactivate the last active admin."
                    );
                    return;
                }
            } catch (Exception e) {
                // If the guard check itself fails, fail CLOSED.
                sendJson(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to verify admin count."
                );
                return;
            }
        }

        String updateQuery = """
                UPDATE users
                SET status = ?
                WHERE user_id = ?
                """;

        try (Connection connection =
                     DBConnection.getConnection()) {

            // Check whether user exists
            String checkQuery =
                    "SELECT user_id FROM users WHERE user_id = ?";

            try (PreparedStatement checkStatement =
                         connection.prepareStatement(checkQuery)) {

                checkStatement.setInt(1, userId);

                try (ResultSet result =
                             checkStatement.executeQuery()) {

                    if (!result.next()) {

                        sendJson(
                                response,
                                HttpServletResponse.SC_NOT_FOUND,
                                "User not found."
                        );

                        return;
                    }
                }
            }

            // Update user status
            try (PreparedStatement statement =
                         connection.prepareStatement(updateQuery)) {

                statement.setString(1, status);
                statement.setInt(2, userId);

                statement.executeUpdate();
            }

            sendJson(
                    response,
                    HttpServletResponse.SC_OK,
                    "User status updated to " + status + "."
            );

        } catch (SQLException exception) {

            exception.printStackTrace();

            sendJson(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update user status."
            );
        }
    }


    // =========================
    // FETCH ALL USER STATUSES
    // =========================

    private Map<Integer, String> getUserStatuses()
            throws SQLException {

        Map<Integer, String> statuses =
                new HashMap<>();

        String query =
                "SELECT user_id, status FROM users";

        try (Connection connection =
                     DBConnection.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(query);

             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                statuses.put(
                        result.getInt("user_id"),
                        result.getString("status")
                );
            }
        }

        return statuses;
    }


    // =========================
    // ADMIN AUTHENTICATION
    // =========================

    private boolean isAdmin(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session =
                request.getSession(false);

        if (session == null
                || session.getAttribute("userId") == null
                || !"ADMIN".equalsIgnoreCase(
                        String.valueOf(session.getAttribute("role")))) {

            sendJson(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Admin access required."
            );

            return false;
        }

        return true;
    }


    // =========================
    // SYSTEM SETTINGS
    // =========================

    private boolean getSetting(
            String key,
            boolean defaultValue) {

        String sql = """
                SELECT setting_value
                FROM system_settings
                WHERE setting_key = ?
                """;

        try (Connection connection =
                     DBConnection.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, key);

            try (ResultSet result =
                         statement.executeQuery()) {

                if (result.next()) {

                    return "true".equalsIgnoreCase(
                            result.getString(1)
                    );
                }
            }

        } catch (Exception exception) {

            exception.printStackTrace();
        }

        return defaultValue;
    }


    // =========================
    // JSON RESPONSE
    // =========================

    private void sendJson(
            HttpServletResponse response,
            int status,
            String message)
            throws IOException {

        response.setStatus(status);

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write(
                "{\"message\":\""
                        + escape(message)
                        + "\"}"
        );
    }


    // =========================
    // JSON ESCAPE
    // =========================

    private String escape(String value) {

        if (value == null) {
            return "";
        }

        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026");
    }
}
