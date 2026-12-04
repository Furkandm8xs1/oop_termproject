package foodflow.domain;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class CustomerTest {

    private final DeliveryAddress address = new DeliveryAddress("Kadıköy", "Moda Cad. 5");

    @Test
    void emailWithoutAtSignIsRejected_BR8() {
        assertThrows(IllegalArgumentException.class, () -> new Customer("Ali", "ali.example.com", address));
        assertThrows(IllegalArgumentException.class, () -> new Customer("Ali", "", address));
        assertThrows(IllegalArgumentException.class, () -> new Customer("Ali", "@example.com", address));
    }

    @Test
    void duplicateEmailIsRejectedEvenWithDifferentCase_BR8() {
        CustomerRegistry registry = new CustomerRegistry();
        registry.register("Ali", "ali@example.com", address);

        assertThrows(IllegalStateException.class, () -> registry.register("Veli", "ALI@Example.com", address));
    }

    @Test
    void registeredCustomerCanBeFoundByEmail_BR8() {
        CustomerRegistry registry = new CustomerRegistry();
        registry.register("Ali", "ali@example.com", address);

        assertNotNull(registry.findByEmail("Ali@Example.com"));
        assertNull(registry.findByEmail("nobody@example.com"));
        assertThrows(IllegalArgumentException.class, () -> registry.login("nobody@example.com"));
    }

    @Test
    void customerNeedsADeliveryAddress_BR4() {
        assertThrows(IllegalArgumentException.class, () -> new Customer("Ali", "ali@example.com", null));
        assertThrows(IllegalArgumentException.class, () -> new DeliveryAddress("Kadıköy", " "));
    }

    @Test
    void nonPositivePriceIsRejected_BR1() {
        assertThrows(IllegalArgumentException.class, () -> new MenuItem("X-1", "Free", "Main", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new MenuItem("X-2", "Negative", "Main", new BigDecimal("-5")));
        MenuItem validItem = new MenuItem("X-3", "Ok", "Main", BigDecimal.TEN);
        assertEquals(new BigDecimal("10.00"), validItem.price());
    }

    @Test
    void filterIgnoresCaseAndTurkishCharacters() {
        RestaurantCatalog catalog = TestData.catalog();

        List<Restaurant> turkishInKadikoy = catalog.search("turkish", "kadikoy");
        assertEquals(1, turkishInKadikoy.size());
        assertEquals("R01", turkishInKadikoy.get(0).id());

        List<Restaurant> inBesiktas = catalog.search(null, "BESIKTAS");
        assertEquals(1, inBesiktas.size());
        assertEquals("R02", inBesiktas.get(0).id());

        assertEquals(2, catalog.search(null, null).size());
        assertTrue(catalog.search("Japanese", null).isEmpty());
    }

    @Test
    void unknownRestaurantAndItemThrowFriendlyErrorsAndCaseIsIgnored() {
        RestaurantCatalog catalog = TestData.catalog();

        assertThrows(IllegalArgumentException.class, () -> catalog.getById("R99"));
        assertThrows(IllegalArgumentException.class, () -> catalog.getByItemId("NOPE-1"));

        Restaurant found = catalog.getByItemId("r01-01");
        MenuItem item = found.getItem("r01-01");
        assertEquals("R01-01", item.id());
    }

    @Test
    void menuIsGroupedByCategory() {
        Restaurant kebab = TestData.kebab();
        List<String> categories = List.copyOf(kebab.menuByCategory().keySet());
        assertEquals(List.of("Main", "Drink"), categories);
    }
}
