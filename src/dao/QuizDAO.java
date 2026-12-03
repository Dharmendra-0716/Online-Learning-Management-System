package dao;

import dao.DAOException;
import util.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class QuizDAO {

    // =========================
    // Quiz Model
    // =========================

    public static class Quiz {

        public int quizId;
        public int courseId;
        public int instructorId;
        public String title;
        public String description;
        /** C5: minutes allowed for the quiz; null = untimed. */
        public Integer timeLimitMinutes;
        public Timestamp createdAt;

        public Quiz(
                int quizId,
                int courseId,
                int instructorId,
                String title,
                String description,
                Timestamp createdAt) {
            this(quizId, courseId, instructorId, title, description, null, createdAt);
        }

        public Quiz(
                int quizId,
                int courseId,
                int instructorId,
                String title,
                String description,
                Integer timeLimitMinutes,
                Timestamp createdAt) {

            this.quizId = quizId;
            this.courseId = courseId;
            this.instructorId = instructorId;
            this.title = title;
            this.description = description;
            this.timeLimitMinutes = timeLimitMinutes;
            this.createdAt = createdAt;
        }
    }


    // =========================
    // Question Model
    // =========================

    public static class Question {

        public int questionId;
        public int quizId;
        public String questionText;
        public String optionA;
        public String optionB;
        public String optionC;
        public String optionD;
        public String correctOption;

        public Question(
                int questionId,
                int quizId,
                String questionText,
                String optionA,
                String optionB,
                String optionC,
                String optionD,
                String correctOption) {

            this.questionId = questionId;
            this.quizId = quizId;
            this.questionText = questionText;
            this.optionA = optionA;
            this.optionB = optionB;
            this.optionC = optionC;
            this.optionD = optionD;
            this.correctOption = correctOption;
        }
    }


    // =========================
    // Create Quiz
    // =========================

    public int createQuiz(
            int courseId,
            int instructorId,
            String title,
            String description) {
        return createQuiz(courseId, instructorId, title, description, null);
    }

    /** C5: timeLimitMinutes null = untimed; otherwise 1..1440 minutes. */
    public int createQuiz(
            int courseId,
            int instructorId,
            String title,
            String description,
            Integer timeLimitMinutes) {

        if (timeLimitMinutes != null
                && (timeLimitMinutes < 1 || timeLimitMinutes > 1440)) {
            throw new IllegalArgumentException(
                    "Time limit must be between 1 and 1440 minutes.");
        }

        String sql = """
                INSERT INTO quizzes
                (course_id, instructor_id, title, description, time_limit_minutes)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(
                                sql,
                                Statement.RETURN_GENERATED_KEYS
                        )
        ) {

            ps.setInt(1, courseId);
            ps.setInt(2, instructorId);
            ps.setString(3, title);
            ps.setString(4, description);
            if (timeLimitMinutes == null) {
                ps.setNull(5, Types.INTEGER);
            } else {
                ps.setInt(5, timeLimitMinutes);
            }

            int rows = ps.executeUpdate();

            if (rows == 0) {
                return -1;
            }

            try (ResultSet rs = ps.getGeneratedKeys()) {

                if (rs.next()) {
                    return rs.getInt(1);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return -1;
    }


    // =========================
    // Add Question
    // =========================

    public boolean addQuestion(
            int quizId,
            String questionText,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correctOption) {

        // M16: the DAO must not trust callers on the enum.
        if (correctOption == null
                || !(correctOption.equals("A") || correctOption.equals("B")
                || correctOption.equals("C") || correctOption.equals("D"))) {
            throw new IllegalArgumentException(
                    "correctOption must be A, B, C or D.");
        }
        // M13: questions are frozen once anyone has attempted the quiz.
        if (countAttempts(quizId) > 0) {
            throw new DAOException(
                    "Cannot add questions: students have already attempted this quiz.",
                    DAOException.Kind.CONFLICT);
        }

        String sql = """
                INSERT INTO quiz_questions
                (quiz_id, question_text, option_a, option_b,
                 option_c, option_d, correct_option)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, quizId);
            ps.setString(2, questionText);
            ps.setString(3, optionA);
            ps.setString(4, optionB);
            ps.setString(5, optionC);
            ps.setString(6, optionD);
            ps.setString(7, correctOption);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }


    // =========================
    // Get Quiz By ID
    // =========================

    public Quiz getQuizById(int quizId) {

        String sql = """
                SELECT quiz_id, course_id, instructor_id,
                       title, description, time_limit_minutes, created_at
                FROM quizzes
                WHERE quiz_id = ?
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, quizId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return new Quiz(
                            rs.getInt("quiz_id"),
                            rs.getInt("course_id"),
                            rs.getInt("instructor_id"),
                            rs.getString("title"),
                            rs.getString("description"),
                            timeLimitOf(rs),
                            rs.getTimestamp("created_at")
                    );
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }


    /** Reads nullable time_limit_minutes without throwing on SQL NULL. */
    private static Integer timeLimitOf(ResultSet rs) throws SQLException {
        Object value = rs.getObject("time_limit_minutes");
        return value == null ? null : rs.getInt("time_limit_minutes");
    }

    public int countQuestions(int quizId) {
        String sql = "SELECT COUNT(*) FROM quiz_questions WHERE quiz_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException | IllegalStateException e) {
            throw new DAOException("Unable to count quiz questions.", e);
        }
    }

    /** Number of students with a row for this quiz (started or completed). */
    public int countAttempts(int quizId) {
        String sql = "SELECT COUNT(*) FROM quiz_attempts WHERE quiz_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException | IllegalStateException e) {
            throw new DAOException("Unable to count quiz attempts.", e);
        }
    }

    // =========================
    // Get Quizzes By Course
    // =========================

    public List<Quiz> getQuizzesByCourse(int courseId) {
        return getQuizzesByCourse(courseId, 50, 0);
    }

    /** M15: LIMIT/OFFSET pagination (limit clamped 1..100). */
    public List<Quiz> getQuizzesByCourse(int courseId, int limit, int offset) {

        List<Quiz> quizzes = new ArrayList<>();

        String sql = """
                SELECT quiz_id, course_id, instructor_id,
                       title, description, time_limit_minutes, created_at
                FROM quizzes
                WHERE course_id = ?
                ORDER BY created_at DESC
                LIMIT ? OFFSET ?
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, courseId);
            ps.setInt(2, Math.max(1, Math.min(limit, 100)));
            ps.setInt(3, Math.max(0, offset));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    quizzes.add(
                            new Quiz(
                                    rs.getInt("quiz_id"),
                                    rs.getInt("course_id"),
                                    rs.getInt("instructor_id"),
                                    rs.getString("title"),
                                    rs.getString("description"),
                                    timeLimitOf(rs),
                                    rs.getTimestamp("created_at")
                            )
                    );
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return quizzes;
    }


    // =========================
    // Get Questions By Quiz
    // =========================

    public List<Question> getQuestionsByQuiz(int quizId) {

        List<Question> questions = new ArrayList<>();

        String sql = """
                SELECT question_id, quiz_id, question_text,
                       option_a, option_b, option_c,
                       option_d, correct_option
                FROM quiz_questions
                WHERE quiz_id = ?
                ORDER BY question_id
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, quizId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    questions.add(
                            new Question(
                                    rs.getInt("question_id"),
                                    rs.getInt("quiz_id"),
                                    rs.getString("question_text"),
                                    rs.getString("option_a"),
                                    rs.getString("option_b"),
                                    rs.getString("option_c"),
                                    rs.getString("option_d"),
                                    rs.getString("correct_option")
                            )
                    );
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return questions;
    }


    // =========================
    // Check Course Ownership
    // =========================

    public boolean isQuizOwnedByInstructor(
            int quizId,
            int instructorId) {

        String sql = """
                SELECT quiz_id
                FROM quizzes
                WHERE quiz_id = ?
                AND instructor_id = ?
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, quizId);
            ps.setInt(2, instructorId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }


    // =========================
    // Check Student Enrollment
    // =========================

    public boolean isStudentEnrolled(
            int studentId,
            int courseId) {

        String sql = """
                SELECT enrollment_id
                FROM enrollments
                WHERE student_id = ?
                AND course_id = ?
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, studentId);
            ps.setInt(2, courseId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }


    // =========================
    // Get Quizzes For Student
    // =========================

    public List<Quiz> getQuizzesForStudent(int studentId) {
        return getQuizzesForStudent(studentId, 50, 0);
    }

    /** M15: LIMIT/OFFSET pagination (limit clamped 1..100). */
    public List<Quiz> getQuizzesForStudent(int studentId, int limit, int offset) {

        List<Quiz> quizzes = new ArrayList<>();

        String sql = """
                SELECT DISTINCT
                       q.quiz_id,
                       q.course_id,
                       q.instructor_id,
                       q.title,
                       q.description,
                       q.time_limit_minutes,
                       q.created_at
                FROM quizzes q
                INNER JOIN enrollments e
                    ON q.course_id = e.course_id
                WHERE e.student_id = ?
                ORDER BY q.created_at DESC
                LIMIT ? OFFSET ?
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, studentId);
            ps.setInt(2, Math.max(1, Math.min(limit, 100)));
            ps.setInt(3, Math.max(0, offset));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    quizzes.add(
                            new Quiz(
                                    rs.getInt("quiz_id"),
                                    rs.getInt("course_id"),
                                    rs.getInt("instructor_id"),
                                    rs.getString("title"),
                                    rs.getString("description"),
                                    timeLimitOf(rs),
                                    rs.getTimestamp("created_at")
                            )
                    );
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return quizzes;
    }
    public List<Quiz> getQuizzesByInstructor(int instructorId) {
        return getQuizzesByInstructor(instructorId, 50, 0);
    }

    /** M15: LIMIT/OFFSET pagination (limit clamped 1..100). */
    public List<Quiz> getQuizzesByInstructor(int instructorId, int limit, int offset) {

    List<Quiz> quizzes = new ArrayList<>();

    String sql = """
        SELECT quiz_id, course_id, instructor_id,
               title, description, time_limit_minutes, created_at
        FROM quizzes
        WHERE instructor_id = ?
        ORDER BY created_at DESC
        LIMIT ? OFFSET ?
        """;

    try (Connection con = DBConnection.getConnection();
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setInt(1, instructorId);
        ps.setInt(2, Math.max(1, Math.min(limit, 100)));
        ps.setInt(3, Math.max(0, offset));

        try (ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                quizzes.add(
                    new Quiz(
                        rs.getInt("quiz_id"),
                        rs.getInt("course_id"),
                        rs.getInt("instructor_id"),
                        rs.getString("title"),
                        rs.getString("description"),
                        timeLimitOf(rs),
                        rs.getTimestamp("created_at")
                    )
                );
            }
        }

    } catch (Exception e) {
        e.printStackTrace();
    }

    return quizzes;
}
    /**
     * M8: true only for a COMPLETED attempt (attempted_at NOT NULL).
     * A row with attempted_at NULL is only an attempt START (C5
     * placeholder stamped by startAttempt); it must not block a
     * submit. Throws DAOException on DB failure instead of
     * returning false and masking the outage.
     */
    public boolean hasStudentAttempted(int quizId, int studentId) {

        String sql = "SELECT 1 FROM quiz_attempts "
                + "WHERE quiz_id = ? AND student_id = ? AND attempted_at IS NOT NULL";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, quizId);
            ps.setInt(2, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException | IllegalStateException e) {
            throw new DAOException("Unable to check whether the quiz was attempted.", e);
        }
    }

    /** One attempt row: start time, snapshot question count, completed flag. C5/H6. */
    public static class AttemptInfo {
        public final Timestamp startedAt;
        public final int snapshotTotal;
        public final boolean attempted;

        public AttemptInfo(Timestamp startedAt, int snapshotTotal, boolean attempted) {
            this.startedAt = startedAt;
            this.snapshotTotal = snapshotTotal;
            this.attempted = attempted;
        }
    }

    public AttemptInfo getAttemptInfo(int quizId, int studentId) {
        String sql = "SELECT started_at, total_marks, attempted_at "
                + "FROM quiz_attempts WHERE quiz_id = ? AND student_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            ps.setInt(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new AttemptInfo(
                        rs.getTimestamp("started_at"),
                        rs.getInt("total_marks"),
                        rs.getTimestamp("attempted_at") != null);
            }
        } catch (SQLException | IllegalStateException e) {
            throw new DAOException("Unable to read quiz attempt.", e);
        }
    }

    /**
     * H6: question count frozen at attempt start. The placeholder
     * row stores the question count at first fetch; later-added
     * questions (M13 blocks this anyway) cannot change the total.
     * Falls back to the live count when no attempt was started.
     */
    public int getSnapshotQuestionCount(int quizId, int studentId) {
        AttemptInfo info = getAttemptInfo(quizId, studentId);
        if (info != null && info.snapshotTotal > 0) {
            return info.snapshotTotal;
        }
        return countQuestions(quizId);
    }

    /**
     * C5: stamps the attempt start on first quiz-questions fetch.
     * Inserts a placeholder row (attempted_at NULL, total_marks =
     * question count at start) with INSERT IGNORE, so a second
     * fetch keeps the ORIGINAL started_at. A missing started_at
     * column (migration not yet applied) is logged and ignored —
     * the quiz still works, just untimed.
     */
    public void startAttempt(int quizId, int studentId) {
        int total;
        try {
            total = countQuestions(quizId);
        } catch (DAOException e) {
            System.err.println("[QuizDAO] startAttempt: cannot count questions: " + e.getMessage());
            return;
        }
        String sql = "INSERT IGNORE INTO quiz_attempts "
                + "(quiz_id, student_id, score, total_marks, attempted_at, started_at) "
                + "VALUES (?, ?, 0, ?, NULL, NOW())";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            ps.setInt(2, studentId);
            ps.setInt(3, total);
            ps.executeUpdate();
        } catch (SQLException | IllegalStateException e) {
            // Most likely the started_at column does not exist yet.
            System.err.println("[QuizDAO] startAttempt ignored (time limit unavailable): "
                    + e.getMessage());
        }
    }

