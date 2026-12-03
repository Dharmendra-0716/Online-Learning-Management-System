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
 * Fix 6, hardened (H2, M5): CSRF defence for state-changing requests.
 *
 * For POST/PUT/DELETE the browser-sent Origin (or Referer) must
 * match this app's own origin. H2: the old filter SKIPPED the
 * check when both headers were absent — fail OPEN. It now DENIES
 * state-changing requests with no Origin AND no Referer, because a
 * legitimate browser always sends Origin on a POST. M5: /login is
 * no longer exempt (the Origin check needs no session); /logout
 * is checked too, so a cross-site auto-submitted logout form is
 * blocked. /register stays exempt: it creates an account for the
 * caller, not an action on the victim's session.
 *
 * SameSite=Lax on the session cookie (web/META-INF/context.xml)
 * is the second layer.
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
            boolean exempt = path.endsWith("/register");

            if (!exempt) {
                String origin = req.getHeader("Origin");
                if (origin == null || origin.isBlank()) {
                    origin = req.getHeader("Referer");
                }
                if (origin == null || origin.isBlank()) {
                    // H2: fail CLOSED. A browser POST always carries
                    // an Origin; a request with neither header is
                    // not a normal same-origin form/fetches.
                    res.sendError(
                            HttpServletResponse.SC_FORBIDDEN,
                            "Cross-site request blocked: missing Origin.");
                    return;
                }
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

        chain.doFilter(request, response);
    }
}
