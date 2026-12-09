package dao;

import java.sql.SQLIntegrityConstraintViolationException;

import util.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SubmissionDAO {

    public boolean createSubmission(int assignmentId, int studentId,
                                    String fileName, String filePath) {

        String sql = """
            INSERT INTO submissions
            (assignment_id, student_id, file_name, file_path)
            VALUES (?, ?, ?, ?)
            """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, assignmentId);
            ps.setInt(2, studentId);
            ps.setString(3, fileName);
            ps.setString(4, filePath);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new DAOException("Unable to create submission.", e);
        }
    }

    public boolean hasSubmitted(int assignmentId, int studentId) {

        String sql = """
            SELECT submission_id
            FROM submissions
            WHERE assignment_id = ? AND student_id = ?
            """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, assignmentId);
            ps.setInt(2, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            throw new DAOException("Unable to check whether the submission exists.", e);
        }
    }

    public boolean updateSubmission(int assignmentId, int studentId,
                                String fileName, String filePath) {

    String sql = """
        UPDATE submissions
        SET file_name = ?, file_path = ?, submitted_at = CURRENT_TIMESTAMP
        WHERE assignment_id = ? AND student_id = ?
        """;

    try (Connection con = DBConnection.getConnection();
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, fileName);
        ps.setString(2, filePath);
        ps.setInt(3, assignmentId);
        ps.setInt(4, studentId);

        return ps.executeUpdate() > 0;

    } catch (SQLException e) {
        throw new DAOException("Unable to update submission.", e);
    }
}

    public Submission getStudentSubmission(int assignmentId, int studentId) {

        // L10: the NULL columns keep one mapper for both queries
        // instead of exception-for-control-flow in mapSubmission.
        String sql = """
            SELECT submission_id, assignment_id, student_id,
                   file_name, file_path, submitted_at, marks, feedback,
                   NULL AS student_name, NULL AS student_email
            FROM submissions
            WHERE assignment_id = ? AND student_id = ?
            """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, assignmentId);
            ps.setInt(2, studentId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapSubmission(rs);
                }
            }

        } catch (SQLException e) {
            throw new DAOException("Unable to read student submission.", e);
        }

        return null;
    }

    public Submission getSubmissionById(int submissionId) {

        String sql = """
            SELECT s.submission_id, s.assignment_id, s.student_id,
                   s.file_name, s.file_path, s.submitted_at,
                   s.marks, s.feedback,
                   u.name AS student_name,
                   u.email AS student_email
            FROM submissions s
            JOIN users u ON s.student_id = u.user_id
            WHERE s.submission_id = ?
            """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, submissionId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapSubmission(rs);
                }
            }

        } catch (SQLException e) {
            throw new DAOException("Unable to read submission.", e);
        }

        return null;
    }

    public List<Submission> getSubmissionsByAssignment(int assignmentId) {
        return getSubmissionsByAssignment(assignmentId, 50, 0);
    }

    /** M15: LIMIT/OFFSET pagination (limit clamped 1..100). */
    public List<Submission> getSubmissionsByAssignment(
            int assignmentId, int limit, int offset) {

        List<Submission> submissions = new ArrayList<>();

        String sql = """
            SELECT s.submission_id, s.assignment_id, s.student_id,
                   s.file_name, s.file_path, s.submitted_at,
                   s.marks, s.feedback,
                   u.name AS student_name,
                   u.email AS student_email
            FROM submissions s
            JOIN users u ON s.student_id = u.user_id
            WHERE s.assignment_id = ?
            ORDER BY s.submitted_at DESC
            LIMIT ? OFFSET ?
            """;

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, assignmentId);
            ps.setInt(2, Math.max(1, Math.min(limit, 100)));
            ps.setInt(3, Math.max(0, offset));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    submissions.add(mapSubmission(rs));
                }
            }

        } catch (SQLException e) {
            throw new DAOException("Unable to read submissions for assignment.", e);
        }

        return submissions;
    }

    public boolean gradeSubmission(int submissionId, int marks,
                                   String feedback) {
        // H3: only an ungraded submission can be graded. 0 updated
        // rows means "already graded" (or missing) — the caller
        // re-reads the row to tell the two apart (409 vs 500).
        // M16: marks can never be negative at the DAO layer.
        if (marks < 0) {
            throw new IllegalArgumentException("Marks cannot be negative.");
        }
        String sql = """
            UPDATE submissions
            SET marks = ?, feedback = ?
            WHERE submission_id = ? AND marks IS NULL
            """;
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, marks);
            ps.setString(2, feedback);
            ps.setInt(3, submissionId);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            throw new DAOException("Unable to grade submission.", e);
        }
    }

    /** M16: marks validated against the assignment's max marks where known. */
    public boolean gradeSubmission(int submissionId, int marks,
                                   String feedback, int maxMarks) {
        if (marks < 0 || marks > maxMarks) {
            throw new IllegalArgumentException(
                    "Marks must be between 0 and " + maxMarks + ".");
        }
        return gradeSubmission(submissionId, marks, feedback);
    }

    private Submission mapSubmission(ResultSet rs) throws SQLException {

        Submission s = new Submission();

        s.submissionId = rs.getInt("submission_id");
        s.assignmentId = rs.getInt("assignment_id");
        s.studentId = rs.getInt("student_id");
        s.fileName = rs.getString("file_name");
        s.filePath = rs.getString("file_path");
        s.submittedAt = rs.getTimestamp("submitted_at");

        int marks = rs.getInt("marks");
        s.marks = rs.wasNull() ? null : marks;

        s.feedback = rs.getString("feedback");

        s.studentName = rs.getString("student_name");
        s.studentEmail = rs.getString("student_email");

        return s;
    }

    public enum SaveResult {
        CREATED, UPDATED, ALREADY_GRADED, DATABASE_ERROR
    }

    /**
     * C2: the submission check-then-insert/update as ONE
     * transaction: the existing row is locked (FOR UPDATE), so two
     * concurrent submits cannot both insert, and a graded
     * submission can never be overwritten.
     */
    public SaveResult saveSubmission(int assignmentId, int studentId,
                                     String fileName, String filePath) {
        String selectSql = "SELECT submission_id, marks FROM submissions "
                + "WHERE assignment_id = ? AND student_id = ? FOR UPDATE";
        String insertSql = "INSERT INTO submissions "
                + "(assignment_id, student_id, file_name, file_path) VALUES (?, ?, ?, ?)";
        String updateSql = "UPDATE submissions SET file_name = ?, file_path = ?, "
                + "submitted_at = CURRENT_TIMESTAMP WHERE assignment_id = ? AND student_id = ?";
        Connection con = null;
        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false);
            boolean exists = false;
            try (PreparedStatement ps = con.prepareStatement(selectSql)) {
                ps.setInt(1, assignmentId);
                ps.setInt(2, studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        exists = true;
                        if (rs.getObject("marks") != null) {
                            con.rollback();
                            return SaveResult.ALREADY_GRADED;
                        }
                    }
                }
            }
            if (exists) {
                try (PreparedStatement ps = con.prepareStatement(updateSql)) {
                    ps.setString(1, fileName);
                    ps.setString(2, filePath);
                    ps.setInt(3, assignmentId);
                    ps.setInt(4, studentId);
                    ps.executeUpdate();
                }
                con.commit();
                return SaveResult.UPDATED;
            }
            try (PreparedStatement ps = con.prepareStatement(insertSql)) {
                ps.setInt(1, assignmentId);
                ps.setInt(2, studentId);
                ps.setString(3, fileName);
                ps.setString(4, filePath);
                ps.executeUpdate();
            }
            con.commit();
            return SaveResult.CREATED;
        } catch (SQLIntegrityConstraintViolationException e) {
            rollbackQuietly(con);
            return SaveResult.DATABASE_ERROR;
        } catch (SQLException | IllegalStateException e) {
            rollbackQuietly(con);
            e.printStackTrace();
            return SaveResult.DATABASE_ERROR;
        } finally {
            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException ignored) {
                    // Nothing more to do.
                }
            }
        }
    }

    private static void rollbackQuietly(Connection con) {
        if (con != null) {
            try {
                con.rollback();
            } catch (SQLException ignored) {
                // Nothing more to do.
            }
        }
    }

    /** M11: stored file paths for one student, for quota accounting. */
    public List<String> getFilePathsByStudent(int studentId) {
        List<String> paths = new ArrayList<>();
        String sql = "SELECT file_path FROM submissions WHERE student_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    paths.add(rs.getString("file_path"));
                }
            }
        } catch (SQLException e) {
            throw new DAOException("Unable to read submission file paths.", e);
        }
        return paths;
    }

    public static class Submission {

        public int submissionId;
        public int assignmentId;
        public int studentId;

        public String fileName;
        public String filePath;
        public Timestamp submittedAt;

        public Integer marks;
        public String feedback;

        public String studentName;
        public String studentEmail;

        public Integer getMarks() {
    return marks;
}

public String getFilePath() {
    return filePath;
}
    }
}

