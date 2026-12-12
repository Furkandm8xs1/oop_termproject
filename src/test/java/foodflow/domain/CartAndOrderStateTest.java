package foodflow.domain;

import static foodflow.domain.TestData.DEFAULT_DELIVERY_FEE;
import static foodflow.domain.TestData.OPEN_CLOCK;
import static foodflow.domain.TestData.ali;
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

/** Error cases and "nothing changed" checks for the cart (BR-1, BR-2, BR-3) and the order (BR-4, BR-6, BR-7). */
class CartAndOrderStateTest {

    private Restaurant kebab;
    private Restaurant pizza;
    private MenuItem lahmacun;
    private MenuItem ayran;
    private Cart cart;
    private OrderNumberGenerator numbers;

    @BeforeEach
    void setUp() {
        kebab = kebab();
        pizza = pizza();
        lahmacun = kebab.getItem("R01-01");
        ayran = kebab.getItem("R01-05");
        cart = new Cart();
        numbers = new OrderNumberGenerator();
    }

    @Test
    void itemThatIsNotOnTheRestaurantsMenuIsRefusedAndCartStaysEmpty_BR2() {
        MenuItem margherita = pizza.getItem("R02-01");

        assertThrows(IllegalArgumentException.class, () -> cart.addItem(kebab, margherita, 1, OPEN_CLOCK));

        assertTrue(cart.isEmpty());
        assertNull(cart.restaurant());
    }

    @Test
    void firstItemWithInvalidQuantityDoesNotTieTheCartToARestaurant_BR1_BR2() {
        assertThrows(IllegalArgumentException.class, () -> cart.addItem(kebab, lahmacun, 0, OPEN_CLOCK));

        assertNull(cart.restaurant());
        MenuItem margherita = pizza.getItem("R02-01");
        cart.addItem(pizza, margherita, 1, OPEN_CLOCK);
        assertEquals(pizza, cart.restaurant());
    }

    @Test
    void refusedSecondRestaurantKeepsLinesQuantitiesAndTotalsExactly_BR2() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);
        cart.addItem(kebab, ayran, 1, OPEN_CLOCK);
        BigDecimal totalBefore = cart.totalWithFee(DEFAULT_DELIVERY_FEE);
        MenuItem margherita = pizza.getItem("R02-01");

        assertThrows(IllegalStateException.class,
                () -> cart.addItem(pizza, margherita, 5, OPEN_CLOCK));

        assertEquals(2, cart.lines().size());
        assertEquals(2, cart.lines().get(0).quantity());
        assertEquals(1, cart.lines().get(1).quantity());
        assertEquals(totalBefore, cart.totalWithFee(DEFAULT_DELIVERY_FEE));
    }

    @Test
    void addingSameItemUpToExactlyTwentyIsAllowed_BR1_BR3() {
        cart.addItem(kebab, lahmacun, 15, OPEN_CLOCK);
        cart.addItem(kebab, lahmacun, 5, OPEN_CLOCK);

        assertEquals(1, cart.lines().size());
        assertEquals(20, cart.lines().get(0).quantity());
    }

    @Test
    void changingOrRemovingAnItemThatIsNotInTheCartIsRefusedAndNothingChanges() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);

        assertThrows(IllegalArgumentException.class, () -> cart.changeQuantity("R01-05", 1));
        assertThrows(IllegalArgumentException.class, () -> cart.removeItem("R01-05"));

        assertEquals(1, cart.lines().size());
        assertEquals(new BigDecimal("280.00"), cart.subtotal());
    }

    @Test
    void nullCartIsRefusedAndNoOrderNumberIsUsed_BR4() {
        assertThrows(IllegalStateException.class,
                () -> Order.place(numbers, ali(), null, DEFAULT_DELIVERY_FEE, OPEN_CLOCK));

        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order order = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);
        assertEquals(1001, order.number());
    }

    @Test
    void fillingTheCartAgainAfterOrderingDoesNotChangeThePlacedOrder_BR7() {
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order first = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        cart.addItem(kebab, ayran, 3, OPEN_CLOCK);

        assertEquals(1, first.lines().size());
        assertEquals(new BigDecimal("165.00"), first.total());
    }

    @Test
    void secondOrderContainsOnlyItsOwnLines_BR6_BR7() {
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order first = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);
        cart.addItem(kebab, ayran, 3, OPEN_CLOCK); // 3 x 40.00 = 120.00 >= 100.00 minimumBasket

        Order second = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        assertEquals(1001, first.number());
        assertEquals(1002, second.number());
        assertEquals(1, second.lines().size());
        assertEquals("Ayran", second.lines().get(0).itemName());
        assertEquals(new BigDecimal("145.00"), second.total());
    }
}
