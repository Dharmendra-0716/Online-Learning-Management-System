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
 * M6: this is also the central auth filter for API servlets.
 * AuthFilter covers only /pages/* and every servlet had to
 * remember its own login check. Now a request to any protected
 * path WITHOUT a session is rejected here (401 JSON for APIs,
 * login redirect for pages), so a future servlet that forgets
 * its own check is still unauthenticated by default. Public
 * paths (/login, /register, /logout, landing/auth pages and
 * static assets) stay open.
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
        boolean hasSessionUser = session != null
                && session.getAttribute("userId") != null;

        // M6: no session at all on a protected path -> reject here.
        if (!hasSessionUser) {
            if (isPublicPath(httpRequest)) {
                chain.doFilter(request, response);
                return;
            }
            rejectUnauthenticated(httpRequest, httpResponse);
            return;
        }

        if (isPublicPath(httpRequest)) {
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
        rejectUnauthenticated(request, response);
    }

    /** M6: 401 JSON for API calls, login redirect for pages. */
    private void rejectUnauthenticated(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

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
                "{\"message\":\"Please log in first.\"}");
    }

    private boolean isPublicPath(HttpServletRequest request) {
        String path = request.getRequestURI()
                .substring(request.getContextPath().length());

        // Auth endpoints and the public landing / auth pages.
        if (path.equals("/")
                || path.equals("")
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
