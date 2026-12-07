
package servlet;

import dao.QuizDAO;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet("/instructor-analytics")
public class InstructorAnalyticsServlet extends HttpServlet {

    private final QuizDAO quizDAO = new QuizDAO();

    @Override
    protected void doGet(HttpServletRequest request,
                          HttpServletResponse response)
            throws IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(
                    "{\"message\":\"Please login first.\"}");
            return;
        }

        if (!"INSTRUCTOR".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write(
                    "{\"message\":\"Only instructors can view analytics.\"}");
            return;
        }

        int instructorId = (Integer) session.getAttribute("userId");

        QuizDAO.Analytics analytics =
                quizDAO.getInstructorAnalytics(instructorId);

        StringBuilder json = new StringBuilder("{");

        json.append("\"totalAttempts\":")
            .append(analytics.totalAttempts).append(",");

        json.append("\"distribution\":[");
        boolean first = true;
        for (QuizDAO.DistributionBucket bucket : analytics.distribution) {
            if (!first) {
                json.append(",");
            }
            first = false;
            json.append("{\"label\":\"")
                .append(util.JsonUtil.escape(bucket.label))
                .append("\",\"count\":").append(bucket.count).append("}");
        }
        json.append("],");

        json.append("\"trend\":[");
        first = true;
        for (QuizDAO.TrendPoint point : analytics.trend) {
            if (!first) {
                json.append(",");
            }
            first = false;
            json.append("{\"quizTitle\":\"")
                .append(util.JsonUtil.escape(point.quizTitle))
                .append("\",\"avgPct\":")
                .append(String.format(java.util.Locale.US, "%.1f", point.avgPct))
                .append(",\"attempts\":").append(point.attempts)
                .append(",\"date\":\"")
                .append(util.JsonUtil.escape(point.date))
                .append("\"}");
        }
        json.append("],");

        json.append("\"topics\":[");
        first = true;
        for (QuizDAO.TopicStat stat : analytics.topics) {
            if (!first) {
                json.append(",");
            }
            first = false;
            json.append("{\"topic\":\"")
                .append(util.JsonUtil.escape(stat.topic))
                .append("\",\"total\":").append(stat.total)
                .append(",\"wrong\":").append(stat.wrong)
                .append(",\"wrongPct\":")
                .append(String.format(java.util.Locale.US, "%.1f", stat.wrongPct))
                .append("}");
        }
        json.append("]");

        json.append("}");

        response.getWriter().write(json.toString());
    }
}
