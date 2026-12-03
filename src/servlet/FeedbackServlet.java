
package servlet;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

import dao.*;
import util.DBConnection;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/course-feedback")
public class FeedbackServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws IOException {

        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            sendJson(response, 401, "{\"message\":\"Please login first.\"}");
            return;
        }

        if (!"STUDENT".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {
            sendJson(response, 403, "{\"message\":\"Only students can submit feedback.\"}");
            return;
        }

        int studentId;
        int courseId;
        int rating;

        try {
            studentId = Integer.parseInt(session.getAttribute("userId").toString());
            courseId = Integer.parseInt(request.getParameter("courseId"));
            rating = Integer.parseInt(request.getParameter("rating"));
        } catch (Exception e) {
            sendJson(response, 400, "{\"message\":\"Invalid request data.\"}");
            return;
        }

        String feedback = request.getParameter("feedback");

        // L7: feedback length cap (TEXT column, unbounded before).
        if (courseId <= 0 || rating < 1 || rating > 5
                || feedback == null || feedback.trim().isEmpty()
                || feedback.trim().length() > 2000) {
            sendJson(response, 400, "{\"message\":\"Please provide a valid rating and feedback (2000 characters or fewer).\"}");
            return;
        }

        String checkSql =
                "SELECT 1 FROM enrollments WHERE student_id = ? AND course_id = ?";

        String insertSql =
                "INSERT INTO course_feedback (student_id, course_id, rating, feedback) VALUES (?, ?, ?, ?)";

        // C2: enrolment check + insert in one transaction.
        Connection connection = null;
        try {
            connection = DBConnection.getConnection();
            connection.setAutoCommit(false);

            try (PreparedStatement check = connection.prepareStatement(checkSql)) {

                check.setInt(1, studentId);
                check.setInt(2, courseId);

                try (ResultSet rs = check.executeQuery()) {
                    if (!rs.next()) {
                        sendJson(response, 403, "{\"message\":\"You are not enrolled in this course.\"}");
                        return;
                    }
                }
            }

            try (PreparedStatement insert = connection.prepareStatement(insertSql)) {

                insert.setInt(1, studentId);
                insert.setInt(2, courseId);
                insert.setInt(3, rating);
                insert.setString(4, feedback.trim());

                insert.executeUpdate();
            }

            connection.commit();
            sendJson(response, 200,
                    "{\"message\":\"Feedback submitted successfully.\"}");

        } catch (SQLIntegrityConstraintViolationException e) {
            rollbackQuietly(connection);
            sendJson(response, 409,
                    "{\"message\":\"You have already submitted feedback for this course.\"}");

        } catch (SQLException e) {
            rollbackQuietly(connection);
            e.printStackTrace();
            sendJson(response, 500,
                    "{\"message\":\"Unable to save feedback.\"}");
        } finally {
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

    private static void rollbackQuietly(Connection connection) {
        if (connection != null) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
                // Nothing more to do.
            }
        }
    }

    private void sendJson(HttpServletResponse response,
                          int status,
                          String json) throws IOException {

        response.setStatus(status);
        response.getWriter().write(json);
    }
}
