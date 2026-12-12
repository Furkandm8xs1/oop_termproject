package foodflow.domain.model;

import foodflow.domain.Texts;
import java.math.BigDecimal;
import java.util.Objects;

/** Immutable snapshot of one line in a placed order, independent of live MenuItem edits (BR-7, BR-17). */
public final class OrderLine {

    // GRASP Information Expert (Snapshot): copies id, name, price, quantity and total at order time (BR-7).
    private final String itemId;
    private final String itemName;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final BigDecimal lineTotal;

    /** Creates an immutable order line snapshot. */
    public OrderLine(String itemId, String itemName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
        this.itemId = Texts.requireText(itemId, "Item id");
        this.itemName = Texts.requireText(itemName, "Item name");
        this.unitPrice = Texts.money(unitPrice, "Unit price");
        if (this.unitPrice.signum() <= 0) {
            throw new IllegalArgumentException("Order line unit price must be positive.");
        }
        CartLine.requireValidQuantity(quantity);
        this.quantity = quantity;
        this.lineTotal = Texts.money(lineTotal, "Line total");
    }

    /** Copies item details and price from a CartLine at the moment an order is placed (BR-7, BR-17). */
    public static OrderLine snapshotOf(CartLine line) {
        if (line == null) {
            throw new IllegalArgumentException("Cart line is required.");
        }
        MenuItem item = line.item();
        return new OrderLine(item.id(), item.name(), item.price(), line.quantity(), line.lineTotal());
    }

    /** Returns the snapshotted item ID. */
    public String itemId() {
        return itemId;
    }

    /** Returns the snapshotted item name. */
    public String itemName() {
        return itemName;
    }

    /** Returns the snapshotted unit price in TL. */
    public BigDecimal unitPrice() {
        return unitPrice;
    }

    /** Returns the ordered quantity. */
    public int quantity() {
        return quantity;
    }

    /** Returns the snapshotted line total in TL. */
    public BigDecimal lineTotal() {
        return lineTotal;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof OrderLine)) {
            return false;
        }
        OrderLine other = (OrderLine) obj;
        return quantity == other.quantity
                && Objects.equals(itemId, other.itemId)
                && Objects.equals(itemName, other.itemName)
                && Objects.equals(unitPrice, other.unitPrice)
                && Objects.equals(lineTotal, other.lineTotal);
    }

    @Override
    public int hashCode() {
        return Objects.hash(itemId, itemName, unitPrice, quantity, lineTotal);
    }
}
