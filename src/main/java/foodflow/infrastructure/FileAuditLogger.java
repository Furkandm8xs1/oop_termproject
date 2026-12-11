package foodflow.infrastructure;

import foodflow.domain.repositories.AuditLogger;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public final class FileAuditLogger implements AuditLogger {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Path logFile;

    public FileAuditLogger(Path logFile) {
        this.logFile = Objects.requireNonNull(logFile, "Log file path is required");
    }

    @Override
    public void logOperation(String actor, String op, String detail) {
        appendLine("OK", actor, op, detail);
    }

    @Override
    public void logRefusal(String actor, String op, String reason) {
        appendLine("REFUSED", actor, op, reason);
    }

    private synchronized void appendLine(String status, String actor, String op, String message) {
        String line = String.format("[%s] [%s] actor=%s op=%s detail=%s%n",
                LocalDateTime.now().format(TS), status, actor, op, message);
        try {
            if (logFile.getParent() != null) {
                Files.createDirectories(logFile.getParent());
            }
            Files.writeString(logFile, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new DataLoadException("Cannot write audit log file: " + logFile, e);
        }
    }
}
