package foodflow.domain.controllers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import foodflow.domain.model.CartLine;

/**
 * Read-only picture of the customer's cart that {@link CustomerController} returns to the UI
 * after every cart operation (F5, F6). The delivery fee is already calculated (BR-12), so the UI
 * only prints the numbers and never holds the real {@code Cart}.
 *
 * @param restaurantName name of the restaurant the cart belongs to; empty text when the cart is empty
 * @param lines          cart lines in the order they were added
 * @param subtotal       sum of the line totals
 * @param deliveryFee    delivery fee for the customer's district (BR-12)
 * @param total          subtotal plus delivery fee
 */
public record CartSummary(String restaurantName,
                          List<CartLine> lines,
                          BigDecimal subtotal,
                          BigDecimal deliveryFee,
                          BigDecimal total) {
    // GRASP Low Coupling: the UI depends on this small read model instead of the mutable Cart.

    /** Returns the summary of an empty cart: no lines and all amounts 0.00. */
    public static CartSummary empty() {
        BigDecimal zero = new BigDecimal("0.00");
        return new CartSummary("", new ArrayList<CartLine>(), zero, zero, zero);
    }

    /** Returns true when the cart has no lines. */
    public boolean isEmpty() {
        return lines.isEmpty();
    }
}
