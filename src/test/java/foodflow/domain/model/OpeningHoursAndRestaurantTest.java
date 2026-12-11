package foodflow.domain.model;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OpeningHoursAndRestaurantTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    private Restaurant burgerStation;

    @BeforeEach
    void setUp() {
        Map<DayOfWeek, OpeningHours> hours = new LinkedHashMap<>();
        hours.put(DayOfWeek.MONDAY, OpeningHours.parse(DayOfWeek.MONDAY, "11:00-23:00"));
        hours.put(DayOfWeek.WEDNESDAY, OpeningHours.parse(DayOfWeek.WEDNESDAY, "11:00-23:00"));
        hours.put(DayOfWeek.THURSDAY, OpeningHours.parse(DayOfWeek.THURSDAY, "11:00-23:00"));
        hours.put(DayOfWeek.FRIDAY, OpeningHours.parse(DayOfWeek.FRIDAY, "11:00-02:00"));
        hours.put(DayOfWeek.SATURDAY, OpeningHours.parse(DayOfWeek.SATURDAY, "11:00-02:00"));
        hours.put(DayOfWeek.SUNDAY, OpeningHours.parse(DayOfWeek.SUNDAY, "12:00-22:00"));

        List<MenuItem> menu = new ArrayList<>();
        menu.add(new MenuItem("R03-01", "Classic Burger", "Burger", new BigDecimal("290.00"), true));
        menu.add(new MenuItem("R03-02", "Cheese Fries", "Side", new BigDecimal("95.00"), true));

        burgerStation = new Restaurant(
                "R03",
                "Burger Station",
                "American",
                "Şişli",
                new BigDecimal("200.00"),
                "5560",
                hours,
                menu
        );
    }

    private static Clock fixedClock(int year, int month, int day, int hour, int minute) {
        LocalDateTime dt = LocalDateTime.of(year, month, day, hour, minute);
        return Clock.fixed(dt.atZone(ISTANBUL).toInstant(), ISTANBUL);
    }

    @Test
    void overnightFridayScheduleIsOpenOnSaturdayAt0130AndClosedOnMondayAt0130_BR10() {
        Clock fridayNight = fixedClock(2026, 11, 20, 21, 30);
        Clock saturdayEarlyMorning = fixedClock(2026, 11, 21, 1, 30);
        Clock saturdayAfterClosing = fixedClock(2026, 11, 21, 2, 15);
        Clock mondayEarlyMorning = fixedClock(2026, 11, 23, 1, 30);

        assertTrue(burgerStation.isOpenAt(fridayNight));
        assertTrue(burgerStation.isOpenAt(saturdayEarlyMorning));
        assertFalse(burgerStation.isOpenAt(saturdayAfterClosing));
        assertFalse(burgerStation.isOpenAt(mondayEarlyMorning));
    }

    @Test
    void missingDayInOpeningHoursMeansClosedAllDay_BR10() {
        Clock tuesdayNoon = fixedClock(2026, 11, 24, 13, 0);
        Clock tuesdayEvening = fixedClock(2026, 11, 24, 19, 45);

        assertFalse(burgerStation.isOpenAt(tuesdayNoon));
        assertFalse(burgerStation.isOpenAt(tuesdayEvening));
    }

    @Test
    void sameDayOpeningHoursAcceptsExactBoundariesAndRejectsOutsideTimes_BR10() {
        assertFalse(burgerStation.isOpenAt(fixedClock(2026, 11, 23, 10, 59)));
        assertTrue(burgerStation.isOpenAt(fixedClock(2026, 11, 23, 11, 0)));
        assertTrue(burgerStation.isOpenAt(fixedClock(2026, 11, 23, 23, 0)));
        assertFalse(burgerStation.isOpenAt(fixedClock(2026, 11, 23, 23, 1)));
    }

    @Test
    void invalidOpeningHoursFormatOrIdenticalTimesAreRejected_BR10() {
        assertThrows(IllegalArgumentException.class,
                () -> OpeningHours.parse(DayOfWeek.MONDAY, "11:00"));
        assertThrows(IllegalArgumentException.class,
                () -> OpeningHours.parse(DayOfWeek.MONDAY, "25:00-22:00"));
        assertThrows(IllegalArgumentException.class,
                () -> OpeningHours.parse(DayOfWeek.MONDAY, "11:00-11:00"));
    }

    @Test
    void meetsMinimumBasketRefusesBelowAndAcceptsExactAndAbove_BR11() {
        assertFalse(burgerStation.meetsMinimumBasket(new BigDecimal("199.99")));
        assertTrue(burgerStation.meetsMinimumBasket(new BigDecimal("200.00")));
        assertTrue(burgerStation.meetsMinimumBasket(new BigDecimal("290.00")));
    }

    @Test
    void addMenuItemAllocatesNextSequentialIdAndStartsAvailable_F8_BR1() {
        MenuItem added = burgerStation.addMenuItem("Onion Rings", "Side", new BigDecimal("85.00"));

        assertEquals("R03-03", added.id());
        assertTrue(added.isAvailable());
        assertEquals(new BigDecimal("85.00"), added.price());
        assertEquals(3, burgerStation.menu().size());
    }

    @Test
    void invalidMenuPriceChangeIsRejectedAndOldPriceRemainsUnchanged_BR1_BR17() {
        assertThrows(IllegalArgumentException.class,
                () -> burgerStation.changeItemPrice("R03-01", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> burgerStation.changeItemPrice("R03-01", new BigDecimal("-15.00")));

        assertEquals(new BigDecimal("290.00"), burgerStation.getItem("R03-01").price());
    }

    @Test
    void verifyOwnerPinMatchesTrimmedPinAndRejectsWrongOrNullPin() {
        assertTrue(burgerStation.verifyOwnerPin("5560"));
        assertTrue(burgerStation.verifyOwnerPin(" 5560 "));
        assertFalse(burgerStation.verifyOwnerPin("0000"));
        assertFalse(burgerStation.verifyOwnerPin(null));
    }
}
