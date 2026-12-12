package foodflow.domain;

import static foodflow.domain.TestData.dailyHours;
import static foodflow.domain.TestData.item;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Constructor invariant tests for Restaurant (BR-3, BR-11, owner PIN). */
class RestaurantAndCatalogTest {

    private static Restaurant restaurant(String id, String minBasket, String pin, List<MenuItem> menu) {
        return new Restaurant(id, "Name " + id, "Turkish", "Kadıköy",
                minBasket == null ? null : new BigDecimal(minBasket),
                pin, dailyHours("10:00-23:00"), menu);
    }

    @Test
    void negativeOrMissingMinimumBasketIsRejectedButZeroIsAllowed_BR11() {
        assertThrows(IllegalArgumentException.class, () -> restaurant("R1", "-1", "1234", List.of()));
        assertThrows(IllegalArgumentException.class, () -> restaurant("R1", null, "1234", List.of()));
        assertEquals(new BigDecimal("0.00"), restaurant("R1", "0", "1234", List.of()).minimumBasket());
    }

    @Test
    void blankOrMissingOwnerPinIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> restaurant("R1", "100", null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> restaurant("R1", "100", "   ", List.of()));
    }

    @Test
    void duplicateItemIdInOneMenuIsRejectedEvenWithDifferentCase_BR3() {
        List<MenuItem> menu = List.of(item("R1-1", "A", "Main", "10"), item("r1-1", "B", "Main", "20"));

        assertThrows(IllegalArgumentException.class, () -> restaurant("R1", "100", "1234", menu));
    }
}
