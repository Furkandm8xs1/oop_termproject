package foodflow.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import foodflow.domain.Cart;
import foodflow.domain.Customer;
import foodflow.domain.CustomerRegistry;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.MenuItem;
import foodflow.domain.Order;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.Restaurant;
import foodflow.domain.RestaurantCatalog;
import foodflow.domain.controllers.CourierController;
import foodflow.domain.model.Courier;
import foodflow.dal.CourierJsonMapper;
import foodflow.dal.CustomerJsonMapper;
import foodflow.dal.DistrictJsonMapper;
import foodflow.dal.FileAuditLogger;
import foodflow.dal.JsonCourierRepository;
import foodflow.dal.JsonCustomerRepository;
import foodflow.dal.JsonDistrictRepository;
import foodflow.dal.JsonFileStore;
import foodflow.dal.JsonOrderRepository;
import foodflow.dal.OrderJsonMapper;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.CourierRepository;
import foodflow.domain.repositories.DistrictRepository;
import foodflow.domain.repositories.OrderRepository;
import foodflow.domain.services.CourierDispatcher;
import java.time.Clock;

/** Reads console commands, delegates to domain objects, and prints formatted results. */
public final class ConsoleUI {

    private final RestaurantCatalog catalog;
    private final CustomerRegistry customers;
    private final OrderNumberGenerator orderNumbers;
    private final OrderRepository orderRepository;
    private final CourierDispatcher dispatcher;
    private final CourierController courierController;
    private final AuditLogger auditLogger;

    private final Cart cart = new Cart();
    private Customer currentCustomer;

    private final BufferedReader in;
    private final PrintStream out;
    private final boolean echo;
    private final ConsoleFormatter formatter = new ConsoleFormatter();

    /** Backward-compatible constructor used by existing Iteration 1 tests. */
    public ConsoleUI(RestaurantCatalog catalog, CustomerRegistry customers,
                     OrderNumberGenerator orderNumbers, BufferedReader in, PrintStream out, boolean echo) {
        this(catalog, customers, orderNumbers,
                createDefaultOrderRepo(),
                createDefaultCourierRepo(),
                createDefaultDistrictRepo(),
                new FileAuditLogger(Path.of("target/test-runtime-audit.log"), Clock.systemDefaultZone()),
                in, out, echo);
    }

    private static OrderRepository createDefaultOrderRepo() {
        JsonFileStore store = new JsonFileStore();
        JsonCustomerRepository custRepo = new JsonCustomerRepository(
                store, new CustomerJsonMapper(), Path.of("target/test-runtime-customers.json"));
        JsonOrderRepository orderRepo = new JsonOrderRepository(
                store, new OrderJsonMapper(), custRepo, Path.of("target/test-runtime-orders.json"));
        return orderRepo;
    }

    private static CourierRepository createDefaultCourierRepo() {
        JsonFileStore store = new JsonFileStore();
        JsonCourierRepository repo = new JsonCourierRepository(
                store, new CourierJsonMapper(),
                Path.of("data/couriers.json"), Path.of("target/test-runtime-couriers.json"));
        repo.load();
        return repo;
    }

    private static DistrictRepository createDefaultDistrictRepo() {
        JsonFileStore store = new JsonFileStore();
        JsonDistrictRepository repo = new JsonDistrictRepository(
                store, new DistrictJsonMapper(), Path.of("data/districts.json"));
        repo.load();
        return repo;
    }

    public ConsoleUI(RestaurantCatalog catalog, CustomerRegistry customers,
                     OrderNumberGenerator orderNumbers,
                     OrderRepository orderRepository,
                     CourierRepository courierRepository,
                     DistrictRepository districtRepository,
                     AuditLogger auditLogger,
                     BufferedReader in, PrintStream out, boolean echo) {
        this.catalog = catalog;
        this.customers = customers;
        this.orderNumbers = orderNumbers;
        this.orderRepository = orderRepository;
        this.auditLogger = auditLogger;
        this.dispatcher = new CourierDispatcher(courierRepository, districtRepository, orderRepository);
        this.courierController = new CourierController(courierRepository, orderRepository, dispatcher, auditLogger);
        this.in = in;
        this.out = out;
        this.echo = echo;
    }

    public void run() {
        out.println("FoodFlow — type 'help' for commands.");
        while (true) {
            out.print("> ");
            out.flush();
            String line;
            try {
                line = in.readLine();
            } catch (IOException e) {
                out.println("Could not read input: " + e.getMessage());
                return;
            }
            if (line == null) {
                return;
            }
            if (echo) {
                out.println(line);
            }
            try {
                Command command = Command.parse(line);
                if (!execute(command)) {
                    return;
                }
            } catch (InvalidInputException | IllegalArgumentException | IllegalStateException e) {
                out.println("Error: " + e.getMessage());
            }
        }
    }

