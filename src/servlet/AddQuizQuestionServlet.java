package servlet;

import dao.DAOException;
import dao.QuizDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet("/add-quiz-question")
public class AddQuizQuestionServlet extends HttpServlet {

    private final QuizDAO quizDAO = new QuizDAO();

    @Override
    protected void doPost(HttpServletRequest request,
                           HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        // =========================
        // Check Login
        // =========================
        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("userId") == null) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            response.getWriter().write(
                    "{\"message\":\"Please login first.\"}"
            );

            return;
        }

        // =========================
        // Check Instructor Role
        // =========================
        String role =
                String.valueOf(session.getAttribute("role"))
                      .trim()
                      .toUpperCase();

        if (!"INSTRUCTOR".equals(role)) {

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);

            response.getWriter().write(
                    "{\"message\":\"Only instructors can add quiz questions.\"}"
            );

            return;
        }

        // =========================
        // Get Instructor ID
        // =========================
        int instructorId;

        try {

            instructorId =
                    Integer.parseInt(
                            String.valueOf(
                                    session.getAttribute("userId")
                            )
                    );

        } catch (NumberFormatException e) {

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                    "{\"message\":\"Invalid instructor session.\"}"
            );

            return;
        }

        // =========================
        // Get Parameters
        // =========================
        String quizIdParam =
                request.getParameter("quizId");

        String questionText =
                request.getParameter("questionText");

        String optionA =
                request.getParameter("optionA");

        String optionB =
                request.getParameter("optionB");

        String optionC =
                request.getParameter("optionC");

        String optionD =
                request.getParameter("optionD");

        String correctOption =
                request.getParameter("correctOption");

        String topic =
                request.getParameter("topic");

        // =========================
        // Validate Quiz ID
        // =========================
        int quizId;

        try {

            quizId = Integer.parseInt(quizIdParam);

        } catch (Exception e) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Invalid quiz ID.\"}"
            );

            return;
        }

        // =========================
        // Validate Fields
        // =========================
        if (questionText == null ||
            questionText.trim().isEmpty() ||
            optionA == null ||
            optionA.trim().isEmpty() ||
            optionB == null ||
            optionB.trim().isEmpty() ||
            optionC == null ||
            optionC.trim().isEmpty() ||
            optionD == null ||
            optionD.trim().isEmpty() ||
            optionA.trim().length() > 500 ||
            optionB.trim().length() > 500 ||
            optionC.trim().length() > 500 ||
            optionD.trim().length() > 500) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Question and all four options are required, each 500 characters or fewer.\"}"
            );

            return;
        }

        // Options must be distinct — otherwise the question is broken.
        java.util.Set<String> distinctOptions = new java.util.HashSet<>();
        distinctOptions.add(optionA.trim());
        distinctOptions.add(optionB.trim());
        distinctOptions.add(optionC.trim());
        distinctOptions.add(optionD.trim());
        if (distinctOptions.size() < 4) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                    "{\"message\":\"All four options must be different.\"}"
            );
            return;
        }

        // =========================
        // Validate Correct Option
        // =========================
        if (correctOption == null) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Correct option is required.\"}"
            );

            return;
        }

        correctOption =
                correctOption.trim().toUpperCase();

        if (!correctOption.equals("A") &&
            !correctOption.equals("B") &&
            !correctOption.equals("C") &&
            !correctOption.equals("D")) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Correct option must be A, B, C, or D.\"}"
            );

            return;
        }

        // =========================
        // Get Quiz
        // =========================
        QuizDAO.Quiz quiz =
                quizDAO.getQuizById(quizId);

        if (quiz == null) {

            response.setStatus(HttpServletResponse.SC_NOT_FOUND);

            response.getWriter().write(
                    "{\"message\":\"Quiz not found.\"}"
            );

            return;
        }

        // =========================
        // Verify Quiz Ownership
        // =========================
        if (!quizDAO.isQuizOwnedByInstructor(
                quizId,
                instructorId)) {

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);

            response.getWriter().write(
                    "{\"message\":\"You can add questions only to your own quizzes.\"}"
            );

            return;
        }

        // =========================
        // M13: freeze questions once attempted
        // =========================
        try {
            if (quizDAO.countAttempts(quizId) > 0) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write(
                        "{\"message\":\"Cannot add questions: students have already attempted this quiz.\"}"
                );
                return;
            }
        } catch (DAOException e) {
            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(
                    "{\"message\":\"Unable to check quiz attempts.\"}"
            );
            return;
        }

        // =========================
        // Add Question
        // =========================
        boolean added;
        try {
            added = quizDAO.addQuestion(
                    quizId,
                    questionText.trim(),
                    topic,
                    optionA.trim(),
                    optionB.trim(),
                    optionC.trim(),
                    optionD.trim(),
                    correctOption
            );
        } catch (DAOException e) {
            // DAO-level M13 guard (also guards future callers).
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().write(
                    "{\"message\":\"Cannot add questions: students have already attempted this quiz.\"}"
            );
            return;
        }

        if (!added) {

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                    "{\"message\":\"Failed to add question.\"}"
            );

            return;
        }

        // =========================
        // Success
        // =========================
        response.setStatus(HttpServletResponse.SC_CREATED);

        response.getWriter().write(
                "{"
                + "\"message\":\"Question added successfully.\","
                + "\"quizId\":" + quizId
                + "}"
        );
    }
}