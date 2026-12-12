package foodflow.domain;

import foodflow.domain.model.Cart;
import foodflow.domain.model.CartLine;
import foodflow.domain.model.OrderLine;
import foodflow.domain.model.Restaurant;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * A placed cash-on-delivery order. Immutable line snapshot of the cart at the moment of ordering,
 * with controlled lifecycle transitions (BR-13, BR-14) and courier assignment (BR-15, BR-16).
 */
public final class Order {

    private final int number;
    private OrderStatus status;
    private final Customer customer;
    private final DeliveryAddress deliveryAddress;
    private final String restaurantId;
    private final String restaurantName;
    private final String restaurantDistrict;
    private final List<OrderLine> lines;
    private final BigDecimal subtotal;
    private final BigDecimal deliveryFee;
    private final BigDecimal total;
    private Integer prepMinutes;
    private String rejectionReason;
    private String assignedCourierId;

    private Order(int number, Customer customer, String restaurantId, String restaurantName,
                  String restaurantDistrict, List<OrderLine> lines,
                  BigDecimal subtotal, BigDecimal deliveryFee, BigDecimal total) {
        this.number = number;
        this.status = OrderStatus.PLACED;
        this.customer = customer;
        this.deliveryAddress = customer.address();
        this.restaurantId = restaurantId;
        this.restaurantName = restaurantName;
        this.restaurantDistrict = restaurantDistrict;
        this.lines = List.copyOf(lines);
        this.subtotal = subtotal;
        this.deliveryFee = deliveryFee;
        this.total = total;
    }

    /**
     * Places an order for the cart's content after verifying checkout rules (BR-4, BR-6, BR-7, BR-10, BR-11, BR-12, BR-17).
     */
    public static Order place(OrderNumberGenerator numbers,
                              Customer customer,
                              Cart cart,
                              BigDecimal deliveryFee,
                              Clock clock) {
        if (numbers == null) {
            throw new IllegalArgumentException("Order number generator is required.");
        }
        if (customer == null) {
            throw new IllegalStateException("Identify yourself first (register or login) before ordering.");
        }
        if (cart == null || cart.isEmpty()) {
            throw new IllegalStateException("Your cart is empty. Add items before ordering.");
        }
        cart.validateReadyForCheckout(clock);

        BigDecimal scaledFee = Texts.money(deliveryFee, "Delivery fee");
        if (scaledFee.signum() < 0) {
            throw new IllegalArgumentException("Delivery fee must not be negative.");
        }

        Restaurant restaurant = cart.restaurant();
        List<OrderLine> snapshot = new ArrayList<>();
        for (CartLine cartLine : cart.lines()) {
            OrderLine orderLine = OrderLine.snapshotOf(cartLine);
            snapshot.add(orderLine);
        }

        int orderNumber = numbers.next();
        BigDecimal cartSubtotal = cart.subtotal();
        BigDecimal cartTotal = cart.totalWithFee(scaledFee);

        Order order = new Order(orderNumber, customer, restaurant.id(), restaurant.name(),
                restaurant.district(), snapshot, cartSubtotal, scaledFee, cartTotal);

        cart.clear();
        customer.addOrder(order);
        return order;
    }

    /**
     * Reconstitutes a persisted order from storage (e.g. JsonOrderRepository) without re-running cart placement.
     */
    public static Order reconstitute(int number, OrderStatus status, Customer customer,
                                     String restaurantId, String restaurantName, String restaurantDistrict,
                                     List<OrderLine> lines, BigDecimal subtotal, BigDecimal deliveryFee,
                                     BigDecimal total, Integer prepMinutes, String rejectionReason,
                                     String assignedCourierId) {
        Order order = new Order(number, customer, restaurantId, restaurantName,
                restaurantDistrict, lines, subtotal, deliveryFee, total);
        order.status = status;
        order.prepMinutes = prepMinutes;
        order.rejectionReason = rejectionReason;
        order.assignedCourierId = assignedCourierId;
        customer.addOrder(order);
        return order;
    }

    /** GRASP Information Expert (BR-13, BR-14): Accepts a PLACED order with 5..90 prep minutes. */
    public void accept(int prepMinutes) {
        if (status != OrderStatus.PLACED) {
            throw new IllegalStateException("Only PLACED orders can be accepted (current: " + status + ").");
        }
        if (prepMinutes < 5 || prepMinutes > 90) {
            throw new IllegalArgumentException("Preparation time must be between 5 and 90 minutes.");
        }
        this.prepMinutes = prepMinutes;
        this.status = OrderStatus.ACCEPTED;
    }

