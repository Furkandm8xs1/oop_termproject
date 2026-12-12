package foodflow.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import foodflow.dal.CourierJsonMapper;
import foodflow.dal.CustomerJsonMapper;
import foodflow.dal.DistrictJsonMapper;
import foodflow.dal.FileAuditLogger;
import foodflow.dal.JsonCourierRepository;
import foodflow.dal.JsonCustomerRepository;
import foodflow.dal.JsonDistrictRepository;
import foodflow.dal.JsonFileStore;
import foodflow.dal.JsonOrderRepository;
import foodflow.dal.JsonRestaurantRepository;
import foodflow.dal.OrderJsonMapper;
import foodflow.dal.RestaurantJsonMapper;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.controllers.CourierController;
import foodflow.domain.controllers.CustomerController;
import foodflow.domain.controllers.OwnerController;
import foodflow.domain.services.CourierDispatcher;
import foodflow.domain.services.DeliveryFeeCalculator;

/**
 * Runs whole console sessions with the real JSON DAL on copies of the data files in a temporary
 * folder, at a fixed time (Friday 20 Nov 2026, 21:30), so the project's data folder is never changed.
 */
class ConsoleUITest {

    @TempDir
    Path tempDir;

    @Test
    void customerOwnerAndCourierWorkThroughOneOrder_BR9() throws IOException {
        String output = runSession(
                "unknowncmd",
                "add R01-01 2",
                "login owner R01 0000",
                "register --name Ali Yılmaz --email ali@example.com --district Kadıköy --street Moda Cad. 5",
                "restaurants --cuisine Turkish",
                "menu R01",
                "add R01-01 1",
                "order",
                "add R01-01 1",
                "order",
                "orders",
                "cart",
                "login courier C01 0000",
                "login courier C01 1111",
                "online",
                "login owner R01 1120",
                "orders",
                "accept 1001 20",
                "ready 1001",
                "login courier C01 1111",
                "pickup 1001",
                "deliver 1001",
                "logout",
                "exit");

        assertTrue(output.contains("Error: Unknown command 'unknowncmd'"));
        assertTrue(output.contains("Error: Please log in as a customer first"));
        assertTrue(output.contains("Error: Invalid PIN for restaurant R01"));
        assertTrue(output.contains("Registered Ali Yılmaz <ali@example.com>. You are logged in."));
        assertTrue(output.contains("customer ali@example.com > "));
        assertTrue(output.contains("Kebapçı Mehmet"));
        assertTrue(output.contains("is below the minimum basket"));
        assertTrue(output.contains("Order #1001  status: PLACED"));
        assertTrue(output.contains("#1001  Kebapçı Mehmet"));
        assertTrue(output.contains("Your cart is empty."));
        assertTrue(output.contains("Error: Invalid PIN for courier C01"));
        assertTrue(output.contains("You are online."));
        assertTrue(output.contains("Logged in as owner of Kebapçı Mehmet."));
        assertTrue(output.contains("Order #1001 accepted (ready in 20 min). Courier C01"));
        assertTrue(output.contains("Order #1001 is READY."));
        assertTrue(output.contains("Order #1001 picked up."));
        assertTrue(output.contains("Order #1001 delivered."));
        assertTrue(output.contains("Logged out."));
        assertTrue(output.contains("Goodbye."));
    }

    @Test
    void roleCommandsAreRefusedForTheWrongRole() throws IOException {
        String output = runSession(
                "accept 1001 20",
                "pickup 1001",
                "login customer nobody@example.com",
                "login boss X",
                "exit");

        assertTrue(output.contains("Error: Please log in as a restaurant owner first"));
        assertTrue(output.contains("Error: Please log in as a courier first"));
        assertTrue(output.contains("Error: No customer with e-mail 'nobody@example.com'"));
        assertTrue(output.contains("Error: Use: login customer EMAIL"));
    }

    @Test
    void failedLoginKeepsCurrentActiveSessionIntact_BR9() throws IOException {
        String output = runSession(
                "login owner R01 1120",
                "login courier C01 9999",
                "login customer nobody@example.com",
                "orders",
                "exit");

        assertTrue(output.contains("Logged in as owner of Kebapçı Mehmet."));
        assertTrue(output.contains("Error: Invalid PIN for courier C01"));
        assertTrue(output.contains("Error: No customer with e-mail 'nobody@example.com'"));
        assertTrue(output.contains("owner R01 > orders"));

        String auditContent = Files.readString(tempDir.resolve("foodflow.log"), StandardCharsets.UTF_8);
        long ownerLoginCount = auditContent.lines().filter(l -> l.contains("loginOwner") && !l.contains("REFUSED")).count();
        org.junit.jupiter.api.Assertions.assertEquals(1L, ownerLoginCount);
    }

    /** Builds the application like App does, runs the given lines and returns everything printed. */
    private String runSession(String... lines) throws IOException {
        Path restaurantsFile = copyDataFile("restaurants.json");
        Path districtsFile = copyDataFile("districts.json");
        Path couriersFile = copyDataFile("couriers.json");
        ZoneId istanbul = ZoneId.of("Europe/Istanbul");
        Clock clock = Clock.fixed(LocalDateTime.of(2026, 11, 20, 21, 30).atZone(istanbul).toInstant(), istanbul);

        JsonFileStore store = new JsonFileStore();
        JsonRestaurantRepository restaurants = new JsonRestaurantRepository(store,
                new RestaurantJsonMapper(), restaurantsFile, tempDir.resolve("state/menus.json"));
        JsonDistrictRepository districts = new JsonDistrictRepository(store, new DistrictJsonMapper(), districtsFile);
        JsonCourierRepository couriers = new JsonCourierRepository(store, new CourierJsonMapper(),
                couriersFile, tempDir.resolve("state/couriers.json"));
        JsonCustomerRepository customers = new JsonCustomerRepository(store, new CustomerJsonMapper(),
                tempDir.resolve("state/customers.json"));
        JsonOrderRepository orders = new JsonOrderRepository(store, new OrderJsonMapper(),
                customers, tempDir.resolve("state/orders.json"));

        districts.load();
        restaurants.load();
        couriers.load();
        customers.load();
        orders.load();

        FileAuditLogger logger = new FileAuditLogger(tempDir.resolve("foodflow.log"), clock);

        CourierDispatcher dispatcher = new CourierDispatcher(couriers, districts, orders);
        CourierController courierController = new CourierController(couriers, orders, dispatcher, logger);
        OwnerController ownerController = new OwnerController(restaurants, orders, dispatcher, logger, clock);
        CustomerController customerController = new CustomerController(restaurants, customers,
                orders, districts, new DeliveryFeeCalculator(districts), new OrderNumberGenerator(), logger, clock);

        String script = String.join("\n", lines);
        BufferedReader in = new BufferedReader(new StringReader(script));
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);

        ConsoleUI ui = new ConsoleUI(customerController, ownerController, courierController, in, out, true);
        ui.run();
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private Path copyDataFile(String name) throws IOException {
        Path target = tempDir.resolve(name);
        Files.copy(Path.of("data", name), target);
        return target;
    }
}
