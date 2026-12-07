
package servlet;

import dao.AssignmentDAO;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.List;

@WebServlet("/instructor-pending-work")
public class InstructorPendingWorkServlet extends HttpServlet {

    private final AssignmentDAO assignmentDAO = new AssignmentDAO();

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
                    "{\"message\":\"Only instructors can view pending work.\"}");
            return;
        }

        int instructorId = (Integer) session.getAttribute("userId");

        List<AssignmentDAO.PendingWork> rows =
                assignmentDAO.getPendingWorkByInstructor(instructorId);

        StringBuilder json = new StringBuilder("[");
        boolean first = true;

        for (AssignmentDAO.PendingWork row : rows) {

            if (!first) {
                json.append(",");
            }
            first = false;

            json.append("{")
                .append("\"assignmentId\":").append(row.assignmentId).append(",")
                .append("\"title\":\"").append(util.JsonUtil.escape(row.title)).append("\",")
                .append("\"dueDate\":\"").append(util.JsonUtil.escape(String.valueOf(row.dueDate))).append("\",")
                .append("\"maxMarks\":").append(row.maxMarks).append(",")
                .append("\"courseId\":").append(row.courseId).append(",")
                .append("\"courseTitle\":\"").append(util.JsonUtil.escape(row.courseTitle)).append("\",")
                .append("\"enrolled\":").append(row.enrolled).append(",")
                .append("\"submitted\":").append(row.submitted).append(",")
                .append("\"pending\":").append(row.pending)
                .append("}");
        }

        json.append("]");

        response.getWriter().write(json.toString());
    }
}
