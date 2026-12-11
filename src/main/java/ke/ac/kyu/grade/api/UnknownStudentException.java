package ke.ac.kyu.grade.api;

/** No marks have ever been recorded for this student. */
public class UnknownStudentException extends GradeException {
    private static final long serialVersionUID = 1L;
    public UnknownStudentException(String studentId) { super("Unknown student: " + studentId); }
}
