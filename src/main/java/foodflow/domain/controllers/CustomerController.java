package foodflow.domain.controllers;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import foodflow.domain.Customer;
import foodflow.domain.CustomerRegistry;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.Order;
import foodflow.domain.OrderLine;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.OrderStatus;
import foodflow.domain.model.Cart;
import foodflow.domain.model.CartLine;
import foodflow.domain.model.District;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.CustomerRepository;
import foodflow.domain.repositories.DistrictRepository;
import foodflow.domain.repositories.OrderRepository;
import foodflow.domain.repositories.RestaurantRepository;
import foodflow.domain.services.DeliveryFeeCalculator;

/**
 * Receives every customer system operation from the console and coordinates the domain
 * objects and repositories that carry it out (F1–F7, F15, F18).
 *
 * <p>GRASP Controller: the UI forwards each system event here and only prints the result;
 * no business rule lives in the UI. Every operation and every refusal is written to the
 * {@link AuditLogger} (F18).
 *
 * <p>The controller keeps the session of the customer who is using the console: the active
 * customer and the cart (design decision H in docs/design/customer-ui-design.md).
 */
public final class CustomerController {

    // SOLID DIP: depends on domain-owned interfaces; the JSON DAL is injected by App.
    private final RestaurantRepository restaurants;
    private final CustomerRepository customerRepository;
    private final CustomerRegistry customers;
    private final OrderRepository orders;
    private final DistrictRepository districts;
    private final DeliveryFeeCalculator feeCalculator;
    private final OrderNumberGenerator orderNumbers;
    private final AuditLogger logger;
    // Injected so --time and tests control "now" (BR-10); the controller never reads the system clock.
    private final Clock clock;

    private Customer activeCustomer;
    private Cart cart = new Cart();

    /**
     * Creates the controller with a persistent {@link CustomerRepository} (SOLID DIP, BR-18).
     */
    public CustomerController(RestaurantRepository restaurants,
                              CustomerRepository customerRepository,
                              OrderRepository orders,
                              DistrictRepository districts,
                              DeliveryFeeCalculator feeCalculator,
                              OrderNumberGenerator orderNumbers,
                              AuditLogger logger,
                              Clock clock) {
        if (restaurants == null || customerRepository == null || orders == null || districts == null
                || feeCalculator == null || orderNumbers == null || logger == null || clock == null) {
            throw new IllegalArgumentException("CustomerController needs all of its collaborators.");
        }
        this.restaurants = restaurants;
        this.customerRepository = customerRepository;
        this.customers = null;
        this.orders = orders;
        this.districts = districts;
        this.feeCalculator = feeCalculator;
        this.orderNumbers = orderNumbers;
        this.logger = logger;
        this.clock = clock;
    }

