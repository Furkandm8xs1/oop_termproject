package foodflow.domain.services;

import foodflow.dal.DistrictJsonMapper;
import foodflow.dal.JsonDistrictRepository;
import foodflow.dal.JsonFileStore;
import foodflow.domain.Customer;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.Order;
import foodflow.domain.OrderStatus;
import foodflow.domain.controllers.CourierController;
import foodflow.domain.model.Courier;
import foodflow.domain.model.OrderLine;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.CourierRepository;
import foodflow.domain.repositories.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for BR-15 (nearest courier, tie by lowest ID, FIFO waiting queue) and BR-16 (single active job).
 */
class CourierDispatchAndRulesTest {

    private JsonDistrictRepository districts;
    private FakeCourierRepository couriers;
    private InMemoryOrderRepository orders;
    private CourierDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        districts = new JsonDistrictRepository(
                new JsonFileStore(), new DistrictJsonMapper(), Path.of("data/districts.json"));
        districts.load();
        couriers = new FakeCourierRepository();
        orders = new InMemoryOrderRepository();
        dispatcher = new CourierDispatcher(couriers, districts, orders);
    }

    @Test
    void assignsNearestOnlineCourierAndBreaksTiesByLowestId_BR15() {
        Courier c06 = new Courier("C06", "Elif Şahin", "6666", "Kadıköy");
        Courier c01 = new Courier("C01", "Ahmet Kaya", "1111", "Kadıköy");
        Courier c02 = new Courier("C02", "Zeynep Demir", "2222", "Beşiktaş");
        couriers.save(c06);
        couriers.save(c01);
        couriers.save(c02);

        Order order = acceptedOrder(1001, "Kadıköy", "Üsküdar");
        orders.save(order);

        Optional<Courier> assigned = dispatcher.dispatch(order);

        assertTrue(assigned.isPresent());
        assertEquals("C01", assigned.get().id());
        assertEquals("C01", order.assignedCourierId());
        assertEquals(1001, c01.activeOrderNumber());
    }

    @Test
    void queuesWaitingOrdersFifoAndDispatchesOldestWhenCourierBecomesFree_BR15() {
        Courier c01 = new Courier("C01", "Ahmet Kaya", "1111", "Kadıköy");
        c01.setAvailable(false); // offline
        couriers.save(c01);

        Order first = acceptedOrder(1001, "Kadıköy", "Kadıköy");
        Order second = acceptedOrder(1002, "Kadıköy", "Kadıköy");
        orders.save(first);
        orders.save(second);

        assertTrue(dispatcher.dispatch(first).isEmpty());
        assertTrue(dispatcher.dispatch(second).isEmpty());
        assertEquals(List.of(1001, 1002), orders.waitingOrderNumbers());

        // Courier comes online -> oldest waiting order (#1001) is assigned first.
        c01.setAvailable(true);
        Optional<Order> assigned = dispatcher.dispatchNextWaitingTo(c01);

        assertTrue(assigned.isPresent());
        assertEquals(1001, assigned.get().number());
        assertEquals(List.of(1002), orders.waitingOrderNumbers());
    }

    @Test
    void dispatchesWaitingOrderEvenAfterOwnerMarksItReady_BR14_BR15() {
        Courier c01 = new Courier("C01", "Ahmet Kaya", "1111", "Kadıköy");
        c01.setAvailable(false);
        couriers.save(c01);

        Order waitingOrder = acceptedOrder(1001, "Kadıköy", "Kadıköy");
        orders.save(waitingOrder);

        // No courier free when accepted -> queued FIFO.
        assertTrue(dispatcher.dispatch(waitingOrder).isEmpty());
        assertEquals(List.of(1001), orders.waitingOrderNumbers());

        // Owner marks the queued order READY before a courier comes online (BR-14).
        waitingOrder.markReady();
        orders.save(waitingOrder);

        // Courier comes online -> READY waiting order is still assigned and can be picked up.
        c01.setAvailable(true);
        Optional<Order> assigned = dispatcher.dispatchNextWaitingTo(c01);

        assertTrue(assigned.isPresent());
        assertEquals(1001, assigned.get().number());
        assertEquals("C01", waitingOrder.assignedCourierId());
        assertEquals(1001, c01.activeOrderNumber());
        assertTrue(orders.waitingOrderNumbers().isEmpty());
    }

    @Test
    void courierWithActiveJobCannotGoOfflineOrTakeSecondOrder_BR16() {
        Courier c01 = new Courier("C01", "Ahmet Kaya", "1111", "Kadıköy");
        c01.assignOrder(1001);

        assertThrows(IllegalStateException.class, () -> c01.assignOrder(1002));
        assertThrows(IllegalStateException.class, () -> c01.setAvailable(false));

        // After delivery, courier moves to delivery district and becomes free (BR-15, BR-16).
        c01.completeDelivery("Beşiktaş");
        assertEquals("Beşiktaş", c01.currentDistrict());
        assertTrue(c01.isAvailable());
    }

    @Test
    void courierControllerLoginVerifiesPinAndLogsRefusals() {
        Courier c01 = new Courier("C01", "Ahmet Kaya", "1111", "Kadıköy");
        couriers.save(c01);
        List<String> logs = new ArrayList<>();
        AuditLogger auditLogger = new AuditLogger() {
            @Override
            public void logOperation(String actor, String op, String detail) {
                logs.add("OK " + actor + " " + op);
            }

            @Override
            public void logRefusal(String actor, String op, String reason) {
                logs.add("REFUSED " + actor + " " + op);
            }
        };
        CourierController controller = new CourierController(couriers, orders, dispatcher, auditLogger);

        assertThrows(IllegalArgumentException.class, () -> controller.loginCourier("C99", "1111"));
        assertThrows(IllegalArgumentException.class, () -> controller.loginCourier("C01", "9999"));
        assertEquals(c01, controller.loginCourier("C01", " 1111 "));
        assertEquals(List.of(
                "REFUSED courier:unauthenticated LOGIN_COURIER",
                "REFUSED courier:unauthenticated LOGIN_COURIER",
                "OK courier:C01 LOGIN_COURIER"), logs);
    }

    private static Order acceptedOrder(int number, String restaurantDistrict, String customerDistrict) {
        Customer customer = new Customer("Ali", "ali@example.com", new DeliveryAddress(customerDistrict, "Moda 5"));
        OrderLine line = new OrderLine("R01-01", "Lahmacun", new BigDecimal("140.00"), 2, new BigDecimal("280.00"));
        return Order.reconstitute(
                number, OrderStatus.ACCEPTED, customer,
                "R01", "Kebapçı Mehmet", restaurantDistrict,
                List.of(line),
                new BigDecimal("280.00"), new BigDecimal("29.00"), new BigDecimal("309.00"),
                20, null, null);
    }

    private static final class FakeCourierRepository implements CourierRepository {
        private final Map<String, Courier> map = new LinkedHashMap<>();

        @Override
        public Courier findById(String courierId) {
            return map.get(courierId);
        }

        @Override
        public List<Courier> findAll() {
            return new ArrayList<>(map.values());
        }

        @Override
        public void save(Courier courier) {
            map.put(courier.id(), courier);
        }
    }

    private static final class InMemoryOrderRepository implements OrderRepository {
        private final Map<Integer, Order> map = new LinkedHashMap<>();
        private final Deque<Integer> queue = new ArrayDeque<>();

        @Override
        public Order findByNumber(int orderNumber) {
            return map.get(orderNumber);
        }

        @Override
        public List<Order> findByRestaurantId(String restaurantId) {
            return List.of();
        }

        @Override
        public List<Order> findByCustomerEmail(String customerEmail) {
            return List.of();
        }

        @Override
        public List<Order> findAll() {
            return new ArrayList<>(map.values());
        }

        @Override
        public void save(Order order) {
            map.put(order.number(), order);
        }

        @Override
        public int maxOrderNumber() {
            return map.size();
        }

        @Override
        public void enqueueWaitingOrder(int orderNumber) {
            if (!queue.contains(orderNumber)) {
                queue.addLast(orderNumber);
            }
        }

        @Override
        public Order dequeueWaitingOrder() {
            Integer next = queue.pollFirst();
            return next == null ? null : map.get(next);
        }

        @Override
        public List<Integer> waitingOrderNumbers() {
            return List.copyOf(queue);
        }
    }
}
