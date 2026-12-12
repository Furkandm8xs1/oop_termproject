package foodflow.domain.model;

import foodflow.domain.Texts;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Restaurant aggregate owning opening hours, minimum basket, owner PIN, and live menu (BR-10, BR-11, BR-17). */
public final class Restaurant {

    // GRASP Information Expert & SOLID SRP: Restaurant owns schedule, minimumBasket, PIN and menu rules.
    private final String id;
    private final String name;
    private final String cuisine;
    private final String district;
    private final BigDecimal minimumBasket;
    private final String ownerPin;
    private final Map<DayOfWeek, OpeningHours> openingHours;
    private final List<MenuItem> menu;

    /** Creates a restaurant with its opening hours, minimum basket, owner PIN, and menu items. */
    public Restaurant(String id,
                      String name,
                      String cuisine,
                      String district,
                      BigDecimal minimumBasket,
                      String ownerPin,
                      Map<DayOfWeek, OpeningHours> openingHours,
                      List<MenuItem> menu) {
        this.id = Texts.requireText(id, "Restaurant id");
        this.name = Texts.requireText(name, "Restaurant name");
        this.cuisine = Texts.requireText(cuisine, "Cuisine");
        this.district = Texts.requireText(district, "District");
        this.minimumBasket = Texts.money(minimumBasket, "Minimum basket");
        if (this.minimumBasket.signum() < 0) {
            throw new IllegalArgumentException("Minimum basket of '" + this.name + "' must not be negative.");
        }
        this.ownerPin = Texts.requireText(ownerPin, "Owner PIN");

        if (openingHours == null) {
            throw new IllegalArgumentException("Opening hours map is required.");
        }
        Map<DayOfWeek, OpeningHours> copiedHours = new LinkedHashMap<>();
        for (Map.Entry<DayOfWeek, OpeningHours> entry : openingHours.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new IllegalArgumentException("Opening hours entries must not be null.");
            }
            copiedHours.put(entry.getKey(), entry.getValue());
        }
        this.openingHours = Collections.unmodifiableMap(copiedHours);

