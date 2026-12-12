package foodflow.dal;

import com.google.gson.JsonObject;
import foodflow.domain.Customer;
import foodflow.domain.DeliveryAddress;

/**
 * Explicit field-by-field JSON mapper for {@link Customer} (F17, BR-18).
 *
 * <p>SOLID — SRP: maps Customer fields to and from {@link JsonObject} without touching files.
 */
public class CustomerJsonMapper {

    // SOLID SRP: maps Customer fields explicitly without reflection serialization.

    /** Creates a customer JSON mapper. */
    public CustomerJsonMapper() {
    }

    /** Converts a {@link Customer} into an explicit {@link JsonObject}. */
    public JsonObject toJson(Customer customer) {
        if (customer == null) {
            throw new DataAccessException("Customer must not be null.");
        }
        JsonObject json = new JsonObject();
        json.addProperty("name", customer.name());
        json.addProperty("email", customer.email());
        json.addProperty("district", customer.address().district());
        json.addProperty("street", customer.address().street());
        return json;
    }

    /** Builds a validated {@link Customer} from a {@link JsonObject}. */
    public Customer fromJson(JsonObject json) {
        String name = JsonFieldReader.requireString(json, "name");
        String email = JsonFieldReader.requireString(json, "email");
        String district = JsonFieldReader.requireString(json, "district");
        String street = JsonFieldReader.requireString(json, "street");

        try {
            DeliveryAddress address = new DeliveryAddress(district, street);
            return new Customer(name, email, address);
        } catch (IllegalArgumentException e) {
            throw new DataAccessException("Invalid customer '" + email + "': " + e.getMessage(), e);
        }
    }
}
