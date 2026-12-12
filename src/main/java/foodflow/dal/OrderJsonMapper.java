package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import foodflow.domain.Customer;
import foodflow.domain.Order;
import foodflow.domain.OrderStatus;
import foodflow.domain.model.OrderLine;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Explicit field-by-field JSON mapper for {@link Order} and {@link OrderLine} (F17, BR-7, BR-12, BR-17, BR-18).
 *
 * <p>SOLID — SRP: writes money as exact decimal strings (e.g. {@code "29.00"}) and rebuilds orders via
 * {@link Order#reconstitute} without recalculating prices or fees.
 */
public class OrderJsonMapper {

    // SOLID SRP: explicit field-by-field serialization; never uses gson.toJson(order).

    /** Creates an order JSON mapper. */
    public OrderJsonMapper() {
    }

    /** Converts an {@link Order} into an explicit {@link JsonObject}. */
    public JsonObject toJson(Order order) {
        if (order == null) {
            throw new DataAccessException("Order must not be null.");
        }
        JsonObject json = new JsonObject();
        json.addProperty("number", order.number());
        json.addProperty("status", order.status().name());
        json.addProperty("customerEmail", order.customer().email());
        json.addProperty("restaurantId", order.restaurantId());
        json.addProperty("restaurantName", order.restaurantName());
        json.addProperty("restaurantDistrict", order.restaurantDistrict());

        JsonArray linesArray = new JsonArray();
        for (OrderLine line : order.lines()) {
            linesArray.add(lineToJson(line));
        }
        json.add("lines", linesArray);

        json.addProperty("subtotal", order.subtotal().toPlainString());
        json.addProperty("deliveryFee", order.deliveryFee().toPlainString());
        json.addProperty("total", order.total().toPlainString());

        if (order.prepMinutes() != null) {
            json.addProperty("preparationMinutes", order.prepMinutes());
        } else {
            json.add("preparationMinutes", JsonNull.INSTANCE);
        }
        if (order.rejectionReason() != null) {
            json.addProperty("rejectionReason", order.rejectionReason());
        } else {
            json.add("rejectionReason", JsonNull.INSTANCE);
        }
        if (order.assignedCourierId() != null) {
            json.addProperty("assignedCourierId", order.assignedCourierId());
        } else {
            json.add("assignedCourierId", JsonNull.INSTANCE);
        }
        return json;
    }

    /** Reads the {@code customerEmail} reference field from a stored order JSON object. */
    public String customerEmailOf(JsonObject json) {
        return JsonFieldReader.requireString(json, "customerEmail");
    }

    /** Rebuilds an {@link Order} from JSON using the already-resolved {@link Customer}. */
    public Order fromJson(JsonObject json, Customer customer) {
        if (customer == null) {
            throw new DataAccessException("Resolved customer is required to restore an order.");
        }
        int number = JsonFieldReader.requireInt(json, "number");
        String statusText = JsonFieldReader.requireString(json, "status");
        OrderStatus status;
        try {
            status = OrderStatus.valueOf(statusText);
        } catch (IllegalArgumentException e) {
            throw new DataAccessException("Order #" + number + " has unknown status '" + statusText + "'.", e);
        }

        String restaurantId = JsonFieldReader.requireString(json, "restaurantId");
        String restaurantName = JsonFieldReader.requireString(json, "restaurantName");
        String restaurantDistrict = JsonFieldReader.requireString(json, "restaurantDistrict");

        JsonArray linesArray = JsonFieldReader.requireArray(json, "lines");
        List<OrderLine> lines = new ArrayList<>();
        for (JsonElement element : linesArray) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Order #" + number + " has a non-object line entry.");
            }
            lines.add(lineFromJson(element.getAsJsonObject()));
        }
        if (lines.isEmpty()) {
            throw new DataAccessException("Order #" + number + " must have at least one line.");
        }

        BigDecimal subtotal = JsonFieldReader.requireDecimal(json, "subtotal");
        BigDecimal deliveryFee = JsonFieldReader.requireDecimal(json, "deliveryFee");
        BigDecimal total = JsonFieldReader.requireDecimal(json, "total");
        if (subtotal.signum() <= 0 || deliveryFee.signum() < 0 || total.signum() <= 0) {
            throw new DataAccessException("Order #" + number + " has invalid negative or zero money amounts.");
        }

        Integer preparationMinutes = JsonFieldReader.optionalInteger(json, "preparationMinutes");
        String rejectionReason = JsonFieldReader.optionalString(json, "rejectionReason");
        String assignedCourierId = JsonFieldReader.optionalString(json, "assignedCourierId");

        try {
            return Order.reconstitute(
                    number,
                    status,
                    customer,
                    restaurantId,
                    restaurantName,
                    restaurantDistrict,
                    lines,
                    subtotal,
                    deliveryFee,
                    total,
                    preparationMinutes,
                    rejectionReason,
                    assignedCourierId);
        } catch (IllegalArgumentException e) {
            throw new DataAccessException("Invalid order #" + number + ": " + e.getMessage(), e);
        }
    }

    private JsonObject lineToJson(OrderLine line) {
        JsonObject json = new JsonObject();
        json.addProperty("itemId", line.itemId());
        json.addProperty("itemName", line.itemName());
        json.addProperty("unitPrice", line.unitPrice().toPlainString());
        json.addProperty("quantity", line.quantity());
        json.addProperty("lineTotal", line.lineTotal().toPlainString());
        return json;
    }

    private OrderLine lineFromJson(JsonObject json) {
        String itemId = JsonFieldReader.requireString(json, "itemId");
        String itemName = JsonFieldReader.requireString(json, "itemName");
        BigDecimal unitPrice = JsonFieldReader.requireDecimal(json, "unitPrice");
        int quantity = JsonFieldReader.requireInt(json, "quantity");
        BigDecimal lineTotal = JsonFieldReader.requireDecimal(json, "lineTotal");
        if (unitPrice.signum() <= 0 || quantity <= 0 || lineTotal.signum() <= 0) {
            throw new DataAccessException("Invalid order line '" + itemId + "': price and quantity must be positive.");
        }
        return new OrderLine(itemId, itemName, unitPrice, quantity, lineTotal);
    }
}
