package ke.ac.kyu.grade.server;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvGradeImporterTest {
    @Test
    void acceptsTheExpectedCsvHeadersInAnyOrder() {
        CsvGradeImporter.validateHeaders(
                List.of("mark", "student_id", "unit_code", "student_name"));
    }

    @Test
    void rejectsUnexpectedCsvHeaders() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> CsvGradeImporter.validateHeaders(
                        List.of("student", "student_name", "unit_code", "mark")));
        assertTrue(error.getMessage().contains("exactly these headers"));
    }

    @Test
    void trimsFieldsAndRejectsDuplicateStudentUnitRows() {
        var seen = new HashSet<String>();
        CsvGradeImporter.GradeRow first = CsvGradeImporter.validateRow(
                1, " S1 ", " Test Student ", " U1 ", "70", seen);
        assertTrue(first.studentId().equals("S1"));
        assertTrue(first.studentName().equals("Test Student"));
        assertThrows(IllegalArgumentException.class,
                () -> CsvGradeImporter.validateRow(2, "S1", "Test Student", "U1", "75", seen));
    }

    @Test
    void rejectsMarksOutsideTheAllowedRange() {
        assertThrows(IllegalArgumentException.class,
                () -> CsvGradeImporter.validateRow(1, "S1", "Test Student", "U1", "101", new HashSet<>()));
    }
}