    private boolean execute(Command command) {
        switch (command.name()) {
            case "help" -> printHelp();
            case "restaurants" -> handleRestaurants(command);
            case "menu" -> handleMenu(command);
            case "add" -> handleAdd(command);
            case "cart" -> showCart();
            case "qty" -> handleQuantity(command);
            case "remove" -> handleRemove(command);
            case "clear" -> handleClear();
            case "register" -> handleRegister(command);
            case "login" -> handleLogin(command);
            case "order" -> handleOrder();
            case "orders" -> handleOrders();
            case "restaurant-orders" -> handleRestaurantOrders(command);
            case "accept" -> handleAccept(command);
            case "reject" -> handleReject(command);
            case "ready" -> handleReady(command);
            case "cancel" -> handleCancel(command);
            case "couriers" -> handleCouriers();
            case "courier-order" -> handleCourierOrder(command);
            case "pickup" -> handlePickup(command);
            case "deliver" -> handleDeliver(command);
            case "courier-avail" -> handleCourierAvailability(command);
            case "exit", "quit" -> {
                out.println("Goodbye.");
                return false;
            }
            default -> throw new InvalidInputException("Unknown command '" + command.name() + "'. Type 'help'.");
        }
        return true;
    }

    private void handleRestaurants(Command command) {
        command.allowOnlyOptions("cuisine", "district");
        List<Restaurant> matches = catalog.search(command.option("cuisine"), command.option("district"));
        out.println(formatter.legacyRestaurantList(matches));
    }

    private void handleMenu(Command command) {
        Restaurant restaurant = catalog.getById(command.argument(0, "restaurant id"));
        out.println(formatter.menu(restaurant));
    }

    private void handleAdd(Command command) {
        String itemId = command.argument(0, "menu item id");
        int quantity = command.intArgument(1, "quantity");
        Restaurant restaurant = catalog.getByItemId(itemId);
        MenuItem item = restaurant.getItem(itemId);
        cart.addItem(restaurant, item, quantity);
        out.println("Added " + item.name() + ".");
        showCart();
    }

    private void handleQuantity(Command command) {
        cart.changeQuantity(command.argument(0, "menu item id"), command.intArgument(1, "quantity"));
        showCart();
    }

    private void handleRemove(Command command) {
        cart.removeItem(command.argument(0, "menu item id"));
        showCart();
    }

    private void handleClear() {
        cart.clear();
        out.println("Cart cleared.");
    }

    private void handleRegister(Command command) {
        command.allowOnlyOptions("name", "email", "district", "street");
        DeliveryAddress address = new DeliveryAddress(
                command.requiredOption("district"), command.requiredOption("street"));
        Customer customer = customers.register(
                command.requiredOption("name"), command.requiredOption("email"), address);
        currentCustomer = customer;
        auditLogger.logOperation("customer:" + customer.email(), "REGISTER", customer.name());
        out.println("Registered " + customer.name() + " <" + customer.email() + ">.");
    }

    private void handleLogin(Command command) {
        Customer customer = customers.login(command.argument(0, "e-mail"));
        currentCustomer = customer;
        out.println("Logged in as " + customer.name() + ".");
    }

    private void handleOrder() {
        Order order = Order.place(orderNumbers, currentCustomer, cart);
        orderRepository.save(order);
        auditLogger.logOperation("customer:" + order.customer().email(), "PLACE_ORDER", "Order #" + order.number());
        out.println(formatter.receipt(order));
    }

    private void handleOrders() {
        out.println(formatter.orderHistory(Customer.ordersOf(currentCustomer)));
    }

    private void handleRestaurantOrders(Command command) {
        String restaurantId = command.argument(0, "restaurant id");
        catalog.getById(restaurantId);
        out.println(formatter.orderHistory(orderRepository.findByRestaurantId(restaurantId)));
    }

    private void handleAccept(Command command) {
        int orderNumber = command.intArgument(0, "order number");
        int prepMinutes = command.intArgument(1, "prep minutes");
        Order order = requireOrder(orderNumber);
        try {
            order.accept(prepMinutes);
            orderRepository.save(order);
            auditLogger.logOperation("restaurant:" + order.restaurantId(), "ACCEPT_ORDER",
                    "Order #" + orderNumber + " (" + prepMinutes + " min)");
            Optional<Courier> assigned = dispatcher.dispatch(order);
            if (assigned.isPresent()) {
                out.println("Order #" + orderNumber + " ACCEPTED (" + prepMinutes + " min). Assigned courier: "
                        + assigned.get().id() + " (" + assigned.get().name() + ").");
            } else {
                out.println("Order #" + orderNumber + " ACCEPTED (" + prepMinutes + " min). No courier free; added to waiting queue.");
            }
        } catch (RuntimeException ex) {
            auditLogger.logRefusal("restaurant:" + order.restaurantId(), "ACCEPT_ORDER", ex.getMessage());
            throw ex;
        }
    }

