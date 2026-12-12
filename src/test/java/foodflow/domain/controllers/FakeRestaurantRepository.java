package foodflow.domain.controllers;

import java.util.ArrayList;
import java.util.List;

import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.RestaurantRepository;

/** In-memory stand-in for JsonRestaurantRepository, used by the controller tests. */
class FakeRestaurantRepository implements RestaurantRepository {

    private final List<Restaurant> restaurants;

    FakeRestaurantRepository(List<Restaurant> restaurants) {
        this.restaurants = new ArrayList<>(restaurants);
    }

    @Override
    public Restaurant findById(String restaurantId) {
        for (Restaurant r : restaurants) {
            if (r.id().equalsIgnoreCase(restaurantId)) {
                return r;
            }
        }
        return null;
    }

    @Override
    public Restaurant findByItemId(String itemId) {
        for (Restaurant r : restaurants) {
            if (r.findItem(itemId) != null) {
                return r;
            }
        }
        return null;
    }

    @Override
    public List<Restaurant> findAll() {
        return new ArrayList<>(restaurants);
    }

    @Override
    public void save(Restaurant restaurant) {
        // nothing to do: the objects are already in the list
    }
}
