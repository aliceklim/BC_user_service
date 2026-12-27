package school.faang.user_service.exception;

/** The file storage did not answer, or refused a request. */
public class StorageException extends RuntimeException {
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
