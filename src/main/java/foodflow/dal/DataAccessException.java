package foodflow.dal;

/**
 * Exception thrown by the DAL when reading or writing a JSON file fails
 * or when a state/reference file has damaged data (BR-18).
 */
public class DataAccessException extends RuntimeException {

    /** Creates an exception with an error message. */
    public DataAccessException(String message) {
        super(message);
    }

    /** Creates an exception with an error message and the original cause. */
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
