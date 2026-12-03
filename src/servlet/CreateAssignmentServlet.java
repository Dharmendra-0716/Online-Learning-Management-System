package servlet;

import java.io.IOException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import dao.AssignmentDAO;
import dao.CourseDAO;
import dao.CourseDAO.Course;
import dao.MaterialDAO;
import util.FileStorage;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.Part;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 20 * 1024 * 1024,
        maxRequestSize = 25 * 1024 * 1024
)
@WebServlet("/create-assignment")
public class CreateAssignmentServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final AssignmentDAO assignmentDAO =
            new AssignmentDAO();

    private final CourseDAO courseDAO =
            new CourseDAO();

    // M11: combined per-course quota for materials + assignment
    // files: 100 MB total, 200 files.
    private static final long COURSE_QUOTA_BYTES = 100L * 1024 * 1024;
    private static final int COURSE_QUOTA_FILES = 200;

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session =
                request.getSession(false);

        // Check login
        if (session == null ||
                session.getAttribute("userId") == null) {

            sendJson(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Please login first."
            );

            return;
        }

        // Check instructor role
        String role =
                String.valueOf(
                        session.getAttribute("role")
                );

        if (!"INSTRUCTOR".equalsIgnoreCase(role)) {

            sendJson(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Only instructors can create assignments."
            );

            return;
        }

        // M9: the written file is tracked so ANY failure after
        // the write deletes it again (no orphaned files).
        java.io.File destination = null;

        try {

            int instructorId =
                    Integer.parseInt(
                            session.getAttribute("userId")
                                    .toString()
                    );

            String courseIdParam =
                    request.getParameter("courseId");

            String title =
                    request.getParameter("title");

            String description =
                    request.getParameter("description");

            String dueDateParam =
                    request.getParameter("dueDate");

            String maxMarksParam =
                    request.getParameter("maxMarks");

            Part assignmentFilePart =
                    request.getPart("assignmentFile");

        if (assignmentFilePart == null ||
        assignmentFilePart.getSize() == 0) {

    sendJson(
            response,
            HttpServletResponse.SC_BAD_REQUEST,
            "Please select an assignment file."
    );

    return;
}

            // M9: validate/parse ALL fields BEFORE writing any file.
            // (The old code wrote the file first, then parsed the
            // due date — a bad date leaked a file on disk.)
            if (courseIdParam == null ||
                    title == null ||
                    description == null ||
                    dueDateParam == null ||
                    maxMarksParam == null ||
                    title.trim().isEmpty() ||
                    description.trim().isEmpty()) {

                sendJson(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "All assignment fields are required."
                );

                return;
            }

            // L6: title is varchar(150).
            if (title.trim().length() > 150) {
                sendJson(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Assignment title must be 150 characters or fewer."
                );
                return;
            }

            int courseId =
                    Integer.parseInt(
                            courseIdParam.trim()
                    );

            int maxMarks =
                    Integer.parseInt(
                            maxMarksParam.trim()
                    );

            // H4: bounded marks, and the due date must be in the
            // future — a past due date makes every submit fail.
            if (maxMarks <= 0 || maxMarks > 1000) {

                sendJson(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Maximum marks must be between 1 and 1000."
                );

                return;
            }

            LocalDateTime localDateTime;
            try {
                localDateTime =
                        LocalDateTime.parse(
                                dueDateParam
                        );
            } catch (DateTimeParseException e) {
                sendJson(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Invalid due date."
                );
                return;
            }

            if (!localDateTime.isAfter(LocalDateTime.now())) {
                sendJson(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Due date must be in the future."
                );
                return;
            }

            Timestamp dueDate =
                    Timestamp.valueOf(
                            localDateTime
                    );

            // Check course
            Course course =
                    courseDAO.getCourseById(courseId);

            if (course == null) {

                sendJson(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Course not found."
                );

                return;
            }

            // Instructor can create assignment
            // only for their own course
            if (course.getInstructorId() != instructorId) {

                sendJson(
                        response,
                        HttpServletResponse.SC_FORBIDDEN,
                        "You can only create assignments for your own courses."
                );

                return;
            }

            // Save assignment file outside the webapp (see FileStorage).
java.io.File uploadFolder = FileStorage.uploadDir();

String originalFileName =
        FileStorage.originalName(assignmentFilePart);

if (originalFileName == null ||
        originalFileName.isBlank()) {

    sendJson(
            response,
            HttpServletResponse.SC_BAD_REQUEST,
            "Invalid assignment file."
    );

    return;
}

if (!FileStorage.isAllowed(originalFileName)) {
    sendJson(
            response,
            HttpServletResponse.SC_BAD_REQUEST,
            "File type not allowed. Allowed: pdf, doc, docx, ppt, pptx, txt, png, jpg, jpeg."
    );
    return;
}

// H5: magic-byte sniffing — the extension alone lets a
// renamed executable/HTML file through.
if (!FileStorage.contentMatchesExtension(
        assignmentFilePart,
        FileStorage.extension(originalFileName))) {
    sendJson(
            response,
            HttpServletResponse.SC_BAD_REQUEST,
            "File contents do not match the file extension."
    );
    return;
}

// M11: course storage quota, checked BEFORE Part.write().
MaterialDAO materialDAO = new MaterialDAO();
java.util.List<String> existingPaths = new java.util.ArrayList<>();
existingPaths.addAll(materialDAO.getFilePathsByCourse(courseId));
existingPaths.addAll(assignmentDAO.getFilePathsByCourse(courseId));
if (existingPaths.size() >= COURSE_QUOTA_FILES
        || FileStorage.diskBytes(existingPaths)
                + assignmentFilePart.getSize() > COURSE_QUOTA_BYTES) {
    sendJson(
            response,
            413,
            "Course storage quota exceeded (100 MB / 200 files)."
    );
    return;
}

String storedFileName =
        FileStorage.storedName(originalFileName);

destination =
        new java.io.File(
                uploadFolder,
                storedFileName
        );

assignmentFilePart.write(
        destination.getAbsolutePath()
);

String assignmentFilePath = storedFileName;

boolean created =
        assignmentDAO.createAssignment(
                courseId,
                instructorId,
                title.trim(),
                description.trim(),
                dueDate,
                maxMarks,
                originalFileName,
                assignmentFilePath
        );

            if (!created) {
                destination.delete();
                destination = null;

                sendJson(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to create assignment."
                );

                return;
            }

            sendJson(
                    response,
                    HttpServletResponse.SC_OK,
                    "Assignment created successfully."
            );

        } catch (IllegalStateException e) {
            // M10: oversize upload (exceeds @MultipartConfig) is a
            // 413 with JSON, not a 500/login page.
            if (destination != null) {
                destination.delete();
            }
            sendJson(
                    response,
                    413,
                    "File is too large. Maximum size is 20 MB."
            );

        } catch (NumberFormatException e) {

            sendJson(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid course or marks value."
            );

        } catch (Exception e) {

            if (destination != null) {
                destination.delete();
            }
            e.printStackTrace();

            sendJson(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Server error while creating assignment."
            );
        }
    }

    private void sendJson(
            HttpServletResponse response,
            int status,
            String message)
            throws IOException {

        response.setStatus(status);

        response.setContentType(
                "application/json"
        );

        response.setCharacterEncoding(
                "UTF-8"
        );

        String safeMessage =
                message.replace(
                        "\"",
                        "\\\""
                );

        response.getWriter().write(
                "{\"message\":\""
                        + safeMessage
                        + "\"}"
        );
    }
}