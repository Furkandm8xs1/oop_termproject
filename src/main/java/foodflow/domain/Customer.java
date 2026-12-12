package foodflow.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A registered customer (GRASP Information Expert: validates e-mail format per BR-8 and delivery address per BR-4).
 */
public final class Customer {

    private final String name;
    private final String email;
    private final DeliveryAddress address;
    private final List<Order> orders = new ArrayList<>();

    /** Creates a customer with non-blank name, valid e-mail (BR-8), and delivery address (BR-4). */
    public Customer(String name, String email, DeliveryAddress address) {
        this.name = Texts.requireText(name, "Name");
        this.email = requireValidEmail(email);
        if (address == null) {
            throw new IllegalArgumentException("A delivery address is required.");
        }
        this.address = address;
    }

    private static String requireValidEmail(String email) {
        String trimmed = Texts.requireText(email, "E-mail");
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!hasValidEmailFormat(lower)) {
            throw new IllegalArgumentException("'" + email + "' is not a valid e-mail address (it must contain '@').");
        }
        return lower;
    }

    private static boolean hasValidEmailFormat(String value) {
        int atIndex = value.indexOf('@');
        int lastAtIndex = value.lastIndexOf('@');
        boolean hasSingleAt = atIndex > 0 && atIndex == lastAtIndex && atIndex < value.length() - 1;
        if (!hasSingleAt) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    void addOrder(Order order) {
        orders.add(order);
    }

    /** Returns an unmodifiable snapshot of this customer's orders in memory. */
    public List<Order> orders() {
        return List.copyOf(orders);
    }

    /** Returns the orders of the given customer, throwing if no customer is logged in. */
    public static List<Order> ordersOf(Customer customer) {
        if (customer == null) {
            throw new IllegalStateException("Identify yourself first (register or login).");
        }
        return customer.orders();
    }

    /** Returns the customer's full name. */
    public String name() {
        return name;
    }

    /** Returns the customer's normalized lowercase e-mail address. */
    public String email() {
        return email;
    }

    /** Returns the customer's delivery address. */
    public DeliveryAddress address() {
        return address;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Customer)) {
            return false;
        }
        Customer other = (Customer) obj;
        return email.equals(other.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(email);
    }
}
