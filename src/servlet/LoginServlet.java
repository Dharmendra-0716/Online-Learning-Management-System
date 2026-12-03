
package servlet;

import java.io.IOException;

import dao.DAOException;
import dao.UserDAO;
import dao.UserDAO.LoginResult;
import util.PasswordHasher;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final UserDAO userDAO = new UserDAO();

    // M2: brute-force protection, persisted per EMAIL in the
    // login_attempts table — 5 failed logins lock the email for
    // 15 minutes no matter which IP the guesses come from (the old
    // email+IP key was bypassable by IP rotation, and a restart
    // cleared it). The in-memory maps below are only a fallback
    // when the table is unavailable (migration not yet applied).
    private static final int MAX_FAILURES = 5;
    private static final long LOCKOUT_MS = 15 * 60 * 1000L;
    private static final Map<String, int[]> FAILED =
            new ConcurrentHashMap<>();
    private static final Map<String, Long> LOCKED_UNTIL =
            new ConcurrentHashMap<>();

    private boolean isLocked(String email) {
        try {
            return userDAO.isEmailLocked(email);
        } catch (DAOException e) {
            Long until = LOCKED_UNTIL.get(email);
            if (until == null) {
                return false;
            }
            if (System.currentTimeMillis() > until) {
                LOCKED_UNTIL.remove(email);
                FAILED.remove(email);
                return false;
            }
            return true;
        }
    }

    private void recordFailure(String email) {
        try {
            userDAO.recordLoginFailure(email);
            return;
        } catch (DAOException e) {
            // Fall through to the in-memory limiter.
        }
        int[] count = FAILED.computeIfAbsent(email, k -> new int[]{0});
        count[0]++;
        if (count[0] >= MAX_FAILURES) {
            LOCKED_UNTIL.put(email,
                    System.currentTimeMillis() + LOCKOUT_MS);
        }
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        request.setCharacterEncoding("UTF-8");

        String email = request.getParameter("email");
        String password = request.getParameter("password");

        // Validate input
        if (email == null || password == null
                || email.trim().isEmpty()
                || password.isEmpty()) {

            sendJson(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Email and password are required."
            );

            return;
        }

        email = email.trim().toLowerCase();
        String key = email;

        if (isLocked(key)) {
            sendJson(
                    response,
                    429,
                    "Too many failed login attempts. Try again in 15 minutes."
            );
            return;
        }

        // Authenticate user
        LoginResult user =
                userDAO.loginUser(email, password);

        if (user == null) {
            recordFailure(key);
            sendJson(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid email or password."
            );
            return;
        }

        // Check account status. Return the SAME 401 as a wrong
        // password, so an attacker cannot tell an inactive
        // account (with a correct password) apart from a bad login.
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            recordFailure(key);
            sendJson(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid email or password."
            );
            return;
        }

        // Success — clear the failure counter (DB + fallback).
        try {
            userDAO.resetLoginFailures(email);
        } catch (DAOException ignored) {
            // The counter row may not exist; login still succeeds.
        }
        FAILED.remove(key);
        LOCKED_UNTIL.remove(key);

        // L2: re-hash on login when the stored hash was made with
        // fewer iterations than the current 210,000 policy.
        if (user.getPasswordHash() != null
                && PasswordHasher.needsRehash(user.getPasswordHash())) {
            try {
                userDAO.updatePasswordHash(
                        user.getUserId(),
                        PasswordHasher.hash(password));
            } catch (Exception ignored) {
                // Re-hash is best-effort; login already succeeded.
            }
        }

        String role = user.getRole().trim().toUpperCase();

        String dashboard;

        switch (role) {

            case "ADMIN":
                dashboard = "pages/admin-dashboard.html";
                break;

            case "INSTRUCTOR":
                dashboard = "pages/instructor-dashboard.html";
                break;

            case "STUDENT":
                dashboard = "pages/student-dashboard.html";
                break;

            default:

                sendJson(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Invalid user role."
                );

                return;
        }

        // Fix 6: session fixation. Drop any pre-login session
        // (it may have been fixed by an attacker), create a
        // fresh one, and rotate its ID after authentication.
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession session = request.getSession(true);
        try {
            request.changeSessionId();
        } catch (Exception ignored) {
            // changeSessionId needs a session; we just created one.
        }

        session.setAttribute("userId", user.getUserId());
        session.setAttribute("userName", user.getName());
        session.setAttribute("role", role);

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write(
                "{\"message\":\"Login successful.\","
                        + "\"dashboard\":\""
                        + dashboard
                        + "\"}"
        );
    }


    // =========================
    // JSON RESPONSE
    // =========================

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
                        + "\"}"
        );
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
