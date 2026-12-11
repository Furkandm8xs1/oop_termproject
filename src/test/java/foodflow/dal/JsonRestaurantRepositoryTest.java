package foodflow.dal;

import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonRestaurantRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsReferenceRestaurantsWhenStateFileDoesNotExist() {
        Path refFile = Path.of("data/restaurants.json");
        Path stateFile = tempDir.resolve("state/menus.json");

        JsonRestaurantRepository repo = new JsonRestaurantRepository(
                new JsonFileStore(), new RestaurantJsonMapper(), refFile, stateFile);
        repo.load();

        assertEquals(6, repo.findAll().size());

        Restaurant r02 = repo.findById("r02");
        assertNotNull(r02);
        assertFalse(r02.getItem("R02-06").isAvailable());

        Restaurant r03 = repo.findById("R03");
        assertNotNull(r03);
        assertTrue(r03.openingHours().get(DayOfWeek.FRIDAY).isOvernight());

        Restaurant byItem = repo.findByItemId("R01-01");
        assertNotNull(byItem);
        assertEquals("R01", byItem.id());
        assertNull(repo.findByItemId("R99-99"));
    }

    @Test
    void menuChangesSurviveRestartWithoutModifyingReferenceFile() throws IOException {
        Path refCopy = tempDir.resolve("restaurants.json");
        Files.copy(Path.of("data/restaurants.json"), refCopy);
        String originalRefContent = Files.readString(refCopy, StandardCharsets.UTF_8);

        Path stateFile = tempDir.resolve("state/menus.json");

        JsonRestaurantRepository firstRepo = new JsonRestaurantRepository(
                new JsonFileStore(), new RestaurantJsonMapper(), refCopy, stateFile);
        firstRepo.load();

        Restaurant r01 = firstRepo.findById("R01");
        r01.changeItemPrice("R01-01", new BigDecimal("155.00"));
        r01.setItemAvailability("R01-04", false);
        MenuItem added = r01.addMenuItem("Baklava", "Dessert", new BigDecimal("130.00"));
        firstRepo.save(r01);

        // Fresh repository simulates a full application restart (BR-18).
        JsonRestaurantRepository secondRepo = new JsonRestaurantRepository(
                new JsonFileStore(), new RestaurantJsonMapper(), refCopy, stateFile);
        secondRepo.load();

        Restaurant reloaded = secondRepo.findById("R01");
        assertEquals(new BigDecimal("155.00"), reloaded.getItem("R01-01").price());
        assertFalse(reloaded.getItem("R01-04").isAvailable());
        assertNotNull(reloaded.findItem(added.id()));
        assertEquals("Baklava", reloaded.getItem(added.id()).name());

        // Reference file must remain untouched.
        assertEquals(originalRefContent, Files.readString(refCopy, StandardCharsets.UTF_8));
    }

    @Test
    void rejectsDamagedMenusStateFileWithUnknownRestaurant() throws IOException {
        Path refFile = Path.of("data/restaurants.json");
        Path stateFile = tempDir.resolve("state/menus.json");
        Files.createDirectories(stateFile.getParent());
        Files.writeString(stateFile, """
                {
                  "menus": [
                    { "restaurantId": "R99", "items": [] }
                  ]
                }
                """, StandardCharsets.UTF_8);

        JsonRestaurantRepository repo = new JsonRestaurantRepository(
                new JsonFileStore(), new RestaurantJsonMapper(), refFile, stateFile);

        assertThrows(DataAccessException.class, repo::load);
    }
}
