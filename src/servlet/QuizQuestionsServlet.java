package servlet;

import dao.QuizDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;

@WebServlet("/quiz-questions")
public class QuizQuestionsServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("userId") == null) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(
                "{\"message\":\"Please login first.\"}"
            );
            return;
        }

        String role = String.valueOf(
                session.getAttribute("role")
        ).trim().toUpperCase();

        if (!"STUDENT".equals(role)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write(
                "{\"message\":\"Access denied.\"}"
            );
            return;
        }

        try {
            int quizId = Integer.parseInt(
                    request.getParameter("quizId")
            );

            int studentId = Integer.parseInt(
                    String.valueOf(
                            session.getAttribute("userId")
                    )
            );

            QuizDAO dao = new QuizDAO();

            // Check student enrollment
       QuizDAO.Quiz quiz = dao.getQuizById(quizId);

if (quiz == null) {
    response.setStatus(
            HttpServletResponse.SC_NOT_FOUND
    );

    response.getWriter().write(
        "{\"message\":\"Quiz not found.\"}"
    );
    return;
}
if (dao.hasStudentAttempted(quizId, studentId)) {
    response.setStatus(HttpServletResponse.SC_CONFLICT);
    response.getWriter().write(
        "{\"message\":\"You have already attempted this quiz.\"}"
    );
    return;
}
if (!dao.isStudentEnrolled(studentId, quiz.courseId)) {
    response.setStatus(
            HttpServletResponse.SC_FORBIDDEN
    );

    response.getWriter().write(
        "{\"message\":\"You are not enrolled in this course.\"}"
    );
    return;
}

            // Quiz timetable: questions must not load outside the
            // window. The start button is hidden/disabled by then,
            // but the server is the real gate — a direct URL hit
            // must fail here too, before startAttempt stamps the
            // attempt (a stamp before the open time would otherwise
            // burn the time limit while the student waits).
            long nowMs = System.currentTimeMillis();
            if (quiz.availableFrom != null
                    && nowMs < quiz.availableFrom.getTime()) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write(
                    "{\"message\":\"This quiz opens on "
                    + displayTime(quiz.availableFrom)
                    + ". Please come back then.\"}"
                );
                return;
            }
            if (quiz.availableUntil != null
                    && nowMs > quiz.availableUntil.getTime()) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write(
                    "{\"message\":\"This quiz closed on "
                    + displayTime(quiz.availableUntil)
                    + ".\"}"
                );
                return;
            }

            // C5: stamp the attempt start (first fetch). The
            // placeholder row records started_at + the question
            // count snapshot; later fetches keep the original start.
            dao.startAttempt(quizId, studentId);

            List<QuizDAO.Question> questions =
                    dao.getQuestionsByQuiz(quizId);

            // C5: tell the client the limit (if any) so it can show
            // a countdown. The remaining seconds come from the
            // server-side started_at, so reloading the page never
            // restarts the clock. The server still enforces the
            // limit on submit.
            if (quiz.timeLimitMinutes != null) {
                response.setHeader("X-Quiz-Time-Limit-Minutes",
                        String.valueOf(quiz.timeLimitMinutes));
                QuizDAO.AttemptInfo info =
                        dao.getAttemptInfo(quizId, studentId);
                if (info != null && info.startedAt != null) {
                    long elapsedSec =
                            (System.currentTimeMillis()
                                - info.startedAt.getTime()) / 1000L;
                    long remainingSec =
                            (long) quiz.timeLimitMinutes * 60L - elapsedSec;
                    // Safety net: a started_at in the future (clock
                    // skew, or an old NOW()-stamped row) must never
                    // give MORE than the full limit.
                    remainingSec = Math.min(remainingSec,
                            (long) quiz.timeLimitMinutes * 60L);
                    if (remainingSec <= 0) {
                        response.setStatus(
                                HttpServletResponse.SC_CONFLICT);
                        response.getWriter().write(
                            "{\"message\":\"Time limit exceeded. Your answers were not recorded.\"}"
                        );
                        return;
                    }
                    response.setHeader("X-Quiz-Remaining-Seconds",
                            String.valueOf(remainingSec));
                }
            }

            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");

            StringBuilder json = new StringBuilder("[");
            
            for (int i = 0; i < questions.size(); i++) {

                QuizDAO.Question q = questions.get(i);

                if (i > 0) {
                    json.append(",");
                }

                json.append("{")
                    .append("\"questionId\":")
                    .append(q.questionId)
                    .append(",")

                    .append("\"questionText\":\"")
                    .append(escapeJson(q.questionText))
                    .append("\",")

                    .append("\"optionA\":\"")
                    .append(escapeJson(q.optionA))
                    .append("\",")

                    .append("\"optionB\":\"")
                    .append(escapeJson(q.optionB))
                    .append("\",")

                    .append("\"optionC\":\"")
                    .append(escapeJson(q.optionC))
                    .append("\",")

                    .append("\"optionD\":\"")
                    .append(escapeJson(q.optionD))
                    .append("\"")

                    .append("}");
            }

            json.append("]");

            response.getWriter().write(
                    json.toString()
            );

        } catch (NumberFormatException e) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST
            );

            response.getWriter().write(
                "{\"message\":\"Invalid quiz ID.\"}"
            );

        } catch (Exception e) {

            e.printStackTrace();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                "{\"message\":\"Unable to load quiz questions.\"}"
            );
        }
    }

    /** "06 Dec 2026, 10:00 AM" for timetable messages. */
    private static String displayTime(java.sql.Timestamp ts) {
        return new java.text.SimpleDateFormat(
                "dd MMM yyyy, hh:mm a", java.util.Locale.ENGLISH)
                .format(ts);
    }

    private String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026");
    }
}