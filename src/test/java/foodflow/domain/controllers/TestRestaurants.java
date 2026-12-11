package foodflow.domain.controllers;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import foodflow.domain.model.MenuItem;
import foodflow.domain.model.OpeningHours;
import foodflow.domain.model.Restaurant;

/** Small test data shared by the controller tests. */
final class TestRestaurants {

    static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
    /** Friday 20 Nov 2026, 21:30 — the time used by the demo script. */
    static final Clock FRIDAY_2130 = Clock.fixed(
            LocalDateTime.of(2026, 11, 20, 21, 30).atZone(ISTANBUL).toInstant(), ISTANBUL);

    private TestRestaurants() {
    }

    /**
     * R01 Kebab House (Kadıköy, open 10-23, minimum 150), R02 Pide Point (Beşiktaş, open 10-23)
     * and R04 Morning Bakery (Kadıköy, open 07-15). Items -01 cost 100.00, items -02 are unavailable.
     */
    static List<Restaurant> sample() {
        List<Restaurant> list = new ArrayList<>();
        list.add(restaurant("R01", "Kebab House", "Turkish", "Kadıköy", "10:00-23:00"));
        list.add(restaurant("R02", "Pide Point", "Turkish", "Beşiktaş", "10:00-23:00"));
        list.add(restaurant("R04", "Morning Bakery", "Bakery", "Kadıköy", "07:00-15:00"));
        return list;
    }

    static Restaurant restaurant(String id, String name, String cuisine, String district, String hours) {
        Map<DayOfWeek, OpeningHours> week = new HashMap<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            week.put(day, OpeningHours.parse(day, hours));
        }
        List<MenuItem> menu = new ArrayList<>();
        menu.add(new MenuItem(id + "-01", "Item one", "Mains", new BigDecimal("100.00"), true));
        menu.add(new MenuItem(id + "-02", "Item two", "Drinks", new BigDecimal("30.00"), false));
        menu.add(new MenuItem(id + "-03", "Item three", "Drinks", new BigDecimal("20.00"), true));
        return new Restaurant(id, name, cuisine, district, new BigDecimal("150.00"), "1234", week, menu);
    }
}
