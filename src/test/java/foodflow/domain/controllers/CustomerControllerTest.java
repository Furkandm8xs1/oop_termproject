package foodflow.domain.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import foodflow.domain.Customer;
import foodflow.domain.CustomerRegistry;
import foodflow.domain.Order;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.OrderStatus;
import foodflow.domain.services.DeliveryFeeCalculator;

/**
 * Identify, Manage Cart and order tests for CustomerController, with fake repositories,
 * a fake logger and a fixed clock (Friday 21:30), so no file or real time is used (Week 8).
 */
class CustomerControllerTest {

    private FakeRestaurantRepository restaurants;
    private FakeOrderRepository orders;
    private DeliveryFeeCalculator feeCalculator;
    private RecordingLogger logger;
    private CustomerController controller;

    @BeforeEach
    void setUp() {
        restaurants = new FakeRestaurantRepository(TestRestaurants.sample());
        orders = new FakeOrderRepository();
        FakeDistrictRepository districts = new FakeDistrictRepository();
        feeCalculator = new DeliveryFeeCalculator(districts);
        logger = new RecordingLogger();
        controller = new CustomerController(restaurants, new CustomerRegistry(), orders, districts,
                feeCalculator, new OrderNumberGenerator(), logger, TestRestaurants.FRIDAY_2130);
    }

    private void registerAyse() {
        controller.registerCustomer("Ayşe", "ayse@example.com", "Kadıköy", "Moda Cd. 1");
    }

    // ------------------------------------------------------------ Identify

    @Test
    void registerLogsTheCustomerInAndUsesTheKnownDistrictName_F1() {
        Customer customer = controller.registerCustomer("Ayşe", "ayse@example.com", "kadikoy", "Moda Cd. 1");

        assertEquals(customer, controller.activeCustomer());
        assertEquals("Kadıköy", customer.address().district());
        assertEquals("OK registerCustomer Ayşe", logger.last());
    }

