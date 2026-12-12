package foodflow;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import foodflow.dal.CourierJsonMapper;
import foodflow.dal.CustomerJsonMapper;
import foodflow.dal.DataAccessException;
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
import foodflow.ui.ConsoleUI;

/**
 * Composition root of FoodFlow: creates the Clock, DAL repositories, domain services,
 * three controllers and console UI via constructor injection (SOLID DIP, D6).
 */
public final class App {

    // Composition Root (D6): the only class that names concrete foodflow.dal implementations.
    private static final String DEFAULT_DATA_FILE = "data/restaurants.json";
    private static final String DEFAULT_DISTRICTS_FILE = "data/districts.json";
    private static final String DEFAULT_COURIERS_FILE = "data/couriers.json";
    private static final String MENU_STATE_FILE = "data/state/menus.json";
    private static final String COURIERS_STATE_FILE = "data/state/couriers.json";
    private static final String CUSTOMERS_STATE_FILE = "data/state/customers.json";
    private static final String ORDERS_STATE_FILE = "data/state/orders.json";
    private static final String DEFAULT_AUDIT_FILE = "logs/foodflow.log";

    private static final String BANNER = """
             _____                 _ _____ _
            |  ___|__   ___   __| |  ___| | _____      __
            | |_ / _ \\ / _ \\ / _` | |_  | |/ _ \\ \\ /\\ / /
            |  _| (_) | (_) | (_| |  _| | | (_) \\ V  V /
            |_|  \\___/ \\___/ \\__,_|_|   |_|\\___/ \\_/\\_/
            """;

    private App() {
    }

    /** Starts the FoodFlow console application. */
    public static void main(String[] args) {
        Clock clock;
        String dataFile;
        try {
            clock = createClock(args);
            dataFile = resolveDataFile(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Cannot start FoodFlow: " + e.getMessage());
            System.exit(1);
            return;
        }

        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        InputStreamReader streamReader = new InputStreamReader(System.in, StandardCharsets.UTF_8);
        BufferedReader in = new BufferedReader(streamReader);

        JsonFileStore store = new JsonFileStore();
        JsonDistrictRepository districtRepository = new JsonDistrictRepository(
                store, new DistrictJsonMapper(), Path.of(DEFAULT_DISTRICTS_FILE));
        JsonRestaurantRepository restaurantRepository = new JsonRestaurantRepository(
                store, new RestaurantJsonMapper(), Path.of(dataFile), Path.of(MENU_STATE_FILE));
        JsonCourierRepository courierRepository = new JsonCourierRepository(
                store, new CourierJsonMapper(), Path.of(DEFAULT_COURIERS_FILE), Path.of(COURIERS_STATE_FILE));
        JsonCustomerRepository customerRepository = new JsonCustomerRepository(
                store, new CustomerJsonMapper(), Path.of(CUSTOMERS_STATE_FILE));
        JsonOrderRepository orderRepository = new JsonOrderRepository(
                store, new OrderJsonMapper(), customerRepository, Path.of(ORDERS_STATE_FILE));

        try {
            // Load everything in dependency order before any controller exists (BR-18).
            districtRepository.load();
            restaurantRepository.load();
            courierRepository.load();
            customerRepository.load();
            orderRepository.load();
        } catch (DataAccessException | IllegalArgumentException e) {
            System.err.println("Cannot start FoodFlow: " + e.getMessage());
            System.exit(1);
            return;
        }

        out.println(BANNER);

        int maxPersisted = orderRepository.maxOrderNumber();
        int firstNumber = Math.max(OrderNumberGenerator.FIRST_NUMBER, maxPersisted + 1);
        OrderNumberGenerator orderNumbers = new OrderNumberGenerator(firstNumber);

        FileAuditLogger auditLogger = new FileAuditLogger(Path.of(DEFAULT_AUDIT_FILE), clock);
        DeliveryFeeCalculator feeCalculator = new DeliveryFeeCalculator(districtRepository);
        CourierDispatcher dispatcher = new CourierDispatcher(courierRepository, districtRepository, orderRepository);

        CustomerController customerController = new CustomerController(
                restaurantRepository, customerRepository, orderRepository,
                districtRepository, feeCalculator, orderNumbers, auditLogger, clock);
        OwnerController ownerController = new OwnerController(
                restaurantRepository, orderRepository, dispatcher, auditLogger, clock);
        CourierController courierController = new CourierController(
                courierRepository, orderRepository, dispatcher, auditLogger);

        boolean echo = isEchoEnabled();
        ConsoleUI ui = new ConsoleUI(customerController, ownerController, courierController, in, out, echo);
        ui.run();
    }

    /** Creates the system clock, or a clock shifted to {@code --time=YYYY-MM-DDTHH:mm}. */
    static Clock createClock(String[] args) {
        Clock baseClock = Clock.systemDefaultZone();
        if (args != null) {
            for (String arg : args) {
                if (arg != null && arg.startsWith("--time=")) {
                    String raw = arg.substring("--time=".length()).trim();
                    try {
                        LocalDateTime target = LocalDateTime.parse(raw);
                        Duration offset = Duration.between(LocalDateTime.now(baseClock), target);
                        return Clock.offset(baseClock, offset);
                    } catch (DateTimeParseException e) {
                        throw new IllegalArgumentException(
                                "Invalid --time format (expected YYYY-MM-DDTHH:MM): " + raw, e);
                    }
                }
            }
        }
        return baseClock;
    }

    static String resolveDataFile(String[] args) {
        if (args != null) {
            for (String arg : args) {
                if (arg != null && !arg.isBlank() && !arg.startsWith("--")) {
                    return arg;
                }
            }
        }
        String fromEnv = System.getenv("FOODFLOW_DATA");
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv;
        }
        return DEFAULT_DATA_FILE;
    }

    private static boolean isEchoEnabled() {
        String echoEnv = System.getenv("FOODFLOW_ECHO");
        return Boolean.parseBoolean(echoEnv);
    }
}
