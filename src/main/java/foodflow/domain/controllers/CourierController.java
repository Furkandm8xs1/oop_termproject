package foodflow.domain.controllers;

import foodflow.domain.Order;
import foodflow.domain.Texts;
import foodflow.domain.model.Courier;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.CourierRepository;
import foodflow.domain.repositories.OrderRepository;
import foodflow.domain.services.CourierDispatcher;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * GRASP (Controller): Coordinates courier use cases (viewing assigned order, pickup, delivery,
 * availability toggles) while delegating domain rules to {@link Order} and {@link Courier}
 * and logging all operations/refusals via {@link AuditLogger} (F18).
 */
public final class CourierController {

    private final CourierRepository courierRepository;
    private final OrderRepository orderRepository;
    private final CourierDispatcher dispatcher;
    private final AuditLogger auditLogger;

    /** Creates the courier controller with its domain repository and service collaborators (SOLID DIP). */
    public CourierController(CourierRepository courierRepository,
                             OrderRepository orderRepository,
                             CourierDispatcher dispatcher,
                             AuditLogger auditLogger) {
        this.courierRepository = Objects.requireNonNull(courierRepository, "CourierRepository is required");
        this.orderRepository = Objects.requireNonNull(orderRepository, "OrderRepository is required");
        this.dispatcher = Objects.requireNonNull(dispatcher, "CourierDispatcher is required");
        this.auditLogger = Objects.requireNonNull(auditLogger, "AuditLogger is required");
    }

    /** Finds a courier by ID or throws {@link IllegalArgumentException} if unknown. */
    public Courier getCourier(String courierId) {
        String id = Texts.requireText(courierId, "Courier ID");
        Courier courier = courierRepository.findById(id);
        if (courier == null) {
            throw new IllegalArgumentException("Courier not found: " + id);
        }
        return courier;
    }

    /**
     * Authenticates a courier using courier ID and PIN (Brief Section 2, UC11, F12, F18).
     */
    public Courier loginCourier(String courierId, String pin) {
        Courier courier = null;
        if (courierId != null && !courierId.isBlank()) {
            courier = courierRepository.findById(courierId.trim());
        }
        if (courier == null) {
            String reason = "Unknown courier: " + courierId;
            auditLogger.logRefusal("courier:unauthenticated", "LOGIN_COURIER", reason);
            throw new IllegalArgumentException(reason);
        }
        if (!courier.verifyPin(pin)) {
            String reason = "Invalid PIN for courier " + courier.id();
            auditLogger.logRefusal("courier:unauthenticated", "LOGIN_COURIER", reason);
            throw new IllegalArgumentException(reason);
        }
        auditLogger.logOperation("courier:" + courier.id(), "LOGIN_COURIER",
                "Authenticated courier " + courier.id());
        return courier;
    }

    /** Returns all registered couriers in repository order. */
    public List<Courier> listAllCouriers() {
        return courierRepository.findAll();
    }

    /** Returns the currently assigned active order of the given courier, if any (F16). */
    public Optional<Order> getAssignedOrder(String courierId) {
        Courier courier = getCourier(courierId);
        Integer activeNumber = courier.activeOrderNumber();
        if (activeNumber == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(orderRepository.findByNumber(activeNumber));
    }

    /**
     * Marks the courier's assigned READY order as PICKED_UP (BR-14, BR-16).
     */
    public Order pickUpOrder(String courierId, int orderNumber) {
        String actor = "courier:" + courierId;
        try {
            Courier courier = getCourier(courierId);
            Order order = requireOrder(orderNumber);

            order.pickUp(courier.id());
            orderRepository.save(order);

            auditLogger.logOperation(actor, "PICK_UP_ORDER", "Picked up order #" + orderNumber);
            return order;
        } catch (RuntimeException ex) {
            auditLogger.logRefusal(actor, "PICK_UP_ORDER", ex.getMessage());
            throw ex;
        }
    }

    /**
     * Marks the courier's assigned PICKED_UP order as DELIVERED, updates courier location
     * to the customer's district, frees the courier, and dispatches any waiting order (BR-15, BR-16).
     */
    public Order deliverOrder(String courierId, int orderNumber) {
        String actor = "courier:" + courierId;
        try {
            Courier courier = getCourier(courierId);
            Order order = requireOrder(orderNumber);

            order.deliver(courier.id());
            courier.completeDelivery(order.deliveryAddress().district());

            orderRepository.save(order);
            courierRepository.save(courier);
            auditLogger.logOperation(actor, "DELIVER_ORDER",
                    "Delivered order #" + orderNumber + " at " + courier.currentDistrict());

            dispatcher.dispatchNextWaitingTo(courier).ifPresent(nextOrder ->
                    auditLogger.logOperation("system", "AUTO_DISPATCH",
                            "Assigned waiting order #" + nextOrder.number() + " to courier " + courier.id())
            );
            return order;
        } catch (RuntimeException ex) {
            auditLogger.logRefusal(actor, "DELIVER_ORDER", ex.getMessage());
            throw ex;
        }
    }

    /**
     * Toggles courier availability; if marked available, attempts to assign the next waiting order.
     */
    public Courier setAvailability(String courierId, boolean available) {
        String actor = "courier:" + courierId;
        try {
            Courier courier = getCourier(courierId);
            courier.setAvailable(available);
            courierRepository.save(courier);
            auditLogger.logOperation(actor, "SET_AVAILABILITY", "Available=" + available);

            if (available) {
                dispatcher.dispatchNextWaitingTo(courier).ifPresent(nextOrder ->
                        auditLogger.logOperation("system", "AUTO_DISPATCH",
                                "Assigned waiting order #" + nextOrder.number() + " to courier " + courier.id())
                );
            }
            return courier;
        } catch (RuntimeException ex) {
            auditLogger.logRefusal(actor, "SET_AVAILABILITY", ex.getMessage());
            throw ex;
        }
    }

    private Order requireOrder(int orderNumber) {
        Order order = orderRepository.findByNumber(orderNumber);
        if (order == null) {
            throw new IllegalArgumentException("Order #" + orderNumber + " not found.");
        }
        return order;
    }
}
