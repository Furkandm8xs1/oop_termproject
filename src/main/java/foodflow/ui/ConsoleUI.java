package foodflow.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

import foodflow.domain.Customer;
import foodflow.domain.Order;
import foodflow.domain.controllers.CartSummary;
import foodflow.domain.controllers.CourierController;
import foodflow.domain.controllers.CustomerController;
import foodflow.domain.controllers.OwnerController;
import foodflow.domain.controllers.RestaurantSummary;
import foodflow.domain.model.Courier;
import foodflow.domain.model.MenuItem;
import foodflow.domain.model.Restaurant;
import foodflow.domain.repositories.AuditLogger;
import foodflow.domain.repositories.OrderRepository;
import foodflow.domain.repositories.RestaurantRepository;
import foodflow.domain.services.CourierDispatcher;

/**
 * The one console of FoodFlow. It reads a command, checks who is logged in (customer, restaurant
 * owner or courier), sends the command to the right controller and prints the result.
 *
 * <p>GRASP Controller / SOLID SRP: the UI only reads input and prints output; the business rules
 * are in the controllers and domain objects. One console serves three roles; {@code login customer},
 * {@code login owner} and {@code login courier} switch the role and {@code logout} ends it
 * (design decision L in docs/design/customer-ui-design.md).
 */
public final class ConsoleUI {

    private final CustomerController customerController;
    private final OwnerController ownerController;
    private final CourierController courierController;

    private final BufferedReader in;
    private final PrintStream out;
    private final boolean echo;
    private final ConsoleFormatter formatter = new ConsoleFormatter();

    private ActiveRole activeRole = ActiveRole.NONE;
    /** Restaurant ID of the logged-in owner, or courier ID of the logged-in courier. */
    private String activeId;

    /**
     * Creates the console with its three GRASP Controllers (SOLID DIP &amp; SRP).
     * The UI never accesses repositories or the DAL directly.
     */
    public ConsoleUI(CustomerController customerController,
                     OwnerController ownerController,
                     CourierController courierController,
                     BufferedReader in,
                     PrintStream out,
                     boolean echo) {
        this.customerController = customerController;
        this.ownerController = ownerController;
        this.courierController = courierController;
        this.in = in;
        this.out = out;
        this.echo = echo;
    }

    /** Convenience constructor wiring an {@link OwnerController} from repositories. */
    public ConsoleUI(CustomerController customerController,
                     CourierController courierController,
                     RestaurantRepository restaurants,
                     OrderRepository orders,
                     CourierDispatcher dispatcher,
                     AuditLogger logger,
                     BufferedReader in,
                     PrintStream out,
                     boolean echo) {
        this(customerController,
                new OwnerController(restaurants, orders, dispatcher, logger, Clock.systemDefaultZone()),
                courierController,
                in, out, echo);
    }

