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
import java.util.List;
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
import foodflow.dal.OrderJsonMapper;
import foodflow.domain.CustomerRegistry;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.Restaurant;
import foodflow.domain.RestaurantCatalog;
import foodflow.infrastructure.DataLoadException;
import foodflow.infrastructure.JsonRestaurantLoader;
import foodflow.ui.ConsoleUI;

/** Creates and connects the objects, then starts the console UI. */
public final class App {

    private static final String DEFAULT_DATA_FILE = "data/restaurants.json";
    private static final String DEFAULT_DISTRICTS_FILE = "data/districts.json";
    private static final String DEFAULT_COURIERS_FILE = "data/couriers.json";
    private static final String DEFAULT_COURIERS_STATE_FILE = "data/state/couriers.json";
    private static final String DEFAULT_CUSTOMERS_STATE_FILE = "data/state/customers.json";
    private static final String DEFAULT_ORDERS_STATE_FILE = "data/state/orders.json";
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

        RestaurantCatalog catalog;
        JsonDistrictRepository districtRepository;
        JsonCourierRepository courierRepository;
        JsonCustomerRepository customerRepository;
        JsonOrderRepository orderRepository;
        FileAuditLogger auditLogger;

        try {
            JsonRestaurantLoader loader = new JsonRestaurantLoader();
            List<Restaurant> restaurants = loader.load(Path.of(dataFile));
            catalog = new RestaurantCatalog(restaurants);

            JsonFileStore store = new JsonFileStore();
            districtRepository = new JsonDistrictRepository(
                    store, new DistrictJsonMapper(), Path.of(DEFAULT_DISTRICTS_FILE));
            courierRepository = new JsonCourierRepository(
                    store, new CourierJsonMapper(),
                    Path.of(DEFAULT_COURIERS_FILE), Path.of(DEFAULT_COURIERS_STATE_FILE));
            customerRepository = new JsonCustomerRepository(
                    store, new CustomerJsonMapper(), Path.of(DEFAULT_CUSTOMERS_STATE_FILE));
            orderRepository = new JsonOrderRepository(
                    store, new OrderJsonMapper(), customerRepository, Path.of(DEFAULT_ORDERS_STATE_FILE));

            // Load in dependency order (BR-18): customers before orders.
            districtRepository.load();
            courierRepository.load();
            customerRepository.load();
            orderRepository.load();

            auditLogger = new FileAuditLogger(Path.of(DEFAULT_AUDIT_FILE), clock);
        } catch (DataLoadException | DataAccessException | IllegalArgumentException e) {
            System.err.println("Cannot start FoodFlow: " + e.getMessage());
            System.exit(1);
            return;
        }

        out.println(BANNER);

        CustomerRegistry customers = new CustomerRegistry();
        int maxPersisted = orderRepository.maxOrderNumber();
        int firstNumber = Math.max(OrderNumberGenerator.FIRST_NUMBER, maxPersisted + 1);
        OrderNumberGenerator orderNumbers = new OrderNumberGenerator(firstNumber);
        boolean echo = isEchoEnabled();

        ConsoleUI ui = new ConsoleUI(catalog, customers, orderNumbers,
                orderRepository, courierRepository, districtRepository, auditLogger,
                in, out, echo);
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
