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

    /** Safe filename for a Content-Disposition header (L5).
     * Strips quotes, backslashes and all control characters, and
     * {@link #contentDisposition(String)} additionally emits an
     * RFC 5987 filename* for non-ASCII names. */
    public static String safeDownloadName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            return "download";
        }
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < originalFileName.length(); i++) {
            char c = originalFileName.charAt(i);
            if (c < 0x20 || c == 0x7F || c == '"' || c == '\\') {
                continue;
            }
            clean.append(c);
        }
        String result = clean.toString().trim();
        return result.isEmpty() ? "download" : result;
    }

    /**
     * Full Content-Disposition value for a download (L5): an ASCII
     * filename plus an RFC 5987 filename* carrying the exact
     * (possibly non-ASCII) name, percent-encoded as UTF-8.
     */
    public static String contentDisposition(String originalFileName) {
        String safe = safeDownloadName(originalFileName);
        StringBuilder ascii = new StringBuilder();
        for (int i = 0; i < safe.length(); i++) {
            char c = safe.charAt(i);
            ascii.append(c >= 0x20 && c < 0x7F ? c : '_');
        }
        StringBuilder encoded = new StringBuilder();
        for (byte b : safe.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            int v = b & 0xFF;
            boolean attrChar = (v >= 'a' && v <= 'z') || (v >= 'A' && v <= 'Z')
                    || (v >= '0' && v <= '9') || v == '!' || v == '#' || v == '$'
                    || v == '&' || v == '+' || v == '-' || v == '.' || v == '^'
                    || v == '_' || v == '`' || v == '|' || v == '~';
            if (attrChar) {
                encoded.append((char) v);
            } else {
                encoded.append(String.format("%%%02X", v));
            }
        }
        return "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded;
    }

    // =========================
    // H5: magic-byte sniffing
    // =========================

    /**
     * True when the file's leading bytes match its claimed
     * extension. The extension allowlist alone lets an HTML/JS
     * polyglot or executable through renamed as .pdf; sniffing
     * the magic bytes closes that. txt has no magic number, so
     * it is accepted unless it contains NUL bytes (binary data).
     * The stream is read from the Part's stored temp file, so
     * this must be called BEFORE Part.write().
     */
    public static boolean contentMatchesExtension(Part part, String extension) throws IOException {
        if (part == null || extension == null) {
            return false;
        }
        String ext = extension.toLowerCase(Locale.ROOT);
        byte[] head = new byte[4096];
        int read;
        try (java.io.InputStream in = part.getInputStream()) {
            read = in.read(head);
        }
        if (read <= 0) {
            return false;
        }
        switch (ext) {
            case "pdf":
                return startsWith(head, read, new byte[]{0x25, 0x50, 0x44, 0x46}); // %PDF
            case "png":
                return startsWith(head, read, new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
            case "jpg":
            case "jpeg":
                return startsWith(head, read, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            case "doc":
            case "docx":
            case "ppt":
            case "pptx":
                // Modern Office files are ZIPs (PK..); legacy ones are OLE compound docs.
                return startsWith(head, read, new byte[]{0x50, 0x4B, 0x03, 0x04})
                        || startsWith(head, read, new byte[]{0x50, 0x4B, 0x05, 0x06})
                        || startsWith(head, read, new byte[]{(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0,
                                (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1});
            case "txt":
                for (int i = 0; i < read; i++) {
                    if (head[i] == 0) {
                        return false;
                    }
                }
                return true;
            default:
                return false;
        }
    }

    private static boolean startsWith(byte[] data, int length, byte[] magic) {
        if (length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (data[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    // =========================
    // M11: storage quotas
    // =========================

    /** Total bytes on disk for the given stored file paths (missing files count as 0). */
    public static long diskBytes(java.util.List<String> storedPaths) {
        long total = 0;
        if (storedPaths == null) {
            return 0;
        }
        for (String path : storedPaths) {
            try {
                File file = resolve(path);
                if (file != null && file.isFile()) {
                    total += file.length();
                }
            } catch (IOException ignored) {
                // Unresolvable path: counts as 0 bytes.
            }
        }
        return total;
    }
}
