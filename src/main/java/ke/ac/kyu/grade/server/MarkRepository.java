package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.api.GradeException;
import ke.ac.kyu.grade.api.InvalidMarkException;

import java.util.List;

public interface MarkRepository extends AutoCloseable {
    void validate(String studentId, String unitCode, int mark) throws InvalidMarkException;

    void put(String studentId, String unitCode, int mark) throws InvalidMarkException;

    int get(String studentId, String unitCode) throws GradeException;

    List<String> studentsWithMarks(String unitCode);

    int submittedCount();

    @Override
    void close();
}
