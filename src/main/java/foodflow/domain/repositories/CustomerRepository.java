package foodflow.domain.repositories;

import foodflow.domain.Customer;

import java.util.List;

/**
 * Domain-owned repository interface for registered customers (F1, F17, BR-8, BR-18).
 *
 * <p>SOLID — DIP &amp; ISP: defined in {@code foodflow.domain.repositories} and implemented in {@code foodflow.dal}.
 */
public interface CustomerRepository {

    // SOLID DIP: controllers and OrderRepository depend on this interface, never on JSON files.

    /** Returns the customer with the given e-mail (case-insensitive), or {@code null} if not found. */
    Customer findByEmail(String email);

    /** Returns true if a customer with the given e-mail is already stored. */
    boolean existsByEmail(String email);

    /** Returns all stored customers. */
    List<Customer> findAll();

    /** Stores or updates the customer and persists the change immediately (BR-18). */
    void save(Customer customer);
}