    /** GRASP Information Expert (BR-13, BR-14): Rejects a PLACED order with a non-blank reason. */
    public void reject(String reason) {
        if (status != OrderStatus.PLACED) {
            throw new IllegalStateException("Only PLACED orders can be rejected (current: " + status + ").");
        }
        this.rejectionReason = Texts.requireText(reason, "Rejection reason");
        this.status = OrderStatus.REJECTED;
    }

    /** GRASP Information Expert (BR-14): Marks an ACCEPTED order as READY for courier pickup. */
    public void markReady() {
        if (status != OrderStatus.ACCEPTED) {
            throw new IllegalStateException("Only ACCEPTED orders can be marked READY (current: " + status + ").");
        }
        this.status = OrderStatus.READY;
    }

    /** GRASP Information Expert (BR-13, BR-14): Cancels a PLACED order for the owning customer. */
    public void cancel(String customerEmail) {
        if (!belongsToCustomer(customerEmail)) {
            throw new IllegalArgumentException("You can only cancel your own orders.");
        }
        if (status != OrderStatus.PLACED) {
            throw new IllegalStateException("Only PLACED orders can be cancelled (current: " + status + ").");
        }
        this.status = OrderStatus.CANCELLED;
    }

    /** Assigns a courier ID to an ACCEPTED order (BR-15). */
    public void assignCourier(String courierId) {
        if (status != OrderStatus.ACCEPTED) {
            throw new IllegalStateException("Courier can only be assigned to an ACCEPTED order.");
        }
        this.assignedCourierId = Texts.requireText(courierId, "Courier ID");
    }

    /** GRASP Information Expert (BR-14, BR-16): Assigned courier picks up a READY order. */
    public void pickUp(String courierId) {
        if (!isAssignedToCourier(courierId)) {
            throw new IllegalArgumentException("Order #" + number + " is not assigned to courier " + courierId + ".");
        }
        if (status != OrderStatus.READY) {
            throw new IllegalStateException("Order #" + number + " must be READY before pickup (current: " + status + ").");
        }
        this.status = OrderStatus.PICKED_UP;
    }

    /** GRASP Information Expert (BR-14, BR-16): Assigned courier delivers a PICKED_UP order. */
    public void deliver(String courierId) {
        if (!isAssignedToCourier(courierId)) {
            throw new IllegalArgumentException("Order #" + number + " is not assigned to courier " + courierId + ".");
        }
        if (status != OrderStatus.PICKED_UP) {
            throw new IllegalStateException("Order #" + number + " must be PICKED_UP before delivery (current: " + status + ").");
        }
        this.status = OrderStatus.DELIVERED;
    }

    /** Returns {@code true} if this order belongs to the given restaurant ID (case-insensitive). */
    public boolean belongsToRestaurant(String targetRestaurantId) {
        return targetRestaurantId != null
                && restaurantId.equalsIgnoreCase(targetRestaurantId.trim());
    }

    /** Returns {@code true} if this order belongs to the customer with the given e-mail (case-insensitive). */
    public boolean belongsToCustomer(String customerEmail) {
        return customerEmail != null
                && customer.email().equalsIgnoreCase(customerEmail.trim());
    }

    /** Returns {@code true} if this order is currently assigned to the given courier ID (case-insensitive). */
    public boolean isAssignedToCourier(String courierId) {
        return assignedCourierId != null && courierId != null
                && assignedCourierId.equalsIgnoreCase(courierId.trim());
    }

    public int number() {
        return number;
    }

    public OrderStatus status() {
        return status;
    }

    public Customer customer() {
        return customer;
    }

    public DeliveryAddress deliveryAddress() {
        return deliveryAddress;
    }

    public String restaurantId() {
        return restaurantId;
    }

    public String restaurantName() {
        return restaurantName;
    }

    public String restaurantDistrict() {
        return restaurantDistrict;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public BigDecimal subtotal() {
        return subtotal;
    }

    public BigDecimal deliveryFee() {
        return deliveryFee;
    }

    public BigDecimal total() {
        return total;
    }

    public Integer prepMinutes() {
        return prepMinutes;
    }

    public String rejectionReason() {
        return rejectionReason;
    }

    public String assignedCourierId() {
        return assignedCourierId;
    }
}
