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
import foodflow.dal.DataAccessException;
import foodflow.dal.FileAuditLogger;
import foodflow.dal.JsonFileStore;
import foodflow.dal.JsonRestaurantRepository;
import foodflow.dal.RestaurantJsonMapper;
import foodflow.domain.CustomerRegistry;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.controllers.CourierController;
import foodflow.domain.controllers.CustomerController;
import foodflow.domain.services.CourierDispatcher;
import foodflow.domain.services.DeliveryFeeCalculator;
import foodflow.infrastructure.DataLoadException;
import foodflow.infrastructure.JsonCourierRepository;
import foodflow.infrastructure.JsonDistrictRepository;
import foodflow.infrastructure.JsonOrderRepository;
import foodflow.ui.ConsoleUI;

/** Creates and connects the objects, then starts the console UI. */
public final class App {

    private static final String DEFAULT_DATA_FILE = "data/restaurants.json";
    private static final String DEFAULT_DISTRICTS_FILE = "data/districts.json";
    private static final String MENU_STATE_FILE = "data/state/menus.json";
    private static final String DEFAULT_COURIERS_FILE = "data/couriers.json";
    private static final String DEFAULT_ORDERS_FILE = "data/orders.json";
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

        JsonRestaurantRepository restaurantRepository;
        JsonDistrictRepository districtRepository;
        JsonCourierRepository courierRepository;
        JsonOrderRepository orderRepository;
        FileAuditLogger auditLogger;

        try {
            restaurantRepository = new JsonRestaurantRepository(new JsonFileStore(), new RestaurantJsonMapper(),
                    Path.of(dataFile), Path.of(MENU_STATE_FILE));
            restaurantRepository.load();

            districtRepository = new JsonDistrictRepository(Path.of(DEFAULT_DISTRICTS_FILE));
            courierRepository = new JsonCourierRepository(Path.of(DEFAULT_COURIERS_FILE));
            orderRepository = new JsonOrderRepository(Path.of(DEFAULT_ORDERS_FILE));
            auditLogger = new FileAuditLogger(Path.of(DEFAULT_AUDIT_FILE), clock);
        } catch (DataLoadException | DataAccessException | IllegalArgumentException e) {
            System.err.println("Cannot start FoodFlow: " + e.getMessage());
            System.exit(1);
            return;
        }

        out.println(BANNER);

        CustomerRegistry customers = new CustomerRegistry();
        OrderNumberGenerator orderNumbers = new OrderNumberGenerator();
        int maxPersisted = orderRepository.maxOrderNumber();
        for (int i = 0; i < maxPersisted; i++) {
            orderNumbers.next();
        }
        boolean echo = isEchoEnabled();

        DeliveryFeeCalculator feeCalculator = new DeliveryFeeCalculator(districtRepository);
        CourierDispatcher dispatcher = new CourierDispatcher(courierRepository, districtRepository, orderRepository);
        CourierController courierController = new CourierController(courierRepository, orderRepository,
                dispatcher, auditLogger);
        CustomerController customerController = new CustomerController(restaurantRepository, customers,
                orderRepository, districtRepository, feeCalculator, orderNumbers, auditLogger, clock);

        ConsoleUI ui = new ConsoleUI(customerController, courierController, restaurantRepository,
                orderRepository, dispatcher, auditLogger, in, out, echo);
        ui.run();
    }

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
                        throw new IllegalArgumentException("Invalid --time format (expected YYYY-MM-DDTHH:MM): " + raw, e);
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
