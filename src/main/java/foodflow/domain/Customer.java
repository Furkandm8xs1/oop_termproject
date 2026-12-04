package foodflow.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** A customer. BR-8 (format part): identified by an e-mail address that contains "@". */
public final class Customer {

    private final String name;
    private final String email;
    private final DeliveryAddress address;
    private final List<Order> orders = new ArrayList<>();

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

    public List<Order> orders() {
        return List.copyOf(orders);
    }

    public static List<Order> ordersOf(Customer customer) {
        if (customer == null) {
            throw new IllegalStateException("Identify yourself first (register or login).");
        }
        return customer.orders();
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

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
