package foodflow;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import foodflow.domain.CustomerRegistry;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.Restaurant;
import foodflow.domain.RestaurantCatalog;
import foodflow.infrastructure.DataLoadException;
import foodflow.infrastructure.FileAuditLogger;
import foodflow.infrastructure.JsonCourierRepository;
import foodflow.infrastructure.JsonDistrictRepository;
import foodflow.infrastructure.JsonOrderRepository;
import foodflow.infrastructure.JsonRestaurantLoader;
import foodflow.ui.ConsoleUI;

/** Creates and connects the objects, then starts the console UI. */
public final class App {

    private static final String DEFAULT_DATA_FILE = "data/restaurants.json";
    private static final String DEFAULT_DISTRICTS_FILE = "data/districts.json";
    private static final String DEFAULT_COURIERS_FILE = "data/couriers.json";
    private static final String DEFAULT_ORDERS_FILE = "data/orders.json";
    private static final String DEFAULT_AUDIT_FILE = "data/audit.log";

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
        String dataFile = resolveDataFile(args);

        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        InputStreamReader streamReader = new InputStreamReader(System.in, StandardCharsets.UTF_8);
        BufferedReader in = new BufferedReader(streamReader);

        RestaurantCatalog catalog;
        JsonDistrictRepository districtRepository;
        JsonCourierRepository courierRepository;
        JsonOrderRepository orderRepository;
        FileAuditLogger auditLogger;

        try {
            JsonRestaurantLoader loader = new JsonRestaurantLoader();
            List<Restaurant> restaurants = loader.load(Path.of(dataFile));
            catalog = new RestaurantCatalog(restaurants);

            districtRepository = new JsonDistrictRepository(Path.of(DEFAULT_DISTRICTS_FILE));
            courierRepository = new JsonCourierRepository(Path.of(DEFAULT_COURIERS_FILE));
            orderRepository = new JsonOrderRepository(Path.of(DEFAULT_ORDERS_FILE));
            auditLogger = new FileAuditLogger(Path.of(DEFAULT_AUDIT_FILE));
        } catch (DataLoadException | IllegalArgumentException e) {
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

        ConsoleUI ui = new ConsoleUI(catalog, customers, orderNumbers,
                orderRepository, courierRepository, districtRepository, auditLogger,
                in, out, echo);
        ui.run();
    }

    private static String resolveDataFile(String[] args) {
        if (args.length > 0) {
            return args[0];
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
