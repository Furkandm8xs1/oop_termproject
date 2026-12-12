package foodflow.domain.services;

import foodflow.domain.Order;
import foodflow.domain.OrderStatus;
import foodflow.domain.model.Courier;
import foodflow.domain.repositories.CourierRepository;
import foodflow.domain.repositories.DistrictRepository;
import foodflow.domain.repositories.OrderRepository;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

/**
 * GRASP (Pure Fabrication) & BR-15: Assigns the nearest available courier to an ACCEPTED order,
 * or enqueues the order into the FIFO waiting queue when no courier is free.
 */
public final class CourierDispatcher {

    private final CourierRepository courierRepository;
    private final DistrictRepository districtRepository;
    private final OrderRepository orderRepository;

    /** Creates the courier dispatcher with its domain repository collaborators (SOLID DIP). */
    public CourierDispatcher(CourierRepository courierRepository,
                             DistrictRepository districtRepository,
                             OrderRepository orderRepository) {
        this.courierRepository = Objects.requireNonNull(courierRepository, "CourierRepository is required");
        this.districtRepository = Objects.requireNonNull(districtRepository, "DistrictRepository is required");
        this.orderRepository = Objects.requireNonNull(orderRepository, "OrderRepository is required");
    }

    /**
     * Attempts to assign the nearest available courier to the given ACCEPTED order.
     * If no courier is available, places the order number into the FIFO waiting queue (BR-15).
     */
    public Optional<Courier> dispatch(Order order) {
        Objects.requireNonNull(order, "Order is required");
        if (order.status() != OrderStatus.ACCEPTED) {
            throw new IllegalStateException("Only ACCEPTED orders can be dispatched (current: " + order.status() + ").");
        }

        Optional<Courier> nearest = findNearestAvailableCourier(order.restaurantDistrict());
        if (nearest.isEmpty()) {
            orderRepository.enqueueWaitingOrder(order.number());
            return Optional.empty();
        }

        Courier courier = nearest.get();
        assignPair(order, courier);
        return Optional.of(courier);
    }

    /**
     * Called when a courier becomes available (e.g. after delivery or status toggle).
     * Dequeues the oldest waiting order (FIFO) and assigns it to this courier if eligible.
     */
    public Optional<Order> dispatchNextWaitingTo(Courier courier) {
        Objects.requireNonNull(courier, "Courier is required");
        if (!courier.isAvailable()) {
            return Optional.empty();
        }

        Order nextOrder;
        while ((nextOrder = orderRepository.dequeueWaitingOrder()) != null) {
            boolean waitingStatus = nextOrder.status() == OrderStatus.ACCEPTED
                    || nextOrder.status() == OrderStatus.READY;
            if (waitingStatus && nextOrder.assignedCourierId() == null) {
                assignPair(nextOrder, courier);
                return Optional.of(nextOrder);
            }
        }
        return Optional.empty();
    }

    private Optional<Courier> findNearestAvailableCourier(String targetDistrict) {
        return courierRepository.findAll().stream()
                .filter(Courier::isAvailable)
                .min(Comparator
                        .comparingDouble((Courier c) -> districtRepository.distanceKm(c.currentDistrict(), targetDistrict))
                        .thenComparing(Courier::id));
    }

    private void assignPair(Order order, Courier courier) {
        order.assignCourier(courier.id());
        courier.assignOrder(order.number());
        orderRepository.save(order);
        courierRepository.save(courier);
    }
}
