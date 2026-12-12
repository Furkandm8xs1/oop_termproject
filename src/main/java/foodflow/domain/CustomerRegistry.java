package foodflow.domain;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * In-memory customer registry enforcing unique e-mail addresses (GRASP Pure Fabrication, BR-8).
 */
public final class CustomerRegistry {

    private final Map<String, Customer> byEmail = new LinkedHashMap<>();

    /** Registers a new customer if the e-mail is not already taken (BR-8). */
    public Customer register(String name, String email, DeliveryAddress address) {
        Customer customer = new Customer(name, email, address);
        if (byEmail.containsKey(customer.email())) {
            throw new IllegalStateException("A customer with e-mail " + customer.email() + " already exists.");
        }
        byEmail.put(customer.email(), customer);
        return customer;
    }

    /** Finds a registered customer by e-mail (case-insensitive), or returns {@code null}. */
    public Customer findByEmail(String email) {
        if (email == null) {
            return null;
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return byEmail.get(normalizedEmail);
    }

    /** Logs in an existing customer by e-mail or throws {@link IllegalArgumentException}. */
    public Customer login(String email) {
        Customer customer = findByEmail(email);
        if (customer == null) {
            throw new IllegalArgumentException("No customer with e-mail '" + email + "'. Register first.");
        }
        return customer;
    }
}
