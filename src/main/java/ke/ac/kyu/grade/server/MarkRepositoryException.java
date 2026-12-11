package ke.ac.kyu.grade.server;

public class MarkRepositoryException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MarkRepositoryException(String message, Throwable cause) {
        super(message, cause);
    }
}
