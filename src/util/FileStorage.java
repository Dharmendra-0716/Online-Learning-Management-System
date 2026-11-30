package util;

import jakarta.servlet.http.Part;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Central helper for all file uploads / downloads (Fix 2).
 *
 * Rules:
 *  - Only an allowlist of extensions is accepted. Everything else
 *    (jsp, html, svg, exe, sh, war, js, ...) is rejected server-side.
 *    Client-side accept="..." in HTML is NOT security.
 *  - Files are stored OUTSIDE the webapp, never under
 *    getRealPath("/uploads"). A file inside the webapp can be
 *    fetched directly by anyone, bypassing all auth checks, and a
 *    .jsp file there would execute.
 *  - Stored names are UUID + extension, so they cannot collide
 *    in the same millisecond and cannot be guessed.
 *  - Downloads resolve only inside the upload dir (canonical-path
 *    check), so a poisoned file_path in the DB cannot escape it.
 *
 * Upload dir: env LMS_UPLOAD_DIR, otherwise
 * $HOME/lms-uploads (create it before first upload).
 * Legacy DB values like "uploads/abc.pdf" are handled by
 * stripping the "uploads/" prefix.
 */
public final class FileStorage {

    private FileStorage() {}

    public static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "ppt", "pptx",
            "txt", "png", "jpg", "jpeg"
    );

    public static File uploadDir() {
        String dir = System.getenv("LMS_UPLOAD_DIR");
        if (dir == null || dir.isBlank()) {
            dir = System.getProperty("user.home")
                    + File.separator + "lms-uploads";
        }
        File folder = new File(dir);
        if (!folder.exists()) {
            folder.mkdirs();
        }
        return folder;
    }

    /** Returns the lower-case extension, or "" if none. */
    public static String extension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** True only for allowlisted extensions. */
    public static boolean isAllowed(String fileName) {
        return ALLOWED_EXTENSIONS.contains(extension(fileName));
    }

    /** Original filename, directory parts stripped, never null. */
    public static String originalName(Part part) {
        if (part == null) {
            return "";
        }
        String name = part.getSubmittedFileName();
        if (name == null) {
            return "";
        }
        // Strip any directory part the client sent (Windows / Unix).
        name = name.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        return name;
    }

    /** UUID-based stored name, e.g. 3f2a...-....pdf */
    public static String storedName(String originalFileName) {
        return UUID.randomUUID().toString()
                + "." + extension(originalFileName);
    }

    /**
     * Resolve a stored file_path from the DB to a File inside the
     * upload dir. Accepts both the new format (just the UUID name)
     * and the legacy format ("uploads/<name>").
     * Returns null if the path escapes the upload dir.
     */
    public static File resolve(String storedFilePath) throws IOException {
        if (storedFilePath == null || storedFilePath.isBlank()) {
            return null;
        }
        String name = storedFilePath.replace('\\', '/');
        if (name.startsWith("uploads/")) {
            name = name.substring("uploads/".length());
        }
        // Only a single file name is allowed, no sub-directories.
        if (name.contains("/") || name.contains("..")) {
            return null;
        }
        File root = uploadDir().getCanonicalFile();
        File file = new File(root, name).getCanonicalFile();
        if (!file.toPath().startsWith(root.toPath())) {
            return null;
        }
        return file;
    }

    /** Safe filename for a Content-Disposition header. */
    public static String safeDownloadName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            return "download";
        }
        return originalFileName
                .replace("\"", "")
                .replace("\r", "")
                .replace("\n", "");
    }
}
