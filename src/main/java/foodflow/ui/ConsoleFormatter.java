package foodflow.ui;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

import foodflow.domain.Cart;
import foodflow.domain.CartLine;
import foodflow.domain.Customer;
import foodflow.domain.MenuItem;
import foodflow.domain.Order;
import foodflow.domain.OrderLine;
import foodflow.domain.Restaurant;
import foodflow.domain.controllers.CartSummary;
import foodflow.domain.controllers.RestaurantSummary;
import foodflow.domain.model.Courier;

/**
 * Turns domain objects into console text. It only formats, it calculates nothing
 * (amounts come from the domain, BR-5) and prints nothing (the caller decides where text goes).
 */
public final class ConsoleFormatter {

    private static final String NL = System.lineSeparator();

    /** Every amount is shown with two decimals and TL. */
    public String money(BigDecimal amount) {
        return String.format(Locale.ROOT, "%.2f TL", amount);
    }

    /**
     * Restaurant list for Browse Restaurants (F2, F3): ID, name, cuisine, district, minimum basket
     * (BR-11) and whether it is open now (BR-10). Open/closed is decided by the controller; this
     * method only prints it.
     */
    public String restaurantList(List<RestaurantSummary> restaurants) {
        if (restaurants.isEmpty()) {
            return "  No restaurants match your search. Try another cuisine or district.";
        }
        StringJoiner out = new StringJoiner(NL);
        for (RestaurantSummary r : restaurants) {
            String minimumText = money(r.minimumBasket());
            String state = "CLOSED";
            if (r.open()) {
                state = "OPEN";
            }
            String row = String.format(Locale.ROOT, "  %-4s %-22s %-11s %-11s min %12s  %s",
                    r.id(), r.name(), r.cuisine(), r.district(), minimumText, state);
            out.add(row);
        }
        return out.toString();
    }

    /**
     * Menu for View Menu (F4): items grouped by category in menu order; items the owner marked
     * unavailable stay visible but are tagged so the customer knows they cannot be added (BR-17).
     */
    public String menu(foodflow.domain.model.Restaurant restaurant) {
        StringJoiner out = new StringJoiner(NL);
        out.add("  " + restaurant.name() + " (" + restaurant.cuisine() + ", " + restaurant.district()
                + ")  minimum basket " + money(restaurant.minimumBasket()));
        Map<String, List<foodflow.domain.model.MenuItem>> groups = restaurant.menuByCategory();
        for (Map.Entry<String, List<foodflow.domain.model.MenuItem>> group : groups.entrySet()) {
            out.add("  " + group.getKey());
            for (foodflow.domain.model.MenuItem item : group.getValue()) {
                String tag = "";
                if (!item.isAvailable()) {
                    tag = "  (unavailable)";
                }
                String row = String.format(Locale.ROOT, "    %-8s %-24s %12s%s",
                        item.id(), item.name(), money(item.price()), tag);
                out.add(row);
            }
        }
        return out.toString();
    }

    /**
     * Iteration 1 restaurant list (flat delivery fee per restaurant). Kept only while ConsoleUI still
     * uses the Iteration 1 catalog; removed when ConsoleUI switches to CustomerController.
     */
    public String legacyRestaurantList(List<Restaurant> restaurants) {
        if (restaurants.isEmpty()) {
            return "  No restaurants match your search. Try another cuisine or district.";
        }
        StringJoiner out = new StringJoiner(NL);
        for (Restaurant r : restaurants) {
            String feeText = money(r.deliveryFee());
            String row = String.format(Locale.ROOT, "  %-4s %-22s %-11s %-11s delivery %s",
                    r.id(), r.name(), r.cuisine(), r.district(), feeText);
            out.add(row);
        }
        return out.toString();
    }

    public String menu(Restaurant restaurant) {
        StringJoiner out = new StringJoiner(NL);
        String header = "  " + restaurant.name() + " (" + restaurant.cuisine() + ", " + restaurant.district() + ")";
        out.add(header);

        Map<String, List<MenuItem>> groups = restaurant.menuByCategory();
        for (Map.Entry<String, List<MenuItem>> group : groups.entrySet()) {
            out.add("  " + group.getKey());
            for (MenuItem item : group.getValue()) {
                String priceText = money(item.price());
                String row = String.format(Locale.ROOT, "    %-8s %-24s %12s",
                        item.id(), item.name(), priceText);
                out.add(row);
            }
        }
        return out.toString();
    }

