package foodflow.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** One line in the shopping cart pairing a live MenuItem with a quantity between 1 and 20 (BR-1). */
public final class CartLine {

    // GRASP Information Expert: CartLine validates quantity (1..20) and calculates live lineTotal (BR-1, BR-5).
    public static final int MIN_QUANTITY = 1;
    public static final int MAX_QUANTITY = 20;

    private final MenuItem item;
    private int quantity;

    CartLine(MenuItem item, int quantity) {
        if (item == null) {
            throw new IllegalArgumentException("Menu item is required.");
        }
        requireValidQuantity(quantity);
        this.item = item;
        this.quantity = quantity;
    }

    static void requireValidQuantity(int quantity) {
        if (quantity < MIN_QUANTITY || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException(
                    "Quantity must be between " + MIN_QUANTITY + " and " + MAX_QUANTITY + " (got " + quantity + ").");
        }
    }

    void changeQuantity(int newQuantity) {
        requireValidQuantity(newQuantity);
        this.quantity = newQuantity;
    }

    /** Returns the live menu item referenced by this line. */
    public MenuItem item() {
        return item;
    }

    /** Returns the line quantity. */
    public int quantity() {
        return quantity;
    }

    /** Computes unit price times quantity scaled to two decimals (BR-5, BR-17). */
    public BigDecimal lineTotal() {
        BigDecimal rawTotal = item.price().multiply(BigDecimal.valueOf(quantity));
        return rawTotal.setScale(2, RoundingMode.HALF_UP);
    }
}
