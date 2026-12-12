package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.util.Config;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CsvGradeImporter {
    private static final List<String> HEADERS = List.of("student_id", "student_name", "unit_code", "mark");
    private static final int BATCH_SIZE = 500;

    private CsvGradeImporter() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: CsvGradeImporter <path-to-csv>");
        }

        Config config = Config.load();
        String username = config.get("database.username");
        if (username.isBlank()) {
            throw new IllegalStateException("Set KYU_DB_USER before importing the CSV");
        }

        Path csvPath = Path.of(args[0]);
        int imported = importFile(
                csvPath,
                config.get("database.url"),
                username,
                config.get("database.password"));
        System.out.println("Imported " + imported + " CSV row(s) into grade_import.");
    }

    static int importFile(Path csvPath, String url, String username, String password)
            throws IOException, SQLException {
        String insertSql = """
                INSERT INTO grade_import (student_id, student_name, unit_code, mark)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection connection = DriverManager.getConnection(url, username, password)) {
            connection.setAutoCommit(false);
            try {
                ensureStagingTableEmpty(connection);
                int count;
                try (BufferedReader reader = readerWithoutBom(csvPath);
                     CSVParser parser = CSVFormat.DEFAULT.builder()
                             .setHeader()
                             .setSkipHeaderRecord(true)
                             .setIgnoreEmptyLines(true)
                             .setTrim(true)
                             .get()
                             .parse(reader);
                     PreparedStatement insert = connection.prepareStatement(insertSql)) {
                    validateHeaders(parser.getHeaderNames());
                    count = insertRows(parser, insert);
                }
                connection.commit();
                return count;
            } catch (Exception e) {
                connection.rollback();
                if (e instanceof IOException io) throw io;
                if (e instanceof SQLException sql) throw sql;
                if (e instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("CSV import failed", e);
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private static BufferedReader readerWithoutBom(Path path) throws IOException {
        BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
        reader.mark(1);
        if (reader.read() != '\uFEFF') reader.reset();
        return reader;
    }

    static void validateHeaders(List<String> headers) {
        if (headers.size() != HEADERS.size() || !Set.copyOf(headers).equals(Set.copyOf(HEADERS))) {
            throw new IllegalArgumentException("CSV must have exactly these headers: "
                    + String.join(", ", HEADERS));
        }
    }

    private static int insertRows(CSVParser parser, PreparedStatement insert) throws SQLException {
        Set<String> seenStudentUnits = new HashSet<>();
        int count = 0;
        int batchCount = 0;
        for (CSVRecord record : parser) {
            GradeRow row = validateRow(
                    record.getRecordNumber(),
                    record.get("student_id"),
                    record.get("student_name"),
                    record.get("unit_code"),
                    record.get("mark"),
                    seenStudentUnits);
            insert.setString(1, row.studentId());
            insert.setString(2, row.studentName());
            insert.setString(3, row.unitCode());
            insert.setInt(4, row.mark());
            insert.addBatch();
            count++;
            batchCount++;
            if (batchCount == BATCH_SIZE) {
                insert.executeBatch();
                batchCount = 0;
            }
        }
        if (batchCount > 0) insert.executeBatch();
        if (count == 0) throw new IllegalArgumentException("CSV contains no data rows");
        return count;
    }

    static GradeRow validateRow(long recordNumber, String studentId, String studentName,
                                String unitCode, String markText, Set<String> seenStudentUnits) {
        studentId = requiredField(recordNumber, "student_id", studentId);
        studentName = requiredField(recordNumber, "student_name", studentName);
        unitCode = requiredField(recordNumber, "unit_code", unitCode);
        markText = requiredField(recordNumber, "mark", markText);

        if (studentId.length() > 64 || unitCode.length() > 64 || studentName.length() > 200) {
            throw new IllegalArgumentException("CSV record " + recordNumber
                    + " exceeds a database column length");
        }
        int mark;
        try {
            mark = Integer.parseInt(markText);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("CSV record " + recordNumber
                    + " has a non-integer mark", e);
        }
        if (mark < 0 || mark > 100) {
            throw new IllegalArgumentException("CSV record " + recordNumber + " has a mark outside 0..100");
        }
        if (!seenStudentUnits.add(studentId + "\u0000" + unitCode)) {
            throw new IllegalArgumentException("CSV contains duplicate student/unit: "
                    + studentId + "/" + unitCode);
        }
        return new GradeRow(studentId, studentName, unitCode, mark);
    }

    private static String requiredField(long recordNumber, String column, String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("CSV record " + recordNumber + " has a blank " + column);
        }
        return trimmed;
    }

    private static void ensureStagingTableEmpty(Connection connection) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT COUNT(*) FROM grade_import");
             ResultSet result = query.executeQuery()) {
            result.next();
            if (result.getLong(1) != 0) {
                throw new IllegalStateException("grade_import is not empty; check its row count before importing");
            }
        }
    }

    record GradeRow(String studentId, String studentName, String unitCode, int mark) { }
}
