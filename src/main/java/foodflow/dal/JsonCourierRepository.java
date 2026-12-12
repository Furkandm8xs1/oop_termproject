package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import foodflow.domain.model.Courier;
import foodflow.domain.repositories.CourierRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON-backed implementation of {@link CourierRepository} (F12–F14, F17, BR-18).
 *
 * <p>SOLID — DIP &amp; LSP: reads immutable {@code data/couriers.json} and persists mutable state
 * (online flag, current district, active order) to {@code data/state/couriers.json}.
 */
public class JsonCourierRepository implements CourierRepository {

    // SOLID DIP & LSP: reference file is never modified; runtime state is saved atomically to data/state/couriers.json.
    private final JsonFileStore store;
    private final CourierJsonMapper mapper;
    private final Path referenceFile;
    private final Path stateFile;
    private Map<String, Courier> couriersById = new LinkedHashMap<>();

    /** Creates a courier repository backed by the given reference file and state file. */
    public JsonCourierRepository(JsonFileStore store,
                                 CourierJsonMapper mapper,
                                 Path referenceFile,
                                 Path stateFile) {
        this.store = store;
        this.mapper = mapper;
        this.referenceFile = referenceFile;
        this.stateFile = stateFile;
    }

    /**
     * Loads all couriers from {@code data/couriers.json} and overlays {@code data/state/couriers.json} (BR-18).
     */
    public void load() {
        JsonObject refRoot = store.readRequired(referenceFile);
        JsonArray refArray = JsonFieldReader.requireArray(refRoot, "couriers");

        Map<String, JsonObject> savedStatesById = readSavedStates();
        Map<String, Courier> loaded = new LinkedHashMap<>();

        for (JsonElement element : refArray) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Each entry in 'couriers' must be a JSON object.");
            }
            JsonObject refObj = element.getAsJsonObject();
            String id = JsonFieldReader.requireString(refObj, "id");
            String key = JsonFieldReader.normalizeKey(id);

            if (loaded.containsKey(key)) {
                throw new DataAccessException("Duplicate courier id: '" + id + "'.");
            }

            JsonObject stateObj = savedStatesById.get(key);
            Courier courier = mapper.fromJson(refObj, stateObj);
            loaded.put(key, courier);
        }

        for (String savedId : savedStatesById.keySet()) {
            if (!loaded.containsKey(savedId)) {
                throw new DataAccessException("Saved state refers to unknown courier id: '" + savedId + "'.");
            }
        }

        // Commit only after every entry is valid (BR-18: no partial data).
        this.couriersById = loaded;
    }

    @Override
    public Courier findById(String courierId) {
        if (courierId == null) {
            return null;
        }
        return couriersById.get(JsonFieldReader.normalizeKey(courierId));
    }

    @Override
    public List<Courier> findAll() {
        return List.copyOf(new ArrayList<>(couriersById.values()));
    }

    @Override
    public void save(Courier courier) {
        if (courier == null) {
            throw new DataAccessException("Courier must not be null.");
        }
        String key = JsonFieldReader.normalizeKey(courier.id());
        couriersById.put(key, courier);
        writeAll();
    }

    private Map<String, JsonObject> readSavedStates() {
        Map<String, JsonObject> result = new LinkedHashMap<>();
        JsonObject stateRoot = store.readOptional(stateFile);
        if (stateRoot == null) {
            return result;
        }

        JsonArray array = JsonFieldReader.requireArray(stateRoot, "couriers");
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Each entry in saved 'couriers' must be a JSON object.");
            }
            JsonObject stateObj = element.getAsJsonObject();
            String id = JsonFieldReader.requireString(stateObj, "id");
            String key = JsonFieldReader.normalizeKey(id);
            if (result.containsKey(key)) {
                throw new DataAccessException("Duplicate saved state for courier '" + id + "'.");
            }
            result.put(key, stateObj);
        }
        return result;
    }

    private void writeAll() {
        JsonArray array = new JsonArray();
        for (Courier courier : couriersById.values()) {
            array.add(mapper.stateToJson(courier));
        }
        JsonObject root = new JsonObject();
        root.add("couriers", array);
        store.writeAtomically(stateFile, root);
    }
}