public static class SubmitResult {
        public final int score;
        public final int total;
        /** 0 = ok, -1 = already attempted, -2 = database error, -3 = time limit exceeded. */
        public final int status;

        public SubmitResult(int score, int total, int status) {
            this.score = score;
            this.total = total;
            this.status = status;
        }
    }

    public int submitQuiz(int quizId, int studentId, java.util.Map<Integer, String> answers) {
        SubmitResult result = submitQuizDetailed(quizId, studentId, answers);
        return result.status == 0 ? result.score : result.status;
    }

    /**
     * C2 + C5 + H6: one connection, one transaction. The duplicate
     * check, the time-limit check (elapsed vs started_at) and the
     * insert/update run atomically; a duplicate-key race maps to
     * -1 (409) instead of a 500. Scoring uses the snapshot question
     * set (first N questions by id, N = count at attempt start).
     * A late submit returns -3 and records NOTHING — the
     * placeholder row stays un-attempted, so the student cannot
     * retry past the limit either (every later submit is late too).
     */
    public SubmitResult submitQuizDetailed(
            int quizId, int studentId, java.util.Map<Integer, String> answers) {

        String attemptSql = "SELECT started_at, total_marks, attempted_at "
                + "FROM quiz_attempts WHERE quiz_id = ? AND student_id = ? FOR UPDATE";
        String limitSql = "SELECT time_limit_minutes FROM quizzes WHERE quiz_id = ?";
        String insertSql = "INSERT INTO quiz_attempts "
                + "(quiz_id, student_id, score, total_marks, attempted_at, started_at) "
                + "VALUES (?, ?, ?, ?, NOW(), NOW())";
        String updateSql = "UPDATE quiz_attempts SET score = ?, total_marks = ?, "
                + "attempted_at = NOW() WHERE quiz_id = ? AND student_id = ? AND attempted_at IS NULL";

        Connection con = null;
        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false);

            Timestamp startedAt = null;
            int snapshotTotal = 0;
            boolean hasPlaceholder = false;
            try (PreparedStatement ps = con.prepareStatement(attemptSql)) {
                ps.setInt(1, quizId);
                ps.setInt(2, studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        hasPlaceholder = true;
                        startedAt = rs.getTimestamp("started_at");
                        snapshotTotal = rs.getInt("total_marks");
                        if (rs.getTimestamp("attempted_at") != null) {
                            con.rollback();
                            return new SubmitResult(0, 0, -1);
                        }
                    }
                }
            }

            Integer timeLimit = null;
            try (PreparedStatement ps = con.prepareStatement(limitSql)) {
                ps.setInt(1, quizId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Object v = rs.getObject("time_limit_minutes");
                        timeLimit = v == null ? null : rs.getInt("time_limit_minutes");
                    }
                }
            }

            // C5: reject late submits server-side.
            if (timeLimit != null && startedAt != null) {
                long elapsedMs = System.currentTimeMillis() - startedAt.getTime();
                if (elapsedMs > (long) timeLimit * 60_000L) {
                    con.rollback();
                    return new SubmitResult(0, 0, -3);
                }
            }

            // H6 snapshot: score only the questions that existed at start.
            String questionSql = snapshotTotal > 0
                    ? "SELECT question_id, correct_option FROM quiz_questions "
                        + "WHERE quiz_id = ? ORDER BY question_id LIMIT ?"
                    : "SELECT question_id, correct_option FROM quiz_questions "
                        + "WHERE quiz_id = ? ORDER BY question_id";
            int score = 0;
            int total = 0;
            try (PreparedStatement ps = con.prepareStatement(questionSql)) {
                ps.setInt(1, quizId);
                if (snapshotTotal > 0) {
                    ps.setInt(2, snapshotTotal);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        total++;
                        int questionId = rs.getInt("question_id");
                        String correct = rs.getString("correct_option");
                        String answer = answers.get(questionId);
                        if (answer != null && answer.equalsIgnoreCase(correct)) {
                            score++;
                        }
                    }
                }
            }

            if (hasPlaceholder) {
                try (PreparedStatement ps = con.prepareStatement(updateSql)) {
                    ps.setInt(1, score);
                    ps.setInt(2, total);
                    ps.setInt(3, quizId);
                    ps.setInt(4, studentId);
                    if (ps.executeUpdate() == 0) {
                        con.rollback();
                        return new SubmitResult(0, 0, -1);
                    }
                }
            } else {
                try (PreparedStatement ps = con.prepareStatement(insertSql)) {
                    ps.setInt(1, quizId);
                    ps.setInt(2, studentId);
                    ps.setInt(3, score);
                    ps.setInt(4, total);
                    ps.executeUpdate();
                }
            }

            con.commit();
            return new SubmitResult(score, total, 0);

        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            rollbackQuietly(con);
            return new SubmitResult(0, 0, -1);
        } catch (Exception e) {
            rollbackQuietly(con);
            e.printStackTrace();
            return new SubmitResult(0, 0, -2);
        } finally {
            closeQuietly(con);
        }
    }

    private static void rollbackQuietly(Connection con) {
        if (con != null) {
            try {
                con.rollback();
            } catch (SQLException ignored) {
                // Nothing more to do; the connection is being closed.
            }
        }
    }

    private static void closeQuietly(Connection con) {
        if (con != null) {
            try {
                con.setAutoCommit(true);
                con.close();
            } catch (SQLException ignored) {
                // Nothing more to do.
            }
        }
    }

