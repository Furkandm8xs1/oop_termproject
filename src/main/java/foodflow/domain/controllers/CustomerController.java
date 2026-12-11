package foodflow.domain.controllers;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.RestaurantRepository;

/**
 * Receives every customer system operation from the console and coordinates the domain
 * objects and repositories that carry it out (F1–F7, F15, F18).
 *
 * <p>GRASP Controller: the UI forwards each system event here and only prints the result;
 * no business rule lives in the UI. Every operation and every refusal is written to the
 * {@link AuditLogger} (F18).
 *
 * <p>This first version covers browsing (Browse Restaurants, View Menu); the cart, identify and
 * order operations of the DCD (docs/design/diagrams/dcd-customer-controller.puml) are added as their
 * domain classes and repositories land on main.
 */
public final class CustomerController {

    // SOLID DIP: depends only on domain-owned interfaces; the JSON DAL is injected by App.
    private final RestaurantRepository restaurants;
    private final AuditLogger logger;
    // Injected so --time and tests control "now" (BR-10); the controller never reads the system clock.
    private final Clock clock;

    /**
     * Creates the controller with its collaborators (constructor injection, Week 8).
     *
     * @param restaurants restaurant repository (DAL)
     * @param logger      audit logger for operations and refusals (F18)
     * @param clock       application clock, shifted by {@code --time}
     */
    public CustomerController(RestaurantRepository restaurants, AuditLogger logger, Clock clock) {
        if (restaurants == null || logger == null || clock == null) {
            throw new IllegalArgumentException("CustomerController needs a restaurant repository, a logger and a clock.");
        }
        this.restaurants = restaurants;
        this.logger = logger;
        this.clock = clock;
    }

    /**
     * Lists restaurants, optionally filtered by cuisine and/or district (F2, F3), each marked
     * open or closed at the application clock's time (BR-10).
     *
     * @param cuisine  cuisine filter, or {@code null}/blank for any
     * @param district district filter, or {@code null}/blank for any
     * @return matching restaurants in catalog order; empty when nothing matches
     */
    public List<RestaurantSummary> listRestaurants(String cuisine, String district) {
        List<RestaurantSummary> result = new ArrayList<>();
        List<Restaurant> allRestaurants = restaurants.findAll();
        for (Restaurant restaurant : allRestaurants) {
            // GRASP Information Expert: Restaurant decides whether it matches and whether it is open.
            if (restaurant.matches(cuisine, district)) {
                boolean open = restaurant.isOpenAt(clock);
                // GRASP Creator: the controller builds the read model it returns to the UI.
                RestaurantSummary summary = new RestaurantSummary(restaurant.id(), restaurant.name(),
                        restaurant.cuisine(), restaurant.district(), restaurant.minimumBasket(), open);
                result.add(summary);
            }
        }
        String detail = "cuisine=" + filterText(cuisine) + ", district=" + filterText(district)
                + ", results=" + result.size();
        logger.logOperation(actorLabel(), "listRestaurants", detail);
        return result;
    }

    /**
     * Returns the restaurant whose menu the customer wants to see (F4). The UI prints it with
     * {@code ConsoleFormatter.menu}, which groups items by category and marks unavailable ones.
     *
     * @param restaurantId restaurant ID, case-insensitive (e.g. {@code r01})
     * @return the restaurant with its live menu
     * @throws IllegalArgumentException when the ID is blank or no restaurant has it (refusal is logged)
     */
    public Restaurant viewMenu(String restaurantId) {
        Restaurant restaurant = null;
        if (restaurantId != null && !restaurantId.isBlank()) {
            restaurant = restaurants.findById(restaurantId.trim());
        }
        if (restaurant == null) {
            String reason = "Unknown restaurant '" + restaurantId + "'. Type 'restaurants' to see the list.";
            logger.logRefusal(actorLabel(), "viewMenu", reason);
            throw new IllegalArgumentException(reason);
        }
        logger.logOperation(actorLabel(), "viewMenu", restaurant.id());
        return restaurant;
    }

    /** Who the log line is about; becomes the customer's e-mail once login is added (F1). */
    private String actorLabel() {
        return "guest";
    }

    private static String filterText(String filter) {
        if (filter == null || filter.isBlank()) {
            return "any";
        }
        return filter.trim();
    }
}
