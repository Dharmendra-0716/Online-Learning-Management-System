package servlet;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import dao.UserDAO;
import dao.UserDAO.RegistrationResult;
import util.Settings;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final UserDAO userDAO = new UserDAO();

    // M3: per-IP registration rate limit (10/hour). No CAPTCHA or
    // email verification exists yet; this at least stops mass
    // account creation from one address.
    private static final int MAX_REGISTRATIONS_PER_HOUR_PER_IP = 10;
    private static final Map<String, ArrayDeque<Long>> REGISTRATIONS =
            new ConcurrentHashMap<>();

    private boolean registrationRateLimited(String ip) {
        long now = System.currentTimeMillis();
        ArrayDeque<Long> times = REGISTRATIONS.computeIfAbsent(
                ip == null ? "" : ip, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty()
                    && now - times.peekFirst() > 3_600_000L) {
                times.pollFirst();
            }
            if (times.size() >= MAX_REGISTRATIONS_PER_HOUR_PER_IP) {
                return true;
            }
            times.addLast(now);
            return false;
        }
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        request.setCharacterEncoding("UTF-8");

        String name = value(request.getParameter("name"));
        String email = value(request.getParameter("email"))
                .toLowerCase(Locale.ROOT);

        String password = request.getParameter("password");
        String confirmPassword = request.getParameter("confirmPassword");

        String validationError =
                validate(name, email, password, confirmPassword);

        if (validationError != null) {
            writeJson(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    validationError
            );
            return;
        }

        if (registrationRateLimited(request.getRemoteAddr())) {
            writeJson(
                    response,
                    429,
                    "Too many accounts created from this address. Try again later."
            );
            return;
        }

        // Fix 7: enforce the admin's registration toggle.
        if (!Settings.getBoolean("registration_enabled", true)) {
            writeJson(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Registration is currently disabled by the administrator."
            );
            return;
        }

        RegistrationResult result =
                userDAO.registerStudent(name, email, password);

        switch (result) {

            case SUCCESS:
                writeJson(
                        response,
                        HttpServletResponse.SC_CREATED,
                        "Account created successfully."
                );
                break;

            case EMAIL_ALREADY_EXISTS:
                // Fix 7: do not reveal whether an email is
                // registered. Return the same success-style
                // response either way.
                writeJson(
                        response,
                        HttpServletResponse.SC_CREATED,
                        "If this email is new, your account was created. If you already have an account, please log in."
                );
                break;

            case DATABASE_ERROR:
                writeJson(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "We could not create your account. Please try again later."
                );
                break;
        }
    }

    private String validate(
            String name,
            String email,
            String password,
            String confirmPassword) {

        if (name.length() < 2 || name.length() > 100) {
            return "Enter a name between 2 and 100 characters.";
        }

        if (!EMAIL_PATTERN.matcher(email).matches()
                || email.length() > 254) {
            return "Enter a valid email address.";
        }

        if (password == null || password.length() < 8 || password.length() > 128) {
            return "Password must be between 8 and 128 characters and include at least one letter and one number.";
        }

        // L2: length-only policy accepted "Password123"-style
        // passwords; require at least one letter AND one digit.
        if (!password.matches(".*[A-Za-z].*")
                || !password.matches(".*[0-9].*")) {
            return "Password must be between 8 and 128 characters and include at least one letter and one number.";
        }

        if (!password.equals(confirmPassword)) {
            return "Passwords do not match.";
        }

        return null;
    }

    private String value(String input) {
        return input == null ? "" : input.trim();
    }

    private void writeJson(
            HttpServletResponse response,
            int status,
            String message) throws IOException {

        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        String escapedMessage = message
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");

        response.getWriter().write(
                "{\"message\":\"" + escapedMessage + "\"}"
        );
    }
}