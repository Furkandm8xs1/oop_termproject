package foodflow.domain;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static foodflow.domain.TestData.ali;
import static foodflow.domain.TestData.kebab;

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
        cart.addItem(kebab, lahmacun, 2);

        Order order = Order.place(numbers, ali(), cart);

        assertEquals(new BigDecimal("280.00"), order.subtotal());
        assertEquals(new BigDecimal("305.00"), order.total());
    }

    @Test
    void twoOrdersGetDifferentIncreasingNumbersAndStatusPlaced_BR6() {
        Customer customer = ali();
        cart.addItem(kebab, lahmacun, 1);
        Order first = Order.place(numbers, customer, cart);

        cart.addItem(kebab, lahmacun, 1);
        Order second = Order.place(numbers, customer, cart);

        assertNotEquals(first.number(), second.number());
        assertTrue(second.number() > first.number());
        assertEquals(1001, first.number());
        assertEquals(OrderStatus.PLACED, first.status());
    }

    @Test
    void placingAnOrderEmptiesTheCart_BR7() {
        cart.addItem(kebab, lahmacun, 2);

        Order.place(numbers, ali(), cart);

        assertTrue(cart.isEmpty());
        assertNull(cart.restaurant());
    }

    @Test
    void failedOrderLeavesTheCartUntouched_BR4() {
        cart.addItem(kebab, lahmacun, 2);

        assertThrows(IllegalStateException.class, () -> Order.place(numbers, null, cart));

        assertEquals(1, cart.lines().size());
    }

    @Test
    void orderLinesCarryNameUnitPriceQuantityAndLineTotal_BR7() {
        cart.addItem(kebab, lahmacun, 2);

        Order order = Order.place(numbers, ali(), cart);
        OrderLine line = order.lines().get(0);

        assertEquals("R01-01", line.itemId());
        assertEquals("Lahmacun", line.itemName());
        assertEquals(new BigDecimal("140.00"), line.unitPrice());
        assertEquals(2, line.quantity());
        assertEquals(new BigDecimal("280.00"), line.lineTotal());
    }

    @Test
    void emptyCartCannotBeOrderedAndConsumesNoNumber_BR4() {
        assertThrows(IllegalStateException.class, () -> Order.place(numbers, ali(), cart));

        cart.addItem(kebab, lahmacun, 1);
        Order order = Order.place(numbers, ali(), cart);
        assertEquals(1001, order.number());
    }

    @Test
    void orderWithoutCustomerIsRejected_BR4() {
        cart.addItem(kebab, lahmacun, 1);

        assertThrows(IllegalStateException.class, () -> Order.place(numbers, null, cart));
    }

    @Test
    void orderKeepsItsPricesWhenCartChangesLater_BR7() {
        cart.addItem(kebab, lahmacun, 2);
        Order order = Order.place(numbers, ali(), cart);

        cart.clear();

        assertEquals(1, order.lines().size());
        assertEquals("Lahmacun", order.lines().get(0).itemName());
        assertEquals(new BigDecimal("305.00"), order.total());
    }

    @Test
    void orderTotalDoesNotDependOnLaterMenuPriceChanges_BR7() {
        cart.addItem(kebab, lahmacun, 1);
        Order order = Order.place(numbers, ali(), cart);

        MenuItem expensiveLahmacun = TestData.item("R01-01", "Lahmacun", "Main", "999.0");
        Restaurant repriced = new Restaurant("R01", "Kebapçı Mehmet", "Turkish", "Kadıköy",
                new BigDecimal("40.0"), BigDecimal.ZERO, List.of(expensiveLahmacun));

        assertEquals(new BigDecimal("999.00"), repriced.getItem("R01-01").price());
        assertEquals(new BigDecimal("165.00"), order.total());
    }

    @Test
    void customerKeepsOnlyTheirOwnPlacedOrders() {
        Customer ali = ali();
        Customer veli = new Customer("Veli", "veli@example.com", new DeliveryAddress("Beşiktaş", "Barbaros Blv. 1"));

        cart.addItem(kebab, lahmacun, 1);
        Order.place(numbers, ali, cart);

        assertEquals(1, Customer.ordersOf(ali).size());
        assertTrue(Customer.ordersOf(veli).isEmpty());
        assertThrows(IllegalStateException.class, () -> Customer.ordersOf(null));
    }
}
