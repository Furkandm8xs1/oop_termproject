package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import foodflow.domain.Customer;
import foodflow.domain.Order;
import foodflow.domain.repositories.CustomerRepository;
import foodflow.domain.repositories.OrderRepository;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * JSON-backed implementation of {@link OrderRepository} storing orders and the FIFO waiting queue
 * in {@code data/state/orders.json} (F13, F17, BR-15, BR-18).
 *
 * <p>SOLID — DIP &amp; LSP: resolves each order's {@link Customer} through {@link CustomerRepository}
 * and validates all entries into local collections before committing so partial data is never loaded (BR-18).
 */
public class JsonOrderRepository implements OrderRepository {

    // SOLID DIP & LSP: persists orders and FIFO waiting queue atomically; zero business rules in DAL.
    private final JsonFileStore store;
    private final OrderJsonMapper mapper;
    private final CustomerRepository customers;
    private final Path stateFile;
    private Map<Integer, Order> ordersByNumber = new TreeMap<>();
    private Deque<Integer> waitingQueue = new ArrayDeque<>();

    /** Creates an order repository backed by the given state file and customer repository. */
    public JsonOrderRepository(JsonFileStore store,
                               OrderJsonMapper mapper,
                               CustomerRepository customers,
                               Path stateFile) {
        this.store = store;
        this.mapper = mapper;
        this.customers = customers;
        this.stateFile = stateFile;
    }

    /**
     * Loads all orders and the FIFO waiting queue from {@code data/state/orders.json} (BR-18).
     * Throws {@link DataAccessException} on missing customers, duplicate numbers, or invalid queue entries.
     */
    public void load() {
        JsonObject root = store.readOptional(stateFile);
        if (root == null) {
            this.ordersByNumber = new TreeMap<>();
            this.waitingQueue = new ArrayDeque<>();
            return;
        }

        JsonArray ordersArray = JsonFieldReader.requireArray(root, "orders");
        Map<Integer, Order> loadedOrders = new TreeMap<>();

        for (JsonElement element : ordersArray) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Each entry in 'orders' must be a JSON object.");
            }
            JsonObject orderJson = element.getAsJsonObject();
            String email = mapper.customerEmailOf(orderJson);
            Customer customer = customers.findByEmail(email);
            if (customer == null) {
                throw new DataAccessException("Order references unknown customer email: '" + email + "'.");
            }

            Order order = mapper.fromJson(orderJson, customer);
            if (loadedOrders.containsKey(order.number())) {
                throw new DataAccessException("Duplicate order number in state file: #" + order.number());
            }
            loadedOrders.put(order.number(), order);
        }

        JsonArray queueArray = JsonFieldReader.requireArray(root, "waitingQueue");
        Deque<Integer> loadedQueue = new ArrayDeque<>();
        for (JsonElement element : queueArray) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
                throw new DataAccessException("Each entry in 'waitingQueue' must be an integer.");
            }
            int orderNumber;
            try {
                orderNumber = element.getAsBigDecimal().intValueExact();
            } catch (ArithmeticException | NumberFormatException e) {
                throw new DataAccessException("Invalid order number in 'waitingQueue'.", e);
            }
            if (!loadedOrders.containsKey(orderNumber)) {
                throw new DataAccessException("Waiting queue references unknown order #" + orderNumber);
            }
            if (!loadedQueue.contains(orderNumber)) {
                loadedQueue.addLast(orderNumber);
            }
        }

        // Commit only after every entry is valid (BR-18: no partial data).
        this.ordersByNumber = loadedOrders;
        this.waitingQueue = loadedQueue;
    }

    @Override
    public Order findByNumber(int orderNumber) {
        return ordersByNumber.get(orderNumber);
    }

    @Override
    public List<Order> findByRestaurantId(String restaurantId) {
        if (restaurantId == null) {
            return List.of();
        }
        String wanted = JsonFieldReader.normalizeKey(restaurantId);
        List<Order> result = new ArrayList<>();
        for (Order order : ordersByNumber.values()) {
            if (JsonFieldReader.normalizeKey(order.restaurantId()).equals(wanted)) {
                result.add(order);
            }
        }
        return result;
    }

    @Override
    public List<Order> findByCustomerEmail(String customerEmail) {
        if (customerEmail == null) {
            return List.of();
        }
        String wanted = customerEmail.trim();
        List<Order> result = new ArrayList<>();
        for (Order order : ordersByNumber.values()) {
            if (order.customer().email().equalsIgnoreCase(wanted)) {
                result.add(order);
            }
        }
        return result;
    }

    @Override
    public List<Order> findAll() {
        return List.copyOf(new ArrayList<>(ordersByNumber.values()));
    }

    @Override
    public void save(Order order) {
        if (order == null) {
            throw new DataAccessException("Order must not be null.");
        }
        ordersByNumber.put(order.number(), order);
        writeAll();
    }

    @Override
    public int maxOrderNumber() {
        int max = 0;
        for (int number : ordersByNumber.keySet()) {
            if (number > max) {
                max = number;
            }
        }
        return max;
    }

    @Override
    public void enqueueWaitingOrder(int orderNumber) {
        if (!waitingQueue.contains(orderNumber)) {
            waitingQueue.addLast(orderNumber);
            writeAll();
        }
    }

    @Override
    public Order dequeueWaitingOrder() {
        while (!waitingQueue.isEmpty()) {
            int nextNumber = waitingQueue.removeFirst();
            writeAll();
            Order order = ordersByNumber.get(nextNumber);
            if (order != null) {
                return order;
            }
        }
        return null;
    }

    @Override
    public List<Integer> waitingOrderNumbers() {
        return List.copyOf(new ArrayList<>(waitingQueue));
    }

    private void writeAll() {
        JsonArray ordersArray = new JsonArray();
        for (Order order : ordersByNumber.values()) {
            ordersArray.add(mapper.toJson(order));
        }

        JsonArray queueArray = new JsonArray();
        for (Integer number : waitingQueue) {
            queueArray.add(number);
        }

        JsonObject root = new JsonObject();
        root.add("orders", ordersArray);
        root.add("waitingQueue", queueArray);
        store.writeAtomically(stateFile, root);
    }
}