    /**
     * Convenience constructor accepting an in-memory {@link CustomerRegistry} for unit tests.
     */
    public CustomerController(RestaurantRepository restaurants,
                              CustomerRegistry customers,
                              OrderRepository orders,
                              DistrictRepository districts,
                              DeliveryFeeCalculator feeCalculator,
                              OrderNumberGenerator orderNumbers,
                              AuditLogger logger,
                              Clock clock) {
        if (restaurants == null || customers == null || orders == null || districts == null
                || feeCalculator == null || orderNumbers == null || logger == null || clock == null) {
            throw new IllegalArgumentException("CustomerController needs all of its collaborators.");
        }
        this.restaurants = restaurants;
        this.customerRepository = null;
        this.customers = customers;
        this.orders = orders;
        this.districts = districts;
        this.feeCalculator = feeCalculator;
        this.orderNumbers = orderNumbers;
        this.logger = logger;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- Identify (F1)

    /**
     * Registers a new customer and logs them in (F1). The district must be one of the known
     * delivery districts (BR-4); the e-mail must be valid and not used before (BR-8).
     *
     * @return the new customer, who is now the active customer
     * @throws IllegalArgumentException or IllegalStateException when a rule refuses it (refusal is logged)
     */
    public Customer registerCustomer(String name, String email, String districtName, String street) {
        District district = districts.findByName(districtName);
        if (district == null) {
            String reason = "We do not deliver to '" + districtName + "'.";
            logger.logRefusal(actorLabel(), "registerCustomer", reason);
            throw new IllegalArgumentException(reason);
        }
        Customer customer;
        try {
            DeliveryAddress address = new DeliveryAddress(district.name(), street);
            if (customerRepository != null) {
                customer = new Customer(name, email, address);
                if (customerRepository.existsByEmail(customer.email())) {
                    throw new IllegalStateException("A customer with e-mail " + customer.email() + " already exists.");
                }
                customerRepository.save(customer);
            } else {
                customer = customers.register(name, email, address);
            }
        } catch (RuntimeException e) {
            logger.logRefusal(actorLabel(), "registerCustomer", e.getMessage());
            throw e;
        }
        startSession(customer);
        logger.logOperation(actorLabel(), "registerCustomer", customer.name());
        return customer;
    }

    /**
     * Logs in a registered customer by e-mail (F1) and starts an empty cart.
     *
     * @throws IllegalArgumentException when no customer has this e-mail (refusal is logged)
     */
    public Customer loginCustomer(String email) {
        Customer customer;
        try {
            if (customerRepository != null) {
                customer = customerRepository.findByEmail(email);
                if (customer == null) {
                    throw new IllegalArgumentException("No customer with e-mail '" + email + "'. Register first.");
                }
            } else {
                customer = customers.login(email);
            }
        } catch (RuntimeException e) {
            logger.logRefusal(actorLabel(), "loginCustomer", e.getMessage());
            throw e;
        }
        startSession(customer);
        logger.logOperation(actorLabel(), "loginCustomer", customer.email());
        return customer;
    }

    /** Ends the customer's session; the cart is dropped. */
    public void logout() {
        if (activeCustomer != null) {
            logger.logOperation(actorLabel(), "logout", activeCustomer.email());
        }
        activeCustomer = null;
        cart = new Cart();
    }

    /** Returns the logged-in customer, or {@code null} when nobody is logged in. */
    public Customer activeCustomer() {
        return activeCustomer;
    }

    // ---------------------------------------------------------------- Browse (F2–F4)

    /**
     * Lists restaurants, optionally filtered by cuisine and/or district (F2, F3), each marked
     * open or closed at the application clock's time (BR-10).
     *
     * @param cuisine  cuisine filter, or {@code null}/blank for any
     * @param district district filter, or {@code null}/blank for any
     * @return matching restaurants in catalog order; empty when nothing matches
     */
    public List<RestaurantSummary> listRestaurants(String cuisine, String district) {
        List<RestaurantSummary> result = new ArrayList<>();
        List<Restaurant> allRestaurants = restaurants.findAll();
        for (Restaurant restaurant : allRestaurants) {
            // GRASP Information Expert: Restaurant decides whether it matches and whether it is open.
            if (restaurant.matches(cuisine, district)) {
                boolean open = restaurant.isOpenAt(clock);
                // GRASP Creator: the controller builds the read model it returns to the UI.
                RestaurantSummary summary = new RestaurantSummary(restaurant.id(), restaurant.name(),
                        restaurant.cuisine(), restaurant.district(), restaurant.minimumBasket(), open);
                result.add(summary);
            }
        }
        String detail = "cuisine=" + filterText(cuisine) + ", district=" + filterText(district)
                + ", results=" + result.size();
        logger.logOperation(actorLabel(), "listRestaurants", detail);
        return result;
    }

    /**
     * Returns the restaurant whose menu the customer wants to see (F4).
     *
     * @param restaurantId restaurant ID, case-insensitive (e.g. {@code r01})
     * @return the restaurant with its live menu
     * @throws IllegalArgumentException when the ID is blank or no restaurant has it (refusal is logged)
     */
    public Restaurant viewMenu(String restaurantId) {
        Restaurant restaurant = null;
        if (restaurantId != null && !restaurantId.isBlank()) {
            restaurant = restaurants.findById(restaurantId.trim());
        }
        if (restaurant == null) {
            String reason = "Unknown restaurant '" + restaurantId + "'. Type 'restaurants' to see the list.";
            logger.logRefusal(actorLabel(), "viewMenu", reason);
            throw new IllegalArgumentException(reason);
        }
        logger.logOperation(actorLabel(), "viewMenu", restaurant.id());
        return restaurant;
    }

    // ---------------------------------------------------------------- Manage Cart (F5, F6)

    /**
     * Adds an item to the cart (F5). The Cart checks BR-1, BR-2, BR-3, BR-10 and BR-17.
     *
     * @return the cart after the change, with the delivery fee (BR-12)
     */
    public CartSummary addItem(String itemId, int quantity) {
        requireActiveCustomer("addItem");
        Restaurant restaurant = restaurants.findByItemId(itemId);
        if (restaurant == null) {
            String reason = "Unknown menu item '" + itemId + "'.";
            logger.logRefusal(actorLabel(), "addItem", reason);
            throw new IllegalArgumentException(reason);
        }
        MenuItem item = restaurant.getItem(itemId);
        try {
            // GRASP Information Expert: the Cart knows its own rules.
            cart.addItem(restaurant, item, quantity, clock);
        } catch (RuntimeException e) {
            logger.logRefusal(actorLabel(), "addItem", e.getMessage());
            throw e;
        }
        logger.logOperation(actorLabel(), "addItem", item.id() + " x" + quantity);
        return summarizeCart();
    }

    /** Changes the quantity of a cart line (F6, BR-1). */
    public CartSummary changeQuantity(String itemId, int quantity) {
        requireActiveCustomer("changeQuantity");
        try {
            cart.changeQuantity(itemId, quantity);
        } catch (RuntimeException e) {
            logger.logRefusal(actorLabel(), "changeQuantity", e.getMessage());
            throw e;
        }
        logger.logOperation(actorLabel(), "changeQuantity", itemId + " x" + quantity);
        return summarizeCart();
    }

    /** Removes a line from the cart (F6). */
    public CartSummary removeItem(String itemId) {
        requireActiveCustomer("removeItem");
        try {
            cart.removeItem(itemId);
        } catch (RuntimeException e) {
            logger.logRefusal(actorLabel(), "removeItem", e.getMessage());
            throw e;
        }
        logger.logOperation(actorLabel(), "removeItem", itemId);
        return summarizeCart();
    }

    /** Empties the cart (F6). */
    public void clearCart() {
        requireActiveCustomer("clearCart");
        cart.clear();
        logger.logOperation(actorLabel(), "clearCart", "");
    }

    /** Returns the current cart with subtotal, delivery fee and total (F6, BR-12). */
    public CartSummary viewCart() {
        requireActiveCustomer("viewCart");
        return summarizeCart();
    }

    // ---------------------------------------------------------------- Orders (F7, F11)

    /**
     * Places the order for the cart (F7). The Cart checks that it is not empty, that the restaurant
     * is open, that every item is still available and that the minimum basket is reached
     * (BR-10, BR-11, BR-17). The order copies the names and prices of the items (BR-7) and keeps
     * the delivery fee calculated now (BR-12). The cart is emptied afterwards.
     *
     * @return the placed order, already saved
     */
    public Order placeOrder() {
        requireActiveCustomer("placeOrder");
        try {
            cart.validateReadyForCheckout(clock);
        } catch (RuntimeException e) {
            logger.logRefusal(actorLabel(), "placeOrder", e.getMessage());
            throw e;
        }
        Restaurant restaurant = cart.restaurant();
        BigDecimal subtotal = cart.subtotal();
        BigDecimal fee = currentDeliveryFee();
        BigDecimal total = cart.totalWithFee(fee);

        // BR-7: snapshot of name and price, so later price changes do not change the order.
        List<OrderLine> orderLines = new ArrayList<>();
        for (CartLine line : cart.lines()) {
            MenuItem item = line.item();
            OrderLine orderLine = new OrderLine(item.id(), item.name(), item.price(), line.quantity(),
                    line.lineTotal());
            orderLines.add(orderLine);
        }

        int number = orderNumbers.next();
        // Order.place still takes the Iteration 1 Cart, so the new PLACED order is built with the
        // general Order factory until Order.place accepts the I2 Cart (see the I2 report).
        Order order = Order.reconstitute(number, OrderStatus.PLACED, activeCustomer,
                restaurant.id(), restaurant.name(), restaurant.district(), orderLines,
                subtotal, fee, total, null, null, null);
        orders.save(order);
        cart.clear();
        logger.logOperation(actorLabel(), "placeOrder", "Order #" + number + " total " + total);
        return order;
    }

    /**
     * Cancels one of the customer's own orders while it is still PLACED (F11, BR-13, BR-14).
     *
     * @return the cancelled order, already saved
     */
    public Order cancelOrder(int orderNumber) {
        requireActiveCustomer("cancelOrder");
        Order order = orders.findByNumber(orderNumber);
        if (order == null) {
            String reason = "Order #" + orderNumber + " not found.";
            logger.logRefusal(actorLabel(), "cancelOrder", reason);
            throw new IllegalArgumentException(reason);
        }
        try {
            // GRASP Information Expert: Order checks the owner e-mail and its own status.
            order.cancel(activeCustomer.email());
        } catch (RuntimeException e) {
            logger.logRefusal(actorLabel(), "cancelOrder", e.getMessage());
            throw e;
        }
        orders.save(order);
        logger.logOperation(actorLabel(), "cancelOrder", "Order #" + orderNumber);
        return order;
    }

    /** Returns all orders of the active customer, also those of earlier runs (F7, BR-18). */
    public List<Order> listMyOrders() {
        requireActiveCustomer("listMyOrders");
        List<Order> myOrders = orders.findByCustomerEmail(activeCustomer.email());
        logger.logOperation(actorLabel(), "listMyOrders", "orders=" + myOrders.size());
        return myOrders;
    }

    // ---------------------------------------------------------------- helpers

    private void startSession(Customer customer) {
        activeCustomer = customer;
        cart = new Cart();
    }

    /** Cart and order operations need a logged-in customer (design decision K). */
    private void requireActiveCustomer(String operation) {
        if (activeCustomer == null) {
            String reason = "Please log in as a customer first (register or login).";
            logger.logRefusal(actorLabel(), operation, reason);
            throw new IllegalStateException(reason);
        }
    }

    private CartSummary summarizeCart() {
        if (cart.isEmpty()) {
            return CartSummary.empty();
        }
        BigDecimal fee = currentDeliveryFee();
        BigDecimal total = cart.totalWithFee(fee);
        return new CartSummary(cart.restaurant().name(), cart.lines(), cart.subtotal(), fee, total);
    }

    /** BR-12: the fee depends on the restaurant's district and the customer's district. */
    private BigDecimal currentDeliveryFee() {
        String restaurantDistrict = cart.restaurant().district();
        String customerDistrict = activeCustomer.address().district();
        return feeCalculator.calculate(restaurantDistrict, customerDistrict, cart.subtotal());
    }

    /** Who the log line is about. */
    private String actorLabel() {
        if (activeCustomer == null) {
            return "guest";
        }
        return "customer:" + activeCustomer.email();
    }

    private static String filterText(String filter) {
        if (filter == null || filter.isBlank()) {
            return "any";
        }
        return filter.trim();
    }
}