    private void handleReject(Command command) {
        command.allowOnlyOptions("reason");
        int orderNumber = command.intArgument(0, "order number");
        String reason = command.requiredOption("reason");
        Order order = requireOrder(orderNumber);
        try {
            order.reject(reason);
            orderRepository.save(order);
            auditLogger.logOperation("restaurant:" + order.restaurantId(), "REJECT_ORDER",
                    "Order #" + orderNumber + ": " + reason);
            out.println("Order #" + orderNumber + " REJECTED: " + reason);
        } catch (RuntimeException ex) {
            auditLogger.logRefusal("restaurant:" + order.restaurantId(), "REJECT_ORDER", ex.getMessage());
            throw ex;
        }
    }

    private void handleReady(Command command) {
        int orderNumber = command.intArgument(0, "order number");
        Order order = requireOrder(orderNumber);
        try {
            order.markReady();
            orderRepository.save(order);
            auditLogger.logOperation("restaurant:" + order.restaurantId(), "MARK_READY", "Order #" + orderNumber);
            out.println("Order #" + orderNumber + " is now READY.");
        } catch (RuntimeException ex) {
            auditLogger.logRefusal("restaurant:" + order.restaurantId(), "MARK_READY", ex.getMessage());
            throw ex;
        }
    }

    private void handleCancel(Command command) {
        if (currentCustomer == null) {
            throw new IllegalStateException("Identify yourself first (register or login) before cancelling.");
        }
        int orderNumber = command.intArgument(0, "order number");
        Order order = requireOrder(orderNumber);
        try {
            order.cancel(currentCustomer.email());
            orderRepository.save(order);
            auditLogger.logOperation("customer:" + currentCustomer.email(), "CANCEL_ORDER", "Order #" + orderNumber);
            out.println("Order #" + orderNumber + " CANCELLED.");
        } catch (RuntimeException ex) {
            auditLogger.logRefusal("customer:" + currentCustomer.email(), "CANCEL_ORDER", ex.getMessage());
            throw ex;
        }
    }

    private void handleCouriers() {
        out.println(formatter.courierList(courierController.listAllCouriers()));
    }

    private void handleCourierOrder(Command command) {
        String courierId = command.argument(0, "courier id");
        Optional<Order> active = courierController.getAssignedOrder(courierId);
        if (active.isEmpty()) {
            out.println("  Courier " + courierId + " has no active order.");
        } else {
            out.println(formatter.receipt(active.get()));
        }
    }

    private void handlePickup(Command command) {
        String courierId = command.argument(0, "courier id");
        int orderNumber = command.intArgument(1, "order number");
        Order order = courierController.pickUpOrder(courierId, orderNumber);
        out.println("Order #" + order.number() + " PICKED_UP by courier " + courierId + ".");
    }

    private void handleDeliver(Command command) {
        String courierId = command.argument(0, "courier id");
        int orderNumber = command.intArgument(1, "order number");
        Order order = courierController.deliverOrder(courierId, orderNumber);
        out.println("Order #" + order.number() + " DELIVERED by courier " + courierId + ".");
    }

    private void handleCourierAvailability(Command command) {
        String courierId = command.argument(0, "courier id");
        String flag = command.argument(1, "true|false");
        if (!"true".equalsIgnoreCase(flag) && !"false".equalsIgnoreCase(flag)) {
            throw new InvalidInputException("Availability must be 'true' or 'false'.");
        }
        Courier courier = courierController.setAvailability(courierId, Boolean.parseBoolean(flag));
        out.println("Courier " + courier.id() + " availability set to " + courier.isAvailable() + ".");
    }

    private Order requireOrder(int orderNumber) {
        Order order = orderRepository.findByNumber(orderNumber);
        if (order == null) {
            throw new IllegalArgumentException("Order #" + orderNumber + " not found.");
        }
        return order;
    }

    private void showCart() {
        out.println(formatter.cart(cart));
    }

    private void printHelp() {
        out.println("Commands:");
        out.println("  restaurants [--cuisine NAME] [--district NAME]");
        out.println("  menu RESTAURANT_ID | add ITEM_ID QUANTITY | cart");
        out.println("  qty ITEM_ID QUANTITY | remove ITEM_ID | clear");
        out.println("  register --name NAME --email EMAIL --district DISTRICT --street STREET");
        out.println("  login EMAIL | order | orders | cancel ORDER_NUMBER");
        out.println("  restaurant-orders RESTAURANT_ID | accept ORDER_NUMBER PREP_MIN | reject ORDER_NUMBER --reason TEXT | ready ORDER_NUMBER");
        out.println("  couriers | courier-order COURIER_ID | pickup COURIER_ID ORDER_NUMBER | deliver COURIER_ID ORDER_NUMBER | courier-avail COURIER_ID true|false");
        out.println("  exit");
    }
}
