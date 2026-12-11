package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.RestaurantRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JSON-backed implementation of {@link RestaurantRepository} (F8, F17, BR-18).
 *
 * <p>SOLID — DIP &amp; LSP: implements the domain interface without putting any business rules in the DAL.
 * Reads immutable {@code data/restaurants.json} and persists menu edits to {@code data/state/menus.json}.
 */
public class JsonRestaurantRepository implements RestaurantRepository {

    // SOLID DIP & LSP: realizes RestaurantRepository; reference file is never modified (Decision E).
    private final JsonFileStore store;
    private final RestaurantJsonMapper mapper;
    private final Path referenceFile;
    private final Path menuStateFile;
    private Map<String, Restaurant> restaurantsById = new LinkedHashMap<>();
    private Set<String> modifiedRestaurantIds = new LinkedHashSet<>();

    /** Creates a restaurant repository backed by the given reference file and menu state file. */
    public JsonRestaurantRepository(JsonFileStore store,
                                    RestaurantJsonMapper mapper,
                                    Path referenceFile,
                                    Path menuStateFile) {
        this.store = store;
        this.mapper = mapper;
        this.referenceFile = referenceFile;
        this.menuStateFile = menuStateFile;
    }

    /**
     * Loads all restaurants from the reference file and overlays any saved menu edits (BR-18).
     * Builds into local maps first so damaged files never leave partial data in memory.
     */
    public void load() {
        JsonObject refRoot = store.readRequired(referenceFile);
        JsonArray refArray = JsonFieldReader.requireArray(refRoot, "restaurants");

        Map<String, JsonArray> savedMenusById = readSavedMenus();

        Map<String, Restaurant> loaded = new LinkedHashMap<>();
        Set<String> seenItemIds = new HashSet<>();

        for (JsonElement element : refArray) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Each entry in 'restaurants' must be a JSON object.");
            }
            JsonObject refObj = element.getAsJsonObject();
            String id = JsonFieldReader.requireString(refObj, "id");
            String key = JsonFieldReader.normalizeKey(id);

            if (loaded.containsKey(key)) {
                throw new DataAccessException("Duplicate restaurant id: '" + id + "'.");
            }

            JsonArray storedMenu = savedMenusById.get(key);
            Restaurant restaurant = mapper.fromJson(refObj, storedMenu);

            for (MenuItem item : restaurant.menu()) {
                String itemKey = JsonFieldReader.normalizeKey(item.id());
                if (!seenItemIds.add(itemKey)) {
                    throw new DataAccessException("Duplicate menu item id across restaurants: '" + item.id() + "'.");
                }
            }
            loaded.put(key, restaurant);
        }

        for (String savedId : savedMenusById.keySet()) {
            if (!loaded.containsKey(savedId)) {
                throw new DataAccessException("Saved menu refers to unknown restaurant id: '" + savedId + "'.");
            }
        }

        // Commit only after every entry is valid (BR-18: no partial data).
        this.restaurantsById = loaded;
        this.modifiedRestaurantIds = new LinkedHashSet<>(savedMenusById.keySet());
    }

    @Override
    public Restaurant findById(String restaurantId) {
        if (restaurantId == null) {
            return null;
        }
        return restaurantsById.get(JsonFieldReader.normalizeKey(restaurantId));
    }

    @Override
    public Restaurant findByItemId(String itemId) {
        if (itemId == null) {
            return null;
        }
        for (Restaurant restaurant : restaurantsById.values()) {
            if (restaurant.findItem(itemId) != null) {
                return restaurant;
            }
        }
        return null;
    }

    @Override
    public List<Restaurant> findAll() {
        return List.copyOf(new ArrayList<>(restaurantsById.values()));
    }

    @Override
    public void save(Restaurant restaurant) {
        if (restaurant == null) {
            throw new DataAccessException("Restaurant must not be null.");
        }
        String key = JsonFieldReader.normalizeKey(restaurant.id());
        restaurantsById.put(key, restaurant);
        modifiedRestaurantIds.add(key);
        writeMenus();
    }

    private Map<String, JsonArray> readSavedMenus() {
        Map<String, JsonArray> result = new LinkedHashMap<>();
        JsonObject stateRoot = store.readOptional(menuStateFile);
        if (stateRoot == null) {
            return result;
        }

        JsonArray menusArray = JsonFieldReader.requireArray(stateRoot, "menus");
        for (JsonElement element : menusArray) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Each entry in 'menus' must be a JSON object.");
            }
            JsonObject menuEntry = element.getAsJsonObject();
            String restaurantId = JsonFieldReader.requireString(menuEntry, "restaurantId");
            String key = JsonFieldReader.normalizeKey(restaurantId);
            if (result.containsKey(key)) {
                throw new DataAccessException("Duplicate saved menu for restaurant '" + restaurantId + "'.");
            }
            JsonArray items = JsonFieldReader.requireArray(menuEntry, "items");
            result.put(key, items);
        }
        return result;
    }

    private void writeMenus() {
        JsonArray menusArray = new JsonArray();
        for (String key : modifiedRestaurantIds) {
            Restaurant restaurant = restaurantsById.get(key);
            if (restaurant != null) {
                JsonObject entry = new JsonObject();
                entry.addProperty("restaurantId", restaurant.id());
                entry.add("items", mapper.menuToJson(restaurant));
                menusArray.add(entry);
            }
        }
        JsonObject root = new JsonObject();
        root.add("menus", menusArray);
        store.writeAtomically(menuStateFile, root);
    }
}
