package servlet;

import java.sql.SQLIntegrityConstraintViolationException;

import dao.AdminDAO;
import dao.UserDAO;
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
    private final UserDAO userDAO = new UserDAO();

    /** M7: true when the target is the last ACTIVE admin. */
    private boolean isLastActiveAdmin(int userId) {
        try {
            UserDAO.StatusAndRole current =
                    userDAO.getStatusAndRoleById(userId);
            if (current == null || !"ADMIN".equalsIgnoreCase(current.role)) {
                return false;
            }
            return userDAO.countActiveAdmins() <= 1;
        } catch (Exception e) {
            // If the check itself fails, fail CLOSED: refuse the
            // destructive action rather than risk the last admin.
            return true;
        }
    }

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
                // L2: same complexity rule as registration.
                if (password == null || password.length() < 8 || password.length() > 128
                        || !password.matches(".*[A-Za-z].*")
                        || !password.matches(".*[0-9].*")) {
                    send(response, HttpServletResponse.SC_BAD_REQUEST, "Password must be between 8 and 128 characters and include at least one letter and one number.");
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

                // M7: demoting the last active admin to a non-admin
                // role would leave no admin at all.
                if (!role.equals("ADMIN") && isLastActiveAdmin(id)) {
                    send(response, HttpServletResponse.SC_CONFLICT, "Cannot remove the ADMIN role from the last active admin.");
                    return;
                }

                // H1(b): previously a supplied password was hashed
                // and then silently discarded — the stored hash
                // never changed. Validate it BEFORE updating, so a
                // bad password does not leave a half-updated user.
                // A blank password means "keep the current one".
                String newHash = null;
                if (password != null && !password.isBlank()) {
                    if (password.length() < 8 || password.length() > 128
                            || !password.matches(".*[A-Za-z].*")
                            || !password.matches(".*[0-9].*")) {
                        send(response, HttpServletResponse.SC_BAD_REQUEST, "Password must be between 8 and 128 characters and include at least one letter and one number.");
                        return;
                    }
                    newHash = util.PasswordHasher.hash(password);
                }

                // M17: 0 updated rows = user does not exist (404),
                // not a silent success.
                if (!adminDAO.updateUser(id, name, email, role)) {
                    send(response, HttpServletResponse.SC_NOT_FOUND, "User not found.");
                    return;
                }
                if (newHash != null) {
                    adminDAO.updateUserPassword(id, newHash);
                }
                send(response, HttpServletResponse.SC_OK, "User updated successfully.");
            }

        } catch (NumberFormatException e) {
            send(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid user ID.");
        } catch (SQLIntegrityConstraintViolationException e) {
            // C2: a concurrent create with the same email is a 409.
            send(response, HttpServletResponse.SC_CONFLICT, "Email is already registered.");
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

            // M7: deleting the last active admin leaves no admin.
            if (isLastActiveAdmin(id)) {
                send(response, HttpServletResponse.SC_CONFLICT, "Cannot delete the last active admin.");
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
