package servlet;

import java.io.IOException;
import java.sql.SQLException;

import dao.UserDAO;
import dao.UserDAO.StatusAndRole;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * C1: re-validates a logged-in session against the database on
 * every protected request. LoginServlet only checks ACTIVE once,
 * at login time, so without this filter a deactivated user (or a
 * demoted instructor / ex-admin) keeps full access until their
 * session expires. The check is one indexed lookup by primary
 * key per request.
 *
 * Requests without a session pass through untouched — the
 * servlets' own login checks still guard unauthenticated access,
 * and public pages stay public.
 */
@WebFilter("/*")
public class SessionValidationFilter implements Filter {

    private final UserDAO userDAO = new UserDAO();

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest =
                (HttpServletRequest) request;
        HttpServletResponse httpResponse =
                (HttpServletResponse) response;

        HttpSession session = httpRequest.getSession(false);

        if (session == null
                || session.getAttribute("userId") == null
                || isPublicPath(httpRequest)) {
            chain.doFilter(request, response);
            return;
        }

        int userId;
        try {
            userId = Integer.parseInt(
                    String.valueOf(session.getAttribute("userId")));
        } catch (NumberFormatException e) {
            // Tampered session attribute — cannot be a real user.
            reject(httpRequest, httpResponse, session);
            return;
        }

        StatusAndRole current;
        try {
            current = userDAO.getStatusAndRoleById(userId);
        } catch (SQLException | IllegalStateException e) {
            // DB unreachable: fail OPEN and let the request reach
            // the servlet, which will surface its own DB error.
            // Logging the user out here would blame the user for
            // a server problem.
            e.printStackTrace();
            chain.doFilter(request, response);
            return;
        }

        String sessionRole =
                String.valueOf(session.getAttribute("role"));

        boolean invalid = current == null
                || !"ACTIVE".equalsIgnoreCase(current.status)
                || !current.role.equalsIgnoreCase(sessionRole);

        if (invalid) {
            reject(httpRequest, httpResponse, session);
            return;
        }

        chain.doFilter(request, response);
    }

    private void reject(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpSession session)
            throws IOException {

        session.invalidate();

        String path = request.getRequestURI()
                .substring(request.getContextPath().length());

        if (path.startsWith("/pages/") || path.endsWith(".html")) {
            // A browser loading a page gets the login page,
            // not a raw JSON error.
            response.sendRedirect(
                    request.getContextPath() + "/login.html");
            return;
        }

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                "{\"message\":\"Your session is no longer valid. "
                        + "Please log in again.\"}");
    }

    private boolean isPublicPath(HttpServletRequest request) {
        String path = request.getRequestURI()
                .substring(request.getContextPath().length());

        // Auth endpoints and the public landing / auth pages.
        if (path.equals("/")
                || path.equals("/login")
                || path.equals("/register")
                || path.equals("/logout")
                || path.equals("/index.html")
                || path.equals("/login.html")
                || path.equals("/register.html")) {
            return true;
        }

        // Static assets. Dashboard pages under /pages/ are NOT
        // skipped — a deactivated user navigating straight to a
        // dashboard must be bounced, not served the page.
        if (!path.startsWith("/pages/")
                && (path.endsWith(".css")
                || path.endsWith(".js")
                || path.endsWith(".png")
                || path.endsWith(".jpg")
                || path.endsWith(".jpeg")
                || path.endsWith(".gif")
                || path.endsWith(".svg")
                || path.endsWith(".ico")
                || path.endsWith(".woff")
                || path.endsWith(".woff2"))) {
            return true;
        }

        return false;
    }
}
