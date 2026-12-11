package foodflow.domain.repositories;

import java.util.List;
import foodflow.domain.Order;

/**
 * Domain-owned repository interface for {@link Order} aggregates and the FIFO waiting queue (BR-15).
 * SOLID (DIP & ISP): Persists order state transitions and waiting-queue changes atomically (BR-18).
 */
public interface OrderRepository {
    Order findByNumber(int orderNumber);
    List<Order> findByRestaurantId(String restaurantId);
    List<Order> findByCustomerEmail(String customerEmail);
    List<Order> findAll();
    void save(Order order);
    int maxOrderNumber();
    void enqueueWaitingOrder(int orderNumber);
    Order dequeueWaitingOrder();
    List<Integer> waitingOrderNumbers();
}
