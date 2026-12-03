package servlet;

import dao.AssignmentDAO;
import dao.AssignmentDAO.Assignment;
import dao.SubmissionDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import util.DBConnection;
import util.FileStorage;

@WebServlet("/submit-assignment")
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 10 * 1024 * 1024,
        maxRequestSize = 15 * 1024 * 1024
)
public class SubmissionUploadServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    // M11: per-student quota for submission files: 50 MB total,
    // 100 files.
    private static final long STUDENT_QUOTA_BYTES = 50L * 1024 * 1024;
    private static final int STUDENT_QUOTA_FILES = 100;

    private final SubmissionDAO submissionDAO =
            new SubmissionDAO();

    private final AssignmentDAO assignmentDAO =
            new AssignmentDAO();

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        // ================= SESSION CHECK =================

        HttpSession session =
                request.getSession(false);

        if (session == null ||
                session.getAttribute("userId") == null) {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED);

            response.getWriter().write(
                    "{\"message\":\"Please login first.\"}");

            return;
        }

        // ================= ROLE CHECK =================

        String role =
                String.valueOf(
                        session.getAttribute("role"));

        if (!"STUDENT".equalsIgnoreCase(role)) {

            response.setStatus(
                    HttpServletResponse.SC_FORBIDDEN);

            response.getWriter().write(
                    "{\"message\":\"Only students can submit assignments.\"}");

            return;
        }

        // ================= STUDENT ID =================

        int studentId;

        try {

            studentId =
                    Integer.parseInt(
                            String.valueOf(
                                    session.getAttribute("userId")));

        } catch (NumberFormatException e) {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED);

            response.getWriter().write(
                    "{\"message\":\"Invalid user session.\"}");

            return;
        }

        // ================= REQUEST DATA =================

        String assignmentIdText =
                request.getParameter("assignmentId");

        // M10: getPart() throws IllegalStateException when the
        // upload exceeds @MultipartConfig — catch it here and
        // return a 413 JSON instead of the container's 500 page
        // (which web.xml maps to the login page).
        Part filePart;
        try {
            filePart = request.getPart("file");
        } catch (IllegalStateException e) {
            response.setStatus(413);
            response.getWriter().write(
                    "{\"message\":\"File is too large. Maximum size is 10 MB.\"}");
            return;
        }

        if (assignmentIdText == null ||
                assignmentIdText.isBlank() ||
                filePart == null ||
                filePart.getSize() == 0) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Assignment and file are required.\"}");

            return;
        }

        // ================= ASSIGNMENT ID =================

        int assignmentId;

        try {

            assignmentId =
                    Integer.parseInt(assignmentIdText);

        } catch (NumberFormatException e) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Invalid assignment ID.\"}");

            return;
        }

        // ================= GET ASSIGNMENT =================

        Assignment assignment =
                assignmentDAO.getAssignmentById(
                        assignmentId);

        if (assignment == null) {

            response.setStatus(
                    HttpServletResponse.SC_NOT_FOUND);

            response.getWriter().write(
                    "{\"message\":\"Assignment not found.\"}");

            return;
        }

        // ================= ENROLLMENT CHECK =================

        boolean enrolled = false;

        try (Connection connection =
                     DBConnection.getConnection()) {

            String sql = """
                    SELECT 1
                    FROM enrollments
                    WHERE student_id = ?
                      AND course_id = ?
                    LIMIT 1
                    """;

            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setInt(1, studentId);

                statement.setInt(
                        2,
                        assignment.getCourseId());

                try (ResultSet result =
                             statement.executeQuery()) {

                    enrolled = result.next();
                }
            }

        } catch (Exception exception) {

            exception.printStackTrace();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            response.getWriter().write(
                    "{\"message\":\"Unable to verify course enrollment.\"}");

            return;
        }

        if (!enrolled) {

            response.setStatus(
                    HttpServletResponse.SC_FORBIDDEN);

            response.getWriter().write(
                    "{\"message\":\"You are not enrolled in this course.\"}");

            return;
        }

        // ================= DUE DATE CHECK =================

        LocalDateTime now =
                LocalDateTime.now();

        if (!now.isBefore(
                assignment.getDueDate()
                        .toLocalDateTime())) {

            response.setStatus(
                    HttpServletResponse.SC_CONFLICT);

            response.getWriter().write(
                    "{\"message\":\"Submission is closed. The due date has passed.\"}");

            return;
        }

        // ================= EXISTING SUBMISSION =================

        SubmissionDAO.Submission existingSubmission =
                submissionDAO.getStudentSubmission(
                        assignmentId,
                        studentId);

        // ================= GRADED CHECK =================

        if (existingSubmission != null &&
                existingSubmission.getMarks() != null) {

            response.setStatus(
                    HttpServletResponse.SC_CONFLICT);

            response.getWriter().write(
                    "{\"message\":\"This submission has already been graded and cannot be edited.\"}");

            return;
        }

        // ================= FILE NAME =================

        String originalFileName =
                FileStorage.originalName(filePart);

        if (originalFileName.isBlank()) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            response.getWriter().write(
                    "{\"message\":\"Invalid file.\"}");

            return;
        }

        if (!FileStorage.isAllowed(originalFileName)) {
            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                    "{\"message\":\"File type not allowed. Allowed: pdf, doc, docx, ppt, pptx, txt, png, jpg, jpeg.\"}");
            return;
        }

        // H5: magic-byte sniffing — reject content that does not
        // match the claimed extension.
        if (!FileStorage.contentMatchesExtension(
                filePart, FileStorage.extension(originalFileName))) {
            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                    "{\"message\":\"File contents do not match the file extension.\"}");
            return;
        }

        // M11: per-student storage quota, checked BEFORE Part.write().
        // An update replaces the old file, so the old file's bytes
        // do not count against the new upload.
        java.util.List<String> studentPaths =
                submissionDAO.getFilePathsByStudent(studentId);
        long usedBytes = FileStorage.diskBytes(studentPaths);
        if (existingSubmission != null
                && existingSubmission.getFilePath() != null) {
            try {
                java.io.File oldFile = FileStorage.resolve(
                        existingSubmission.getFilePath());
                if (oldFile != null && oldFile.isFile()) {
                    usedBytes -= oldFile.length();
                }
            } catch (Exception ignored) {
                // Old file unresolvable; quota stays conservative.
            }
        }
        if (studentPaths.size() >= STUDENT_QUOTA_FILES
                || usedBytes + filePart.getSize() > STUDENT_QUOTA_BYTES) {
            response.setStatus(413);
            response.getWriter().write(
                    "{\"message\":\"Your submission storage quota is exceeded (50 MB / 100 files).\"}");
            return;
        }

        // ================= SERVER FILE NAME =================
        // UUID name, stored OUTSIDE the webapp (see FileStorage).
        String storedFileName =
                FileStorage.storedName(originalFileName);

        File uploadDir = FileStorage.uploadDir();

        // ================= SAVE FILE =================
        // M9: any failure after this point deletes the file again.

        File destination =
                new File(
                        uploadDir,
                        storedFileName);

        try {
            filePart.write(
                    destination.getAbsolutePath());
        } catch (Exception e) {
            destination.delete();
            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(
                    "{\"message\":\"Could not save submission file.\"}");
            return;
        }

        String filePath = storedFileName;

        // ================= CREATE / UPDATE =================
        // C2: one transaction in the DAO (row locked FOR UPDATE),
        // so a concurrent second submit cannot double-insert and a
        // graded submission can never be overwritten.

        SubmissionDAO.SaveResult saveResult =
                submissionDAO.saveSubmission(
                        assignmentId,
                        studentId,
                        originalFileName,
                        filePath);

        // ================= DATABASE FAILURE =================

        if (saveResult == SubmissionDAO.SaveResult.ALREADY_GRADED) {
            destination.delete();
            response.setStatus(
                    HttpServletResponse.SC_CONFLICT);
            response.getWriter().write(
                    "{\"message\":\"This submission has already been graded and cannot be edited.\"}");
            return;
        }

        if (saveResult == SubmissionDAO.SaveResult.DATABASE_ERROR) {

            destination.delete();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            response.getWriter().write(
                    "{\"message\":\"Could not save submission.\"}");

            return;
        }

        // ================= DELETE OLD FILE =================

        if (existingSubmission != null &&
                existingSubmission.getFilePath() != null) {

            try {
                File oldFile = FileStorage.resolve(
                        existingSubmission.getFilePath());
                if (oldFile != null && oldFile.isFile()) {
                    oldFile.delete();
                }
            } catch (Exception ignored) {
                // Old file could not be resolved; DB row is already updated.
            }
        }

        // ================= SUCCESS =================

        if (existingSubmission == null) {

            response.getWriter().write(
                    "{\"message\":\"Assignment submitted successfully.\"}");

        } else {

            response.getWriter().write(
                    "{\"message\":\"Submission updated successfully.\"}");
        }
    }
}