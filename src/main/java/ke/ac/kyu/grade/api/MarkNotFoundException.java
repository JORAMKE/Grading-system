package ke.ac.kyu.grade.api;

/** The student exists but has no mark for the requested unit. */
public class MarkNotFoundException extends GradeException {
    private static final long serialVersionUID = 1L;
    public MarkNotFoundException(String studentId, String unitCode) {
        super("No mark for student " + studentId + " in unit " + unitCode);
    }
}
