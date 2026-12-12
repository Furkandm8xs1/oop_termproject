package foodflow.domain.controllers;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

import foodflow.domain.Order;
import foodflow.domain.model.Courier;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.OrderRepository;
import foodflow.domain.repositories.RestaurantRepository;
import foodflow.domain.services.CourierDispatcher;

/**
 * Coordinates Restaurant Owner system operations from the console UI (UC8, UC9, UC10).
 *
 * <p>GRASP Controller &amp; SOLID SRP/DIP: receives owner events from {@code ConsoleUI},
 * delegates PIN verification and menu rules (F8, BR-1, BR-17) to {@link Restaurant},
 * order lifecycle transitions (BR-13, BR-14) to {@link Order}, and courier assignment (BR-15)
 * to {@link CourierDispatcher}. Depends only on domain repository interfaces (BR-18, F18).
 */
public final class OwnerController {

    private final RestaurantRepository restaurants;
    private final OrderRepository orders;
    private final CourierDispatcher dispatcher;
    private final AuditLogger logger;
    private final Clock clock;
    private String activeRestaurantId;

    /**
     * Creates the owner controller with its domain collaborators and injected clock.
     */
    public OwnerController(RestaurantRepository restaurants,
                           OrderRepository orders,
                           CourierDispatcher dispatcher,
                           AuditLogger logger,
                           Clock clock) {
        if (restaurants == null || orders == null || dispatcher == null
                || logger == null || clock == null) {
            throw new IllegalArgumentException(
                    "OwnerController requires restaurants, orders, dispatcher, logger, and clock.");
        }
        this.restaurants = restaurants;
        this.orders = orders;
        this.dispatcher = dispatcher;
        this.logger = logger;
        this.clock = clock;
    }

    /**
     * Authenticates a restaurant owner using the restaurant ID and owner PIN (UC8, F17).
     */
    public Restaurant loginOwner(String restaurantId, String ownerPin) {
        Restaurant restaurant = null;
        if (restaurantId != null && !restaurantId.isBlank()) {
            restaurant = restaurants.findById(restaurantId.trim());
        }
        if (restaurant == null) {
            String reason = "Unknown restaurant: " + restaurantId;
            logger.logRefusal(actorLabel(), "loginOwner", reason);
            throw new IllegalArgumentException(reason);
        }

        // GRASP Information Expert: Restaurant verifies its own owner PIN.
        if (!restaurant.verifyOwnerPin(ownerPin)) {
            String reason = "Invalid PIN for restaurant " + restaurant.id();
            logger.logRefusal(actorLabel(), "loginOwner", reason);
            throw new IllegalArgumentException(reason);
        }

        this.activeRestaurantId = restaurant.id();
        logger.logOperation(actorLabel(), "loginOwner",
                "Authenticated owner for restaurant " + restaurant.id() + " at " + clock.instant());
        return restaurant;
    }

    /**
     * Ends the active restaurant owner session, if one is open.
     */
    public void logout() {
        if (activeRestaurantId != null) {
            String previousActor = actorLabel();
            String previousRestaurantId = activeRestaurantId;
            this.activeRestaurantId = null;
            logger.logOperation(previousActor, "logout",
                    "Logged out from restaurant " + previousRestaurantId);
        }
    }

    /**
     * Returns the currently authenticated restaurant ID, or {@code null} if logged out.
     */
    public String activeRestaurantId() {
        return activeRestaurantId;
    }

    /**
     * Lists all orders belonging to the authenticated owner's restaurant (UC10, F11, F16).
     */
    public List<Order> listRestaurantOrders() {
        String restaurantId = requireActiveRestaurantId("listRestaurantOrders");
        List<Order> result = orders.findByRestaurantId(restaurantId);
        logger.logOperation(actorLabel(), "listRestaurantOrders",
                "restaurant=" + restaurantId + ", results=" + result.size());
        return result;
    }

    /**
     * Accepts a PLACED order with a 5..90 minute preparation time and dispatches or queues it (BR-13, BR-14, BR-15).
     */
    public Order acceptOrder(int orderNumber, int prepMinutes) {
        String restaurantId = requireActiveRestaurantId("acceptOrder");
        Order order = requireRestaurantOrder(orderNumber, restaurantId, "acceptOrder");

        try {
            // GRASP Information Expert: Order enforces BR-13 (5..90 min) and BR-14 (PLACED -> ACCEPTED).
            order.accept(prepMinutes);
        } catch (RuntimeException ex) {
            logger.logRefusal(actorLabel(), "acceptOrder", ex.getMessage());
            throw ex;
        }

        // GRASP Pure Fabrication: CourierDispatcher assigns nearest free courier or queues FIFO (BR-15).
        Optional<Courier> assignedCourier = dispatcher.dispatch(order);
        orders.save(order);

        String dispatchInfo;
        if (assignedCourier.isPresent()) {
            dispatchInfo = "courier=" + assignedCourier.get().id();
        } else {
            dispatchInfo = "queued=FIFO";
        }
        logger.logOperation(actorLabel(), "acceptOrder",
                "order=#" + orderNumber + ", prepMinutes=" + prepMinutes + ", " + dispatchInfo);
        return order;
    }

