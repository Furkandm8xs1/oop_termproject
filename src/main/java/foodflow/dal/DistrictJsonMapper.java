package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import foodflow.domain.model.District;
import foodflow.domain.model.DistrictDistance;

import java.util.ArrayList;
import java.util.List;

/**
 * Explicit field-by-field JSON mapper for {@code data/districts.json} (BR-12, BR-15, BR-18).
 *
 * <p>SOLID — SRP: parses district names, {@code sameDistrictKm}, and road distances without touching files.
 */
public class DistrictJsonMapper {

    // SOLID SRP: maps districts.json fields explicitly using JsonFieldReader.

    /** Creates a district JSON mapper. */
    public DistrictJsonMapper() {
    }

    /** Reads the {@code sameDistrictKm} value from the root object. */
    public double sameDistrictKmFromJson(JsonObject root) {
        double km = JsonFieldReader.requireDouble(root, "sameDistrictKm");
        if (km <= 0.0) {
            throw new DataAccessException("Field 'sameDistrictKm' must be positive.");
        }
        return km;
    }

    /** Reads all {@link District} entries from the {@code districts} array. */
    public List<District> districtsFromJson(JsonObject root) {
        JsonArray names = JsonFieldReader.requireArray(root, "districts");
        List<District> result = new ArrayList<>();
        for (JsonElement element : names) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                throw new DataAccessException("Each entry in 'districts' must be a string.");
            }
            String name = element.getAsString();
            try {
                result.add(new District(name, "İstanbul"));
            } catch (IllegalArgumentException e) {
                throw new DataAccessException("Invalid district '" + name + "': " + e.getMessage(), e);
            }
        }
        return result;
    }

    /** Reads all symmetric {@link DistrictDistance} pairs from the {@code distances} array. */
    public List<DistrictDistance> distancesFromJson(JsonObject root) {
        JsonArray array = JsonFieldReader.requireArray(root, "distances");
        List<DistrictDistance> result = new ArrayList<>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Each entry in 'distances' must be a JSON object.");
            }
            JsonObject obj = element.getAsJsonObject();
            String from = JsonFieldReader.requireString(obj, "a");
            String to = JsonFieldReader.requireString(obj, "b");
            double km = JsonFieldReader.requireDouble(obj, "km");
            if (km <= 0.0) {
                throw new DataAccessException("Distance between '" + from + "' and '" + to + "' must be positive.");
            }
            try {
                result.add(new DistrictDistance(from, to, km));
            } catch (IllegalArgumentException e) {
                throw new DataAccessException("Invalid distance entry: " + e.getMessage(), e);
            }
        }
        return result;
    }
}
