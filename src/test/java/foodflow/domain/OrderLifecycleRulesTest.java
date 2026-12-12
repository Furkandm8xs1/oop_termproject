package foodflow.domain;

import static foodflow.domain.TestData.DEFAULT_DELIVERY_FEE;
import static foodflow.domain.TestData.OPEN_CLOCK;
import static foodflow.domain.TestData.ali;
import static foodflow.domain.TestData.kebab;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import foodflow.domain.model.Cart;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link Order} lifecycle rules and state machine transitions (BR-13, BR-14).
 */
class OrderLifecycleRulesTest {

    private Order order;

    @BeforeEach
    void setUp() {
        Restaurant restaurant = kebab();
        MenuItem lahmacun = restaurant.getItem("R01-01");
        Cart cart = new Cart();
        cart.addItem(restaurant, lahmacun, 2, OPEN_CLOCK);
        order = Order.place(new OrderNumberGenerator(), ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);
    }

    @Test
    void acceptAllowsBoundaryPreparationMinutesFiveAndNinety_BR13() {
        order.accept(5);
        assertEquals(OrderStatus.ACCEPTED, order.status());
        assertEquals(5, order.prepMinutes());

        Order secondOrder = newPlacedOrder();
        secondOrder.accept(90);
        assertEquals(OrderStatus.ACCEPTED, secondOrder.status());
        assertEquals(90, secondOrder.prepMinutes());
    }

    @Test
    void acceptRejectsPreparationMinutesOutsideFiveToNinetyAndKeepsPlaced_BR13() {
        assertThrows(IllegalArgumentException.class, () -> order.accept(4));
        assertThrows(IllegalArgumentException.class, () -> order.accept(0));
        assertThrows(IllegalArgumentException.class, () -> order.accept(91));

        assertEquals(OrderStatus.PLACED, order.status());
        assertNull(order.prepMinutes());
    }

    @Test
    void rejectRequiresNonBlankReasonAndMovesPlacedToRejected_BR13_BR14() {
        assertThrows(IllegalArgumentException.class, () -> order.reject(null));
        assertThrows(IllegalArgumentException.class, () -> order.reject("   "));
        assertEquals(OrderStatus.PLACED, order.status());

        order.reject("  Kitchen oven is out of service  ");

        assertEquals(OrderStatus.REJECTED, order.status());
        assertEquals("Kitchen oven is out of service", order.rejectionReason());
        assertTrue(order.status().isTerminal());
    }

    @Test
    void customerCanCancelOwnOrderOnlyWhilePlaced_BR13_BR14() {
        assertThrows(IllegalArgumentException.class, () -> order.cancel("other@example.com"));
        assertThrows(IllegalArgumentException.class, () -> order.cancel(null));
        assertEquals(OrderStatus.PLACED, order.status());

        order.cancel("  ALI@EXAMPLE.COM ");

        assertEquals(OrderStatus.CANCELLED, order.status());
        assertTrue(order.status().isTerminal());
    }

    @Test
    void acceptedOrderCannotBeCancelledRejectedOrAcceptedAgain_BR13_BR14() {
        order.accept(25);

        assertThrows(IllegalStateException.class, () -> order.cancel("ali@example.com"));
        assertThrows(IllegalStateException.class, () -> order.reject("Too busy"));
        assertThrows(IllegalStateException.class, () -> order.accept(30));

        assertEquals(OrderStatus.ACCEPTED, order.status());
        assertEquals(25, order.prepMinutes());
    }

    @Test
    void fullHappyPathFollowsAllowedStateTransitionsToDelivered_BR14() {
        assertEquals(OrderStatus.PLACED, order.status());
        assertFalse(order.status().isTerminal());

        order.accept(20);
        assertEquals(OrderStatus.ACCEPTED, order.status());
        assertFalse(order.status().isTerminal());

        order.assignCourier("C01");
        order.markReady();
        assertEquals(OrderStatus.READY, order.status());
        assertFalse(order.status().isTerminal());

        order.pickUp("c01");
        assertEquals(OrderStatus.PICKED_UP, order.status());
        assertFalse(order.status().isTerminal());

        order.deliver("C01");
        assertEquals(OrderStatus.DELIVERED, order.status());
        assertTrue(order.status().isTerminal());
    }

    @Test
    void markReadyRejectsPlacedOrAlreadyReadyOrders_BR14() {
        assertThrows(IllegalStateException.class, () -> order.markReady());
        assertEquals(OrderStatus.PLACED, order.status());

        order.accept(15);
        order.markReady();
        assertEquals(OrderStatus.READY, order.status());

        assertThrows(IllegalStateException.class, () -> order.markReady());
    }

    @Test
    void terminalStatesRejectEveryFurtherTransition_BR14() {
        order.reject("Out of ingredients");
        assertThrows(IllegalStateException.class, () -> order.accept(20));
        assertThrows(IllegalStateException.class, () -> order.markReady());
        assertThrows(IllegalStateException.class, () -> order.cancel("ali@example.com"));

        Order cancelled = newPlacedOrder();
        cancelled.cancel("ali@example.com");
        assertThrows(IllegalStateException.class, () -> cancelled.accept(20));
        assertThrows(IllegalStateException.class, () -> cancelled.reject("Late reject"));
        assertThrows(IllegalStateException.class, () -> cancelled.markReady());

        Order delivered = newPlacedOrder();
        delivered.accept(15);
        delivered.assignCourier("C01");
        delivered.markReady();
        delivered.pickUp("C01");
        delivered.deliver("C01");
        assertThrows(IllegalStateException.class, () -> delivered.markReady());
        assertThrows(IllegalStateException.class, () -> delivered.pickUp("C01"));
        assertThrows(IllegalStateException.class, () -> delivered.deliver("C01"));
    }

    @Test
    void belongsToRestaurantAndCustomerMatchCaseInsensitively() {
        assertTrue(order.belongsToRestaurant("R01"));
        assertTrue(order.belongsToRestaurant(" r01 "));
        assertFalse(order.belongsToRestaurant("R02"));
        assertFalse(order.belongsToRestaurant(null));

        assertTrue(order.belongsToCustomer("ali@example.com"));
        assertTrue(order.belongsToCustomer(" ALI@EXAMPLE.COM "));
        assertFalse(order.belongsToCustomer("veli@example.com"));
        assertFalse(order.belongsToCustomer(null));
    }

    private static Order newPlacedOrder() {
        Restaurant restaurant = kebab();
        MenuItem lahmacun = restaurant.getItem("R01-01");
        Cart cart = new Cart();
        cart.addItem(restaurant, lahmacun, 2, OPEN_CLOCK);
        return Order.place(new OrderNumberGenerator(), ali(), cart, DEFAULT_DELIVERY_FEE, OPEN_CLOCK);
    }
}
