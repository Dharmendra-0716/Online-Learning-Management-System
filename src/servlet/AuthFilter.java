
package servlet;

import java.io.IOException;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebFilter("/pages/*")
public class AuthFilter implements Filter {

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

        httpResponse.setHeader(
                "Cache-Control",
                "no-cache, no-store, must-revalidate");
        httpResponse.setHeader("Pragma", "no-cache");
        httpResponse.setDateHeader("Expires", 0);

        HttpSession session = httpRequest.getSession(false);

        boolean loggedIn = session != null
                && session.getAttribute("userId") != null;

        String role = session == null ? ""
                : String.valueOf(session.getAttribute("role"));

        String path = httpRequest.getRequestURI();

        if (!loggedIn) {
            httpResponse.sendRedirect(
                    httpRequest.getContextPath() + "/login.html");
            return;
        }

        // Fix 5: every dashboard page is mapped to its role.
        // Previously only admin-dashboard.html was checked, so a
        // logged-in student could open instructor-dashboard.html.
        // browse-courses / course-details are shared by students
        // and instructors, so they accept either role.
        if (path.endsWith("/admin-dashboard.html")
                && !"ADMIN".equalsIgnoreCase(role)) {
            httpResponse.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Admin access required.");
            return;
        }

        if (path.endsWith("/instructor-dashboard.html")
                && !"INSTRUCTOR".equalsIgnoreCase(role)) {
            httpResponse.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Instructor access required.");
            return;
        }

        if ((path.endsWith("/student-dashboard.html")
                || path.endsWith("/my-courses.html"))
                && !"STUDENT".equalsIgnoreCase(role)) {
            httpResponse.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Student access required.");
            return;
        }

        if ((path.endsWith("/browse-courses.html")
                || path.endsWith("/course-details.html"))
                && !"STUDENT".equalsIgnoreCase(role)
                && !"INSTRUCTOR".equalsIgnoreCase(role)) {
            httpResponse.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Access required.");
            return;
        }

        chain.doFilter(request, response);
    }
}
