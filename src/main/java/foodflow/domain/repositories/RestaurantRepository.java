package foodflow.domain.repositories;

import foodflow.domain.model.Restaurant;

import java.util.List;

/**
 * Domain-owned repository interface for restaurants and their live menus (F2–F4, F8, F17, BR-18).
 *
 * <p>SOLID — DIP &amp; ISP: defined in {@code foodflow.domain.repositories} and implemented in {@code foodflow.dal}.
 */
public interface RestaurantRepository {

    // SOLID DIP: controllers depend on this interface, never on JSON files or Gson.

    /** Returns the restaurant with the given ID (case-insensitive), or {@code null} if not found. */
    Restaurant findById(String restaurantId);

    /** Returns the restaurant whose menu contains the given item ID (case-insensitive), or {@code null} if not found. */
    Restaurant findByItemId(String itemId);

    /** Returns all restaurants in catalog order. */
    List<Restaurant> findAll();

    /** Saves menu changes for the given restaurant immediately (F8, BR-18). */
    void save(Restaurant restaurant);
}
