package foodflow.dal;

import foodflow.domain.Customer;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.Order;
import foodflow.domain.OrderStatus;
import foodflow.domain.model.OrderLine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonCustomerAndOrderRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void customersOrdersAndWaitingQueueSurviveRestart() {
        Path customerFile = tempDir.resolve("state/customers.json");
        Path orderFile = tempDir.resolve("state/orders.json");
        JsonFileStore store = new JsonFileStore();

        JsonCustomerRepository custRepo1 = new JsonCustomerRepository(store, new CustomerJsonMapper(), customerFile);
        JsonOrderRepository orderRepo1 = new JsonOrderRepository(store, new OrderJsonMapper(), custRepo1, orderFile);
        custRepo1.load();
        orderRepo1.load();

        Customer ali = new Customer("Ali Yılmaz", "ali@example.com", new DeliveryAddress("Kadıköy", "Moda 5"));
        custRepo1.save(ali);

        OrderLine line = new OrderLine("R01-01", "Lahmacun", new BigDecimal("140.00"), 2, new BigDecimal("280.00"));
        Order order = Order.reconstitute(
                1001, OrderStatus.ACCEPTED, ali,
                "R01", "Kebapçı Mehmet", "Kadıköy",
                List.of(line),
                new BigDecimal("280.00"), new BigDecimal("29.00"), new BigDecimal("309.00"),
                20, null, null);
        orderRepo1.save(order);
        orderRepo1.enqueueWaitingOrder(1001);

        // Fresh repositories simulate a full restart (BR-18).
        JsonCustomerRepository custRepo2 = new JsonCustomerRepository(store, new CustomerJsonMapper(), customerFile);
        JsonOrderRepository orderRepo2 = new JsonOrderRepository(store, new OrderJsonMapper(), custRepo2, orderFile);
        custRepo2.load();
        orderRepo2.load();

        assertTrue(custRepo2.existsByEmail("ALI@example.com"));
        assertEquals(1001, orderRepo2.maxOrderNumber());

        Order reloaded = orderRepo2.findByNumber(1001);
        assertNotNull(reloaded);
        assertEquals(OrderStatus.ACCEPTED, reloaded.status());
        assertEquals(new BigDecimal("29.00"), reloaded.deliveryFee());
        assertEquals(20, reloaded.prepMinutes());
        assertEquals("Ali Yılmaz", reloaded.customer().name());
        assertEquals(List.of(1001), orderRepo2.waitingOrderNumbers());

        Order dequeued = orderRepo2.dequeueWaitingOrder();
        assertNotNull(dequeued);
        assertEquals(1001, dequeued.number());
        assertTrue(orderRepo2.waitingOrderNumbers().isEmpty());
    }

    @Test
    void rejectsOrderReferencingUnknownCustomer() throws IOException {
        Path customerFile = tempDir.resolve("state/customers.json");
        Path orderFile = tempDir.resolve("state/orders.json");
        Files.createDirectories(orderFile.getParent());
        Files.writeString(orderFile, """
                {
                  "orders": [
                    {
                      "number": 1001,
                      "status": "PLACED",
                      "customerEmail": "ghost@example.com",
                      "restaurantId": "R01",
                      "restaurantName": "Kebapçı Mehmet",
                      "restaurantDistrict": "Kadıköy",
                      "lines": [
                        { "itemId": "R01-01", "itemName": "Lahmacun", "unitPrice": "140.00", "quantity": 1, "lineTotal": "140.00" }
                      ],
                      "subtotal": "140.00",
                      "deliveryFee": "29.00",
                      "total": "169.00",
                      "preparationMinutes": null,
                      "rejectionReason": null,
                      "assignedCourierId": null
                    }
                  ],
                  "waitingQueue": []
                }
                """, StandardCharsets.UTF_8);

        JsonFileStore store = new JsonFileStore();
        JsonCustomerRepository custRepo = new JsonCustomerRepository(store, new CustomerJsonMapper(), customerFile);
        JsonOrderRepository orderRepo = new JsonOrderRepository(store, new OrderJsonMapper(), custRepo, orderFile);
        custRepo.load();

        assertThrows(DataAccessException.class, orderRepo::load);
    }
}
