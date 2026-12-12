package foodflow.dal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import foodflow.domain.Customer;
import foodflow.domain.repositories.CustomerRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JSON-backed implementation of {@link CustomerRepository} storing registered customers in {@code data/state/customers.json}.
 *
 * <p>SOLID — DIP &amp; LSP: realizes the domain interface; contains zero business rules.
 */
public class JsonCustomerRepository implements CustomerRepository {

    // SOLID DIP & LSP: persists customers atomically; missing file means "nothing yet" (BR-18).
    private final JsonFileStore store;
    private final CustomerJsonMapper mapper;
    private final Path stateFile;
    private Map<String, Customer> customersByEmail = new LinkedHashMap<>();

    /** Creates a customer repository backed by the given state file. */
    public JsonCustomerRepository(JsonFileStore store, CustomerJsonMapper mapper, Path stateFile) {
        this.store = store;
        this.mapper = mapper;
        this.stateFile = stateFile;
    }

    /**
     * Loads all customers from {@code data/state/customers.json} into a local map before committing (BR-18).
     */
    public void load() {
        JsonObject root = store.readOptional(stateFile);
        if (root == null) {
            this.customersByEmail = new LinkedHashMap<>();
            return;
        }

        JsonArray array = JsonFieldReader.requireArray(root, "customers");
        Map<String, Customer> loaded = new LinkedHashMap<>();

        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                throw new DataAccessException("Each entry in 'customers' must be a JSON object.");
            }
            Customer customer = mapper.fromJson(element.getAsJsonObject());
            String key = normalizeEmail(customer.email());
            if (loaded.containsKey(key)) {
                throw new DataAccessException("Duplicate customer email in state file: '" + customer.email() + "'.");
            }
            loaded.put(key, customer);
        }

        this.customersByEmail = loaded;
    }

    @Override
    public Customer findByEmail(String email) {
        if (email == null) {
            return null;
        }
        return customersByEmail.get(normalizeEmail(email));
    }

    @Override
    public boolean existsByEmail(String email) {
        return findByEmail(email) != null;
    }

    @Override
    public List<Customer> findAll() {
        return List.copyOf(new ArrayList<>(customersByEmail.values()));
    }

    @Override
    public void save(Customer customer) {
        if (customer == null) {
            throw new DataAccessException("Customer must not be null.");
        }
        customersByEmail.put(normalizeEmail(customer.email()), customer);
        writeAll();
    }

    private void writeAll() {
        JsonArray array = new JsonArray();
        for (Customer customer : customersByEmail.values()) {
            array.add(mapper.toJson(customer));
        }
        JsonObject root = new JsonObject();
        root.add("customers", array);
        store.writeAtomically(stateFile, root);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
