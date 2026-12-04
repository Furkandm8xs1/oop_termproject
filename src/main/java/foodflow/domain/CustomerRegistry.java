package foodflow.domain;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** All customers registered in this session. BR-8 (uniqueness part): e-mail addresses are unique. */
public final class CustomerRegistry {

    private final Map<String, Customer> byEmail = new LinkedHashMap<>();

    public Customer register(String name, String email, DeliveryAddress address) {
        Customer customer = new Customer(name, email, address);
        if (byEmail.containsKey(customer.email())) {
            throw new IllegalStateException("A customer with e-mail " + customer.email() + " already exists.");
        }
        byEmail.put(customer.email(), customer);
        return customer;
    }

    public Customer findByEmail(String email) {
        if (email == null) {
            return null;
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return byEmail.get(normalizedEmail);
    }

    public Customer login(String email) {
        Customer customer = findByEmail(email);
        if (customer == null) {
            throw new IllegalArgumentException("No customer with e-mail '" + email + "'. Register first.");
        }
        return customer;
    }
}
