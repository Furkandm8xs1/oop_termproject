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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CartCheckoutRulesTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    private Restaurant kebabHouse;
    private Restaurant pizzaPlace;
    private MenuItem lahmacun;
    private MenuItem kunefe;
    private MenuItem ayran;
    private Clock fridayOpenClock;
    private Clock fridayClosedClock;
    private Cart cart;

    @BeforeEach
    void setUp() {
        Map<DayOfWeek, OpeningHours> hours = new LinkedHashMap<>();
        hours.put(DayOfWeek.FRIDAY, OpeningHours.parse(DayOfWeek.FRIDAY, "11:00-23:00"));

        List<MenuItem> kebabMenu = new ArrayList<>();
        lahmacun = new MenuItem("R01-01", "Lahmacun", "Main", new BigDecimal("140.00"), true);
        kunefe = new MenuItem("R01-04", "Künefe", "Dessert", new BigDecimal("120.00"), true);
        ayran = new MenuItem("R01-05", "Ayran", "Drink", new BigDecimal("60.00"), true);
        kebabMenu.add(lahmacun);
        kebabMenu.add(kunefe);
        kebabMenu.add(ayran);

        kebabHouse = new Restaurant(
                "R01",
                "Kebapçı Mehmet",
                "Turkish",
                "Kadıköy",
                new BigDecimal("200.00"),
                "1234",
                hours,
                kebabMenu
        );

        List<MenuItem> pizzaMenu = new ArrayList<>();
        pizzaMenu.add(new MenuItem("R02-01", "Margherita", "Pizza", new BigDecimal("250.00"), true));
        pizzaPlace = new Restaurant(
                "R02",
                "Napoli Pizza",
                "Italian",
                "Beşiktaş",
                new BigDecimal("220.00"),
                "4321",
                hours,
                pizzaMenu
        );

        fridayOpenClock = Clock.fixed(
                LocalDateTime.of(2026, 11, 20, 21, 30).atZone(ISTANBUL).toInstant(), ISTANBUL);
        fridayClosedClock = Clock.fixed(
                LocalDateTime.of(2026, 11, 20, 23, 30).atZone(ISTANBUL).toInstant(), ISTANBUL);

        cart = new Cart();
    }

    @Test
    void closedRestaurantRefusesAddItemAndLeavesCartUnchanged_BR10() {
        assertThrows(IllegalStateException.class,
                () -> cart.addItem(kebabHouse, lahmacun, 2, fridayClosedClock));

        assertTrue(cart.isEmpty());
        assertEquals(BigDecimal.ZERO.setScale(2), cart.subtotal());
    }

    @Test
    void unavailableItemCannotBeAddedToCartAndExistingLinesRemainUnchanged_BR17() {
        cart.addItem(kebabHouse, lahmacun, 2, fridayOpenClock);
        kebabHouse.setItemAvailability("R01-04", false);

        assertThrows(IllegalStateException.class,
                () -> cart.addItem(kebabHouse, kunefe, 1, fridayOpenClock));

        assertEquals(1, cart.lines().size());
        assertEquals(new BigDecimal("280.00"), cart.subtotal());
    }

    @Test
    void itemBecomingUnavailableAfterBeingAddedBlocksCheckoutUntilRemoved_BR17() {
        cart.addItem(kebabHouse, lahmacun, 2, fridayOpenClock);
        cart.addItem(kebabHouse, kunefe, 1, fridayOpenClock);

        kebabHouse.setItemAvailability("R01-04", false);

        assertThrows(IllegalStateException.class,
                () -> cart.validateReadyForCheckout(fridayOpenClock));

        cart.removeItem("R01-04");
        assertDoesNotThrow(() -> cart.validateReadyForCheckout(fridayOpenClock));
    }

    @Test
    void checkoutBelowMinimumBasketIsRefusedAndExactMinimumBasketSucceeds_BR11() {
        cart.addItem(kebabHouse, lahmacun, 1, fridayOpenClock);

        assertThrows(IllegalStateException.class,
                () -> cart.validateReadyForCheckout(fridayOpenClock));

        cart.addItem(kebabHouse, ayran, 1, fridayOpenClock);
        assertEquals(new BigDecimal("200.00"), cart.subtotal());
        assertDoesNotThrow(() -> cart.validateReadyForCheckout(fridayOpenClock));
    }

    @Test
    void checkoutWhenRestaurantClosesLaterIsRefused_BR10() {
        cart.addItem(kebabHouse, lahmacun, 2, fridayOpenClock);

        assertThrows(IllegalStateException.class,
                () -> cart.validateReadyForCheckout(fridayClosedClock));
    }

    @Test
    void menuPriceChangeUpdatesLiveCartSubtotalWhilePlacedOrderLineSnapshotKeepsOldPrice_BR7_BR17() {
        cart.addItem(kebabHouse, lahmacun, 2, fridayOpenClock);
        OrderLine placedSnapshot = OrderLine.snapshotOf(cart.lines().get(0));

        kebabHouse.changeItemPrice("R01-01", new BigDecimal("165.00"));

        assertEquals(new BigDecimal("330.00"), cart.subtotal());

        assertEquals(new BigDecimal("140.00"), placedSnapshot.unitPrice());
        assertEquals(new BigDecimal("280.00"), placedSnapshot.lineTotal());
    }

    @Test
    void addingSameItemMergesLineAndRefusesSecondRestaurant_BR2_BR3() {
        cart.addItem(kebabHouse, lahmacun, 2, fridayOpenClock);
        cart.addItem(kebabHouse, lahmacun, 1, fridayOpenClock);

        assertEquals(1, cart.lines().size());
        assertEquals(3, cart.lines().get(0).quantity());

        MenuItem margherita = pizzaPlace.getItem("R02-01");
        assertThrows(IllegalStateException.class,
                () -> cart.addItem(pizzaPlace, margherita, 1, fridayOpenClock));
        assertEquals(kebabHouse, cart.restaurant());
    }

    @Test
    void totalWithFeeAddsSubtotalAndDistanceBasedFee_BR5_BR12() {
        cart.addItem(kebabHouse, lahmacun, 2, fridayOpenClock);

        assertEquals(new BigDecimal("309.00"), cart.totalWithFee(new BigDecimal("29.00")));
    }
}
