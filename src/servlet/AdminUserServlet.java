package servlet;

import dao.AdminDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Admin-only user CRUD endpoint.
 */
@WebServlet("/admin/users")
public class AdminUserServlet extends HttpServlet {

    private final AdminDAO adminDAO = new AdminDAO();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdmin(request)) {
            send(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required.");
            return;
        }

        String idText = request.getParameter("id");
        String name = trim(request.getParameter("name"));
        String email = trim(request.getParameter("email"));
        String role = trim(request.getParameter("role")).toUpperCase();
        String password = request.getParameter("password");

        if (name.isEmpty() || email.isEmpty() ||
                !(role.equals("STUDENT") || role.equals("INSTRUCTOR") || role.equals("ADMIN"))) {
            send(response, HttpServletResponse.SC_BAD_REQUEST, "Valid name, email and role are required.");
            return;
        }

        try {
            int id = idText == null || idText.isBlank() ? -1 : Integer.parseInt(idText);

            if (adminDAO.emailExists(email, id)) {
                send(response, HttpServletResponse.SC_CONFLICT, "Email is already registered.");
                return;
            }

            if (id == -1) {
                if (password == null || password.length() < 8 || password.length() > 128) {
                    send(response, HttpServletResponse.SC_BAD_REQUEST, "Password must be between 8 and 128 characters.");
                    return;
                }

                // Fix 7: use the shared hasher, don't re-implement PBKDF2 here.
                String hash = util.PasswordHasher.hash(password);
                int createdId = adminDAO.createUser(name, email, role, hash);
                send(response, HttpServletResponse.SC_OK, "User created with ID " + createdId);
            } else {
                if (id == getSessionUserId(request)) {
                    // Do not allow the admin to accidentally remove their own admin role.
                    if (!role.equals("ADMIN")) {
                        send(response, HttpServletResponse.SC_BAD_REQUEST, "You cannot remove your own ADMIN role.");
                        return;
                    }
                }

                // H1(b): previously a supplied password was hashed
                // and then silently discarded — the stored hash
                // never changed. Validate it BEFORE updating, so a
                // bad password does not leave a half-updated user.
                // A blank password means "keep the current one".
                String newHash = null;
                if (password != null && !password.isBlank()) {
                    if (password.length() < 8 || password.length() > 128) {
                        send(response, HttpServletResponse.SC_BAD_REQUEST, "Password must be between 8 and 128 characters.");
                        return;
                    }
                    newHash = util.PasswordHasher.hash(password);
                }

                adminDAO.updateUser(id, name, email, role);
                if (newHash != null) {
                    adminDAO.updateUserPassword(id, newHash);
                }
                send(response, HttpServletResponse.SC_OK, "User updated successfully.");
            }

        } catch (NumberFormatException e) {
            send(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid user ID.");
        } catch (Exception e) {
            e.printStackTrace();
            send(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to save user.");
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

            if (id == getSessionUserId(request)) {
                send(response, HttpServletResponse.SC_BAD_REQUEST, "You cannot delete your own admin account.");
                return;
            }

            if (!adminDAO.deleteUser(id)) {
                send(response, HttpServletResponse.SC_NOT_FOUND, "User not found.");
                return;
            }

            send(response, HttpServletResponse.SC_OK, "User deleted successfully.");

        } catch (NumberFormatException e) {
            send(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid user ID.");
        } catch (Exception e) {
            e.printStackTrace();
            send(response, HttpServletResponse.SC_CONFLICT,
                    "User could not be deleted because other records still reference this account.");
        }
    }

    private boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null &&
                session.getAttribute("userId") != null &&
                "ADMIN".equalsIgnoreCase(String.valueOf(session.getAttribute("role")));
    }

    private int getSessionUserId(HttpServletRequest request) {
        return Integer.parseInt(String.valueOf(request.getSession(false).getAttribute("userId")));
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private void send(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"" + escape(message) + "\"}");
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
