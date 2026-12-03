package servlet;

import java.io.IOException;

import dao.UserDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * H1(a): lets a logged-in user change their own password.
 * The current password must be verified first, and the new
 * password follows the same 8–128 character policy as
 * registration. Only the session user's own row is ever touched.
 * No password value is ever logged.
 */
@WebServlet("/change-password")
public class ChangePasswordServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            sendJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in first.");
            return;
        }

        String currentPassword = request.getParameter("currentPassword");
        String newPassword = request.getParameter("newPassword");

        if (currentPassword == null || newPassword == null
                || currentPassword.isEmpty() || newPassword.isEmpty()) {
            sendJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Current password and new password are required.");
            return;
        }

        if (newPassword.length() < 8 || newPassword.length() > 128
                || !newPassword.matches(".*[A-Za-z].*")
                || !newPassword.matches(".*[0-9].*")) {
            sendJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    "New password must be between 8 and 128 characters and include at least one letter and one number.");
            return;
        }

        if (newPassword.equals(currentPassword)) {
            sendJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    "New password must be different from the current password.");
            return;
        }

        int userId;
        try {
            userId = Integer.parseInt(
                    String.valueOf(session.getAttribute("userId")));
        } catch (NumberFormatException e) {
            sendJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in again.");
            return;
        }

        try {
            String storedHash = userDAO.getPasswordHashById(userId);

            if (storedHash == null) {
                // Account deleted since login — the session
                // filter will catch this on the next request.
                session.invalidate();
                sendJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Please log in again.");
                return;
            }

            if (!util.PasswordHasher.verify(currentPassword, storedHash)) {
                sendJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Current password is incorrect.");
                return;
            }

            String newHash = util.PasswordHasher.hash(newPassword);
            userDAO.updatePasswordHash(userId, newHash);

            // Rotate the session id after a credential change so
            // a fixed session id cannot be reused.
            try {
                request.changeSessionId();
            } catch (Exception ignored) {
                // Session id rotation is best-effort here.
            }

            sendJson(response, HttpServletResponse.SC_OK,
                    "Password changed successfully.");
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to change password. Please try again.");
        }
    }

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
                        + escapeJson(message)
                        + "\"}");
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }
}
