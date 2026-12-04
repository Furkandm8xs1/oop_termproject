package foodflow.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The customer's shopping cart.
 * BR-2: items from one restaurant only. BR-3: one line per item.
 * BR-5: the only place that calculates subtotal, delivery fee and total.
 */
public final class Cart {

    private Restaurant restaurant;
    private final Map<String, CartLine> lines = new LinkedHashMap<>();

    public void addItem(Restaurant fromRestaurant, MenuItem item, int quantity) {
        if (fromRestaurant == null || item == null) {
            throw new IllegalArgumentException("Restaurant and item are required.");
        }
        if (!fromRestaurant.hasItem(item)) {
            throw new IllegalArgumentException("'" + item.name() + "' is not on the menu of " + fromRestaurant.name() + ".");
        }
        CartLine.requireValidQuantity(quantity);
        if (restaurant != null && !restaurant.equals(fromRestaurant)) {
            throw new IllegalStateException("Your cart has items from " + restaurant.name()
                    + ". Empty the cart first to order from " + fromRestaurant.name() + ".");
        }
        CartLine existing = lines.get(item.id());
        if (existing != null) {
            int updatedQuantity = existing.quantity() + quantity;
            existing.changeQuantity(updatedQuantity);
        } else {
            CartLine newLine = new CartLine(item, quantity);
            lines.put(item.id(), newLine);
        }
        restaurant = fromRestaurant;
    }

    public void changeQuantity(String itemId, int newQuantity) {
        CartLine line = findLine(itemId);
        line.changeQuantity(newQuantity);
    }

    public void removeItem(String itemId) {
        CartLine line = findLine(itemId);
        String key = line.item().id();
        lines.remove(key);
        if (lines.isEmpty()) {
            restaurant = null;
        }
    }

    public void clear() {
        lines.clear();
        restaurant = null;
    }

    private CartLine findLine(String itemId) {
        String wanted = Texts.normalize(itemId);
        for (CartLine line : lines.values()) {
            String currentId = Texts.normalize(line.item().id());
            if (currentId.equals(wanted)) {
                return line;
            }
        }
        throw new IllegalArgumentException("Item " + itemId + " is not in your cart.");
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public Restaurant restaurant() {
        return restaurant;
    }

    public List<CartLine> lines() {
        List<CartLine> copy = new ArrayList<>(lines.values());
        return List.copyOf(copy);
    }

    public BigDecimal subtotal() {
        BigDecimal sum = BigDecimal.ZERO;
        for (CartLine line : lines.values()) {
            BigDecimal lineAmount = line.lineTotal();
            sum = sum.add(lineAmount);
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal deliveryFee() {
        if (restaurant == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return restaurant.deliveryFee();
    }

    /** BR-5: subtotal plus the restaurant's delivery fee. */
    public BigDecimal total() {
        BigDecimal currentSubtotal = subtotal();
        BigDecimal currentDeliveryFee = deliveryFee();
        BigDecimal sum = currentSubtotal.add(currentDeliveryFee);
        return sum.setScale(2, RoundingMode.HALF_UP);
    }
}
