
package servlet;

import java.io.IOException;
import java.util.Map;

import dao.UserDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/instructor-profile")
public class InstructorProfileServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(
                "{\"message\":\"Please login first.\"}"
            );
            return;
        }

        if (!"INSTRUCTOR".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write(
                "{\"message\":\"Instructor access only.\"}"
            );
            return;
        }

        int userId = Integer.parseInt(
            session.getAttribute("userId").toString()
        );

        UserDAO userDAO = new UserDAO();

        Map<String, String> details =
                userDAO.getUserDetailsById(userId);

        if (details == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().write(
                "{\"message\":\"User not found.\"}"
            );
            return;
        }

        String name = details.get("name");

        session.setAttribute("userName", name);

        String json = "{"
                + "\"name\":\"" + escapeJson(name) + "\","
                + "\"email\":\"" + escapeJson(details.get("email")) + "\","
                + "\"role\":\"" + escapeJson(details.get("role")) + "\","
                + "\"status\":\"" + escapeJson(details.get("status")) + "\""
                + "}";

        response.getWriter().write(json);
    }

    private String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
