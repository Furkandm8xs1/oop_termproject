package foodflow.domain.controllers;

import java.math.BigDecimal;

/**
 * Read-only row of the restaurant list (F2, F3) that {@link CustomerController} hands to the UI.
 *
 * <p>The {@code open} flag is already decided by {@code Restaurant.isOpenAt(clock)} (BR-10), so the
 * UI tier never needs the {@code Clock} (design decision I in docs/design/customer-ui-design.md).
 *
 * @param id            restaurant ID, e.g. {@code R01}
 * @param name          restaurant name
 * @param cuisine       cuisine shown in the list
 * @param district      district the restaurant is in
 * @param minimumBasket minimum subtotal for checkout (BR-11)
 * @param open          whether the restaurant is open at the application clock's time (BR-10)
 */
public record RestaurantSummary(String id,
                                String name,
                                String cuisine,
                                String district,
                                BigDecimal minimumBasket,
                                boolean open) {
    // GRASP Low Coupling & SOLID ISP: the UI sees only the fields it prints, not the Restaurant aggregate.
}
