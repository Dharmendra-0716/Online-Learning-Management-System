package servlet;

import java.io.IOException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    // L1: doGet logout REMOVED — a GET logout is a logout-CSRF
    // hole (<img src=".../lms/logout"> logs the victim out). Only
    // POST logs out now, and POST passes through CsrfFilter.
    // NOTE FOR THE FRONTEND: the dashboards still link logout as
    // plain <a href="../logout"> GET links; those must become POST
    // forms/fetch calls or logout will 405. See the fix report.
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {
        // Fix 5: the admin dashboard POSTs to /logout. Previously
        // only doGet existed, so that POST got a 405 and the
        // session was never invalidated — "logout" did not log out.
        doLogout(request, response);
    }

    private void doLogout(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.sendRedirect("login.html");
    }
}
