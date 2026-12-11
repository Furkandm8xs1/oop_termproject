package foodflow.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.DayOfWeek;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import foodflow.domain.Cart;
import foodflow.domain.Order;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.Restaurant;
import foodflow.domain.TestData;
import foodflow.domain.controllers.CartSummary;
import foodflow.domain.controllers.RestaurantSummary;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OpeningHours;

class ConsoleFormatterTest {

    private final ConsoleFormatter formatter = new ConsoleFormatter();

    @Test
    void moneyHasTwoDecimalsAndTL_BR5() {
        assertEquals("25.00 TL", formatter.money(new BigDecimal("25")));
        assertEquals("305.50 TL", formatter.money(new BigDecimal("305.5")));
    }

    @Test
    void emptyFilterResultIsReportedPolitely() {
        assertTrue(formatter.legacyRestaurantList(List.of()).contains("No restaurants match"));
    }

    @Test
    void menuShowsCategoriesAndPrices() {
        String text = formatter.menu(TestData.kebab());
        assertTrue(text.indexOf("Main") < text.indexOf("Lahmacun"));
        assertTrue(text.indexOf("Drink") < text.indexOf("Ayran"));
        assertTrue(text.contains("140.00 TL"));
    }

    @Test
    void cartShowsLineTotalsSubtotalFeeAndTotal() {
        Restaurant kebab = TestData.kebab();
        Cart cart = new Cart();
        cart.addItem(kebab, kebab.getItem("R01-01"), 2);
        String text = formatter.cart(cart);
        assertTrue(text.contains("280.00 TL"));
        assertTrue(text.contains("25.00 TL"));
        assertTrue(text.contains("305.00 TL"));
    }

    @Test
    void orderConfirmationMatchesTheBriefsExample() {
        Restaurant kebab = TestData.kebab();
        Cart cart = new Cart();
        cart.addItem(kebab, kebab.getItem("R01-01"), 2);
        Order order = Order.place(new OrderNumberGenerator(), TestData.ali(), cart);
        assertEquals("Order #1001 placed: 305.00 TL (incl. delivery 25.00 TL), cash on delivery.",
                formatter.orderPlaced(order));
    }

    @Test
    void restaurantListShowsMinimumBasketAndOpenOrClosed_BR10_BR11() {
        String text = formatter.restaurantList(List.of(
                new RestaurantSummary("R01", "Kebab House", "Turkish", "Kadıköy", new BigDecimal("150"), true),
                new RestaurantSummary("R04", "Morning Bakery", "Bakery", "Kadıköy", new BigDecimal("80.5"), false)));
        String[] rows = text.split(System.lineSeparator());

        assertEquals(2, rows.length);
        assertTrue(rows[0].contains("R01") && rows[0].contains("150.00 TL") && rows[0].endsWith("OPEN"));
        assertTrue(rows[1].contains("80.50 TL") && rows[1].endsWith("CLOSED"));
    }

    @Test
    void emptyRestaurantSummaryListIsReportedPolitely() {
        List<RestaurantSummary> none = List.of();
        assertTrue(formatter.restaurantList(none).contains("No restaurants match"));
    }

    @Test
    void menuOfI2RestaurantGroupsByCategoryAndTagsUnavailableItems_BR17() {
        Map<DayOfWeek, OpeningHours> week = new HashMap<>();
        week.put(DayOfWeek.FRIDAY, OpeningHours.parse(DayOfWeek.FRIDAY, "10:00-23:00"));
        foodflow.domain.model.Restaurant restaurant = new foodflow.domain.model.Restaurant(
                "R01", "Kebab House", "Turkish", "Kadıköy", new BigDecimal("150.00"), "1234", week, List.of(
                        new MenuItem("R01-01", "Adana Kebab", "Mains", new BigDecimal("210.5"), true),
                        new MenuItem("R01-04", "Künefe", "Desserts", new BigDecimal("120.00"), false)));

        String text = formatter.menu(restaurant);

        assertTrue(text.contains("minimum basket 150.00 TL"));
        assertTrue(text.indexOf("Mains") < text.indexOf("Adana Kebab"));
        assertTrue(text.indexOf("Desserts") < text.indexOf("Künefe"));
        assertTrue(text.contains("210.50 TL"));
        String kunefeRow = rowContaining(text, "Künefe");
        assertTrue(kunefeRow.endsWith("(unavailable)"));
        String adanaRow = rowContaining(text, "Adana");
        assertFalse(adanaRow.contains("unavailable"));
    }

    /** Returns the first line of the text that contains the word. */
    private static String rowContaining(String text, String word) {
        String[] rows = text.split(System.lineSeparator());
        for (String row : rows) {
            if (row.contains(word)) {
                return row;
            }
        }
        return "";
    }

    @Test
    void emptyCartSummaryIsReportedPolitely() {
        assertTrue(formatter.cart(CartSummary.empty()).contains("Your cart is empty."));
    }

    @Test
    void cartSummaryShowsLinesSubtotalFeeAndTotal_BR12() {
        Map<DayOfWeek, OpeningHours> week = new HashMap<>();
        week.put(DayOfWeek.FRIDAY, OpeningHours.parse(DayOfWeek.FRIDAY, "10:00-23:00"));
        MenuItem adana = new MenuItem("R01-01", "Adana Kebab", "Mains", new BigDecimal("210.00"), true);
        foodflow.domain.model.Restaurant restaurant = new foodflow.domain.model.Restaurant(
                "R01", "Kebab House", "Turkish", "Kadıköy", new BigDecimal("150.00"), "1234", week, List.of(adana));
        ZoneId istanbul = ZoneId.of("Europe/Istanbul");
        Clock fridayEvening = Clock.fixed(LocalDateTime.of(2026, 11, 20, 21, 30).atZone(istanbul).toInstant(), istanbul);
        foodflow.domain.model.Cart cart = new foodflow.domain.model.Cart();
        cart.addItem(restaurant, adana, 2, fridayEvening);
        CartSummary summary = new CartSummary("Kebab House", cart.lines(),
                new BigDecimal("420.00"), new BigDecimal("29.00"), new BigDecimal("449.00"));

        String text = formatter.cart(summary);

        assertTrue(text.contains("Cart from Kebab House"));
        assertTrue(text.contains(" 2 x Adana Kebab"));
        assertTrue(text.contains("420.00 TL"));
        assertTrue(text.contains("29.00 TL"));
        assertTrue(text.contains("449.00 TL"));
    }
}
