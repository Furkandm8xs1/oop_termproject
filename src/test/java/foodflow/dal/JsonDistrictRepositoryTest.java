package foodflow.dal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonDistrictRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsDistrictsAndLooksUpSymmetricDistances() {
        JsonDistrictRepository repo = new JsonDistrictRepository(
                new JsonFileStore(), new DistrictJsonMapper(), Path.of("data/districts.json"));
        repo.load();

        assertEquals(6, repo.findAll().size());
        assertTrue(repo.isKnownDistrict("kadikoy"));
        assertTrue(repo.isKnownDistrict("Kadıköy"));
        assertFalse(repo.isKnownDistrict("Ankara"));

        // Same district uses sameDistrictKm (2.0).
        assertEquals(2.0, repo.distanceKm("Kadıköy", "kadikoy"));
        // Symmetric lookup works in both directions.
        assertEquals(5.2, repo.distanceKm("Üsküdar", "Kadıköy"));
        assertEquals(5.2, repo.distanceKm("Kadıköy", "Üsküdar"));
        assertEquals(9.5, repo.distanceKm("Beşiktaş", "Kadıköy"));
    }

    @Test
    void rejectsUnknownDistrictInDistanceLookup() {
        JsonDistrictRepository repo = new JsonDistrictRepository(
                new JsonFileStore(), new DistrictJsonMapper(), Path.of("data/districts.json"));
        repo.load();

        assertThrows(IllegalArgumentException.class, () -> repo.distanceKm("Kadıköy", "Unknown"));
    }

    @Test
    void rejectsDamagedDistrictsFileWithUnknownDistanceEndpoint() throws IOException {
        Path badFile = tempDir.resolve("districts.json");
        Files.writeString(badFile, """
                {
                  "districts": ["Kadıköy", "Beşiktaş"],
                  "sameDistrictKm": 2.0,
                  "distances": [
                    { "a": "Kadıköy", "b": "Mars", "km": 9.5 }
                  ]
                }
                """, StandardCharsets.UTF_8);

        JsonDistrictRepository repo = new JsonDistrictRepository(
                new JsonFileStore(), new DistrictJsonMapper(), badFile);

        assertThrows(DataAccessException.class, repo::load);
    }
}
