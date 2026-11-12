package ma.emsi.dentagest.exception;

/**
 * Exception technique encapsulant les erreurs d'accès aux données JDBC / SQL.
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
