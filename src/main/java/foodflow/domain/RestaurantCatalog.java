package foodflow.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The collection of all restaurants the customer can order from. */
public final class RestaurantCatalog {

    private final List<Restaurant> restaurants;

    public RestaurantCatalog(List<Restaurant> restaurants) {
        if (restaurants == null) {
            throw new IllegalArgumentException("Restaurants are required.");
        }
        Set<String> restaurantIds = new HashSet<>();
        Set<String> itemIds = new HashSet<>();
        for (Restaurant restaurant : restaurants) {
            String normalizedRestaurantId = Texts.normalize(restaurant.id());
            if (!restaurantIds.add(normalizedRestaurantId)) {
                throw new IllegalArgumentException("Duplicate restaurant id: " + restaurant.id());
            }
            for (MenuItem item : restaurant.menu()) {
                String normalizedItemId = Texts.normalize(item.id());
                if (!itemIds.add(normalizedItemId)) {
                    throw new IllegalArgumentException("Duplicate menu item id across restaurants: " + item.id());
                }
            }
        }
        this.restaurants = List.copyOf(restaurants);
    }

    public List<Restaurant> all() {
        return restaurants;
    }

    public Restaurant findById(String restaurantId) {
        String wanted = Texts.normalize(restaurantId);
        for (Restaurant restaurant : restaurants) {
            String currentId = Texts.normalize(restaurant.id());
            if (currentId.equals(wanted)) {
                return restaurant;
            }
        }
        return null;
    }

    public Restaurant getById(String restaurantId) {
        Restaurant restaurant = findById(restaurantId);
        if (restaurant == null) {
            throw new IllegalArgumentException("Unknown restaurant: " + restaurantId);
        }
        return restaurant;
    }

    public Restaurant findByItemId(String itemId) {
        for (Restaurant restaurant : restaurants) {
            MenuItem found = restaurant.findItem(itemId);
            if (found != null) {
                return restaurant;
            }
        }
        return null;
    }

    public Restaurant getByItemId(String itemId) {
        Restaurant restaurant = findByItemId(itemId);
        if (restaurant == null) {
            throw new IllegalArgumentException("Unknown menu item: " + itemId);
        }
        return restaurant;
    }

    /** Filters by cuisine and/or district; null or blank means "any". */
    public List<Restaurant> search(String cuisine, String district) {
        List<Restaurant> matches = new ArrayList<>();
        for (Restaurant restaurant : restaurants) {
            if (restaurant.matches(cuisine, district)) {
                matches.add(restaurant);
            }
        }
        return List.copyOf(matches);
    }
}
