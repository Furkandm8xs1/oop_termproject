package foodflow.domain;

import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OpeningHours;
import foodflow.domain.model.Restaurant;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small hand-made restaurants, customers, and fixed clock shared by domain unit tests. */
public final class TestData {

    public static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
    public static final Clock OPEN_CLOCK = Clock.fixed(
            LocalDateTime.of(2026, 11, 20, 21, 30).atZone(ISTANBUL).toInstant(), ISTANBUL);
    public static final BigDecimal DEFAULT_DELIVERY_FEE = new BigDecimal("25.00");

    private TestData() {
    }

    public static MenuItem item(String id, String name, String category, String price) {
        return new MenuItem(id, name, category, new BigDecimal(price), true);
    }

    public static Map<DayOfWeek, OpeningHours> dailyHours(String interval) {
        Map<DayOfWeek, OpeningHours> hours = new LinkedHashMap<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            hours.put(day, OpeningHours.parse(day, interval));
        }
        return hours;
    }

    public static Restaurant kebab() {
        return new Restaurant("R01", "Kebapçı Mehmet", "Turkish", "Kadıköy",
                new BigDecimal("100.00"), "1120", dailyHours("10:00-23:00"),
                List.of(item("R01-01", "Lahmacun", "Main", "140.0"),
                        item("R01-05", "Ayran", "Drink", "40.0")));
    }

    public static Restaurant pizza() {
        return new Restaurant("R02", "Pizzeria Napoli", "Italian", "Beşiktaş",
                new BigDecimal("150.00"), "2230", dailyHours("10:00-23:00"),
                List.of(item("R02-01", "Margherita", "Main", "180.0")));
    }

    public static Customer ali() {
        return new Customer("Ali Yılmaz", "ali@example.com", new DeliveryAddress("Kadıköy", "Moda Cad. 5"));
    }
}
