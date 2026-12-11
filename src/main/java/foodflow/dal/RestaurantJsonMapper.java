package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OpeningHours;
import foodflow.domain.model.Restaurant;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Explicit field-by-field JSON mapper for {@link Restaurant}, {@link OpeningHours}, and {@link MenuItem}.
 *
 * <p>SOLID — SRP: translates between JSON trees and domain objects without touching files.
 * Ignores legacy {@code deliveryFee} in {@code restaurants.json} (BR-12) and overlays
 * modified menus from {@code data/state/menus.json} when present (F8, BR-18).
 */
public class RestaurantJsonMapper {

    // SOLID SRP: maps Restaurant fields explicitly without reflection serialization.

    /** Creates a restaurant JSON mapper. */
    public RestaurantJsonMapper() {
    }

    /**
     * Builds a {@link Restaurant} from its reference JSON object and an optional saved menu array.
     *
     * @param reference  restaurant object from {@code data/restaurants.json}
     * @param storedMenu menu array from {@code data/state/menus.json}, or {@code null} if not modified
     */
    public Restaurant fromJson(JsonObject reference, JsonArray storedMenu) {
        String id = JsonFieldReader.requireString(reference, "id");
        String name = JsonFieldReader.requireString(reference, "name");
        String cuisine = JsonFieldReader.requireString(reference, "cuisine");
        String district = JsonFieldReader.requireString(reference, "district");
        BigDecimal minimumBasket = JsonFieldReader.requireDecimal(reference, "minimumBasket");
        String ownerPin = JsonFieldReader.requireString(reference, "ownerPin");

        JsonObject hoursJson = JsonFieldReader.requireObject(reference, "openingHours");
        Map<DayOfWeek, OpeningHours> openingHours = openingHoursFromJson(hoursJson);

        JsonArray menuArray;
        if (storedMenu != null) {
            menuArray = storedMenu;
        } else {
            menuArray = JsonFieldReader.requireArray(reference, "menu");
        }

        List<MenuItem> items = new ArrayList<>();
        for (JsonElement element : menuArray) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Menu item in restaurant '" + id + "' must be a JSON object.");
            }
            items.add(menuItemFromJson(element.getAsJsonObject()));
        }

        try {
            return new Restaurant(id, name, cuisine, district, minimumBasket, ownerPin, openingHours, items);
        } catch (IllegalArgumentException e) {
            throw new DataAccessException("Invalid restaurant '" + id + "': " + e.getMessage(), e);
        }
    }

    /** Converts a restaurant's current menu into an explicit {@link JsonArray}. */
    public JsonArray menuToJson(Restaurant restaurant) {
        if (restaurant == null) {
            throw new DataAccessException("Restaurant must not be null.");
        }
        JsonArray array = new JsonArray();
        for (MenuItem item : restaurant.menu()) {
            array.add(menuItemToJson(item));
        }
        return array;
    }

    private JsonObject menuItemToJson(MenuItem item) {
        JsonObject json = new JsonObject();
        json.addProperty("id", item.id());
        json.addProperty("name", item.name());
        json.addProperty("category", item.category());
        json.addProperty("price", item.price().toPlainString());
        json.addProperty("available", item.isAvailable());
        return json;
    }

    private MenuItem menuItemFromJson(JsonObject json) {
        String id = JsonFieldReader.requireString(json, "id");
        String name = JsonFieldReader.requireString(json, "name");
        String category = JsonFieldReader.requireString(json, "category");
        BigDecimal price = JsonFieldReader.requireDecimal(json, "price");
        boolean available = JsonFieldReader.requireBoolean(json, "available");

        try {
            return new MenuItem(id, name, category, price, available);
        } catch (IllegalArgumentException e) {
            throw new DataAccessException("Invalid menu item '" + id + "': " + e.getMessage(), e);
        }
    }

    private Map<DayOfWeek, OpeningHours> openingHoursFromJson(JsonObject json) {
        Map<DayOfWeek, OpeningHours> hoursMap = new LinkedHashMap<>();
        for (String dayKey : json.keySet()) {
            String dayText = dayKey.trim().toUpperCase(Locale.ROOT);
            DayOfWeek day;
            try {
                day = DayOfWeek.valueOf(dayText);
            } catch (IllegalArgumentException e) {
                throw new DataAccessException("Unknown day in openingHours: '" + dayKey + "'.", e);
            }

            String interval = JsonFieldReader.requireString(json, dayKey);
            try {
                hoursMap.put(day, OpeningHours.parse(day, interval));
            } catch (IllegalArgumentException e) {
                throw new DataAccessException("Invalid openingHours for " + day + ": " + e.getMessage(), e);
            }
        }
        return hoursMap;
    }
}
