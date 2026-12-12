package foodflow.domain;

import static foodflow.domain.TestData.DEFAULT_DELIVERY_FEE;
import static foodflow.domain.TestData.OPEN_CLOCK;
import static foodflow.domain.TestData.ali;
import static foodflow.domain.TestData.kebab;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import foodflow.domain.model.Cart;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OrderLine;
import foodflow.domain.model.Restaurant;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderTest {

    private Restaurant kebab;
    private MenuItem lahmacun;
    private Cart cart;
    private OrderNumberGenerator numbers;

    @BeforeEach
    void setUp() {
        kebab = kebab();
        lahmacun = kebab.getItem("R01-01");
        cart = new Cart();
        numbers = new OrderNumberGenerator();
    }

    @Test
    void orderTotalIsSubtotalPlusDeliveryFee_BR5() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);

        Order order = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        assertEquals(new BigDecimal("280.00"), order.subtotal());
        assertEquals(new BigDecimal("305.00"), order.total());
    }

    @Test
    void twoOrdersGetDifferentIncreasingNumbersAndStatusPlaced_BR6() {
        Customer customer = ali();
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order first = Order.place(numbers, customer, cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order second = Order.place(numbers, customer, cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        assertNotEquals(first.number(), second.number());
        assertTrue(second.number() > first.number());
        assertEquals(1001, first.number());
        assertEquals(OrderStatus.PLACED, first.status());
    }

    @Test
    void placingAnOrderEmptiesTheCart_BR7() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);

        Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        assertTrue(cart.isEmpty());
        assertNull(cart.restaurant());
    }

    @Test
    void failedOrderLeavesTheCartUntouched_BR4() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);

        assertThrows(IllegalStateException.class,
                () -> Order.place(numbers, null, cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK));

        assertEquals(1, cart.lines().size());
    }

    @Test
    void orderLinesCarryNameUnitPriceQuantityAndLineTotal_BR7() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);

        Order order = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);
        OrderLine line = order.lines().get(0);

        assertEquals("R01-01", line.itemId());
        assertEquals("Lahmacun", line.itemName());
        assertEquals(new BigDecimal("140.00"), line.unitPrice());
        assertEquals(2, line.quantity());
        assertEquals(new BigDecimal("280.00"), line.lineTotal());
    }

    @Test
    void emptyCartCannotBeOrderedAndConsumesNoNumber_BR4() {
        assertThrows(IllegalStateException.class,
                () -> Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK));

        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order order = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);
        assertEquals(1001, order.number());
    }

    @Test
    void orderWithoutCustomerIsRejected_BR4() {
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);

        assertThrows(IllegalStateException.class,
                () -> Order.place(numbers, null, cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK));
    }

    @Test
    void orderKeepsItsPricesWhenCartChangesLater_BR7() {
        cart.addItem(kebab, lahmacun, 2, OPEN_CLOCK);
        Order order = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        cart.clear();

        assertEquals(1, order.lines().size());
        assertEquals("Lahmacun", order.lines().get(0).itemName());
        assertEquals(new BigDecimal("305.00"), order.total());
    }

    @Test
    void orderTotalDoesNotDependOnLaterMenuPriceChanges_BR7_BR17() {
        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order order = Order.place(numbers, ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        kebab.changeItemPrice("R01-01", new BigDecimal("999.00"));

        assertEquals(new BigDecimal("999.00"), kebab.getItem("R01-01").price());
        assertEquals(new BigDecimal("165.00"), order.total());
    }

    @Test
    void customerKeepsOnlyTheirOwnPlacedOrders() {
        Customer ali = ali();
        Customer veli = new Customer("Veli", "veli@example.com", new DeliveryAddress("Beşiktaş", "Barbaros Blv. 1"));

        cart.addItem(kebab, lahmacun, 1, OPEN_CLOCK);
        Order.place(numbers, ali, cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);

        assertEquals(1, Customer.ordersOf(ali).size());
        assertTrue(Customer.ordersOf(veli).isEmpty());
        assertThrows(IllegalStateException.class, () -> Customer.ordersOf(null));
    }
}
