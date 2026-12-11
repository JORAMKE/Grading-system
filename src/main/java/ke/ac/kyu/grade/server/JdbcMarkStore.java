package ke.ac.kyu.grade.server;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import ke.ac.kyu.grade.api.GradeException;
import ke.ac.kyu.grade.api.InvalidMarkException;
import ke.ac.kyu.grade.api.MarkNotFoundException;
import ke.ac.kyu.grade.api.UnknownStudentException;
import ke.ac.kyu.grade.util.Config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class JdbcMarkStore implements MarkRepository {
    private final HikariDataSource dataSource;
    private final int min;
    private final int max;

    public JdbcMarkStore(Config cfg, int min, int max) {
        this.min = min;
        this.max = max;
        String username = cfg.get("database.username");
        if (username.isBlank()) {
            throw new IllegalStateException("Set KYU_DB_USER before starting the MySQL-backed grade server");
        }

        HikariConfig pool = new HikariConfig();
        pool.setPoolName("kyu-grade-mysql");
        pool.setJdbcUrl(cfg.get("database.url"));
        pool.setUsername(username);
        pool.setPassword(cfg.get("database.password"));
        pool.setDriverClassName("com.mysql.cj.jdbc.Driver");
        pool.setMaximumPoolSize(cfg.getInt("database.pool.max-size"));
        pool.setConnectionTimeout(cfg.getLong("database.connection-timeout.ms"));
        pool.setInitializationFailTimeout(cfg.getLong("database.initialization-timeout.ms"));
        try {
            this.dataSource = new HikariDataSource(pool);
        } catch (RuntimeException e) {
            throw new MarkRepositoryException("Could not connect to the configured MySQL database", e);
        }
    }

    @Override
    public void validate(String studentId, String unitCode, int mark) throws InvalidMarkException {
        if (studentId == null || studentId.isBlank()) throw new InvalidMarkException("Student id is blank");
        if (unitCode == null || unitCode.isBlank()) throw new InvalidMarkException("Unit code is blank");
        if (studentId.length() > 64) throw new InvalidMarkException("Student id must be at most 64 characters");
        if (unitCode.length() > 64) throw new InvalidMarkException("Unit code must be at most 64 characters");
        if (mark < min || mark > max) {
            throw new InvalidMarkException("Mark " + mark + " is outside " + min + ".." + max);
        }
    }

    @Override
    public void put(String studentId, String unitCode, int mark) throws InvalidMarkException {
        validate(studentId, unitCode, mark);
        String studentSql = """
                INSERT INTO students (student_id, student_name) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE student_id = VALUES(student_id)
                """;
        String gradeSql = """
                INSERT INTO grades (student_id, unit_code, mark) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE mark = VALUES(mark)
                """;
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement student = connection.prepareStatement(studentSql);
                     PreparedStatement grade = connection.prepareStatement(gradeSql)) {
                    student.setString(1, studentId);
                    student.setString(2, studentId);
                    student.executeUpdate();
                    grade.setString(1, studentId);
                    grade.setString(2, unitCode);
                    grade.setInt(3, mark);
                    grade.executeUpdate();
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new MarkRepositoryException("Could not save grade for " + studentId + "/" + unitCode, e);
        }
    }

    @Override
    public int get(String studentId, String unitCode) throws GradeException {
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement grade = connection.prepareStatement(
                    "SELECT mark FROM grades WHERE student_id = ? AND unit_code = ?")) {
                grade.setString(1, studentId);
                grade.setString(2, unitCode);
                try (ResultSet result = grade.executeQuery()) {
                    if (result.next()) return result.getInt("mark");
                }
            }

            try (PreparedStatement student = connection.prepareStatement(
                    "SELECT 1 FROM students WHERE student_id = ?")) {
                student.setString(1, studentId);
                try (ResultSet result = student.executeQuery()) {
                    if (!result.next()) throw new UnknownStudentException(studentId);
                }
            }
            throw new MarkNotFoundException(studentId, unitCode);
        } catch (SQLException e) {
            throw new MarkRepositoryException("Could not read grade for " + studentId + "/" + unitCode, e);
        }
    }

    @Override
    public List<String> studentsWithMarks(String unitCode) {
        List<String> studentIds = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT student_id FROM grades WHERE unit_code = ?")) {
            statement.setString(1, unitCode);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) studentIds.add(result.getString("student_id"));
            }
            return studentIds;
        } catch (SQLException e) {
            throw new MarkRepositoryException("Could not list students for unit " + unitCode, e);
        }
    }

    @Override
    public int submittedCount() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM grades");
             ResultSet result = statement.executeQuery()) {
            result.next();
            return result.getInt(1);
        } catch (SQLException e) {
            throw new MarkRepositoryException("Could not count stored grades", e);
        }
    }

    @Override
    public void close() {
        dataSource.close();
    }
}
