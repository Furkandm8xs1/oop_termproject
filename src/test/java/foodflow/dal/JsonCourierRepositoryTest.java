package foodflow.dal;

import foodflow.domain.model.Courier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonCourierRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsReferenceCouriersOfflineOnFirstStart() {
        Path refFile = Path.of("data/couriers.json");
        Path stateFile = tempDir.resolve("state/couriers.json");

        JsonCourierRepository repo = new JsonCourierRepository(
                new JsonFileStore(), new CourierJsonMapper(), refFile, stateFile);
        repo.load();

        assertEquals(6, repo.findAll().size());
        Courier c01 = repo.findById("c01");
        assertNotNull(c01);
        assertEquals("Kadıköy", c01.currentDistrict());
        assertFalse(c01.isAvailable());
        assertNull(c01.activeOrderNumber());
    }

    @Test
    void courierStateSurvivesRestartWithoutModifyingReferenceFile() throws IOException {
        Path refCopy = tempDir.resolve("couriers.json");
        Files.copy(Path.of("data/couriers.json"), refCopy);
        String originalRef = Files.readString(refCopy, StandardCharsets.UTF_8);

        Path stateFile = tempDir.resolve("state/couriers.json");

        JsonCourierRepository firstRepo = new JsonCourierRepository(
                new JsonFileStore(), new CourierJsonMapper(), refCopy, stateFile);
        firstRepo.load();

        Courier c01 = firstRepo.findById("C01");
        c01.setAvailable(true);
        c01.assignOrder(1002);
        firstRepo.save(c01);

        Courier c06 = firstRepo.findById("C06");
        c06.setAvailable(true);
        firstRepo.save(c06);

        // Fresh repository simulates restart (BR-18).
        JsonCourierRepository secondRepo = new JsonCourierRepository(
                new JsonFileStore(), new CourierJsonMapper(), refCopy, stateFile);
        secondRepo.load();

        Courier reloadedC01 = secondRepo.findById("C01");
        assertEquals(1002, reloadedC01.activeOrderNumber());

        Courier reloadedC06 = secondRepo.findById("C06");
        assertTrue(reloadedC06.isAvailable());
        assertNull(reloadedC06.activeOrderNumber());

        // Reference file must remain untouched.
        assertEquals(originalRef, Files.readString(refCopy, StandardCharsets.UTF_8));
    }

    @Test
    void rejectsDamagedCourierStateWithUnknownId() throws IOException {
        Path refFile = Path.of("data/couriers.json");
        Path stateFile = tempDir.resolve("state/couriers.json");
        Files.createDirectories(stateFile.getParent());
        Files.writeString(stateFile, """
                {
                  "couriers": [
                    { "id": "C99", "online": true, "currentDistrict": "Kadıköy", "activeOrderNumber": null }
                  ]
                }
                """, StandardCharsets.UTF_8);

        JsonCourierRepository repo = new JsonCourierRepository(
                new JsonFileStore(), new CourierJsonMapper(), refFile, stateFile);

        assertThrows(DataAccessException.class, repo::load);
    }
}