        if (menu == null) {
            throw new IllegalArgumentException("Menu is required.");
        }
        List<MenuItem> copiedMenu = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();
        for (MenuItem item : menu) {
            if (item == null) {
                throw new IllegalArgumentException("Menu item must not be null.");
            }
            String normalizedId = Texts.normalize(item.id());
            if (!seenIds.add(normalizedId)) {
                throw new IllegalArgumentException("Duplicate menu item id: " + item.id());
            }
            copiedMenu.add(item);
        }
        this.menu = copiedMenu;
    }

    /** Checks whether the given PIN matches this restaurant's owner PIN. */
    public boolean verifyOwnerPin(String candidatePin) {
        if (candidatePin == null) {
            return false;
        }
        return this.ownerPin.equals(candidatePin.trim());
    }

    /** Checks whether the restaurant is open at the current instant of the injected Clock (BR-10). */
    public boolean isOpenAt(Clock clock) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock is required.");
        }
        return isOpenAt(LocalDateTime.now(clock));
    }

    /** Checks today's schedule and yesterday's overnight carry-over; missing days mean closed (BR-10). */
    public boolean isOpenAt(LocalDateTime dateTime) {
        if (dateTime == null) {
            throw new IllegalArgumentException("Date-time is required.");
        }
        DayOfWeek today = dateTime.getDayOfWeek();
        LocalTime time = dateTime.toLocalTime();

        OpeningHours todayHours = openingHours.get(today);
        if (todayHours != null && todayHours.isOpenOnSameDay(time)) {
            return true;
        }

        DayOfWeek yesterday = today.minus(1);
        OpeningHours yesterdayHours = openingHours.get(yesterday);
        return yesterdayHours != null && yesterdayHours.isOpenCarryOverNextDay(time);
    }

    /** Returns true if subtotal is at least this restaurant's minimum basket (BR-11). */
    public boolean meetsMinimumBasket(BigDecimal subtotal) {
        BigDecimal scaledSubtotal = Texts.money(subtotal, "Subtotal");
        return scaledSubtotal.compareTo(minimumBasket) >= 0;
    }

    /** Creates and adds a new available menu item with the next sequential ID (F8, BR-1). */
    public MenuItem addMenuItem(String itemName, String category, BigDecimal price) {
        // GRASP Creator: Restaurant aggregates MenuItems and generates unique sequential item IDs.
        String nextId = nextMenuItemId();
        MenuItem created = new MenuItem(nextId, itemName, category, price, true);
        menu.add(created);
        return created;
    }

    private String nextMenuItemId() {
        int nextNumber = menu.size() + 1;
        String candidate = String.format("%s-%02d", id, nextNumber);
        while (findItem(candidate) != null) {
            nextNumber++;
            candidate = String.format("%s-%02d", id, nextNumber);
        }
        return candidate;
    }

    /** Updates the unit price of an item on this menu (F8, BR-1, BR-17). */
    public void changeItemPrice(String itemId, BigDecimal newPrice) {
        getItem(itemId).changePrice(newPrice);
    }

    /** Marks an item on this menu as available or unavailable (F8, BR-17). */
    public void setItemAvailability(String itemId, boolean available) {
        getItem(itemId).setAvailable(available);
    }

    /** Finds a menu item by ID (case-insensitive), or returns null if absent. */
    public MenuItem findItem(String itemId) {
        String wanted = Texts.normalize(itemId);
        for (MenuItem item : menu) {
            if (Texts.normalize(item.id()).equals(wanted)) {
                return item;
            }
        }
        return null;
    }

    /** Returns a menu item by ID or throws IllegalArgumentException if unknown. */
    public MenuItem getItem(String itemId) {
        MenuItem item = findItem(itemId);
        if (item == null) {
            throw new IllegalArgumentException("Unknown menu item '" + itemId + "' for restaurant " + id + ".");
        }
        return item;
    }

    /** Returns true if the given menu item belongs to this restaurant. */
    public boolean hasItem(MenuItem item) {
        if (item == null) {
            return false;
        }
        for (MenuItem current : menu) {
            if (current == item || current.equals(item)) {
                return true;
            }
        }
        return false;
    }

    /** Groups menu items by category in order of first appearance. */
    public Map<String, List<MenuItem>> menuByCategory() {
        Map<String, List<MenuItem>> grouped = new LinkedHashMap<>();
        for (MenuItem item : menu) {
            String category = item.category();
            List<MenuItem> itemsInCategory = grouped.get(category);
            if (itemsInCategory == null) {
                itemsInCategory = new ArrayList<>();
                grouped.put(category, itemsInCategory);
            }
            itemsInCategory.add(item);
        }
        return grouped;
    }

    /** Matches optional cuisine and district filters ignoring case and Turkish diacritics (F3). */
    public boolean matches(String cuisineFilter, String districtFilter) {
        return matchesText(cuisine, cuisineFilter) && matchesText(district, districtFilter);
    }

    private static boolean matchesText(String actual, String filter) {
        if (filter == null || filter.isBlank()) {
            return true;
        }
        return Texts.normalize(actual).equals(Texts.normalize(filter));
    }

    /** Returns the restaurant ID. */
    public String id() {
        return id;
    }

    /** Returns the restaurant name. */
    public String name() {
        return name;
    }

    /** Returns the cuisine category. */
    public String cuisine() {
        return cuisine;
    }

    /** Returns the restaurant district. */
    public String district() {
        return district;
    }

    /** Returns the minimum basket subtotal in TL. */
    public BigDecimal minimumBasket() {
        return minimumBasket;
    }

    /** Returns the owner PIN. */
    public String ownerPin() {
        return ownerPin;
    }

    /** Returns the weekly opening-hours map. */
    public Map<DayOfWeek, OpeningHours> openingHours() {
        return openingHours;
    }

    /** Returns an unmodifiable snapshot of the menu items. */
    public List<MenuItem> menu() {
        return List.copyOf(menu);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Restaurant)) {
            return false;
        }
        Restaurant other = (Restaurant) obj;
        return Texts.normalize(id).equals(Texts.normalize(other.id));
    }

    @Override
    public int hashCode() {
        return Objects.hash(Texts.normalize(id));
    }
}
