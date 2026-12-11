package foodflow;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppClockTest {

    @Test
    void usesSystemClockWhenNoTimeOptionIsGiven() {
        Clock clock = App.createClock(new String[0]);

        LocalDateTime nowFromApp = LocalDateTime.now(clock);
        LocalDateTime realNow = LocalDateTime.now();

        // Both timestamps should be within a few seconds of each other.
        assertTrue(Math.abs(nowFromApp.getSecond() - realNow.getSecond()) <= 5
                || Math.abs(nowFromApp.getSecond() - realNow.getSecond()) >= 55);
    }

    @Test
    void startsClockAtGivenTimeOption() {
        Clock clock = App.createClock(new String[] {"--time=2026-11-20T21:30"});

        LocalDateTime current = LocalDateTime.now(clock);

        assertEquals(2026, current.getYear());
        assertEquals(11, current.getMonthValue());
        assertEquals(20, current.getDayOfMonth());
        assertEquals(21, current.getHour());
        assertEquals(30, current.getMinute());
    }

    @Test
    void rejectsInvalidTimeOptionFormat() {
        assertThrows(IllegalArgumentException.class,
                () -> App.createClock(new String[] {"--time=not-a-date"}));
    }

    @Test
    void ignoresTimeOptionWhenResolvingDataFile() {
        String dataFile = App.resolveDataFile(new String[] {"--time=2026-11-20T21:30"});

        assertEquals("data/restaurants.json", dataFile);
    }
}
