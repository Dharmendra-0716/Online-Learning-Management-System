package servlet;

import dao.QuizDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet("/create-quiz")
public class CreateQuizServlet extends HttpServlet {

    private final QuizDAO quizDAO = new QuizDAO();

    @Override
    protected void doPost(HttpServletRequest request,
                           HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        // =========================
        // Check Login
        // =========================
        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("userId") == null) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            response.getWriter().write(
                    "{\"message\":\"Please login first.\"}"
            );

            return;
        }

        // =========================
        // Check Instructor Role
        // =========================
        String role =
                String.valueOf(session.getAttribute("role"))
                      .trim()
                      .toUpperCase();

        if (!"INSTRUCTOR".equals(role)) {

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);

            response.getWriter().write(
                    "{\"message\":\"Only instructors can create quizzes.\"}"
            );

            return;
        }

        // =========================
        // Get Instructor ID
        // =========================
        int instructorId;

        try {

            instructorId =
                    Integer.parseInt(
                            String.valueOf(
                                    session.getAttribute("userId")
                            )
                    );

        } catch (NumberFormatException e) {

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                    "{\"message\":\"Invalid instructor session.\"}"
            );

            return;
        }

        // =========================
        // Get Form Data
        // =========================
        String courseIdParam =
                request.getParameter("courseId");

        String title =
                request.getParameter("title");

        String description =
                request.getParameter("description");

        String timeLimitParam =
                request.getParameter("timeLimitMinutes");

        Integer timeLimitMinutes = null;
        if (timeLimitParam != null && !timeLimitParam.isBlank()) {
            try {
                timeLimitMinutes =
                        Integer.parseInt(timeLimitParam.trim());
            } catch (NumberFormatException e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(
                        "{\"message\":\"Invalid time limit.\"}"
                );
                return;
            }
            // C5: 1 minute to 24 hours; null/blank = untimed.
            if (timeLimitMinutes < 1 || timeLimitMinutes > 1440) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(
                        "{\"message\":\"Time limit must be between 1 and 1440 minutes.\"}"
                );
                return;
            }
        }

        // =========================
        // Quiz Timetable (optional)
        // The datetime-local inputs send "yyyy-MM-dd'T'HH:mm".
        // Blank on either side = that bound is open.
        // =========================
        java.sql.Timestamp availableFrom = null;
        java.sql.Timestamp availableUntil = null;

        try {
            availableFrom =
                    parseDateTime(request.getParameter("availableFrom"));
            availableUntil =
                    parseDateTime(request.getParameter("availableUntil"));
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                    "{\"message\":\"Invalid quiz date/time. Use the date-time picker.\"}"
            );
            return;
        }

        if (availableFrom != null && availableUntil != null
                && !availableFrom.before(availableUntil)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                    "{\"message\":\"Quiz end time must be after the start time.\"}"
            );
            return;
        }

        // =========================
        // Validate Course ID
        // =========================
        int courseId;

        try {

            courseId = Integer.parseInt(courseIdParam);

        } catch (Exception e) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Invalid course ID.\"}"
            );

            return;
        }

        // =========================
        // Validate Quiz Details
        // =========================
        if (title == null ||
            title.trim().isEmpty() ||
            title.trim().length() > 150) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Quiz title is required and must be 150 characters or fewer.\"}"
            );

            return;
        }

        if (description == null) {
            description = "";
        }

        // =========================
        // Verify Course Ownership
        // =========================
        if (!isCourseOwnedByInstructor(courseId, instructorId)) {

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);

            response.getWriter().write(
                    "{\"message\":\"You can create quizzes only for your own courses.\"}"
            );

            return;
        }

        // =========================
        // Create Quiz
        // =========================
        int quizId;

        try {
            quizId =
                    quizDAO.createQuiz(
                            courseId,
                            instructorId,
                            title.trim(),
                            description.trim(),
                            timeLimitMinutes,
                            availableFrom,
                            availableUntil
                    );
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                    "{\"message\":\"" + e.getMessage() + "\"}"
            );
            return;
        }

        if (quizId == -1) {

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                    "{\"message\":\"Failed to create quiz.\"}"
            );

            return;
        }

        // =========================
        // Success Response
        // =========================
        response.setStatus(HttpServletResponse.SC_CREATED);

        response.getWriter().write(
                "{"
                + "\"message\":\"Quiz created successfully.\","
                + "\"quizId\":" + quizId
                + "}"
        );
    }

    // ==========================================
    // Parse a datetime-local value ("yyyy-MM-dd'T'HH:mm").
    // Blank/missing = null (no bound). Bad format throws.
    // ==========================================
    private static java.sql.Timestamp parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return java.sql.Timestamp.valueOf(
                java.time.LocalDateTime.parse(raw.trim()));
    }

    // ==========================================
    // Verify Course Ownership
    // ==========================================
    private boolean isCourseOwnedByInstructor(int courseId,
                                               int instructorId) {

        String sql =
                "SELECT course_id FROM courses " +
                "WHERE course_id = ? AND instructor_id = ?";

        try (
                java.sql.Connection con =
                        util.DBConnection.getConnection();

                java.sql.PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, courseId);
            ps.setInt(2, instructorId);

            try (java.sql.ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }

        } catch (java.sql.SQLException e) {

            e.printStackTrace();
            return false;
        }
    }
}