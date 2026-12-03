package servlet;

import dao.AdminDAO;
import dao.UserDAO;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Admin-only course CRUD endpoint.
 */
@WebServlet("/admin/courses")
public class AdminCourseServlet extends HttpServlet {

    private final AdminDAO adminDAO = new AdminDAO();
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdmin(request)) {
            send(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required.");
            return;
        }

        String idText = trim(request.getParameter("id"));
        String title = trim(request.getParameter("title"));
        String description = trim(request.getParameter("description"));
        String syllabus = trim(request.getParameter("syllabus"));
        String instructorText = trim(request.getParameter("instructorId"));

        // L6: title is varchar(150); reject over-long titles with
        // a 400 instead of a 500 from the DB.
        if (title.isEmpty() || title.length() > 150 || instructorText.isEmpty()) {
            send(response, HttpServletResponse.SC_BAD_REQUEST, "Course title (150 characters or fewer) and instructor are required.");
            return;
        }

        try {
            int instructorId = Integer.parseInt(instructorText);

            // M17: the instructor must exist AND have role INSTRUCTOR.
            // The FK alone only proves the id is *a* user.
            UserDAO.StatusAndRole instructor;
            try {
                instructor = userDAO.getStatusAndRoleById(instructorId);
            } catch (Exception e) {
                send(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to verify instructor.");
                return;
            }
            if (instructor == null) {
                send(response, HttpServletResponse.SC_NOT_FOUND, "Instructor not found.");
                return;
            }
            if (!"INSTRUCTOR".equalsIgnoreCase(instructor.role)) {
                send(response, HttpServletResponse.SC_BAD_REQUEST, "Selected user is not an instructor.");
                return;
            }

            if (idText.isEmpty()) {
                adminDAO.createCourse(title, description, syllabus, instructorId);
                send(response, HttpServletResponse.SC_OK, "Course created successfully.");
            } else {
                int id = Integer.parseInt(idText);
                // M17: 0 updated rows = course does not exist (404).
                if (!adminDAO.updateCourse(id, title, description, syllabus, instructorId)) {
                    send(response, HttpServletResponse.SC_NOT_FOUND, "Course not found.");
                    return;
                }
                send(response, HttpServletResponse.SC_OK, "Course updated successfully.");
            }
        } catch (NumberFormatException e) {
            send(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid course or instructor ID.");
        } catch (Exception e) {
            e.printStackTrace();
            send(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to save course.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdmin(request)) {
            send(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required.");
            return;
        }

        try {
            int id = Integer.parseInt(request.getParameter("id"));

            // C2: enrollment check + delete in one DAO transaction.
            switch (adminDAO.deleteCourseIfNoEnrollments(id)) {
                case HAS_ENROLLMENTS:
                    send(response, HttpServletResponse.SC_CONFLICT,
                            "This course has enrolled students. Remove enrollments before deleting it.");
                    return;
                case NOT_FOUND:
                    send(response, HttpServletResponse.SC_NOT_FOUND, "Course not found.");
                    return;
                case DATABASE_ERROR:
                    send(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Unable to delete course.");
                    return;
                default:
                    send(response, HttpServletResponse.SC_OK, "Course deleted successfully.");
            }

        } catch (NumberFormatException e) {
            send(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid course ID.");
        } catch (Exception e) {
            e.printStackTrace();
            send(response, HttpServletResponse.SC_CONFLICT,
                    "Course could not be deleted because related records still exist.");
        }
    }

    private boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null &&
                session.getAttribute("userId") != null &&
                "ADMIN".equalsIgnoreCase(String.valueOf(session.getAttribute("role")));
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private void send(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"" + message.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}");
    }
}