    @Test
    void registerRefusesUnknownDistrict_BR4() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> controller.registerCustomer("Ayşe", "ayse@example.com", "Ankara", "Kızılay"));

        assertTrue(e.getMessage().contains("Ankara"));
        assertNull(controller.activeCustomer());
        assertTrue(logger.last().startsWith("REFUSED registerCustomer"));
    }

    @Test
    void registerRefusesAnE_mailThatIsAlreadyUsed_BR8() {
        registerAyse();
        controller.logout();

        assertThrows(IllegalStateException.class,
                () -> controller.registerCustomer("Other", "ayse@example.com", "Beşiktaş", "Street 2"));
        assertTrue(logger.last().startsWith("REFUSED registerCustomer"));
    }

    @Test
    void loginWithUnknownE_mailIsRefusedAndLogged() {
        assertThrows(IllegalArgumentException.class, () -> controller.loginCustomer("nobody@example.com"));
        assertTrue(logger.last().startsWith("REFUSED loginCustomer"));
    }

    @Test
    void logoutForgetsTheCustomerAndTheCart() {
        registerAyse();
        controller.addItem("R01-01", 2);

        controller.logout();
        controller.loginCustomer("ayse@example.com");

        assertTrue(controller.viewCart().isEmpty());
    }

    // ------------------------------------------------------------ Manage Cart

    @Test
    void cartOperationsNeedALoggedInCustomer() {
        assertThrows(IllegalStateException.class, () -> controller.addItem("R01-01", 1));
        assertThrows(IllegalStateException.class, () -> controller.viewCart());
        assertThrows(IllegalStateException.class, () -> controller.placeOrder());
        assertTrue(logger.last().startsWith("REFUSED placeOrder"));
    }

    @Test
    void addItemReturnsTheCartWithTheDistanceBasedFee_BR12() {
        registerAyse();

        CartSummary cart = controller.addItem("r01-01", 2);

        BigDecimal expectedFee = feeCalculator.calculate("Kadıköy", "Kadıköy", new BigDecimal("200.00"));
        assertEquals("Kebab House", cart.restaurantName());
        assertEquals(1, cart.lines().size());
        assertEquals(new BigDecimal("200.00"), cart.subtotal());
        assertEquals(expectedFee, cart.deliveryFee());
        assertEquals(new BigDecimal("200.00").add(expectedFee), cart.total());
        assertEquals("OK addItem R01-01 x2", logger.last());
    }

    @Test
    void unavailableItemIsRefusedAndLogged_BR17() {
        registerAyse();

        assertThrows(IllegalStateException.class, () -> controller.addItem("R01-02", 1));
        assertTrue(logger.last().startsWith("REFUSED addItem"));
        assertTrue(controller.viewCart().isEmpty());
    }

    @Test
    void itemOfAClosedRestaurantIsRefused_BR10() {
        registerAyse();

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> controller.addItem("R04-01", 1));
        assertTrue(e.getMessage().contains("closed"));
    }

    @Test
    void unknownItemIsRefused() {
        registerAyse();

        assertThrows(IllegalArgumentException.class, () -> controller.addItem("R99-01", 1));
        assertEquals("REFUSED addItem Unknown menu item 'R99-01'.", logger.last());
    }

    @Test
    void changeQuantityRemoveAndClearUpdateTheCart_F6() {
        registerAyse();
        controller.addItem("R01-01", 1);
        controller.addItem("R01-03", 1);

        assertEquals(new BigDecimal("320.00"), controller.changeQuantity("R01-01", 3).subtotal());
        assertEquals(new BigDecimal("300.00"), controller.removeItem("R01-03").subtotal());
        controller.clearCart();
        assertTrue(controller.viewCart().isEmpty());
    }

    // ------------------------------------------------------------ Orders

    @Test
    void orderBelowTheMinimumBasketIsRefusedAndTheCartIsKept_BR11() {
        registerAyse();
        controller.addItem("R01-01", 1);

        assertThrows(IllegalStateException.class, () -> controller.placeOrder());

        assertTrue(logger.last().startsWith("REFUSED placeOrder"));
        assertTrue(orders.saved.isEmpty());
        assertEquals(new BigDecimal("100.00"), controller.viewCart().subtotal());
    }

    @Test
    void placeOrderSavesAPlacedOrderAndEmptiesTheCart_F7() {
        registerAyse();
        CartSummary cart = controller.addItem("R01-01", 2);

        Order order = controller.placeOrder();

        assertEquals(OrderStatus.PLACED, order.status());
        assertEquals("R01", order.restaurantId());
        assertEquals(cart.deliveryFee(), order.deliveryFee());
        assertEquals(cart.total(), order.total());
        assertEquals(List.of(order), orders.saved);
        assertTrue(controller.viewCart().isEmpty());
        assertTrue(logger.last().startsWith("OK placeOrder Order #" + order.number()));
    }

    @Test
    void placedOrderKeepsItsPriceAfterAPriceChange_BR7_BR17() {
        registerAyse();
        controller.addItem("R01-01", 2);
        Order order = controller.placeOrder();

        restaurants.findById("R01").changeItemPrice("R01-01", new BigDecimal("150.00"));

        assertEquals(new BigDecimal("100.00"), order.lines().get(0).unitPrice());
        assertEquals(new BigDecimal("200.00"), order.subtotal());
    }

    @Test
    void customerCancelsOwnPlacedOrderButNotTwice_BR13_BR14() {
        registerAyse();
        controller.addItem("R01-01", 2);
        Order order = controller.placeOrder();

        controller.cancelOrder(order.number());
        assertEquals(OrderStatus.CANCELLED, order.status());

        assertThrows(IllegalStateException.class, () -> controller.cancelOrder(order.number()));
        assertTrue(logger.last().startsWith("REFUSED cancelOrder"));
    }

    @Test
    void customerCannotCancelSomeoneElsesOrder() {
        registerAyse();
        controller.addItem("R01-01", 2);
        Order order = controller.placeOrder();
        controller.logout();
        controller.registerCustomer("Mehmet", "mehmet@example.com", "Beşiktaş", "Barbaros Blv. 5");

        assertThrows(IllegalArgumentException.class, () -> controller.cancelOrder(order.number()));
        assertThrows(IllegalArgumentException.class, () -> controller.cancelOrder(9999));
    }

    @Test
    void listMyOrdersShowsOnlyTheActiveCustomersOrders() {
        registerAyse();
        controller.addItem("R01-01", 2);
        controller.placeOrder();
        controller.logout();
        controller.registerCustomer("Mehmet", "mehmet@example.com", "Beşiktaş", "Barbaros Blv. 5");

        assertTrue(controller.listMyOrders().isEmpty());
        controller.logout();
        controller.loginCustomer("ayse@example.com");
        assertEquals(1, controller.listMyOrders().size());
    }
}
