package servlet;

import dao.AssignmentDAO;
import dao.MaterialDAO;
import dao.CourseDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;

import util.FileStorage;

@WebServlet("/upload-material")
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 20 * 1024 * 1024,
        maxRequestSize = 25 * 1024 * 1024
)
public class MaterialUploadServlet extends HttpServlet {

    // M11: combined per-course quota for materials + assignment
    // files: 100 MB total, 200 files.
    private static final long COURSE_QUOTA_BYTES = 100L * 1024 * 1024;
    private static final int COURSE_QUOTA_FILES = 200;

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();

        HttpSession session =
                request.getSession(false);

        // Login check
        if (session == null ||
                session.getAttribute("userId") == null) {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED);

            out.print("""
                    {
                        "success": false,
                        "message": "Please login first."
                    }
                    """);

            return;
        }

        int instructorId =
                (Integer) session.getAttribute("userId");

        String role =
                (String) session.getAttribute("role");

        // Instructor check
        if (!"INSTRUCTOR".equalsIgnoreCase(role)) {

            response.setStatus(
                    HttpServletResponse.SC_FORBIDDEN);

            out.print("""
                    {
                        "success": false,
                        "message": "Only instructors can upload materials."
                    }
                    """);

            return;
        }

        // M9: track the written file so any failure deletes it.
        File destination = null;

        try {

            String courseIdText =
                    request.getParameter("courseId");

            String title =
                    request.getParameter("title");

            String description =
                    request.getParameter("description");

            Part filePart =
                    request.getPart("file");


            if (courseIdText == null ||
                    courseIdText.isBlank()) {

                response.setStatus(
                        HttpServletResponse.SC_BAD_REQUEST);

                out.print("""
                        {
                            "success": false,
                            "message": "Course is required."
                        }
                        """);

                return;
            }


            if (title == null ||
                    title.isBlank()) {

                response.setStatus(
                        HttpServletResponse.SC_BAD_REQUEST);

                out.print("""
                        {
                            "success": false,
                            "message": "Material title is required."
                        }
                        """);

                return;
            }

            // L6: title is varchar(150); validate before writing.
            if (title.trim().length() > 150) {

                response.setStatus(
                        HttpServletResponse.SC_BAD_REQUEST);

                out.print("""
                        {
                            "success": false,
                            "message": "Material title must be 150 characters or fewer."
                        }
                        """);

                return;
            }


            if (filePart == null ||
                    filePart.getSize() == 0) {

                response.setStatus(
                        HttpServletResponse.SC_BAD_REQUEST);

                out.print("""
                        {
                            "success": false,
                            "message": "Please select a file."
                        }
                        """);

                return;
            }


            int courseId =
                    Integer.parseInt(courseIdText);


            /*
             * IMPORTANT:
             * Check whether this instructor actually owns
             * the selected course.
             */

            CourseDAO courseDAO =
                    new CourseDAO();

            CourseDAO.Course course =
                    courseDAO.getCourseById(courseId);


            if (course == null) {

                response.setStatus(
                        HttpServletResponse.SC_NOT_FOUND);

                out.print("""
                        {
                            "success": false,
                            "message": "Course not found."
                        }
                        """);

                return;
            }


            if (course.getInstructorId()
                    != instructorId) {

                response.setStatus(
                        HttpServletResponse.SC_FORBIDDEN);

                out.print("""
                        {
                            "success": false,
                            "message": "You can only upload materials to your own courses."
                        }
                        """);

                return;
            }


            /*
             * Create uploads directory.
             */

            // Uploads live outside the webapp (see FileStorage).
            File uploadFolder = FileStorage.uploadDir();


            /*
             * Original filename.
             */

            String originalFileName =
                    FileStorage.originalName(filePart);


            if (originalFileName == null ||
                    originalFileName.isBlank()) {

                response.setStatus(
                        HttpServletResponse.SC_BAD_REQUEST);

                out.print("""
                        {
                            "success": false,
                            "message": "Invalid file."
                        }
                        """);

                return;
            }


            /*
             * Remove unsafe characters from filename.
             */

            if (!FileStorage.isAllowed(originalFileName)) {
                response.setStatus(
                        HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"success\": false, \"message\": \"File type not allowed. Allowed: pdf, doc, docx, ppt, pptx, txt, png, jpg, jpeg.\"}");
                return;
            }

            // H5: magic-byte sniffing — reject content that does
            // not match the claimed extension.
            if (!FileStorage.contentMatchesExtension(
                    filePart, FileStorage.extension(originalFileName))) {
                response.setStatus(
                        HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"success\": false, \"message\": \"File contents do not match the file extension.\"}");
                return;
            }

            // M11: course storage quota, checked BEFORE Part.write().
            MaterialDAO quotaMaterialDAO = new MaterialDAO();
            AssignmentDAO quotaAssignmentDAO = new AssignmentDAO();
            java.util.List<String> existingPaths = new java.util.ArrayList<>();
            existingPaths.addAll(
                    quotaMaterialDAO.getFilePathsByCourse(courseId));
            existingPaths.addAll(
                    quotaAssignmentDAO.getFilePathsByCourse(courseId));
            if (existingPaths.size() >= COURSE_QUOTA_FILES
                    || FileStorage.diskBytes(existingPaths)
                            + filePart.getSize() > COURSE_QUOTA_BYTES) {
                response.setStatus(413);
                out.print("{\"success\": false, \"message\": \"Course storage quota exceeded (100 MB / 200 files).\"}");
                return;
            }

            /*
             * Generate unique stored filename (UUID, outside webapp).
             */
            String storedFileName =
                    FileStorage.storedName(originalFileName);


            destination =
                    new File(
                            uploadFolder,
                            storedFileName);


            /*
             * Save actual file.
             */

            filePart.write(
                    destination.getAbsolutePath());


            String filePath = storedFileName;

            // Derive type server-side; never trust the client-supplied type.
            String materialType =
                    getServletContext().getMimeType(storedFileName);
            if (materialType == null) {
                materialType = "application/octet-stream";
            }


            /*
             * Save material information in database.
             */

            MaterialDAO materialDAO =
                    new MaterialDAO();


            boolean saved = materialDAO.addMaterial(
                    courseId,
                    instructorId,
                    title.trim(),
                    description == null
                            ? ""
                            : description.trim(),
                    originalFileName,
                    filePath,
                    materialType
            );

            if (!saved) {
                destination.delete();
                destination = null;
                response.setStatus(
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                out.print("{\"success\": false, \"message\": \"Could not save material.\"}");
                return;
            }

            out.print("""
                    {
                        "success": true,
                        "message": "Material uploaded successfully."
                    }
                    """);


        } catch (NumberFormatException exception) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            out.print("""
                    {
                        "success": false,
                        "message": "Invalid course ID."
                    }
                    """);


        } catch (IllegalStateException exception) {
            // M10: oversize upload (exceeds @MultipartConfig) is a
            // 413 with JSON, not a generic 500.
            if (destination != null) {
                destination.delete();
            }
            response.setStatus(413);

            out.print("""
                    {
                        "success": false,
                        "message": "File is too large. Maximum size is 20 MB."
                    }
                    """);

        } catch (Exception exception) {

            if (destination != null) {
                destination.delete();
            }
            exception.printStackTrace();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            out.print("""
                    {
                        "success": false,
                        "message": "Unable to upload material."
                    }
                    """);
        }
    }
}