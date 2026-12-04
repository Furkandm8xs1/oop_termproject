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
import foodflow.infrastructure.JsonRestaurantLoader;
import foodflow.ui.ConsoleUI;

/** Creates and connects the objects, then starts the console UI. */
public final class App {

    private static final String DEFAULT_DATA_FILE = "data/restaurants.json";

    /**
     * ASCII-art title printed once at startup (backslashes are doubled for the Java
     * text block).
     */
    private static final String BANNER = """
             _____                 _ _____ _
            |  ___|__   ___   __| |  ___| | _____      __
            | |_ / _ \\ / _ \\ / _` | |_  | |/ _ \\ \\ /\\ / /
            |  _| (_) | (_) | (_| |  _| | | (_) \\ V  V /
            |_|  \\___/ \\___/ \\__,_|_|   |_|\\___/ \\_/\\_/
            """;

    private App() {
    }

    /**
     * Data file: first argument, else the FOODFLOW_DATA environment variable, else
     * data/restaurants.json.
     */
    public static void main(String[] args) {
        String dataFile = resolveDataFile(args);

        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        InputStreamReader streamReader = new InputStreamReader(System.in, StandardCharsets.UTF_8);
        BufferedReader in = new BufferedReader(streamReader);

        RestaurantCatalog catalog;
        try {
            JsonRestaurantLoader loader = new JsonRestaurantLoader();
            Path path = Path.of(dataFile);
            List<Restaurant> restaurants = loader.load(path);
            catalog = new RestaurantCatalog(restaurants);
        } catch (DataLoadException | IllegalArgumentException e) {
            System.err.println("Cannot start FoodFlow: " + e.getMessage());
            System.exit(1);
            return;
        }

        out.println(BANNER);

        CustomerRegistry customers = new CustomerRegistry();
        OrderNumberGenerator orderNumbers = new OrderNumberGenerator();
        boolean echo = isEchoEnabled();

        ConsoleUI ui = new ConsoleUI(catalog, customers, orderNumbers, in, out, echo);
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
