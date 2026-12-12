package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Helper class for reading typed fields from a {@link JsonObject} and reporting
 * missing or wrongly typed fields as {@link DataAccessException} (BR-18).
 *
 * <p>GRASP — High Cohesion &amp; Pure Fabrication: one stateless place for all
 * damaged-field checks across the DAL mappers.
 */
public final class JsonFieldReader {

    // GRASP High Cohesion & Pure Fabrication: keeps damaged-state validation consistent in one class.

    private JsonFieldReader() {
    }

    /** Reads a required non-blank string field. */
    public static String requireString(JsonObject json, String field) {
        JsonPrimitive primitive = getRequiredPrimitive(json, field);
        if (!primitive.isString()) {
            throw new DataAccessException("Field '" + field + "' must be a string.");
        }
        String text = primitive.getAsString();
        if (text.isBlank()) {
            throw new DataAccessException("Field '" + field + "' must not be blank.");
        }
        return text;
    }

    /** Reads a required BigDecimal field stored as a number or decimal string. */
    public static BigDecimal requireDecimal(JsonObject json, String field) {
        JsonPrimitive primitive = getRequiredPrimitive(json, field);
        if (!primitive.isNumber() && !primitive.isString()) {
            throw new DataAccessException("Field '" + field + "' must be a decimal value.");
        }
        try {
            return new BigDecimal(primitive.getAsString().trim());
        } catch (NumberFormatException e) {
            throw new DataAccessException("Field '" + field + "' is not a valid decimal.", e);
        }
    }

    /** Reads a required integer field. */
    public static int requireInt(JsonObject json, String field) {
        JsonPrimitive primitive = getRequiredPrimitive(json, field);
        if (!primitive.isNumber()) {
            throw new DataAccessException("Field '" + field + "' must be an integer.");
        }
        try {
            return new BigDecimal(primitive.getAsString()).intValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new DataAccessException("Field '" + field + "' is not a valid integer.", e);
        }
    }

    /** Reads a required boolean field. */
    public static boolean requireBoolean(JsonObject json, String field) {
        JsonPrimitive primitive = getRequiredPrimitive(json, field);
        if (!primitive.isBoolean()) {
            throw new DataAccessException("Field '" + field + "' must be a boolean.");
        }
        return primitive.getAsBoolean();
    }

    /** Reads a required JSON array field. */
    public static JsonArray requireArray(JsonObject json, String field) {
        JsonElement element = getRequiredElement(json, field);
        if (!element.isJsonArray()) {
            throw new DataAccessException("Field '" + field + "' must be a JSON array.");
        }
        return element.getAsJsonArray();
    }

    /** Reads a required JSON object field. */
    public static JsonObject requireObject(JsonObject json, String field) {
        JsonElement element = getRequiredElement(json, field);
        if (!element.isJsonObject()) {
            throw new DataAccessException("Field '" + field + "' must be a JSON object.");
        }
        return element.getAsJsonObject();
    }

    /** Reads an optional string field; returns {@code null} if missing or JSON null. */
    public static String optionalString(JsonObject json, String field) {
        if (json == null || !json.has(field)) {
            return null;
        }
        JsonElement element = json.get(field);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw new DataAccessException("Field '" + field + "' must be a string or null.");
        }
        return element.getAsString();
    }

    /** Reads an optional integer field; returns {@code null} if missing or JSON null. */
    public static Integer optionalInteger(JsonObject json, String field) {
        if (json == null || !json.has(field)) {
            return null;
        }
        JsonElement element = json.get(field);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new DataAccessException("Field '" + field + "' must be an integer or null.");
        }
        try {
            return new BigDecimal(element.getAsString()).intValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new DataAccessException("Field '" + field + "' is not a valid integer.", e);
        }
    }

    /** Reads a required double field (used for road distances in districts.json). */
    static double requireDouble(JsonObject json, String field) {
        JsonPrimitive primitive = getRequiredPrimitive(json, field);
        if (!primitive.isNumber()) {
            throw new DataAccessException("Field '" + field + "' must be a number.");
        }
        double value = primitive.getAsDouble();
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new DataAccessException("Field '" + field + "' must be a finite number.");
        }
        return value;
    }

    /** Normalizes IDs and names for case- and Turkish-character-insensitive lookup in DAL repositories. */
    static String normalizeKey(String text) {
        if (text == null) {
            return "";
        }
        String result = text.trim()
                .replace('İ', 'i')
                .replace('I', 'i')
                .replace('ı', 'i')
                .toLowerCase(Locale.ROOT);
        result = result.replace('ş', 's')
                .replace('ğ', 'g')
                .replace('ü', 'u')
                .replace('ö', 'o')
                .replace('ç', 'c');
        return result;
    }

    private static JsonElement getRequiredElement(JsonObject json, String field) {
        if (json == null || !json.has(field) || json.get(field).isJsonNull()) {
            throw new DataAccessException("Missing required field '" + field + "'.");
        }
        return json.get(field);
    }

    private static JsonPrimitive getRequiredPrimitive(JsonObject json, String field) {
        JsonElement element = getRequiredElement(json, field);
        if (!element.isJsonPrimitive()) {
            throw new DataAccessException("Field '" + field + "' has invalid type.");
        }
        return element.getAsJsonPrimitive();
    }
}
