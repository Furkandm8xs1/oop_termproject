package foodflow.domain.controllers;

import java.util.ArrayList;
import java.util.List;

import foodflow.domain.Order;
import foodflow.domain.repositories.OrderRepository;

/** In-memory stand-in for JsonOrderRepository, used by the controller tests. */
class FakeOrderRepository implements OrderRepository {

    final List<Order> saved = new ArrayList<>();
    int saveCalls = 0;

    @Override
    public Order findByNumber(int orderNumber) {
        for (Order order : saved) {
            if (order.number() == orderNumber) {
                return order;
            }
        }
        return null;
    }

    @Override
    public List<Order> findByRestaurantId(String restaurantId) {
        List<Order> result = new ArrayList<>();
        for (Order order : saved) {
            if (order.restaurantId().equalsIgnoreCase(restaurantId)) {
                result.add(order);
            }
        }
        return result;
    }

    @Override
    public List<Order> findByCustomerEmail(String customerEmail) {
        List<Order> result = new ArrayList<>();
        for (Order order : saved) {
            if (order.customer().email().equalsIgnoreCase(customerEmail)) {
                result.add(order);
            }
        }
        return result;
    }

    @Override
    public List<Order> findAll() {
        return new ArrayList<>(saved);
    }

    @Override
    public void save(Order order) {
        saveCalls++;
        if (!saved.contains(order)) {
            saved.add(order);
        }
    }

    @Override
    public int maxOrderNumber() {
        int max = 0;
        for (Order order : saved) {
            if (order.number() > max) {
                max = order.number();
            }
        }
        return max;
    }

    @Override
    public void enqueueWaitingOrder(int orderNumber) {
        // not used by CustomerController
    }

    @Override
    public Order dequeueWaitingOrder() {
        return null;
    }

    @Override
    public List<Integer> waitingOrderNumbers() {
        return new ArrayList<>();
    }
}
