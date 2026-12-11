package foodflow.infrastructure;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import foodflow.domain.Customer;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.Order;
import foodflow.domain.OrderLine;
import foodflow.domain.OrderStatus;
import foodflow.domain.repositories.OrderRepository;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class JsonOrderRepository implements OrderRepository {

    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    private final Map<Integer, Order> orders = new LinkedHashMap<>();
    private final Deque<Integer> waitingQueue = new ArrayDeque<>();

    public JsonOrderRepository(Path file) {
        this.file = Objects.requireNonNull(file, "Order file path is required");
        loadFromFile();
    }

    private void loadFromFile() {
        if (!Files.exists(file)) {
            return;
        }
        FileDto dto;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            dto = gson.fromJson(reader, FileDto.class);
        } catch (IOException e) {
            throw new DataLoadException("Cannot read order data file: " + file, e);
        } catch (JsonParseException e) {
            throw new DataLoadException("Order data is not valid JSON: " + e.getMessage(), e);
        }
        if (dto == null) {
            return;
        }
        if (dto.orders != null) {
            for (OrderDto o : dto.orders) {
                DeliveryAddress address = new DeliveryAddress(o.deliveryDistrict, o.deliveryStreet);
                Customer customer = new Customer(o.customerName, o.customerEmail, address);
                List<OrderLine> lines = new ArrayList<>();
                if (o.lines != null) {
                    for (OrderLineDto l : o.lines) {
                        lines.add(new OrderLine(l.itemId, l.itemName, l.unitPrice, l.quantity, l.lineTotal));
                    }
                }
                Order order = Order.reconstitute(
                        o.number,
                        OrderStatus.valueOf(o.status),
                        customer,
                        o.restaurantId,
                        o.restaurantName,
                        o.restaurantDistrict,
                        lines,
                        o.subtotal,
                        o.deliveryFee,
                        o.total,
                        o.prepMinutes,
                        o.rejectionReason,
                        o.assignedCourierId
                );
                orders.put(order.number(), order);
            }
        }
        if (dto.waitingQueue != null) {
            for (Integer num : dto.waitingQueue) {
                if (num != null && !waitingQueue.contains(num)) {
                    waitingQueue.addLast(num);
                }
            }
        }
    }

    @Override
    public Order findByNumber(int orderNumber) {
        return orders.get(orderNumber);
    }

    @Override
    public List<Order> findByRestaurantId(String restaurantId) {
        if (restaurantId == null) return List.of();
        List<Order> result = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.restaurantId().equalsIgnoreCase(restaurantId.trim())) {
                result.add(o);
            }
        }
        return result;
    }

    @Override
    public List<Order> findByCustomerEmail(String customerEmail) {
        if (customerEmail == null) return List.of();
        String target = customerEmail.trim();
        List<Order> result = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.customer().email().equalsIgnoreCase(target)) {
                result.add(o);
            }
        }
        return result;
    }

    @Override
    public List<Order> findAll() {
        return new ArrayList<>(orders.values());
    }

    @Override
    public void save(Order order) {
        Objects.requireNonNull(order, "Order is required");
        orders.put(order.number(), order);
        flushToDisk();
    }

    @Override
    public int maxOrderNumber() {
        int max = 0;
        for (int num : orders.keySet()) {
            if (num > max) {
                max = num;
            }
        }
        return max;
    }

    @Override
    public void enqueueWaitingOrder(int orderNumber) {
        if (!waitingQueue.contains(orderNumber)) {
            waitingQueue.addLast(orderNumber);
            flushToDisk();
        }
    }

    @Override
    public Order dequeueWaitingOrder() {
        while (!waitingQueue.isEmpty()) {
            Integer nextNum = waitingQueue.removeFirst();
            flushToDisk();
            Order order = orders.get(nextNum);
            if (order != null) {
                return order;
            }
        }
        return null;
    }

    @Override
    public List<Integer> waitingOrderNumbers() {
        return List.copyOf(waitingQueue);
    }

    private void flushToDisk() {
        FileDto dto = new FileDto();
        dto.orders = new ArrayList<>();
        for (Order o : orders.values()) {
            OrderDto od = new OrderDto();
            od.number = o.number();
            od.status = o.status().name();
            od.customerName = o.customer().name();
            od.customerEmail = o.customer().email();
            od.deliveryDistrict = o.deliveryAddress().district();
            od.deliveryStreet = o.deliveryAddress().street();
            od.restaurantId = o.restaurantId();
            od.restaurantName = o.restaurantName();
            od.restaurantDistrict = o.restaurantDistrict();
            od.subtotal = o.subtotal();
            od.deliveryFee = o.deliveryFee();
            od.total = o.total();
            od.prepMinutes = o.prepMinutes();
            od.rejectionReason = o.rejectionReason();
            od.assignedCourierId = o.assignedCourierId();
            od.lines = new ArrayList<>();
            for (OrderLine l : o.lines()) {
                OrderLineDto ld = new OrderLineDto();
                ld.itemId = l.itemId();
                ld.itemName = l.itemName();
                ld.unitPrice = l.unitPrice();
                ld.quantity = l.quantity();
                ld.lineTotal = l.lineTotal();
                od.lines.add(ld);
            }
            dto.orders.add(od);
        }
        dto.waitingQueue = new ArrayList<>(waitingQueue);

        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Path tempFile = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                gson.toJson(dto, writer);
            }
            Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new DataLoadException("Cannot write order data file: " + file, e);
        }
    }

    private static class FileDto {
        List<OrderDto> orders;
        List<Integer> waitingQueue;
    }

    private static class OrderDto {
        int number;
        String status;
        String customerName;
        String customerEmail;
        String deliveryDistrict;
        String deliveryStreet;
        String restaurantId;
        String restaurantName;
        String restaurantDistrict;
        BigDecimal subtotal;
        BigDecimal deliveryFee;
        BigDecimal total;
        Integer prepMinutes;
        String rejectionReason;
        String assignedCourierId;
        List<OrderLineDto> lines;
    }

    private static class OrderLineDto {
        String itemId;
        String itemName;
        BigDecimal unitPrice;
        int quantity;
        BigDecimal lineTotal;
    }
}
