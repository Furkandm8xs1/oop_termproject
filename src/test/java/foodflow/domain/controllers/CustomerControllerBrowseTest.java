package foodflow.domain.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import foodflow.domain.CustomerRegistry;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.model.Restaurant;
import foodflow.domain.services.DeliveryFeeCalculator;

/** CustomerController browsing tests with fake repositories, a fake logger and a fixed clock (Week 8). */
class CustomerControllerBrowseTest {

    private FakeRestaurantRepository repository;
    private RecordingLogger logger;
    private CustomerController controller;

    @BeforeEach
    void setUp() {
        repository = new FakeRestaurantRepository(TestRestaurants.sample());
        logger = new RecordingLogger();
        FakeDistrictRepository districts = new FakeDistrictRepository();
        controller = new CustomerController(repository, new CustomerRegistry(), new FakeOrderRepository(),
                districts, new DeliveryFeeCalculator(districts), new OrderNumberGenerator(), logger,
                TestRestaurants.FRIDAY_2130);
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
        assertThrows(IllegalArgumentException.class, () -> new CustomerController(null, (CustomerRegistry) null, null, null,
                null, null, null, null));
    }
}
