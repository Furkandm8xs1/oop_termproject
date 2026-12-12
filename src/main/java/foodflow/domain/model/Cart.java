package foodflow.domain.model;

import foodflow.domain.Texts;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Customer shopping cart enforcing single-restaurant, availability, open-hours, and minimum-basket rules. */
public final class Cart {

    // GRASP Information Expert, Creator & High Cohesion: Cart creates CartLines and validates BR-1..3, BR-5, BR-10, BR-11, BR-17.
    private Restaurant restaurant;
    private final Map<String, CartLine> lines = new LinkedHashMap<>();

    /** Creates an empty shopping cart. */
    public Cart() {
    }

    /** Adds an available item from an open restaurant; refuses atomically if any rule fails (BR-1..3, BR-10, BR-17). */
    public void addItem(Restaurant fromRestaurant, MenuItem item, int quantity, Clock clock) {
        if (fromRestaurant == null || item == null) {
            throw new IllegalArgumentException("Restaurant and menu item are required.");
        }
        if (clock == null) {
            throw new IllegalArgumentException("Clock is required.");
        }
        if (!fromRestaurant.hasItem(item)) {
            throw new IllegalArgumentException("'" + item.name() + "' is not on the menu of " + fromRestaurant.name() + ".");
        }
        CartLine.requireValidQuantity(quantity);

        if (restaurant != null && !restaurant.equals(fromRestaurant)) {
            throw new IllegalStateException("Your cart has items from " + restaurant.name()
                    + ". Empty the cart first to order from " + fromRestaurant.name() + ".");
        }
        if (!fromRestaurant.isOpenAt(clock)) {
            throw new IllegalStateException(fromRestaurant.name() + " is currently closed and cannot accept cart items.");
        }
        if (!item.isAvailable()) {
            throw new IllegalStateException("'" + item.name() + "' is currently unavailable and cannot be added to the cart.");
        }

        String key = Texts.normalize(item.id());
        CartLine existing = lines.get(key);
        if (existing != null) {
            existing.changeQuantity(existing.quantity() + quantity);
        } else {
            lines.put(key, new CartLine(item, quantity));
        }
        restaurant = fromRestaurant;
    }

    /** Changes the quantity of an item currently in the cart (BR-1). */
    public void changeQuantity(String itemId, int newQuantity) {
        findLine(itemId).changeQuantity(newQuantity);
    }

    /** Removes an item from the cart and clears the restaurant association if empty (BR-2). */
    public void removeItem(String itemId) {
        CartLine line = findLine(itemId);
        lines.remove(Texts.normalize(line.item().id()));
        if (lines.isEmpty()) {
            restaurant = null;
        }
    }

    /** Empties all cart lines and resets the restaurant association (BR-7). */
    public void clear() {
        lines.clear();
        restaurant = null;
    }

    /** Checks non-empty cart, open restaurant, all items available, and minimum basket before ordering (BR-4, BR-10, BR-11, BR-17). */
    public void validateReadyForCheckout(Clock clock) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock is required.");
        }
        if (isEmpty() || restaurant == null) {
            throw new IllegalStateException("Your cart is empty. Add items before ordering.");
        }
        if (!restaurant.isOpenAt(clock)) {
            throw new IllegalStateException(restaurant.name() + " is currently closed and cannot accept orders.");
        }
        for (CartLine line : lines.values()) {
            if (!line.item().isAvailable()) {
                throw new IllegalStateException("'" + line.item().name()
                        + "' in your cart is currently unavailable. Remove it before placing the order.");
            }
        }
        BigDecimal currentSubtotal = subtotal();
        if (!restaurant.meetsMinimumBasket(currentSubtotal)) {
            throw new IllegalStateException("Cart subtotal (" + currentSubtotal + " TL) is below the minimum basket ("
                    + restaurant.minimumBasket() + " TL) of " + restaurant.name() + ".");
        }
    }

    private CartLine findLine(String itemId) {
        CartLine found = lines.get(Texts.normalize(itemId));
        if (found == null) {
            throw new IllegalArgumentException("Item " + itemId + " is not in your cart.");
        }
        return found;
    }

    /** Returns true when the cart contains no items. */
    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** Returns the restaurant associated with this cart, or null if empty. */
    public Restaurant restaurant() {
        return restaurant;
    }

    /** Returns an unmodifiable list of cart lines. */
    public List<CartLine> lines() {
        return List.copyOf(new ArrayList<>(lines.values()));
    }

    /** Sums live line totals scaled to two decimals (BR-5, BR-17). */
    public BigDecimal subtotal() {
        BigDecimal sum = BigDecimal.ZERO;
        for (CartLine line : lines.values()) {
            sum = sum.add(line.lineTotal());
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    /** Returns subtotal plus the distance-based delivery fee scaled to two decimals (BR-5, BR-12). */
    public BigDecimal totalWithFee(BigDecimal deliveryFee) {
        BigDecimal scaledFee = Texts.money(deliveryFee, "Delivery fee");
        if (scaledFee.signum() < 0) {
            throw new IllegalArgumentException("Delivery fee must not be negative.");
        }
        return subtotal().add(scaledFee).setScale(2, RoundingMode.HALF_UP);
    }
}
