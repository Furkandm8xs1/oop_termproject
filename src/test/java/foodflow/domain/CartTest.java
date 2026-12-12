package foodflow.domain;

import static foodflow.domain.TestData.DEFAULT_DELIVERY_FEE;
import static foodflow.domain.TestData.OPEN_CLOCK;
import static foodflow.domain.TestData.kebab;
import static foodflow.domain.TestData.pizza;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import foodflow.domain.model.Cart;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CartTest {

    private Restaurant kebab;
    private Restaurant pizza;
    private MenuItem lahmacun;
    private MenuItem ayran;
    private Cart cart;

    @BeforeEach
    void setUp() {
        kebab = kebab();
        pizza = pizza();
        lahmacun = kebab.getItem("R01-01");
        ayran = kebab.getItem("R01-05");
        cart = new Cart();
    }

    @Test
    void addingTheSameItemTwiceKeepsOneLineWithSummedQuantity_BR3() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);
        cart.addItem(kebab, lahmacun, 3, OPEN_CLOCK);

        assertEquals(1, cart.lines().size());
        assertEquals(5, cart.lines().get(0).quantity());
    }

    @Test
    void itemFromAnotherRestaurantIsRefusedAndCartIsUnchanged_BR2() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);
        MenuItem margherita = pizza.getItem("R02-01");

        assertThrows(IllegalStateException.class, () -> cart.addItem(pizza, margherita, 1, OPEN_CLOCK));

        assertEquals(1, cart.lines().size());
        assertEquals(kebab, cart.restaurant());
        assertEquals(new BigDecimal("280.00"), cart.subtotal());
    }

    @Test
    void afterEmptyingTheCartAnotherRestaurantIsAllowed_BR2() {
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        cart.clear();

        MenuItem margherita = pizza.getItem("R02-01");
        cart.addItem(pizza, margherita, 1, OPEN_CLOCK);

        assertEquals(pizza, cart.restaurant());
    }

    @Test
    void quantityZeroAndTwentyOneAreRejected_BR1() {
        assertThrows(IllegalArgumentException.class, () -> cart.addItem(kebab, lahmacun, 0, OPEN_CLOCK));
        assertThrows(IllegalArgumentException.class, () -> cart.addItem(kebab, lahmacun, 21, OPEN_CLOCK));
        assertTrue(cart.isEmpty());
    }

    @Test
    void quantitiesOneAndTwentyAreAccepted_BR1() {
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        cart.addItem(kebab, ayran, 20, OPEN_CLOCK);

        assertEquals(2, cart.lines().size());
    }

    @Test
    void summedQuantityAboveTwentyIsRejectedAndLineKeepsOldQuantity_BR1_BR3() {
        cart.addItem(kebab, lahmacun, 15, OPEN_CLOCK);

        assertThrows(IllegalArgumentException.class, () -> cart.addItem(kebab, lahmacun, 6, OPEN_CLOCK));

        assertEquals(15, cart.lines().get(0).quantity());
    }

    @Test
    void changingQuantityToInvalidValueIsRejectedAndKeepsOldValue_BR1() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);

        assertThrows(IllegalArgumentException.class, () -> cart.changeQuantity("R01-01", 0));

        assertEquals(2, cart.lines().get(0).quantity());
    }

    @Test
    void removingTheLastItemFreesTheCartForAnyRestaurant() {
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        cart.removeItem("R01-01");

        assertTrue(cart.isEmpty());
        assertNull(cart.restaurant());
    }

    @Test
    void totalWithFeeIsSubtotalPlusDeliveryFee_BR5() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK); // 280
        cart.addItem(kebab, ayran, 1, OPEN_CLOCK);    // 40

        assertEquals(new BigDecimal("320.00"), cart.subtotal());
        assertEquals(new BigDecimal("345.00"), cart.totalWithFee(DEFAULT_DELIVERY_FEE));
    }
}