    /**
     * Cart view for Manage Cart (F5, F6): one row per line, then subtotal, delivery fee and total.
     * All amounts come from the controller (BR-5, BR-12); this method only prints them.
     */
    public String cart(CartSummary cart) {
        if (cart.isEmpty()) {
            return "  Your cart is empty.";
        }
        StringJoiner out = new StringJoiner(NL);
        out.add("  Cart from " + cart.restaurantName());
        for (foodflow.domain.model.CartLine line : cart.lines()) {
            foodflow.domain.model.MenuItem item = line.item();
            String row = String.format(Locale.ROOT, "    %-8s %2d x %-20s %12s",
                    item.id(), line.quantity(), item.name(), money(line.lineTotal()));
            out.add(row);
        }
        out.add(amountRow("Subtotal", cart.subtotal()));
        out.add(amountRow("Delivery fee", cart.deliveryFee()));
        out.add(amountRow("Total", cart.total()));
        return out.toString();
    }

    public String cart(Cart cart) {
        if (cart.isEmpty()) {
            return "  Your cart is empty.";
        }
        StringJoiner out = new StringJoiner(NL);
        Restaurant restaurant = cart.restaurant();
        if (restaurant != null) {
            out.add("  Cart from " + restaurant.name());
        }
        for (CartLine line : cart.lines()) {
            MenuItem item = line.item();
            String lineTotalText = money(line.lineTotal());
            String row = String.format(Locale.ROOT, "    %-8s %2d x %-20s %12s",
                    item.id(), line.quantity(), item.name(), lineTotalText);
            out.add(row);
        }
        out.add(amountRow("Subtotal", cart.subtotal()));
        out.add(amountRow("Delivery fee", cart.deliveryFee()));
        out.add(amountRow("Total", cart.total()));
        return out.toString();
    }

    public String receipt(Order order) {
        StringJoiner out = new StringJoiner(NL);
        Customer customer = order.customer();
        out.add("  ---------------- RECEIPT ----------------");
        out.add("  Order #" + order.number() + "  status: " + order.status());
        out.add("  Restaurant: " + order.restaurantName());
        out.add("  Customer:   " + customer.name() + " <" + customer.email() + ">");
        out.add("  Deliver to: " + order.deliveryAddress());
        if (order.prepMinutes() != null) {
            out.add("  Prep time:  " + order.prepMinutes() + " min");
        }
        if (order.assignedCourierId() != null) {
            out.add("  Courier:    " + order.assignedCourierId());
        }
        if (order.rejectionReason() != null) {
            out.add("  Rejected:   " + order.rejectionReason());
        }
        for (OrderLine line : order.lines()) {
            String unitPriceText = money(line.unitPrice());
            String lineTotalText = money(line.lineTotal());
            String row = String.format(Locale.ROOT, "    %2d x %-20s %10s %12s",
                    line.quantity(), line.itemName(), unitPriceText, lineTotalText);
            out.add(row);
        }
        out.add(amountRow("Subtotal", order.subtotal()));
        out.add(amountRow("Delivery fee", order.deliveryFee()));
        out.add(amountRow("Total", order.total()));
        out.add("  Payment: cash on delivery");
        out.add("  -----------------------------------------");
        return out.toString();
    }

    public String orderPlaced(Order order) {
        String totalText = money(order.total());
        String feeText = money(order.deliveryFee());
        return "Order #" + order.number() + " placed: " + totalText
                + " (incl. delivery " + feeText + "), cash on delivery.";
    }

    public String orderHistory(List<Order> orders) {
        if (orders.isEmpty()) {
            return "  You have not placed any orders in this session.";
        }
        StringJoiner out = new StringJoiner(NL);
        for (Order order : orders) {
            String totalText = money(order.total());
            String extra = order.assignedCourierId() != null ? " [courier: " + order.assignedCourierId() + "]" : "";
            String row = String.format(Locale.ROOT, "  #%d  %-22s %-10s %12s%s",
                    order.number(), order.restaurantName(), order.status(), totalText, extra);
            out.add(row);
        }
        return out.toString();
    }

    public String courierList(List<Courier> couriers) {
        if (couriers.isEmpty()) {
            return "  No couriers registered.";
        }
        StringJoiner out = new StringJoiner(NL);
        for (Courier c : couriers) {
            String state = c.isAvailable()
                    ? "AVAILABLE"
                    : (c.activeOrderNumber() != null ? "BUSY (order #" + c.activeOrderNumber() + ")" : "OFFLINE");
            out.add(String.format(Locale.ROOT, "  %-4s %-18s %-12s %s",
                    c.id(), c.name(), c.currentDistrict(), state));
        }
        return out.toString();
    }

    private String amountRow(String label, BigDecimal amount) {
        String amountText = money(amount);
        return String.format(Locale.ROOT, "  %-37s %12s", label + ":", amountText);
    }
}