    /**
     * Rejects a PLACED order with a non-blank reason (BR-13, BR-14).
     */
    public Order rejectOrder(int orderNumber, String reason) {
        String restaurantId = requireActiveRestaurantId("rejectOrder");
        Order order = requireRestaurantOrder(orderNumber, restaurantId, "rejectOrder");

        try {
            order.reject(reason);
        } catch (RuntimeException ex) {
            logger.logRefusal(actorLabel(), "rejectOrder", ex.getMessage());
            throw ex;
        }

        orders.save(order);
        logger.logOperation(actorLabel(), "rejectOrder",
                "order=#" + orderNumber + ", reason=" + order.rejectionReason());
        return order;
    }

    /**
     * Marks an ACCEPTED order of the active restaurant as READY for courier pickup (BR-14).
     */
    public Order markOrderReady(int orderNumber) {
        String restaurantId = requireActiveRestaurantId("markOrderReady");
        Order order = requireRestaurantOrder(orderNumber, restaurantId, "markOrderReady");

        try {
            order.markReady();
        } catch (RuntimeException ex) {
            logger.logRefusal(actorLabel(), "markOrderReady", ex.getMessage());
            throw ex;
        }

        orders.save(order);
        logger.logOperation(actorLabel(), "markOrderReady",
                "order=#" + orderNumber + ", status=READY");
        return order;
    }

    /**
     * Adds a new available item to the active restaurant's live menu and persists it immediately (UC9, F8, BR-1, BR-18).
     */
    public MenuItem addMenuItem(String name, String category, BigDecimal price) {
        String restaurantId = requireActiveRestaurantId("addMenuItem");
        Restaurant restaurant = requireActiveRestaurant(restaurantId, "addMenuItem");

        MenuItem created;
        try {
            created = restaurant.addMenuItem(name, category, price);
        } catch (RuntimeException ex) {
            logger.logRefusal(actorLabel(), "addMenuItem", ex.getMessage());
            throw ex;
        }

        restaurants.save(restaurant);
        logger.logOperation(actorLabel(), "addMenuItem",
                "item=" + created.id() + ", price=" + created.price());
        return created;
    }

    /**
     * Updates the price of an item on the active restaurant's menu and persists it immediately (UC9, F8, BR-1, BR-17, BR-18).
     */
    public void changeItemPrice(String itemId, BigDecimal newPrice) {
        String restaurantId = requireActiveRestaurantId("changeItemPrice");
        Restaurant restaurant = requireActiveRestaurant(restaurantId, "changeItemPrice");

        try {
            restaurant.changeItemPrice(itemId, newPrice);
        } catch (RuntimeException ex) {
            logger.logRefusal(actorLabel(), "changeItemPrice", ex.getMessage());
            throw ex;
        }

        restaurants.save(restaurant);
        MenuItem updated = restaurant.getItem(itemId);
        logger.logOperation(actorLabel(), "changeItemPrice",
                "item=" + updated.id() + ", newPrice=" + updated.price());
    }

    /**
     * Marks an item on the active restaurant's menu as available or unavailable and persists it (UC9, F8, BR-17, BR-18).
     */
    public void setItemAvailability(String itemId, boolean available) {
        String restaurantId = requireActiveRestaurantId("setItemAvailability");
        Restaurant restaurant = requireActiveRestaurant(restaurantId, "setItemAvailability");

        try {
            restaurant.setItemAvailability(itemId, available);
        } catch (RuntimeException ex) {
            logger.logRefusal(actorLabel(), "setItemAvailability", ex.getMessage());
            throw ex;
        }

        restaurants.save(restaurant);
        MenuItem updated = restaurant.getItem(itemId);
        logger.logOperation(actorLabel(), "setItemAvailability",
                "item=" + updated.id() + ", available=" + available);
    }

    private String requireActiveRestaurantId(String op) {
        if (activeRestaurantId == null) {
            String reason = "Log in as a restaurant owner first.";
            logger.logRefusal(actorLabel(), op, reason);
            throw new IllegalStateException(reason);
        }
        return activeRestaurantId;
    }

    private Restaurant requireActiveRestaurant(String restaurantId, String op) {
        Restaurant restaurant = restaurants.findById(restaurantId);
        if (restaurant == null) {
            String reason = "Active restaurant not found: " + restaurantId;
            logger.logRefusal(actorLabel(), op, reason);
            throw new IllegalStateException(reason);
        }
        return restaurant;
    }

    private Order requireRestaurantOrder(int orderNumber, String restaurantId, String op) {
        Order order = orders.findByNumber(orderNumber);
        if (order == null || !order.belongsToRestaurant(restaurantId)) {
            String reason = "Order #" + orderNumber + " not found for restaurant " + restaurantId + ".";
            logger.logRefusal(actorLabel(), op, reason);
            throw new IllegalArgumentException(reason);
        }
        return order;
    }

    private String actorLabel() {
        if (activeRestaurantId == null) {
            return "owner:unauthenticated";
        }
        return "owner:" + activeRestaurantId;
    }
}
