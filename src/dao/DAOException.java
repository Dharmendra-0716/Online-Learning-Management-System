package dao;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

/**
 * Typed DAO failure (M19). Lets callers tell a real database error
 * apart from "not found" / "already exists" instead of every DAO
 * returning false/null/empty on any failure. Only used in the code
 * paths touched by the Dec 2026 backend fix batch; older call sites
 * keep their boolean/null contracts.
 */
public class DAOException extends RuntimeException {

    public enum Kind {
        NOT_FOUND,
        ALREADY_EXISTS,
        ALREADY_GRADED,
        CONFLICT,
        DATABASE_ERROR
    }

    private final Kind kind;

    public DAOException(String message, Kind kind) {
        super(message);
        this.kind = kind;
    }

    public DAOException(String message, Throwable cause) {
        super(message, cause);
        this.kind = Kind.DATABASE_ERROR;
    }

    public DAOException(String message, Kind kind, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }

    /** Maps a SQLException to the typed kind; duplicate/FK violations become ALREADY_EXISTS. */
    public static DAOException fromSQLException(SQLException e) {
        if (e instanceof SQLIntegrityConstraintViolationException) {
            return new DAOException("Duplicate or conflicting row.", Kind.ALREADY_EXISTS, e);
        }
        return new DAOException("Database error.", e);
    }
}
