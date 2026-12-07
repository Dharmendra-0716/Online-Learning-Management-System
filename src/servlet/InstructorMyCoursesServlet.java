package servlet;

import dao.CourseDAO;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.List;

@WebServlet("/instructor-my-courses")
public class InstructorMyCoursesServlet extends HttpServlet {

    private final CourseDAO courseDAO = new CourseDAO();

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(
                    "{\"message\":\"Please login first.\"}");
            return;
        }

        if (!"INSTRUCTOR".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write(
                    "{\"message\":\"Only instructors can view their courses.\"}");
            return;
        }

        int instructorId = (Integer) session.getAttribute("userId");

        List<CourseDAO.CourseStats> courses =
                courseDAO.getCoursesByInstructorWithStats(instructorId);

        StringBuilder json = new StringBuilder("[");

        boolean first = true;
        for (CourseDAO.CourseStats course : courses) {
            if (!first) {
                json.append(",");
            }
            first = false;
            json.append("{\"courseId\":").append(course.getCourseId())
                .append(",\"title\":\"")
                .append(util.JsonUtil.escape(course.getTitle()))
                .append("\",\"description\":\"")
                .append(util.JsonUtil.escape(
                        course.getDescription() == null
                                ? "" : course.getDescription()))
                .append("\",\"instructorName\":\"")
                .append(util.JsonUtil.escape(course.getInstructorName()))
                .append("\",\"studentCount\":").append(course.getStudentCount())
                .append(",\"materialCount\":").append(course.getMaterialCount())
                .append(",\"assignmentCount\":").append(course.getAssignmentCount())
                .append(",\"quizCount\":").append(course.getQuizCount())
                .append("}");
        }

        json.append("]");

        response.getWriter().write(json.toString());
    }
}
