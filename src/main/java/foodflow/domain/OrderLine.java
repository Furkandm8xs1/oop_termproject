package foodflow.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * A line of a placed order. It copies the item's id, name and price at the moment of ordering
 * instead of pointing to the live {@link MenuItem}, so later menu changes never alter an old
 * order (BR-7). The line total is copied from the cart line, not calculated again (BR-5).
 */
public final class OrderLine {

    private final String itemId;
    private final String itemName;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final BigDecimal lineTotal;

    public OrderLine(String itemId, String itemName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
        this.itemId = itemId;
        this.itemName = itemName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.lineTotal = lineTotal;
    }

    static OrderLine snapshotOf(CartLine line) {
        MenuItem item = line.item();
        String id = item.id();
        String name = item.name();
        BigDecimal price = item.price();
        int qty = line.quantity();
        BigDecimal total = line.lineTotal();
        return new OrderLine(id, name, price, qty, total);
    }

    public String itemId() {
        return itemId;
    }

    public String itemName() {
        return itemName;
    }

    public BigDecimal unitPrice() {
        return unitPrice;
    }

    public int quantity() {
        return quantity;
    }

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