public java.util.Map<String, Object> getQuizResult(int quizId, int studentId) {

    java.util.Map<String, Object> result =
        new java.util.HashMap<>();

    String sql =
        "SELECT score, total_marks, attempted_at " +
        "FROM quiz_attempts " +
        "WHERE quiz_id = ? AND student_id = ? AND attempted_at IS NOT NULL";

    try (Connection con = DBConnection.getConnection();
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setInt(1, quizId);
        ps.setInt(2, studentId);

        try (ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {

                result.put("score", rs.getInt("score"));
                result.put("totalMarks", rs.getInt("total_marks"));
                // M14: attempted_at is nullable; mirror the :664 pattern.
                java.sql.Timestamp attemptedAt = rs.getTimestamp("attempted_at");
                result.put(
                    "attemptedAt",
                    attemptedAt == null ? null : attemptedAt.toString()
                );

            }
        }

    } catch (Exception e) {
        e.printStackTrace();
    }

    return result;
}
public List<String[]> getInstructorQuizResults(
        int quizId,
        int instructorId) {

    List<String[]> results = new ArrayList<>();

    String sql = """
        SELECT
            u.name,
            qa.score,
            qa.total_marks,
            qa.attempted_at
        FROM quizzes q
        INNER JOIN enrollments e
            ON q.course_id = e.course_id
        INNER JOIN users u
            ON e.student_id = u.user_id
        LEFT JOIN quiz_attempts qa
            ON qa.quiz_id = q.quiz_id
            AND qa.student_id = u.user_id
            AND qa.attempted_at IS NOT NULL
        WHERE q.quiz_id = ?
        AND q.instructor_id = ?
        ORDER BY u.name
        """;

    try (Connection con = DBConnection.getConnection();
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setInt(1, quizId);
        ps.setInt(2, instructorId);

        try (ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                String name =
                    rs.getString("name");

                String score =
                    rs.getObject("score") == null
                    ? null
                    : String.valueOf(rs.getInt("score"));

                String total =
                    rs.getObject("total_marks") == null
                    ? null
                    : String.valueOf(
                        rs.getInt("total_marks")
                    );

                String attemptedAt =
                    rs.getTimestamp("attempted_at") == null
                    ? null
                    : rs.getTimestamp(
                        "attempted_at"
                    ).toString();

                results.add(
                    new String[] {
                        name,
                        score,
                        total,
                        attemptedAt
                    }
                );
            }
        }

    } catch (Exception e) {
        e.printStackTrace();
    }

    return results;
}
}