    /** Reads and runs commands until {@code exit} or the end of the input. */
    public void run() {
        out.println("FoodFlow — type 'help' for commands.");
        while (true) {
            out.print(prompt());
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
                boolean keepRunning = execute(command);
                if (!keepRunning) {
                    return;
                }
            } catch (InvalidInputException | IllegalArgumentException | IllegalStateException e) {
                // BR-9: a wrong command or a refused rule never stops the program.
                out.println("Error: " + e.getMessage());
            }
        }
    }

    /** Shows who is logged in, e.g. {@code customer ali@example.com > } or {@code owner R01 > }. */
    private String prompt() {
        if (activeRole == ActiveRole.CUSTOMER) {
            return "customer " + customerController.activeCustomer().email() + " > ";
        }
        if (activeRole == ActiveRole.OWNER) {
            return "owner " + activeId + " > ";
        }
        if (activeRole == ActiveRole.COURIER) {
            return "courier " + activeId + " > ";
        }
        return "> ";
    }

    /** Runs one command. Returns false when the user wants to quit. */
    private boolean execute(Command command) {
        String name = command.name();
        if (name.equals("exit") || name.equals("quit")) {
            out.println("Goodbye.");
            return false;
        }
        switch (name) {
            case "help":
                printHelp();
                break;
            case "restaurants":
                handleRestaurants(command);
                break;
            case "menu":
                handleMenu(command);
                break;
            case "register":
                handleRegister(command);
                break;
            case "login":
                handleLogin(command);
                break;
            case "logout":
                handleLogout();
                break;
            case "couriers":
                out.println(formatter.courierList(courierController.listAllCouriers()));
                break;
            case "orders":
                handleOrders();
                break;
            default:
                executeRoleCommand(command);
        }
        return true;
    }

    /** Commands that belong to one role only. */
    private void executeRoleCommand(Command command) {
        String name = command.name();
        if (activeRole == ActiveRole.CUSTOMER && handleCustomerCommand(command)) {
            return;
        }
        if (activeRole == ActiveRole.OWNER && handleOwnerCommand(command)) {
            return;
        }
        if (activeRole == ActiveRole.COURIER && handleCourierCommand(command)) {
            return;
        }
        if (isCustomerCommand(name)) {
            throw new IllegalStateException("Please log in as a customer first: register ... or login customer EMAIL");
        }
        if (isOwnerCommand(name)) {
            throw new IllegalStateException("Please log in as a restaurant owner first: login owner RESTAURANT_ID PIN");
        }
        if (isCourierCommand(name)) {
            throw new IllegalStateException("Please log in as a courier first: login courier COURIER_ID PIN");
        }
        throw new InvalidInputException("Unknown command '" + name + "'. Type 'help'.");
    }

    private static boolean isCustomerCommand(String name) {
        return name.equals("add") || name.equals("qty") || name.equals("remove") || name.equals("clear")
                || name.equals("cart") || name.equals("order") || name.equals("cancel");
    }

    private static boolean isOwnerCommand(String name) {
        return name.equals("accept") || name.equals("reject") || name.equals("ready")
                || name.equals("additem") || name.equals("price")
                || name.equals("available") || name.equals("unavailable");
    }

    private static boolean isCourierCommand(String name) {
        return name.equals("online") || name.equals("offline") || name.equals("job")
                || name.equals("pickup") || name.equals("deliver");
    }

    // ---------------------------------------------------------------- everyone

    private void handleRestaurants(Command command) {
        command.allowOnlyOptions("cuisine", "district");
        String cuisine = command.option("cuisine");
        String district = command.option("district");
        List<RestaurantSummary> result = customerController.listRestaurants(cuisine, district);
        out.println(formatter.restaurantList(result));
    }

    private void handleMenu(Command command) {
        String restaurantId = command.argument(0, "restaurant id");
        Restaurant restaurant = customerController.viewMenu(restaurantId);
        out.println(formatter.menu(restaurant));
    }

    private void handleRegister(Command command) {
        command.allowOnlyOptions("name", "email", "district", "street");
        String customerName = command.requiredOption("name");
        String email = command.requiredOption("email");
        String district = command.requiredOption("district");
        String street = command.requiredOption("street");
        ActiveRole previousRole = activeRole;
        Customer customer = customerController.registerCustomer(customerName, email, district, street);
        if (previousRole == ActiveRole.OWNER) {
            ownerController.logout();
        }
        activeRole = ActiveRole.CUSTOMER;
        activeId = null;
        out.println("Registered " + customer.name() + " <" + customer.email() + ">. You are logged in.");
    }

    /** {@code login customer EMAIL}, {@code login owner RESTAURANT_ID PIN} or {@code login courier COURIER_ID PIN}. */
    private void handleLogin(Command command) {
        String role = command.argument(0, "role (customer, owner or courier)");
        if (role.equalsIgnoreCase("customer")) {
            String email = command.argument(1, "e-mail");
            ActiveRole previousRole = activeRole;
            Customer customer = customerController.loginCustomer(email);
            if (previousRole == ActiveRole.OWNER) {
                ownerController.logout();
            }
            activeRole = ActiveRole.CUSTOMER;
            activeId = null;
            out.println("Logged in as customer " + customer.name() + ".");
        } else if (role.equalsIgnoreCase("owner")) {
            String restaurantId = command.argument(1, "restaurant id");
            String pin = command.argument(2, "PIN");
            ActiveRole previousRole = activeRole;
            Restaurant restaurant = ownerController.loginOwner(restaurantId, pin);
            if (previousRole == ActiveRole.CUSTOMER) {
                customerController.logout();
            }
            activeRole = ActiveRole.OWNER;
            activeId = restaurant.id();
            out.println("Logged in as owner of " + restaurant.name() + ".");
        } else if (role.equalsIgnoreCase("courier")) {
            String courierId = command.argument(1, "courier id");
            String pin = command.argument(2, "PIN");
            Courier courier = courierController.loginCourier(courierId, pin);
            endCurrentSession();
            activeRole = ActiveRole.COURIER;
            activeId = courier.id();
            out.println("Logged in as courier " + courier.name() + ".");
        } else {
            throw new InvalidInputException(
                    "Use: login customer EMAIL | login owner RESTAURANT_ID PIN | login courier COURIER_ID PIN");
        }
    }

    private void handleLogout() {
        if (activeRole == ActiveRole.NONE) {
            out.println("Nobody is logged in.");
            return;
        }
        endCurrentSession();
        out.println("Logged out.");
    }

    /** Logs the current user out before somebody else logs in. */
    private void endCurrentSession() {
        if (activeRole == ActiveRole.CUSTOMER) {
            customerController.logout();
        } else if (activeRole == ActiveRole.OWNER) {
            ownerController.logout();
        }
        activeRole = ActiveRole.NONE;
        activeId = null;
    }

    /** {@code orders}: the customer's own orders, or the orders of the owner's restaurant. */
    private void handleOrders() {
        if (activeRole == ActiveRole.CUSTOMER) {
            List<Order> myOrders = customerController.listMyOrders();
            out.println(formatter.orderHistory(myOrders));
        } else if (activeRole == ActiveRole.OWNER) {
            List<Order> restaurantOrders = ownerController.listRestaurantOrders();
            out.println(formatter.orderHistory(restaurantOrders));
        } else {
            throw new IllegalStateException("Please log in as a customer or a restaurant owner first.");
        }
    }

    // ---------------------------------------------------------------- customer

    /** Returns false when the command is not a customer command. */
    private boolean handleCustomerCommand(Command command) {
        switch (command.name()) {
            case "add":
                String itemId = command.argument(0, "menu item id");
                int quantity = command.intArgument(1, "quantity");
                CartSummary afterAdd = customerController.addItem(itemId, quantity);
                out.println(formatter.cart(afterAdd));
                return true;
            case "qty":
                String changedItem = command.argument(0, "menu item id");
                int newQuantity = command.intArgument(1, "quantity");
                out.println(formatter.cart(customerController.changeQuantity(changedItem, newQuantity)));
                return true;
            case "remove":
                String removedItem = command.argument(0, "menu item id");
                out.println(formatter.cart(customerController.removeItem(removedItem)));
                return true;
            case "clear":
                customerController.clearCart();
                out.println("Cart cleared.");
                return true;
            case "cart":
                out.println(formatter.cart(customerController.viewCart()));
                return true;
            case "order":
                Order order = customerController.placeOrder();
                out.println(formatter.receipt(order));
                return true;
            case "cancel":
                int orderNumber = command.intArgument(0, "order number");
                Order cancelled = customerController.cancelOrder(orderNumber);
                out.println("Order #" + cancelled.number() + " is CANCELLED.");
                return true;
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- owner

    /** Returns false when the command is not an owner command. */
    private boolean handleOwnerCommand(Command command) {
        switch (command.name()) {
            case "accept":
                handleAccept(command);
                return true;
            case "reject":
                handleReject(command);
                return true;
            case "ready":
                handleReady(command);
                return true;
            case "additem":
                handleAddMenuItem(command);
                return true;
            case "price":
                handleChangePrice(command);
                return true;
            case "available":
                handleAvailability(command, true);
                return true;
            case "unavailable":
                handleAvailability(command, false);
                return true;
            default:
                return false;
        }
    }

    private void handleAccept(Command command) {
        int orderNumber = command.intArgument(0, "order number");
        int prepMinutes = command.intArgument(1, "prep minutes");
        Order order = ownerController.acceptOrder(orderNumber, prepMinutes);
        if (order.assignedCourierId() != null) {
            Courier courier = courierController.getCourier(order.assignedCourierId());
            out.println("Order #" + orderNumber + " accepted (ready in " + prepMinutes + " min). Courier "
                    + courier.id() + " " + courier.name() + " assigned.");
        } else {
            out.println("Order #" + orderNumber + " accepted (ready in " + prepMinutes
                    + " min). No courier is free; the order waits in the queue.");
        }
    }

    private void handleReject(Command command) {
        command.allowOnlyOptions("reason");
        int orderNumber = command.intArgument(0, "order number");
        String reason = command.requiredOption("reason");
        ownerController.rejectOrder(orderNumber, reason);
        out.println("Order #" + orderNumber + " rejected: " + reason);
    }

    private void handleReady(Command command) {
        int orderNumber = command.intArgument(0, "order number");
        ownerController.markOrderReady(orderNumber);
        out.println("Order #" + orderNumber + " is READY.");
    }

    private void handleAddMenuItem(Command command) {
        command.allowOnlyOptions("name", "category", "price");
        String itemName = command.requiredOption("name");
        String category = command.requiredOption("category");
        BigDecimal price = parsePrice(command.requiredOption("price"));
        MenuItem created = ownerController.addMenuItem(itemName, category, price);
        out.println("Added menu item " + created.id() + " " + created.name()
                + " (" + formatter.money(created.price()) + ").");
    }

    private void handleChangePrice(Command command) {
        String itemId = command.argument(0, "menu item id");
        BigDecimal newPrice = parsePrice(command.argument(1, "new price"));
        ownerController.changeItemPrice(itemId, newPrice);
        out.println("Updated price of " + itemId + " to " + formatter.money(newPrice) + ".");
    }

    private void handleAvailability(Command command, boolean available) {
        String itemId = command.argument(0, "menu item id");
        ownerController.setItemAvailability(itemId, available);
        String label = available ? "available" : "unavailable";
        out.println("Marked " + itemId + " as " + label + ".");
    }

    private static BigDecimal parsePrice(String text) {
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            throw new InvalidInputException("'" + text + "' is not a valid price.");
        }
    }

    // ---------------------------------------------------------------- courier

    /** Returns false when the command is not a courier command. */
    private boolean handleCourierCommand(Command command) {
        switch (command.name()) {
            case "online":
                courierController.setAvailability(activeId, true);
                out.println("You are online.");
                return true;
            case "offline":
                courierController.setAvailability(activeId, false);
                out.println("You are offline.");
                return true;
            case "job":
                Optional<Order> job = courierController.getAssignedOrder(activeId);
                if (job.isPresent()) {
                    out.println(formatter.receipt(job.get()));
                } else {
                    out.println("  You have no active delivery.");
                }
                return true;
            case "pickup":
                int pickupNumber = command.intArgument(0, "order number");
                courierController.pickUpOrder(activeId, pickupNumber);
                out.println("Order #" + pickupNumber + " picked up.");
                return true;
            case "deliver":
                int deliverNumber = command.intArgument(0, "order number");
                courierController.deliverOrder(activeId, deliverNumber);
                out.println("Order #" + deliverNumber + " delivered.");
                return true;
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- help

    private void printHelp() {
        out.println("Everyone:");
        out.println("  restaurants [--cuisine NAME] [--district NAME] | menu RESTAURANT_ID | couriers");
        out.println("  register --name NAME --email EMAIL --district DISTRICT --street STREET");
        out.println("  login customer EMAIL | login owner RESTAURANT_ID PIN | login courier COURIER_ID PIN");
        out.println("  logout | help | exit");
        out.println("Customer:");
        out.println("  add ITEM_ID QUANTITY | qty ITEM_ID QUANTITY | remove ITEM_ID | clear | cart");
        out.println("  order | orders | cancel ORDER_NUMBER");
        out.println("Restaurant owner:");
        out.println("  orders | accept ORDER_NUMBER PREP_MINUTES | reject ORDER_NUMBER --reason TEXT | ready ORDER_NUMBER");
        out.println("  additem --name NAME --category CAT --price PRICE | price ITEM_ID PRICE | available ITEM_ID | unavailable ITEM_ID");
        out.println("Courier:");
        out.println("  online | offline | job | pickup ORDER_NUMBER | deliver ORDER_NUMBER");
    }
}
