package foodflow.dal;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import foodflow.domain.model.Courier;

/**
 * Explicit field-by-field JSON mapper for {@link Courier} combining reference data and runtime state (F17, BR-18).
 *
 * <p>SOLID — SRP: reads immutable courier info from {@code data/couriers.json} and overlays
 * mutable runtime state from {@code data/state/couriers.json} without touching files.
 */
public class CourierJsonMapper {

    // SOLID SRP: explicit field-by-field mapping for Courier reference and state files.

    /** Creates a courier JSON mapper. */
    public CourierJsonMapper() {
    }

    /**
     * Builds a {@link Courier} from its reference JSON entry and an optional saved state object.
     *
     * @param reference   courier object from {@code data/couriers.json}
     * @param storedState state object from {@code data/state/couriers.json}, or {@code null} on first start
     */
    public Courier fromJson(JsonObject reference, JsonObject storedState) {
        String id = JsonFieldReader.requireString(reference, "id");
        String name = JsonFieldReader.requireString(reference, "name");
        String startDistrict = JsonFieldReader.requireString(reference, "district");
        String pinOrEmail = JsonFieldReader.optionalString(reference, "pin");
        if (pinOrEmail == null || pinOrEmail.isBlank()) {
            pinOrEmail = JsonFieldReader.requireString(reference, "email");
        }

        try {
            if (storedState == null) {
                Courier courier = new Courier(id, name, pinOrEmail, startDistrict);
                // First start: all couriers begin offline (Brief Section 4).
                courier.setAvailable(false);
                return courier;
            }

            boolean online = JsonFieldReader.requireBoolean(storedState, "online");
            String currentDistrict = JsonFieldReader.requireString(storedState, "currentDistrict");
            Integer activeOrderNumber = JsonFieldReader.optionalInteger(storedState, "activeOrderNumber");

            Courier courier = new Courier(id, name, pinOrEmail, currentDistrict);
            if (activeOrderNumber != null) {
                courier.assignOrder(activeOrderNumber);
            } else {
                courier.setAvailable(online);
            }
            return courier;
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new DataAccessException("Invalid courier '" + id + "': " + e.getMessage(), e);
        }
    }

    /** Converts a courier's mutable runtime state into an explicit {@link JsonObject}. */
    public JsonObject stateToJson(Courier courier) {
        if (courier == null) {
            throw new DataAccessException("Courier must not be null.");
        }
        JsonObject json = new JsonObject();
        json.addProperty("id", courier.id());
        json.addProperty("online", courier.isAvailable() || courier.activeOrderNumber() != null);
        json.addProperty("currentDistrict", courier.currentDistrict());
        if (courier.activeOrderNumber() != null) {
            json.addProperty("activeOrderNumber", courier.activeOrderNumber());
        } else {
            json.add("activeOrderNumber", JsonNull.INSTANCE);
        }
        return json;
    }
}
