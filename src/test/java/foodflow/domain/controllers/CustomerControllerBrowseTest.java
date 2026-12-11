package foodflow.domain.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OpeningHours;
import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.RestaurantRepository;

/** CustomerController browsing tests with a fake repository, a fake logger and a fixed clock (Week 8). */
class CustomerControllerBrowseTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
    /** Friday 20 Nov 2026, 21:30 — the time used by the demo script. */
    private static final Clock FRIDAY_2130 = Clock.fixed(
            LocalDateTime.of(2026, 11, 20, 21, 30).atZone(ISTANBUL).toInstant(), ISTANBUL);

    private FakeRestaurantRepository repository;
    private RecordingLogger logger;
    private CustomerController controller;

    @BeforeEach
    void setUp() {
        repository = new FakeRestaurantRepository(List.of(
                restaurant("R01", "Kebab House", "Turkish", "Kadıköy", "10:00-23:00"),
                restaurant("R02", "Pide Point", "Turkish", "Beşiktaş", "10:00-23:00"),
                restaurant("R04", "Morning Bakery", "Bakery", "Kadıköy", "07:00-15:00")));
        logger = new RecordingLogger();
        controller = new CustomerController(repository, logger, FRIDAY_2130);
    }

    @Test
    void listRestaurantsMarksOpenAndClosedAtTheInjectedClock_BR10() {
        List<RestaurantSummary> all = controller.listRestaurants(null, null);

        assertEquals(3, all.size());
        assertTrue(all.get(0).open(), "R01 is open on Friday 21:30");
        assertFalse(all.get(2).open(), "R04 closes at 15:00");
        assertEquals(new BigDecimal("150.00"), all.get(0).minimumBasket());
    }

    @Test
    void listRestaurantsFiltersByCuisineAndDistrictIgnoringCaseAndDiacritics_F3() {
        List<RestaurantSummary> result = controller.listRestaurants("turkish", "kadikoy");

        assertEquals(1, result.size());
        assertEquals("R01", result.get(0).id());
        assertEquals(List.of("OK listRestaurants cuisine=turkish, district=kadikoy, results=1"), logger.lines);
    }

    @Test
    void listRestaurantsReturnsEmptyListWhenNothingMatches() {
        assertTrue(controller.listRestaurants("Sushi", null).isEmpty());
    }

    @Test
    void viewMenuFindsRestaurantCaseInsensitivelyAndLogsIt_F4() {
        Restaurant menu = controller.viewMenu(" r01 ");

        assertSame(repository.findById("R01"), menu);
        assertEquals(List.of("OK viewMenu R01"), logger.lines);
    }

    @Test
    void viewMenuRefusesUnknownOrBlankIdAndLogsTheRefusal_F18() {
        IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class,
                () -> controller.viewMenu("R99"));
        assertTrue(unknown.getMessage().contains("Unknown restaurant 'R99'"));
        assertThrows(IllegalArgumentException.class, () -> controller.viewMenu("  "));

        assertEquals(2, logger.lines.size());
        assertTrue(logger.lines.get(0).startsWith("REFUSED viewMenu Unknown restaurant 'R99'"));
    }

    @Test
    void constructorRejectsMissingCollaborators() {
        assertThrows(IllegalArgumentException.class, () -> new CustomerController(null, logger, FRIDAY_2130));
        assertThrows(IllegalArgumentException.class, () -> new CustomerController(repository, null, FRIDAY_2130));
        assertThrows(IllegalArgumentException.class, () -> new CustomerController(repository, logger, null));
    }

    private static Restaurant restaurant(String id, String name, String cuisine, String district, String hours) {
        Map<DayOfWeek, OpeningHours> week = new HashMap<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            week.put(day, OpeningHours.parse(day, hours));
        }
        List<MenuItem> menu = List.of(
                new MenuItem(id + "-01", "Item one", "Mains", new BigDecimal("100.00"), true),
                new MenuItem(id + "-02", "Item two", "Drinks", new BigDecimal("30.00"), false));
        return new Restaurant(id, name, cuisine, district, new BigDecimal("150.00"), "1234", week, menu);
    }

    /** In-memory stand-in for JsonRestaurantRepository. */
    private static final class FakeRestaurantRepository implements RestaurantRepository {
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
            // browsing never saves
        }
    }

    /** Keeps log lines in memory as "OK op detail" / "REFUSED op reason". */
    private static final class RecordingLogger implements AuditLogger {
        private final List<String> lines = new ArrayList<>();

        @Override
        public void logOperation(String actor, String op, String detail) {
            lines.add("OK " + op + " " + detail);
        }

        @Override
        public void logRefusal(String actor, String op, String reason) {
            lines.add("REFUSED " + op + " " + reason);
        }
    }
}
