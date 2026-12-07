package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import util.DBConnection;

public class AssignmentDAO {

    public boolean courseBelongsToInstructor(int courseId, int instructorId) {

        String sql =

                "SELECT 1 FROM courses " +
                "WHERE course_id = ? AND instructor_id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, courseId);
            statement.setInt(2, instructorId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }

        } catch (SQLException exception) {

            exception.printStackTrace();
            return false;
        }
    }


public boolean createAssignment(
        int courseId,
        int instructorId,
        String title,
        String description,
        Timestamp dueDate,
        int maxMarks,
        String fileName,
        String filePath) {

String sql =
        "INSERT INTO assignments " +
        "(course_id, instructor_id, title, description, due_date, max_marks, file_name, file_path) " +
        "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

    // C3: the runtime-DDL helper ensureAssignmentFileColumns() was
    // deleted — the file_name/file_path columns already exist in
    // database.sql and schema changes belong in migrations, not on
    // the request path (DDL also implicitly commits transactions).
    if (maxMarks < 1 || maxMarks > 1000) {
        throw new IllegalArgumentException(
                "Maximum marks must be between 1 and 1000.");
    }
    if (title != null && title.length() > 150) {
        throw new IllegalArgumentException(
                "Assignment title must be 150 characters or fewer.");
    }

    try (Connection connection = DBConnection.getConnection()) {

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, courseId);
            statement.setInt(2, instructorId);
            statement.setString(3, title);
            statement.setString(4, description);
            statement.setTimestamp(5, dueDate);
       statement.setInt(6, maxMarks);
statement.setString(7, fileName);
statement.setString(8, filePath);

return statement.executeUpdate() == 1;
        }

    } catch (SQLException exception) {

        exception.printStackTrace();
        return false;
    }
}


    /** M11: stored file paths for one course, for quota accounting. */
    public List<String> getFilePathsByCourse(int courseId) {
        List<String> paths = new ArrayList<>();
        String sql = "SELECT file_path FROM assignments "
                + "WHERE course_id = ? AND file_path IS NOT NULL";
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, courseId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    paths.add(resultSet.getString("file_path"));
                }
            }
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
        return paths;
    }

    // Get one assignment by ID
    public Assignment getAssignmentById(int assignmentId) {

String sql =
        "SELECT assignment_id, course_id, instructor_id, " +
        "title, description, due_date, max_marks, " +
        "file_name, file_path, created_at " +
        "FROM assignments " +
        "WHERE assignment_id = ?";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, assignmentId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {

                    Assignment assignment = new Assignment();

                    assignment.assignmentId =
                            resultSet.getInt("assignment_id");

                    assignment.courseId =
                            resultSet.getInt("course_id");

                    assignment.instructorId =
                            resultSet.getInt("instructor_id");

                    assignment.title =
                            resultSet.getString("title");

                    assignment.description =
                            resultSet.getString("description");

                    assignment.dueDate =
                            resultSet.getTimestamp("due_date");

                    assignment.maxMarks =
        resultSet.getInt("max_marks");

assignment.fileName =
        resultSet.getString("file_name");

assignment.filePath =
        resultSet.getString("file_path");

assignment.createdAt =
        resultSet.getTimestamp("created_at");

                    return assignment;
                }
            }

        } catch (SQLException exception) {

            exception.printStackTrace();
        }

        return null;
    }


    public List<Assignment> getAssignmentsByCourse(int courseId) {

        List<Assignment> assignments =
                new ArrayList<>();

String sql =
        "SELECT assignment_id, course_id, instructor_id, " +
        "title, description, due_date, max_marks, " +
        "file_name, file_path, created_at " +
        "FROM assignments " +
        "WHERE course_id = ? " +
        "ORDER BY due_date ASC, assignment_id DESC";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, courseId);

            try (ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {

                    Assignment assignment =
                            new Assignment();

                    assignment.assignmentId =
                            resultSet.getInt("assignment_id");

                    assignment.courseId =
                            resultSet.getInt("course_id");

                    assignment.instructorId =
                            resultSet.getInt("instructor_id");

                    assignment.title =
                            resultSet.getString("title");

                    assignment.description =
                            resultSet.getString("description");

                    assignment.dueDate =
                            resultSet.getTimestamp("due_date");

                    assignment.maxMarks =
                            resultSet.getInt("max_marks");

                    assignment.fileName =
                            resultSet.getString("file_name");

                    assignment.filePath =
                            resultSet.getString("file_path");

                    assignment.createdAt =
                            resultSet.getTimestamp("created_at");

                    assignments.add(assignment);
                }
            }

        } catch (SQLException exception) {

            exception.printStackTrace();
        }

        return assignments;
    }

    /*
     * Pending work for an instructor: one row per assignment they
     * created, with how many students are enrolled in the course,
     * how many submitted, and how many submissions still need marks
     * (marks IS NULL). Most pending first, then earliest due date.
     */
    public List<PendingWork> getPendingWorkByInstructor(int instructorId) {

        List<PendingWork> rows = new ArrayList<>();

        String sql =
            "SELECT a.assignment_id, a.title, a.due_date, a.max_marks, "
            + "c.course_id, c.title AS course_title, "
            + "(SELECT COUNT(*) FROM enrollments e "
            + "WHERE e.course_id = a.course_id) AS enrolled, "
            + "(SELECT COUNT(*) FROM submissions s "
            + "WHERE s.assignment_id = a.assignment_id) AS submitted, "
            + "(SELECT COUNT(*) FROM submissions s "
            + "WHERE s.assignment_id = a.assignment_id "
            + "AND s.marks IS NULL) AS pending "
            + "FROM assignments a "
            + "JOIN courses c ON c.course_id = a.course_id "
            + "WHERE a.instructor_id = ? "
            + "ORDER BY pending DESC, a.due_date ASC, a.assignment_id DESC";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, instructorId);

            try (ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {

                    PendingWork row = new PendingWork();

                    row.assignmentId =
                            resultSet.getInt("assignment_id");
                    row.title =
                            resultSet.getString("title");
                    row.dueDate =
                            resultSet.getTimestamp("due_date");
                    row.maxMarks =
                            resultSet.getInt("max_marks");
                    row.courseId =
                            resultSet.getInt("course_id");
                    row.courseTitle =
                            resultSet.getString("course_title");
                    row.enrolled =
                            resultSet.getInt("enrolled");
                    row.submitted =
                            resultSet.getInt("submitted");
                    row.pending =
                            resultSet.getInt("pending");

                    rows.add(row);
                }
            }

        } catch (SQLException exception) {

            exception.printStackTrace();
        }

        return rows;
    }


    public static class PendingWork {

        public int assignmentId;

        public String title;

        public Timestamp dueDate;

        public int maxMarks;

        public int courseId;

        public String courseTitle;

        public int enrolled;

        public int submitted;

        public int pending;
    }


    public static class Assignment {

        public int assignmentId;

        public int courseId;

        public int instructorId;

        public String title;

        public String description;

        public Timestamp dueDate;

        public int maxMarks;

        public String fileName;

public String filePath;

        public Timestamp createdAt;


        // Getters

        public Timestamp getDueDate() {
            return dueDate;
        }

        public int getAssignmentId() {
            return assignmentId;
        }

        public int getCourseId() {
            return courseId;
        }

        public int getInstructorId() {
            return instructorId;
        }

        public String getTitle() {
            return title;
        }

        public String getDescription() {
            return description;
        }

        public int getMaxMarks() {
            return maxMarks;
        }

        public String getFileName() {
    return fileName;
}

public String getFilePath() {
    return filePath;
}

        public Timestamp getCreatedAt() {
            return createdAt;
        }
    }
}