package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import util.DBConnection;

public class CourseDAO {

    // =========================
    // GET ALL COURSES
    // =========================

    public List<Course> getAllCourses() {
        return getAllCourses(50, 0);
    }

    /** M15: LIMIT/OFFSET pagination (limit clamped 1..100). */
    public List<Course> getAllCourses(int limit, int offset) {

        List<Course> courses = new ArrayList<>();

        String query = """
                SELECT
                    c.course_id,
                    c.title,
                    c.description,
                    c.syllabus,
                    c.instructor_id,
                    u.name AS instructor_name
                FROM courses c
                JOIN users u
                    ON c.instructor_id = u.user_id
                ORDER BY c.course_id DESC
                LIMIT ? OFFSET ?
                """;

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(query)) {

            statement.setInt(1, Math.max(1, Math.min(limit, 100)));
            statement.setInt(2, Math.max(0, offset));

            try (ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                Course course = new Course();

                course.setCourseId(
                        result.getInt("course_id")
                );

                course.setTitle(
                        result.getString("title")
                );

                course.setDescription(
                        result.getString("description")
                );

                course.setSyllabus(
                        result.getString("syllabus")
                );

                course.setInstructorId(
                        result.getInt("instructor_id")
                );

                course.setInstructorName(
                        result.getString("instructor_name")
                );

                courses.add(course);
            }
            }

        } catch (Exception e) {

            e.printStackTrace();
        }

        return courses;
    }


    // =========================
    // GET COURSE BY ID
    // =========================

    public Course getCourseById(int courseId) {

        String query = """
                SELECT
                    c.course_id,
                    c.title,
                    c.description,
                    c.syllabus,
                    c.instructor_id,
                    u.name AS instructor_name
                FROM courses c
                JOIN users u
                    ON c.instructor_id = u.user_id
                WHERE c.course_id = ?
                """;

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(query)) {

            statement.setInt(1, courseId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    Course course = new Course();

                    course.setCourseId(
                            result.getInt("course_id")
                    );

                    course.setTitle(
                            result.getString("title")
                    );

                    course.setDescription(
                            result.getString("description")
                    );

                    course.setSyllabus(
                            result.getString("syllabus")
                    );

                    course.setInstructorId(
                            result.getInt("instructor_id")
                    );

                    course.setInstructorName(
                            result.getString("instructor_name")
                    );

                    return course;
                }
            }

        } catch (Exception e) {

            e.printStackTrace();
        }

        return null;
    }

    // =========================
// GET COURSES BY INSTRUCTOR
// =========================

public List<Course> getCoursesByInstructor(int instructorId) {
    return getCoursesByInstructor(instructorId, 50, 0);
}

