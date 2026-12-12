package foodflow.domain.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import foodflow.domain.Customer;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.Order;
import foodflow.domain.OrderStatus;
import foodflow.domain.model.Courier;
import foodflow.domain.model.District;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OpeningHours;
import foodflow.domain.model.OrderLine;
import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.CourierRepository;
import foodflow.domain.repositories.DistrictRepository;
import foodflow.domain.repositories.OrderRepository;
import foodflow.domain.repositories.RestaurantRepository;
import foodflow.domain.services.CourierDispatcher;

/**
 * Unit tests for {@link OwnerController} using in-memory fakes and a fixed {@link Clock}.
 */
class OwnerControllerTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
    private static final Clock FIXED_CLOCK = Clock.fixed(
            LocalDateTime.of(2026, 11, 20, 21, 30).atZone(ISTANBUL).toInstant(), ISTANBUL);

    private FakeRestaurantRepository restaurantRepo;
    private FakeOrderRepository orderRepo;
    private FakeCourierRepository courierRepo;
    private FakeDistrictRepository districtRepo;
    private RecordingLogger logger;
    private OwnerController controller;

    @BeforeEach
    void setUp() {
        restaurantRepo = new FakeRestaurantRepository(List.of(
                restaurant("R01", "Kebapçı Mehmet", "Kadıköy", "1111"),
                restaurant("R02", "Pizzeria Napoli", "Beşiktaş", "2222")));
        orderRepo = new FakeOrderRepository();
        courierRepo = new FakeCourierRepository();
        districtRepo = new FakeDistrictRepository();
        logger = new RecordingLogger();

        CourierDispatcher dispatcher = new CourierDispatcher(courierRepo, districtRepo, orderRepo);
        controller = new OwnerController(restaurantRepo, orderRepo, dispatcher, logger, FIXED_CLOCK);
    }

    @Test
    void loginOwnerAuthenticatesWithMatchingPinAndLogoutClearsSession() {
        Restaurant loggedIn = controller.loginOwner(" r01 ", "1111");

        assertSame(restaurantRepo.findById("R01"), loggedIn);
        assertEquals("R01", controller.activeRestaurantId());

        controller.logout();
        assertNull(controller.activeRestaurantId());
        assertEquals(2, logger.lines.size());
        assertTrue(logger.lines.get(0).startsWith("OK owner:R01 loginOwner"));
        assertTrue(logger.lines.get(1).startsWith("OK owner:R01 logout"));
    }

    @Test
    void loginOwnerRefusesUnknownRestaurantOrWrongPinAndLogsRefusal() {
        assertThrows(IllegalArgumentException.class, () -> controller.loginOwner("R99", "1111"));
        assertThrows(IllegalArgumentException.class, () -> controller.loginOwner("R01", "9999"));

        assertNull(controller.activeRestaurantId());
        assertEquals(2, logger.lines.size());
        assertTrue(logger.lines.get(0).startsWith("REFUSED owner:unauthenticated loginOwner"));
        assertTrue(logger.lines.get(1).startsWith("REFUSED owner:unauthenticated loginOwner"));
    }

    @Test
    void operationsRequireAuthenticatedOwnerSession() {
        assertThrows(IllegalStateException.class, () -> controller.listRestaurantOrders());
        assertThrows(IllegalStateException.class, () -> controller.acceptOrder(1001, 20));
        assertThrows(IllegalStateException.class, () -> controller.rejectOrder(1001, "Closed"));
        assertThrows(IllegalStateException.class, () -> controller.markOrderReady(1001));
        assertThrows(IllegalStateException.class,
                () -> controller.addMenuItem("Baklava", "Dessert", new BigDecimal("90.00")));
        assertThrows(IllegalStateException.class,
                () -> controller.changeItemPrice("R01-01", new BigDecimal("120.00")));
        assertThrows(IllegalStateException.class,
                () -> controller.setItemAvailability("R01-01", false));
    }

    @Test
    void listRestaurantOrdersReturnsOnlyActiveRestaurantOrders() {
        orderRepo.save(placedOrder(1001, "R01", "Kadıköy"));
        orderRepo.save(placedOrder(1002, "R02", "Beşiktaş"));

        controller.loginOwner("R01", "1111");
        List<Order> result = controller.listRestaurantOrders();

        assertEquals(1, result.size());
        assertEquals(1001, result.get(0).number());
    }

    @Test
    void acceptOrderAssignsNearestAvailableCourierAndSavesOrder_BR13_BR14_BR15() {
        orderRepo.save(placedOrder(1001, "R01", "Kadıköy"));
        courierRepo.save(new Courier("C01", "Deniz", "deniz@courier.com", "Beşiktaş"));
        courierRepo.save(new Courier("C02", "Mert", "mert@courier.com", "Kadıköy"));
        districtRepo.setDistance("Beşiktaş", "Kadıköy", 9.0);
        districtRepo.setDistance("Kadıköy", "Kadıköy", 0.0);

        controller.loginOwner("R01", "1111");
        Order accepted = controller.acceptOrder(1001, 25);

        assertEquals(OrderStatus.ACCEPTED, accepted.status());
        assertEquals(25, accepted.prepMinutes());
        assertEquals("C02", accepted.assignedCourierId());
        assertEquals(1001, courierRepo.findById("C02").activeOrderNumber());
        assertTrue(orderRepo.waitingOrderNumbers().isEmpty());
    }

    @Test
    void acceptOrderEnqueuesWaitingOrderWhenNoCourierIsAvailable_BR15() {
        orderRepo.save(placedOrder(1001, "R01", "Kadıköy"));

        controller.loginOwner("R01", "1111");
        Order accepted = controller.acceptOrder(1001, 30);

        assertEquals(OrderStatus.ACCEPTED, accepted.status());
        assertNull(accepted.assignedCourierId());
        assertEquals(List.of(1001), orderRepo.waitingOrderNumbers());
    }

    @Test
    void acceptOrderRefusesForeignOrderOrInvalidPrepMinutesAndLogsRefusal_BR13() {
        orderRepo.save(placedOrder(1001, "R01", "Kadıköy"));
        orderRepo.save(placedOrder(1002, "R02", "Beşiktaş"));

        controller.loginOwner("R01", "1111");

        assertThrows(IllegalArgumentException.class, () -> controller.acceptOrder(1002, 20));
        assertThrows(IllegalArgumentException.class, () -> controller.acceptOrder(1001, 4));
        assertThrows(IllegalArgumentException.class, () -> controller.acceptOrder(1001, 95));
        assertEquals(OrderStatus.PLACED, orderRepo.findByNumber(1001).status());
    }

    @Test
    void rejectOrderAndMarkOrderReadyFollowLifecycleAndPersist_BR13_BR14() {
        orderRepo.save(placedOrder(1001, "R01", "Kadıköy"));
        orderRepo.save(placedOrder(1002, "R01", "Kadıköy"));
        controller.loginOwner("R01", "1111");

        assertThrows(IllegalArgumentException.class, () -> controller.rejectOrder(1001, "   "));
        Order rejected = controller.rejectOrder(1001, "Sold out");
        assertEquals(OrderStatus.REJECTED, rejected.status());
        assertEquals("Sold out", rejected.rejectionReason());

        assertThrows(IllegalStateException.class, () -> controller.markOrderReady(1002));
        controller.acceptOrder(1002, 15);
        Order ready = controller.markOrderReady(1002);
        assertEquals(OrderStatus.READY, ready.status());
    }

    @Test
    void liveMenuOperationsPersistRestaurantAndLogRefusals_F8_BR1_BR17() {
        controller.loginOwner("R01", "1111");

        MenuItem added = controller.addMenuItem("Künefe", "Dessert", new BigDecimal("110.00"));
        assertEquals("R01-03", added.id());
        assertTrue(added.isAvailable());
        assertEquals(1, restaurantRepo.saveCount);

        controller.changeItemPrice("R01-01", new BigDecimal("160.00"));
        assertEquals(new BigDecimal("160.00"), restaurantRepo.findById("R01").getItem("R01-01").price());
        assertEquals(2, restaurantRepo.saveCount);

        controller.setItemAvailability("R01-01", false);
        assertFalse(restaurantRepo.findById("R01").getItem("R01-01").isAvailable());
        assertEquals(3, restaurantRepo.saveCount);

        assertThrows(IllegalArgumentException.class,
                () -> controller.changeItemPrice("R01-01", new BigDecimal("0.00")));
        assertThrows(IllegalArgumentException.class,
                () -> controller.setItemAvailability("R01-99", false));
        assertEquals(3, restaurantRepo.saveCount);
    }

    private static Restaurant restaurant(String id, String name, String district, String pin) {
        Map<DayOfWeek, OpeningHours> week = new HashMap<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            week.put(day, OpeningHours.parse(day, "10:00-23:00"));
        }
        List<MenuItem> menu = List.of(
                new MenuItem(id + "-01", "Main Dish", "Mains", new BigDecimal("140.00"), true),
                new MenuItem(id + "-02", "Ayran", "Drinks", new BigDecimal("35.00"), true));
        return new Restaurant(id, name, "Turkish", district, new BigDecimal("100.00"), pin, week, menu);
    }

    private static Order placedOrder(int number, String restaurantId, String restaurantDistrict) {
        Customer customer = new Customer("Ali Yılmaz", "ali@example.com",
                new DeliveryAddress("Kadıköy", "Moda Cad. 5"));
        OrderLine line = new OrderLine(
                restaurantId + "-01", "Main Dish", new BigDecimal("140.00"), 1, new BigDecimal("140.00"));
        return Order.reconstitute(number, OrderStatus.PLACED, customer,
                restaurantId, "Test Restaurant", restaurantDistrict,
                List.of(line), new BigDecimal("140.00"), new BigDecimal("15.00"),
                new BigDecimal("155.00"), null, null, null);
    }

    private static final class FakeRestaurantRepository implements RestaurantRepository {
        private final List<Restaurant> restaurants;
        private int saveCount;

        FakeRestaurantRepository(List<Restaurant> restaurants) {
            this.restaurants = new ArrayList<>(restaurants);
        }

        @Override
        public Restaurant findById(String restaurantId) {
            for (Restaurant r : restaurants) {
                if (r.id().equalsIgnoreCase(restaurantId)) {
                    return r;
                }
            }
            return null;
        }

        @Override
        public Restaurant findByItemId(String itemId) {
            for (Restaurant r : restaurants) {
                if (r.findItem(itemId) != null) {
                    return r;
                }
            }
            return null;
        }

        @Override
        public List<Restaurant> findAll() {
            return new ArrayList<>(restaurants);
        }

        @Override
        public void save(Restaurant restaurant) {
            saveCount++;
        }
    }

    private static final class FakeOrderRepository implements OrderRepository {
        private final List<Order> stored = new ArrayList<>();
        private final List<Integer> waitingQueue = new ArrayList<>();

        @Override
        public Order findByNumber(int orderNumber) {
            for (Order order : stored) {
                if (order.number() == orderNumber) {
                    return order;
                }
            }
            return null;
        }

        @Override
        public List<Order> findByRestaurantId(String restaurantId) {
            List<Order> result = new ArrayList<>();
            for (Order order : stored) {
                if (order.belongsToRestaurant(restaurantId)) {
                    result.add(order);
                }
            }
            return result;
        }

        @Override
        public List<Order> findByCustomerEmail(String customerEmail) {
            List<Order> result = new ArrayList<>();
            for (Order order : stored) {
                if (order.belongsToCustomer(customerEmail)) {
                    result.add(order);
                }
            }
            return result;
        }

        @Override
        public List<Order> findAll() {
            return new ArrayList<>(stored);
        }

        @Override
        public void save(Order order) {
            for (int i = 0; i < stored.size(); i++) {
                if (stored.get(i).number() == order.number()) {
                    stored.set(i, order);
                    return;
                }
            }
            stored.add(order);
        }

        @Override
        public int maxOrderNumber() {
            int max = 1000;
            for (Order order : stored) {
                if (order.number() > max) {
                    max = order.number();
                }
            }
            return max;
        }

        @Override
        public void enqueueWaitingOrder(int orderNumber) {
            if (!waitingQueue.contains(orderNumber)) {
                waitingQueue.add(orderNumber);
            }
        }

        @Override
        public Order dequeueWaitingOrder() {
            if (waitingQueue.isEmpty()) {
                return null;
            }
            int number = waitingQueue.remove(0);
            return findByNumber(number);
        }

        @Override
        public List<Integer> waitingOrderNumbers() {
            return new ArrayList<>(waitingQueue);
        }
    }

    private static final class FakeCourierRepository implements CourierRepository {
        private final List<Courier> couriers = new ArrayList<>();

        @Override
        public Courier findById(String courierId) {
            for (Courier courier : couriers) {
                if (courier.id().equalsIgnoreCase(courierId)) {
                    return courier;
                }
            }
            return null;
        }

        @Override
        public List<Courier> findAll() {
            return new ArrayList<>(couriers);
        }

        @Override
        public void save(Courier courier) {
            for (int i = 0; i < couriers.size(); i++) {
                if (couriers.get(i).id().equalsIgnoreCase(courier.id())) {
                    couriers.set(i, courier);
                    return;
                }
            }
            couriers.add(courier);
        }
    }

    private static final class FakeDistrictRepository implements DistrictRepository {
        private final Map<String, Double> distances = new HashMap<>();

        void setDistance(String from, String to, double km) {
            distances.put(key(from, to), km);
            distances.put(key(to, from), km);
        }

        @Override
        public District findByName(String name) {
            return new District(name, "Istanbul");
        }

        @Override
        public boolean isKnownDistrict(String name) {
            return true;
        }

        @Override
        public List<District> findAll() {
            return List.of();
        }

        @Override
        public double distanceKm(String fromDistrict, String toDistrict) {
            Double km = distances.get(key(fromDistrict, toDistrict));
            return km != null ? km : 0.0;
        }

        private static String key(String from, String to) {
            return from.toLowerCase() + "->" + to.toLowerCase();
        }
    }

    private static final class RecordingLogger implements AuditLogger {
        private final List<String> lines = new ArrayList<>();

        @Override
        public void logOperation(String actor, String op, String detail) {
            lines.add("OK " + actor + " " + op + " " + detail);
        }

        @Override
        public void logRefusal(String actor, String op, String reason) {
            lines.add("REFUSED " + actor + " " + op + " " + reason);
        }
    }
}
