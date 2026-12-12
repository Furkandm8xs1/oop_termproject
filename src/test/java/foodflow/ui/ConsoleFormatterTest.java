package foodflow.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

import org.junit.jupiter.api.Test;

import foodflow.domain.Customer;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.Order;
import foodflow.domain.OrderStatus;
import foodflow.domain.controllers.CartSummary;
import foodflow.domain.controllers.RestaurantSummary;
import foodflow.domain.model.Cart;
import foodflow.domain.model.Courier;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OpeningHours;
import foodflow.domain.model.OrderLine;
import foodflow.domain.model.Restaurant;

class ConsoleFormatterTest {

    private final ConsoleFormatter formatter = new ConsoleFormatter();

    @Test
    void moneyHasTwoDecimalsAndTL_BR5() {
        assertEquals("25.00 TL", formatter.money(new BigDecimal("25")));
        assertEquals("305.50 TL", formatter.money(new BigDecimal("305.5")));
    }

    @Test
    void restaurantListShowsMinimumBasketAndOpenOrClosed_BR10_BR11() {
        List<RestaurantSummary> list = new ArrayList<>();
        list.add(new RestaurantSummary("R01", "Kebab House", "Turkish", "Kadıköy", new BigDecimal("150"), true));
        list.add(new RestaurantSummary("R04", "Morning Bakery", "Bakery", "Kadıköy", new BigDecimal("80.5"), false));

        String[] rows = formatter.restaurantList(list).split(System.lineSeparator());

        assertEquals(2, rows.length);
        assertTrue(rows[0].contains("R01") && rows[0].contains("150.00 TL") && rows[0].endsWith("OPEN"));
        assertTrue(rows[1].contains("80.50 TL") && rows[1].endsWith("CLOSED"));
    }

    @Test
    void emptyRestaurantListIsReportedPolitely() {
        List<RestaurantSummary> none = new ArrayList<>();
        assertTrue(formatter.restaurantList(none).contains("No restaurants match"));
    }

    @Test
    void menuGroupsByCategoryAndTagsUnavailableItems_BR17() {
        String text = formatter.menu(kebabHouse());

        assertTrue(text.contains("minimum basket 150.00 TL"));
        assertTrue(text.indexOf("Mains") < text.indexOf("Adana Kebab"));
        assertTrue(text.indexOf("Desserts") < text.indexOf("Künefe"));
        assertTrue(text.contains("210.50 TL"));
        assertTrue(rowContaining(text, "Künefe").endsWith("(unavailable)"));
        assertFalse(rowContaining(text, "Adana").contains("unavailable"));
    }

    @Test
    void emptyCartIsReportedPolitely() {
        assertTrue(formatter.cart(CartSummary.empty()).contains("Your cart is empty."));
    }

    @Test
    void cartShowsLinesSubtotalFeeAndTotal_BR12() {
        Restaurant restaurant = kebabHouse();
        ZoneId istanbul = ZoneId.of("Europe/Istanbul");
        Clock fridayEvening = Clock.fixed(LocalDateTime.of(2026, 11, 20, 21, 30).atZone(istanbul).toInstant(), istanbul);
        Cart cart = new Cart();
        cart.addItem(restaurant, restaurant.getItem("R01-01"), 2, fridayEvening);
        CartSummary summary = new CartSummary("Kebab House", cart.lines(),
                new BigDecimal("421.00"), new BigDecimal("29.00"), new BigDecimal("450.00"));

        String text = formatter.cart(summary);

        assertTrue(text.contains("Cart from Kebab House"));
        assertTrue(text.contains(" 2 x Adana Kebab"));
        assertTrue(text.contains("421.00 TL"));
        assertTrue(text.contains("29.00 TL"));
        assertTrue(text.contains("450.00 TL"));
    }

    @Test
    void receiptShowsTheCopiedLinesFeeAndTotal_BR7() {
        String text = formatter.receipt(sampleOrder());

        assertTrue(text.contains("Order #1001  status: PLACED"));
        assertTrue(text.contains("Ali <ali@example.com>"));
        assertTrue(text.contains(" 2 x Adana Kebab"));
        assertTrue(text.contains("29.00 TL"));
        assertTrue(text.contains("450.00 TL"));
        assertTrue(text.contains("cash on delivery"));
    }

    @Test
    void orderHistoryHasOneRowPerOrder() {
        List<Order> orders = new ArrayList<>();
        assertTrue(formatter.orderHistory(orders).contains("No orders yet."));

        orders.add(sampleOrder());
        String text = formatter.orderHistory(orders);
        assertTrue(text.contains("#1001  Kebab House"));
        assertTrue(text.contains("PLACED"));
    }

    @Test
    void courierListShowsAvailableOrOffline() {
        Courier online = new Courier("C01", "Ahmet Kaya", "ahmet@example.com", "Kadıköy");
        Courier offline = new Courier("C02", "Ayşe Demir", "ayse@example.com", "Beşiktaş");
        offline.setAvailable(false);
        List<Courier> couriers = new ArrayList<>();
        couriers.add(online);
        couriers.add(offline);

        String text = formatter.courierList(couriers);

        assertTrue(rowContaining(text, "C01").endsWith("AVAILABLE"));
        assertTrue(rowContaining(text, "C02").endsWith("OFFLINE"));
    }

    private static Restaurant kebabHouse() {
        Map<DayOfWeek, OpeningHours> week = new HashMap<>();
        week.put(DayOfWeek.FRIDAY, OpeningHours.parse(DayOfWeek.FRIDAY, "10:00-23:00"));
        List<MenuItem> menu = new ArrayList<>();
        menu.add(new MenuItem("R01-01", "Adana Kebab", "Mains", new BigDecimal("210.5"), true));
        menu.add(new MenuItem("R01-04", "Künefe", "Desserts", new BigDecimal("120.00"), false));
        return new Restaurant("R01", "Kebab House", "Turkish", "Kadıköy", new BigDecimal("150.00"), "1234",
                week, menu);
    }

    private static Order sampleOrder() {
        Customer ali = new Customer("Ali", "ali@example.com", new DeliveryAddress("Kadıköy", "Moda Cd. 5"));
        List<OrderLine> lines = new ArrayList<>();
        lines.add(new OrderLine("R01-01", "Adana Kebab", new BigDecimal("210.50"), 2, new BigDecimal("421.00")));
        return Order.reconstitute(1001, OrderStatus.PLACED, ali, "R01", "Kebab House", "Kadıköy", lines,
                new BigDecimal("421.00"), new BigDecimal("29.00"), new BigDecimal("450.00"), null, null, null);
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
}
