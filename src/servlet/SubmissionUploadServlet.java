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

        Part filePart =
                request.getPart("file");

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

        // ================= SERVER FILE NAME =================
        // UUID name, stored OUTSIDE the webapp (see FileStorage).
        String storedFileName =
                FileStorage.storedName(originalFileName);

        File uploadDir = FileStorage.uploadDir();

        // ================= SAVE FILE =================

        File destination =
                new File(
                        uploadDir,
                        storedFileName);

        filePart.write(
                destination.getAbsolutePath());

        String filePath = storedFileName;

        // ================= CREATE / UPDATE =================

        boolean saved;

        if (existingSubmission == null) {

            saved =
                    submissionDAO.createSubmission(
                            assignmentId,
                            studentId,
                            originalFileName,
                            filePath);

        } else {

            saved =
                    submissionDAO.updateSubmission(
                            assignmentId,
                            studentId,
                            originalFileName,
                            filePath);
        }

        // ================= DATABASE FAILURE =================

        if (!saved) {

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