package foodflow.dal;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonFileStoreAndReaderTest {

    @TempDir
    Path tempDir;

    @Test
    void readOptionalReturnsNullWhenStateFileIsMissing() {
        JsonFileStore store = new JsonFileStore();
        Path missing = tempDir.resolve("state/missing.json");

        assertNull(store.readOptional(missing));
    }

    @Test
    void readRequiredThrowsWhenReferenceFileIsMissing() {
        JsonFileStore store = new JsonFileStore();
        Path missing = tempDir.resolve("restaurants.json");

        assertThrows(DataAccessException.class, () -> store.readRequired(missing));
    }

    @Test
    void writeAtomicallyAndReadBackPreservesUtf8AndFields() {
        JsonFileStore store = new JsonFileStore();
        Path file = tempDir.resolve("state/sample.json");

        JsonObject root = new JsonObject();
        root.addProperty("district", "Kadıköy");
        root.addProperty("price", "29.00");
        root.addProperty("count", 3);
        root.addProperty("online", true);
        root.add("note", JsonNull.INSTANCE);

        store.writeAtomically(file, root);
        JsonObject loaded = store.readOptional(file);

        assertEquals("Kadıköy", JsonFieldReader.requireString(loaded, "district"));
        assertEquals(new BigDecimal("29.00"), JsonFieldReader.requireDecimal(loaded, "price"));
        assertEquals(3, JsonFieldReader.requireInt(loaded, "count"));
        assertTrue(JsonFieldReader.requireBoolean(loaded, "online"));
        assertNull(JsonFieldReader.optionalString(loaded, "note"));
    }

    @Test
    void readOptionalThrowsOnMalformedJson() throws IOException {
        JsonFileStore store = new JsonFileStore();
        Path broken = tempDir.resolve("broken.json");
        Files.writeString(broken, "{ not valid json", StandardCharsets.UTF_8);

        assertThrows(DataAccessException.class, () -> store.readOptional(broken));
    }

    @Test
    void fieldReaderRejectsMissingOrWronglyTypedFields() {
        JsonObject json = new JsonObject();
        json.addProperty("count", "three");

        assertThrows(DataAccessException.class, () -> JsonFieldReader.requireString(json, "name"));
        assertThrows(DataAccessException.class, () -> JsonFieldReader.requireInt(json, "count"));
    }
}
