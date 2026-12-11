package foodflow.dal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Reads and writes UTF-8 JSON object trees for the DAL (BR-18).
 *
 * <p>GRASP — Pure Fabrication; SOLID — SRP: this is the only DAL class that
 * touches files. It writes explicitly built {@link JsonObject} trees, never
 * domain objects by reflection.
 */
public class JsonFileStore {

    // GRASP Pure Fabrication & SOLID SRP: isolates file reading and atomic writing from repositories and mappers.
    private final Gson gson;

    /** Creates a file store that formats JSON cleanly and keeps null fields visible. */
    public JsonFileStore() {
        this.gson = new GsonBuilder()
                .setPrettyPrinting()
                .serializeNulls()
                .disableHtmlEscaping()
                .create();
    }

    /**
     * Reads a required JSON file (for example a reference file).
     * Throws {@link DataAccessException} if the file is missing or damaged.
     */
    public JsonObject readRequired(Path file) {
        if (file == null) {
            throw new DataAccessException("File path is required.");
        }
        if (!Files.exists(file)) {
            throw new DataAccessException("Required file not found: " + file);
        }
        return readJsonObject(file);
    }

    /**
     * Reads an optional state file.
     * Returns {@code null} if the file does not exist yet (BR-18), or throws
     * {@link DataAccessException} if the file exists but is damaged.
     */
    public JsonObject readOptional(Path file) {
        if (file == null) {
            throw new DataAccessException("File path is required.");
        }
        if (!Files.exists(file)) {
            return null;
        }
        return readJsonObject(file);
    }

    /**
     * Writes a {@link JsonObject} to disk using a temporary file and atomic move
     * so a crash never leaves a half-written file (BR-18).
     */
    public void writeAtomically(Path file, JsonObject root) {
        if (file == null || root == null) {
            throw new DataAccessException("File path and JSON content are required.");
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            Path tempFile = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                gson.toJson(root, writer);
            }

            try {
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new DataAccessException("Cannot write file: " + file, e);
        }
    }

    private JsonObject readJsonObject(Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (element == null || !element.isJsonObject()) {
                throw new DataAccessException("Damaged JSON in '" + file + "': root must be an object.");
            }
            return element.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new DataAccessException("Malformed JSON in '" + file + "': " + e.getMessage(), e);
        } catch (IOException e) {
            throw new DataAccessException("Cannot read file: " + file, e);
        }
    }
}
