package foodflow.dal;

import foodflow.domain.repositories.AuditLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FileAuditLoggerTest {

    @TempDir
    Path tempDir;

    @Test
    void writesOperationsAndRefusalsUsingInjectedClock() throws IOException {
        Path logFile = tempDir.resolve("logs/foodflow.log");
        Clock fixedClock = Clock.fixed(Instant.parse("2026-11-20T21:30:00Z"), ZoneOffset.UTC);

        AuditLogger logger = new FileAuditLogger(logFile, fixedClock);
        logger.logOperation("OWNER:R01", "acceptOrder", "order=#1001 prep=20m");
        logger.logRefusal("COURIER:C06", "pickUpOrder", "order #1001 is assigned to C01");

        List<String> lines = Files.readAllLines(logFile, StandardCharsets.UTF_8);

        assertEquals(2, lines.size());
        assertEquals("2026-11-20T21:30:00 | OWNER:R01 | acceptOrder | OK | order=#1001 prep=20m", lines.get(0));
        assertEquals("2026-11-20T21:30:00 | COURIER:C06 | pickUpOrder | REFUSED | order #1001 is assigned to C01", lines.get(1));
    }
}
