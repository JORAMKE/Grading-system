package ke.ac.kyu.grade.api;

/** Application-level (non-network) failure. Never retried by the client: retrying cannot fix it. */
public class GradeException extends Exception {
    private static final long serialVersionUID = 1L;
    public GradeException(String message) { super(message); }
}
