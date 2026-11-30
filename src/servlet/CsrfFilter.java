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

/**
 * Fix 6: lightweight CSRF defence for state-changing requests.
 *
 * A full synchronizer token would need every fetch() in the
 * frontend to send a token — a bigger change for later. This
 * filter blocks the common CSRF case now, with no frontend
 * changes: for POST/PUT/DELETE, if the browser sent an Origin
 * (or Referer) header, it must match this app's own origin.
 * A malicious site posting to /lms/enroll etc. from another
 * origin is rejected with 403. Same-origin fetches from the
 * app's own pages pass, because their Origin is this app.
 *
 * /login and /register are exempt: they have no session yet,
 * and login already has brute-force protection.
 */
@WebFilter("/*")
public class CsrfFilter implements Filter {

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String method = req.getMethod();
        if ("POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method)) {

            String path = req.getRequestURI();
            boolean exempt = path.endsWith("/login")
                    || path.endsWith("/register")
                    || path.endsWith("/logout");

            if (!exempt) {
                String origin = req.getHeader("Origin");
                if (origin == null || origin.isBlank()) {
                    origin = req.getHeader("Referer");
                }
                if (origin != null && !origin.isBlank()) {
                    String expected = req.getScheme() + "://"
                            + req.getHeader("Host");
                    String originHost = origin
                            .replaceFirst("^https?://", "")
                            .split("[/?#]", 2)[0];
                    String expectedHost = expected
                            .replaceFirst("^https?://", "")
                            .split("[/?#]", 2)[0];
                    if (!originHost.equalsIgnoreCase(expectedHost)) {
                        res.sendError(
                                HttpServletResponse.SC_FORBIDDEN,
                                "Cross-site request blocked.");
                        return;
                    }
                }
            }
        }

        chain.doFilter(request, response);
    }
}