/** M15: LIMIT/OFFSET pagination (limit clamped 1..100). */
public List<Course> getCoursesByInstructor(int instructorId, int limit, int offset) {

    List<Course> courses = new ArrayList<>();

    String query = """
            SELECT
                c.course_id,
                c.title,
                c.description,
                c.syllabus,
                c.instructor_id,
                u.name AS instructor_name
            FROM courses c
            JOIN users u
                ON c.instructor_id = u.user_id
            WHERE c.instructor_id = ?
            ORDER BY c.course_id DESC
            LIMIT ? OFFSET ?
            """;

    try (Connection connection = DBConnection.getConnection();
         PreparedStatement statement =
                 connection.prepareStatement(query)) {

        statement.setInt(1, instructorId);
        statement.setInt(2, Math.max(1, Math.min(limit, 100)));
        statement.setInt(3, Math.max(0, offset));

        try (ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                Course course = new Course();

                course.setCourseId(
                        result.getInt("course_id")
                );

                course.setTitle(
                        result.getString("title")
                );

                course.setDescription(
                        result.getString("description")
                );

                course.setSyllabus(
                        result.getString("syllabus")
                );

                course.setInstructorId(
                        result.getInt("instructor_id")
                );

                course.setInstructorName(
                        result.getString("instructor_name")
                );

                courses.add(course);
            }
        }

    } catch (Exception e) {

        e.printStackTrace();
    }

    return courses;
}

    /** My Courses page: instructor's courses with live counts of
        enrolled students, materials, assignments and quizzes —
        one query, no N+1 calls from the frontend. */
    public List<CourseStats> getCoursesByInstructorWithStats(int instructorId) {

        List<CourseStats> courses = new ArrayList<>();

        String query = """
                SELECT
                    c.course_id,
                    c.title,
                    c.description,
                    u.name AS instructor_name,
                    (SELECT COUNT(*) FROM enrollments e
                        WHERE e.course_id = c.course_id) AS student_count,
                    (SELECT COUNT(*) FROM materials m
                        WHERE m.course_id = c.course_id) AS material_count,
                    (SELECT COUNT(*) FROM assignments a
                        WHERE a.course_id = c.course_id) AS assignment_count,
                    (SELECT COUNT(*) FROM quizzes q
                        WHERE q.course_id = c.course_id) AS quiz_count
                FROM courses c
                JOIN users u
                    ON c.instructor_id = u.user_id
                WHERE c.instructor_id = ?
                ORDER BY c.course_id DESC
                """;

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(query)) {

            statement.setInt(1, instructorId);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    CourseStats course = new CourseStats();

                    course.setCourseId(
                            result.getInt("course_id")
                    );

                    course.setTitle(
                            result.getString("title")
                    );

                    course.setDescription(
                            result.getString("description")
                    );

                    course.setInstructorName(
                            result.getString("instructor_name")
                    );

                    course.setStudentCount(
                            result.getInt("student_count")
                    );

                    course.setMaterialCount(
                            result.getInt("material_count")
                    );

                    course.setAssignmentCount(
                            result.getInt("assignment_count")
                    );

                    course.setQuizCount(
                            result.getInt("quiz_count")
                    );

                    courses.add(course);
                }
            }

        } catch (Exception e) {

            e.printStackTrace();
        }

        return courses;
    }

    public static class CourseStats {

        private int courseId;
        private String title;
        private String description;
        private String instructorName;
        private int studentCount;
        private int materialCount;
        private int assignmentCount;
        private int quizCount;

        public int getCourseId() {
            return courseId;
        }

        public void setCourseId(int courseId) {
            this.courseId = courseId;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getInstructorName() {
            return instructorName;
        }

        public void setInstructorName(String instructorName) {
            this.instructorName = instructorName;
        }

        public int getStudentCount() {
            return studentCount;
        }

        public void setStudentCount(int studentCount) {
            this.studentCount = studentCount;
        }

        public int getMaterialCount() {
            return materialCount;
        }

        public void setMaterialCount(int materialCount) {
            this.materialCount = materialCount;
        }

        public int getAssignmentCount() {
            return assignmentCount;
        }

        public void setAssignmentCount(int assignmentCount) {
            this.assignmentCount = assignmentCount;
        }

        public int getQuizCount() {
            return quizCount;
        }

        public void setQuizCount(int quizCount) {
            this.quizCount = quizCount;
        }
    }

    // =========================
// CREATE COURSE
// =========================

public boolean createCourse(
        String title,
        String description,
        String syllabus,
        int instructorId) {
    if (title != null && title.length() > 150) {
        throw new IllegalArgumentException(
                "Course title must be 150 characters or fewer.");
    }

    String query = """
            INSERT INTO courses
                (title, description, syllabus, instructor_id)
            VALUES
                (?, ?, ?, ?)
            """;

    try (Connection connection = DBConnection.getConnection();
         PreparedStatement statement =
                 connection.prepareStatement(query)) {

        statement.setString(1, title);
        statement.setString(2, description);
        statement.setString(3, syllabus);
        statement.setInt(4, instructorId);

        return statement.executeUpdate() == 1;

    } catch (Exception e) {

        e.printStackTrace();
        return false;
    }
}


    // =========================
    // COURSE MODEL
    // =========================

    public static class Course {

        private int courseId;
        private String title;
        private String description;
        private String syllabus;
        private int instructorId;
        private String instructorName;


        public int getCourseId() {
            return courseId;
        }

        public void setCourseId(int courseId) {
            this.courseId = courseId;
        }


        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }


        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }


        public String getSyllabus() {
            return syllabus;
        }

        public void setSyllabus(String syllabus) {
            this.syllabus = syllabus;
        }


        public int getInstructorId() {
            return instructorId;
        }

        public void setInstructorId(int instructorId) {
            this.instructorId = instructorId;
        }


        public String getInstructorName() {
            return instructorName;
        }

        public void setInstructorName(String instructorName) {
            this.instructorName = instructorName;
        }
    }
}