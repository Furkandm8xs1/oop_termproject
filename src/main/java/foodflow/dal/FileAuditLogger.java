package foodflow.dal;

import foodflow.domain.repositories.AuditLogger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * File-backed implementation of {@link AuditLogger} that appends UTF-8 log lines
 * to {@code logs/foodflow.log} using an injected {@link Clock} (F18).
 *
 * <p>SOLID — SRP &amp; DIP: implements the domain's {@link AuditLogger} interface and
 * only handles formatting and appending log lines.
 */
public class FileAuditLogger implements AuditLogger {

    // SOLID SRP & DIP: realizes AuditLogger and respects the injected Clock (--time).
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final Path logFile;
    private final Clock clock;

    /** Creates a file audit logger writing to {@code logFile} with timestamps from {@code clock}. */
    public FileAuditLogger(Path logFile, Clock clock) {
        if (logFile == null) {
            throw new IllegalArgumentException("Log file path is required.");
        }
        if (clock == null) {
            throw new IllegalArgumentException("Clock is required.");
        }
        this.logFile = logFile;
        this.clock = clock;
    }

    @Override
    public void logOperation(String actor, String op, String detail) {
        append(actor, op, "OK", detail);
    }

    @Override
    public void logRefusal(String actor, String op, String reason) {
        append(actor, op, "REFUSED", reason);
    }

    private void append(String actor, String op, String status, String text) {
        String timestamp = LocalDateTime.now(clock).format(TIMESTAMP_FORMAT);
        String safeActor = clean(actor);
        String safeOp = clean(op);
        String safeText = clean(text);
        String line = timestamp + " | " + safeActor + " | " + safeOp + " | " + status + " | " + safeText
                + System.lineSeparator();

        try {
            Path parent = logFile.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(
                    logFile,
                    line,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new DataAccessException("Cannot write audit log: " + logFile, e);
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }
}
