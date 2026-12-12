package foodflow.domain.model;

import foodflow.domain.Texts;
import java.math.BigDecimal;
import java.util.Objects;

/** One item on a restaurant's menu with positive price (BR-1) and live availability (F8, BR-17). */
public final class MenuItem {

    // GRASP Information Expert & SOLID SRP: MenuItem owns price and availability rules (BR-1, BR-17).
    private final String id;
    private final String name;
    private final String category;
    private BigDecimal price;
    private boolean available;

    /** Creates a menu item with an explicit availability state. */
    public MenuItem(String id, String name, String category, BigDecimal price, boolean available) {
        this.id = Texts.requireText(id, "Item id");
        this.name = Texts.requireText(name, "Item name");
        this.category = Texts.requireText(category, "Item category");
        this.price = validatePositivePrice(name, price);
        this.available = available;
    }

    /** Creates an available menu item. */
    public MenuItem(String id, String name, String category, BigDecimal price) {
        this(id, name, category, price, true);
    }

    private static BigDecimal validatePositivePrice(String itemName, BigDecimal candidatePrice) {
        BigDecimal scaled = Texts.money(candidatePrice, "Price");
        if (scaled.signum() <= 0) {
            throw new IllegalArgumentException("Price of '" + itemName + "' must be positive.");
        }
        return scaled;
    }

    /** Updates the live unit price for carts and future orders (F8, BR-1, BR-17). */
    public void changePrice(BigDecimal newPrice) {
        this.price = validatePositivePrice(this.name, newPrice);
    }

    /** Marks this item available or unavailable (F8, BR-17). */
    public void setAvailable(boolean available) {
        this.available = available;
    }

    /** Returns the item ID. */
    public String id() {
        return id;
    }

    /** Returns the item name. */
    public String name() {
        return name;
    }

    /** Returns the menu category. */
    public String category() {
        return category;
    }

    /** Returns the current unit price in TL. */
    public BigDecimal price() {
        return price;
    }

    /** Returns true if this item can currently be added to carts and ordered (BR-17). */
    public boolean isAvailable() {
        return available;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MenuItem)) {
            return false;
        }
        MenuItem other = (MenuItem) obj;
        return Texts.normalize(id).equals(Texts.normalize(other.id));
    }

    @Override
    public int hashCode() {
        return Objects.hash(Texts.normalize(id));
    }
}
