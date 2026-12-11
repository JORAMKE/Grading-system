package ke.ac.kyu.grade.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/** Timestamped log written to the console and appended to a file (task 6.4). */
public final class FailureLogger {
    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private final Path file;

    public FailureLogger(String path) {
        this.file = (path == null || path.isBlank()) ? null : Path.of(path);
        if (file != null && file.getParent() != null) {
            try { Files.createDirectories(file.getParent()); } catch (IOException ignored) { }
        }
    }

    public void info(String component, String message) { write("INFO ", component, message, null); }
    public void warn(String component, String message, Throwable t) { write("WARN ", component, message, t); }

    private synchronized void write(String level, String component, String message, Throwable t) {
        String line = OffsetDateTime.now().format(TS) + " [" + level + "] [" + component + "] " + message
                + (t == null ? "" : " | " + t);
        (level.startsWith("INFO") ? System.out : System.err).println(line);
        if (file != null) {
            try {
                Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) { /* logging must never break the service */ }
        }
    }
}
