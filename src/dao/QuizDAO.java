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
        /** Quiz timetable: null = no opening bound (always open). */
        public Timestamp availableFrom;
        /** Quiz timetable: null = no closing bound (never closes). */
        public Timestamp availableUntil;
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
            this(quizId, courseId, instructorId, title, description,
                    timeLimitMinutes, null, null, createdAt);
        }

        public Quiz(
                int quizId,
                int courseId,
                int instructorId,
                String title,
                String description,
                Integer timeLimitMinutes,
                Timestamp availableFrom,
                Timestamp availableUntil,
                Timestamp createdAt) {

            this.quizId = quizId;
            this.courseId = courseId;
            this.instructorId = instructorId;
            this.title = title;
            this.description = description;
            this.timeLimitMinutes = timeLimitMinutes;
            this.availableFrom = availableFrom;
            this.availableUntil = availableUntil;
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
        return createQuiz(
                courseId, instructorId, title, description,
                timeLimitMinutes, null, null);
    }

    /**
     * Quiz timetable: availableFrom/availableUntil null = that bound
     * is open (quiz always open when both are null). When both are
     * set, the end must be after the start.
     */
    public int createQuiz(
            int courseId,
            int instructorId,
            String title,
            String description,
            Integer timeLimitMinutes,
            Timestamp availableFrom,
            Timestamp availableUntil) {

        if (timeLimitMinutes != null
                && (timeLimitMinutes < 1 || timeLimitMinutes > 1440)) {
            throw new IllegalArgumentException(
                    "Time limit must be between 1 and 1440 minutes.");
        }

        if (availableFrom != null && availableUntil != null
                && !availableFrom.before(availableUntil)) {
            throw new IllegalArgumentException(
                    "Quiz end time must be after its start time.");
        }

        String sql = """
                INSERT INTO quizzes
                (course_id, instructor_id, title, description,
                 time_limit_minutes, available_from, available_until)
                VALUES (?, ?, ?, ?, ?, ?, ?)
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
            if (availableFrom == null) {
                ps.setNull(6, Types.TIMESTAMP);
            } else {
                ps.setTimestamp(6, availableFrom);
            }
            if (availableUntil == null) {
                ps.setNull(7, Types.TIMESTAMP);
            } else {
                ps.setTimestamp(7, availableUntil);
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

    /*
     * Same as addQuestion, plus the topic/chapter the question
     * belongs to (free text, optional). Powers the topic-wise
     * weakness chart. Blank topic is stored as NULL.
     */
    public boolean addQuestion(
            int quizId,
            String questionText,
            String topic,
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

        String cleanTopic = topic == null ? null : topic.trim();
        if (cleanTopic != null && cleanTopic.isEmpty()) {
            cleanTopic = null;
        }
        if (cleanTopic != null && cleanTopic.length() > 100) {
            cleanTopic = cleanTopic.substring(0, 100);
        }

        String sql = """
                INSERT INTO quiz_questions
                (quiz_id, question_text, topic, option_a, option_b,
                 option_c, option_d, correct_option)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (
                Connection con = DBConnection.getConnection();
                PreparedStatement ps =
                        con.prepareStatement(sql)
        ) {

            ps.setInt(1, quizId);
            ps.setString(2, questionText);
            ps.setString(3, cleanTopic);
            ps.setString(4, optionA);
            ps.setString(5, optionB);
            ps.setString(6, optionC);
            ps.setString(7, optionD);
            ps.setString(8, correctOption);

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
                       title, description, time_limit_minutes,
                       available_from, available_until, created_at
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

                    return quizOf(rs);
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

    /** Builds a Quiz from the current row of any quiz SELECT above. */
    private static Quiz quizOf(ResultSet rs) throws SQLException {
        return new Quiz(
                rs.getInt("quiz_id"),
                rs.getInt("course_id"),
                rs.getInt("instructor_id"),
                rs.getString("title"),
                rs.getString("description"),
                timeLimitOf(rs),
                rs.getTimestamp("available_from"),
                rs.getTimestamp("available_until"),
                rs.getTimestamp("created_at")
        );
    }

    /**
     * Quiz timetable status at a moment: "UPCOMING" before
     * availableFrom, "CLOSED" after availableUntil, otherwise
     * "OPEN". A null bound means that side is open, so a quiz
     * with no window at all is always OPEN.
     */
    public static String windowStatus(Quiz quiz, long nowMs) {
        if (quiz.availableFrom != null
                && nowMs < quiz.availableFrom.getTime()) {
            return "UPCOMING";
        }
        if (quiz.availableUntil != null
                && nowMs > quiz.availableUntil.getTime()) {
            return "CLOSED";
        }
        return "OPEN";
    }

    /**
     * Timestamp -> "yyyy-MM-dd'T'HH:mm:ss" (parseable by
     * JavaScript `new Date(...)` as local time), null -> null.
     */
    public static String iso(Timestamp ts) {
        if (ts == null) {
            return null;
        }
        return new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss")
                .format(ts);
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
                       title, description, time_limit_minutes,
                       available_from, available_until, created_at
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

                    quizzes.add(quizOf(rs));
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
                       q.available_from,
                       q.available_until,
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

                    quizzes.add(quizOf(rs));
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
               title, description, time_limit_minutes,
               available_from, available_until, created_at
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

                quizzes.add(quizOf(rs));
            }
        }

    } catch (Exception e) {
        e.printStackTrace();
    }

    return quizzes;
}

    // =========================
    // Instructor analytics
    // =========================

    public static class DistributionBucket {
        public String label;
        public int count;
    }

    public static class TrendPoint {
        public String quizTitle;
        public double avgPct;
        public int attempts;
        public String date;
    }

    public static class TopicStat {
        public String topic;
        public int total;
        public int wrong;
        public double wrongPct;
    }

    public static class Analytics {
        public List<DistributionBucket> distribution = new ArrayList<>();
        public List<TrendPoint> trend = new ArrayList<>();
        public List<TopicStat> topics = new ArrayList<>();
        public int totalAttempts;
    }

    /*
     * Visual analytics for one instructor: score distribution across
     * all their quizzes' completed attempts, average % per quiz over
     * time, and wrong-answer rate per question topic (from the
     * quiz_answers rows recorded at submit time; questions without
     * a topic group under "General").
     */
    public Analytics getInstructorAnalytics(int instructorId) {

        Analytics analytics = new Analytics();

        // ---- Score distribution ----
        String distSql = "SELECT score, total_marks FROM quiz_attempts qa "
                + "JOIN quizzes q ON q.quiz_id = qa.quiz_id "
                + "WHERE q.instructor_id = ? "
                + "AND qa.attempted_at IS NOT NULL AND qa.total_marks > 0";

        int[] buckets = new int[4];
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(distSql)) {

            ps.setInt(1, instructorId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    double pct = rs.getInt("score") * 100.0
                            / rs.getInt("total_marks");
                    analytics.totalAttempts++;
                    if (pct >= 90) {
                        buckets[0]++;
                    } else if (pct >= 70) {
                        buckets[1]++;
                    } else if (pct >= 50) {
                        buckets[2]++;
                    } else {
                        buckets[3]++;
                    }
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        String[] labels = {
            "90%+ (Excellent)", "70-89% (Good)",
            "50-69% (Average)", "Below 50% (At risk)"
        };
        for (int i = 0; i < 4; i++) {
            DistributionBucket bucket = new DistributionBucket();
            bucket.label = labels[i];
            bucket.count = buckets[i];
            analytics.distribution.add(bucket);
        }

        // ---- Performance trend: average % per quiz, by first attempt ----
        String trendSql = "SELECT q.title, MIN(qa.attempted_at) AS first_attempt, "
                + "AVG(qa.score * 100.0 / qa.total_marks) AS avg_pct, "
                + "COUNT(*) AS attempts "
                + "FROM quiz_attempts qa "
                + "JOIN quizzes q ON q.quiz_id = qa.quiz_id "
                + "WHERE q.instructor_id = ? "
                + "AND qa.attempted_at IS NOT NULL AND qa.total_marks > 0 "
                + "GROUP BY q.quiz_id, q.title ORDER BY first_attempt ASC";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(trendSql)) {

            ps.setInt(1, instructorId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TrendPoint point = new TrendPoint();
                    point.quizTitle = rs.getString("title");
                    point.avgPct = rs.getDouble("avg_pct");
                    point.attempts = rs.getInt("attempts");
                    Timestamp first = rs.getTimestamp("first_attempt");
                    point.date = first == null
                            ? "" : String.valueOf(first);
                    analytics.trend.add(point);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        // ---- Topic-wise weakness: wrong-answer rate per topic ----
        String topicSql = "SELECT COALESCE(NULLIF(TRIM(qq.topic), ''), 'General') AS topic, "
                + "COUNT(*) AS total, "
                + "SUM(CASE WHEN qa2.is_correct = 0 THEN 1 ELSE 0 END) AS wrong, "
                + "SUM(CASE WHEN qa2.is_correct = 0 THEN 1 ELSE 0 END) * 100.0 / COUNT(*) AS wrong_pct "
                + "FROM quiz_answers qa2 "
                + "JOIN quiz_questions qq ON qq.question_id = qa2.question_id "
                + "JOIN quizzes q ON q.quiz_id = qq.quiz_id "
                + "WHERE q.instructor_id = ? "
                + "GROUP BY topic ORDER BY wrong_pct DESC LIMIT 8";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(topicSql)) {

            ps.setInt(1, instructorId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TopicStat stat = new TopicStat();
                    stat.topic = rs.getString("topic");
                    stat.total = rs.getInt("total");
                    stat.wrong = rs.getInt("wrong");
                    stat.wrongPct = rs.getDouble("wrong_pct");
                    analytics.topics.add(stat);
                }
            }

        } catch (SQLException e) {
            // quiz_answers table missing (migration not run yet):
            // topic chart simply stays empty.
            e.printStackTrace();
        }

        return analytics;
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
        // The start instant is stamped from the JVM clock, not
        // MySQL NOW(): NOW() is wall time in MySQL's timezone,
        // and the driver re-interprets it in serverTimezone, so
        // under serverTimezone=UTC an IST NOW() came back 5:30 in
        // the future and the countdown showed 334:32 for a 5-min
        // quiz. A Java-stamped value round-trips exactly, whatever
        // the env var says.
        String sql = "INSERT IGNORE INTO quiz_attempts "
                + "(quiz_id, student_id, score, total_marks, attempted_at, started_at) "
                + "VALUES (?, ?, 0, ?, NULL, ?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            ps.setInt(2, studentId);
            ps.setInt(3, total);
            ps.setTimestamp(4, new Timestamp(System.currentTimeMillis()));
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
        /** 0 = ok, -1 = already attempted, -2 = database error, -3 = time limit exceeded, -4 = outside the quiz timetable. */
        public final int status;
        /** Human-readable reason for a non-zero status (null when ok). */
        public final String message;

        public SubmitResult(int score, int total, int status) {
            this(score, total, status, null);
        }

        public SubmitResult(int score, int total, int status, String message) {
            this.score = score;
            this.total = total;
            this.status = status;
            this.message = message;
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

        // One row of per-question answers, for the topic-wise chart.
        record AnswerRow(int questionId, String selected, boolean correct) {}

        String attemptSql = "SELECT attempt_id, started_at, total_marks, attempted_at "
                + "FROM quiz_attempts WHERE quiz_id = ? AND student_id = ? FOR UPDATE";
        String limitSql = "SELECT time_limit_minutes, available_from, available_until FROM quizzes WHERE quiz_id = ?";
        String insertSql = "INSERT INTO quiz_attempts "
                + "(quiz_id, student_id, score, total_marks, attempted_at, started_at) "
                + "VALUES (?, ?, ?, ?, NOW(), ?)";
        String updateSql = "UPDATE quiz_attempts SET score = ?, total_marks = ?, "
                + "attempted_at = NOW() WHERE quiz_id = ? AND student_id = ? AND attempted_at IS NULL";

        Connection con = null;
        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false);

            Timestamp startedAt = null;
            int snapshotTotal = 0;
            int attemptId = -1;
            boolean hasPlaceholder = false;
            try (PreparedStatement ps = con.prepareStatement(attemptSql)) {
                ps.setInt(1, quizId);
                ps.setInt(2, studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        hasPlaceholder = true;
                        attemptId = rs.getInt("attempt_id");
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
            Timestamp availableFrom = null;
            Timestamp availableUntil = null;
            try (PreparedStatement ps = con.prepareStatement(limitSql)) {
                ps.setInt(1, quizId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Object v = rs.getObject("time_limit_minutes");
                        timeLimit = v == null ? null : rs.getInt("time_limit_minutes");
                        availableFrom = rs.getTimestamp("available_from");
                        availableUntil = rs.getTimestamp("available_until");
                    }
                }
            }

            // Quiz timetable: reject submits outside the window.
            // A student who started before the close and submits
            // after it is late, exactly like the time limit.
            long nowMs = System.currentTimeMillis();
            if (availableFrom != null && nowMs < availableFrom.getTime()) {
                con.rollback();
                return new SubmitResult(0, 0, -4,
                        "This quiz has not opened yet.");
            }
            if (availableUntil != null && nowMs > availableUntil.getTime()) {
                con.rollback();
                return new SubmitResult(0, 0, -4,
                        "This quiz closed. Your answers were not recorded.");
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
            // Per-question rows for the topic-wise weakness chart.
            java.util.List<AnswerRow> answerRows = new java.util.ArrayList<>();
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
                        boolean isCorrect =
                                answer != null && answer.equalsIgnoreCase(correct);
                        if (isCorrect) {
                            score++;
                        }
                        answerRows.add(
                                new AnswerRow(questionId, answer, isCorrect));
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
                try (PreparedStatement ps = con.prepareStatement(
                        insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, quizId);
                    ps.setInt(2, studentId);
                    ps.setInt(3, score);
                    ps.setInt(4, total);
                    // Same JVM-clock stamp as startAttempt (see above).
                    ps.setTimestamp(5,
                            new Timestamp(System.currentTimeMillis()));
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            attemptId = keys.getInt(1);
                        }
                    }
                }
            }

            // Analytics-only: record per-question answers for the
            // topic-wise weakness chart. A missing quiz_answers table
            // (migration not run yet) must never fail a student's
            // submit — the attempt above is already recorded.
            if (attemptId > 0 && !answerRows.isEmpty()) {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO quiz_answers "
                        + "(attempt_id, question_id, selected_option, is_correct) "
                        + "VALUES (?, ?, ?, ?)")) {
                    for (AnswerRow row : answerRows) {
                        ps.setInt(1, attemptId);
                        ps.setInt(2, row.questionId());
                        ps.setString(3, row.selected());
                        ps.setInt(4, row.correct() ? 1 : 0);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                } catch (SQLException answerError) {
                    answerError.printStackTrace();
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