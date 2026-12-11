package ke.ac.kyu.grade.api;

/** Mark outside the allowed range, or a blank student id / unit code. */
public class InvalidMarkException extends GradeException {
    private static final long serialVersionUID = 1L;
    public InvalidMarkException(String message) { super(message); }
}
