
package servlet;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import util.DBConnection;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/instructor-feedback")
public class InstructorFeedbackServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            sendJson(response, 401, "{\"message\":\"Please login first.\"}");
            return;
        }

        if (!"INSTRUCTOR".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {
            sendJson(response, 403, "{\"message\":\"Only instructors can access feedback.\"}");
            return;
        }

        int instructorId;

        try {
            instructorId = Integer.parseInt(
                    session.getAttribute("userId").toString());
        } catch (NumberFormatException e) {
            sendJson(response, 500, "{\"message\":\"Invalid user session.\"}");
            return;
        }

        String sql = """
                SELECT
                    cf.feedback_id,
                    cf.rating,
                    cf.feedback,
                    cf.created_at,
                    u.name AS student_name,
                    c.title AS course_title
                FROM course_feedback cf
                JOIN users u ON cf.student_id = u.user_id
                JOIN courses c ON cf.course_id = c.course_id
                WHERE c.instructor_id = ?
                ORDER BY cf.created_at DESC
                """;

        StringBuilder json = new StringBuilder("[");

        try (Connection connection = DBConnection.getConnection()) {

            try (PreparedStatement statement = connection.prepareStatement(sql)) {

                statement.setInt(1, instructorId);

                try (ResultSet rs = statement.executeQuery()) {

                    boolean first = true;

                    while (rs.next()) {

                        if (!first) {
                            json.append(",");
                        }

                        first = false;

                        json.append("{")
                            .append("\"feedbackId\":").append(rs.getInt("feedback_id")).append(",")
                            .append("\"rating\":").append(rs.getInt("rating")).append(",")
                            .append("\"feedback\":\"").append(escapeJson(rs.getString("feedback"))).append("\",")
                            .append("\"studentName\":\"").append(escapeJson(rs.getString("student_name"))).append("\",")
                            .append("\"courseTitle\":\"").append(escapeJson(rs.getString("course_title"))).append("\",")
                            .append("\"createdAt\":\"").append(escapeJson(rs.getString("created_at"))).append("\"")
                            .append("}");
                    }
                }
            }

            json.append("]");
            response.getWriter().write(json.toString());

        } catch (SQLException e) {
            e.printStackTrace();
            sendJson(response, 500, "{\"message\":\"Unable to load feedback.\"}");
        }
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }

        // L7: also escape <>& so feedback text can never break
        // out of a JSON string into markup.
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026");
    }

    private void sendJson(HttpServletResponse response,
                          int status,
                          String json) throws IOException {
        response.setStatus(status);
        response.getWriter().write(json);
    }
}
