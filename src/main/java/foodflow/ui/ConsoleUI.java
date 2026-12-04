package foodflow.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;

import foodflow.domain.Cart;
import foodflow.domain.Customer;
import foodflow.domain.CustomerRegistry;
import foodflow.domain.DeliveryAddress;
import foodflow.domain.MenuItem;
import foodflow.domain.Order;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.Restaurant;
import foodflow.domain.RestaurantCatalog;

/** Reads console commands, delegates to domain objects, and prints formatted results. */
public final class ConsoleUI {

    private final RestaurantCatalog catalog;
    private final CustomerRegistry customers;
    private final OrderNumberGenerator orderNumbers;
    private final Cart cart = new Cart();
    private Customer currentCustomer;

    private final BufferedReader in;
    private final PrintStream out;
    private final boolean echo;
    private final ConsoleFormatter formatter = new ConsoleFormatter();

    public ConsoleUI(RestaurantCatalog catalog, CustomerRegistry customers,
                     OrderNumberGenerator orderNumbers, BufferedReader in, PrintStream out, boolean echo) {
        this.catalog = catalog;
        this.customers = customers;
        this.orderNumbers = orderNumbers;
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
                boolean keepRunning = execute(command);
                if (!keepRunning) {
                    return;
                }
            } catch (InvalidInputException | IllegalArgumentException | IllegalStateException e) {
                out.println("Error: " + e.getMessage());
            }
        }
    }

    private boolean execute(Command command) {
        String commandName = command.name();
        switch (commandName) {
            case "help":
                printHelp();
                break;
            case "restaurants":
                handleRestaurants(command);
                break;
            case "menu":
                handleMenu(command);
                break;
            case "add":
                handleAdd(command);
                break;
            case "cart":
                showCart();
                break;
            case "qty":
                handleQuantity(command);
                break;
            case "remove":
                handleRemove(command);
                break;
            case "clear":
                handleClear();
                break;
            case "register":
                handleRegister(command);
                break;
            case "login":
                handleLogin(command);
                break;
            case "order":
                handleOrder();
                break;
            case "orders":
                handleOrders();
                break;
            case "exit":
            case "quit":
                out.println("Goodbye.");
                return false;
            default:
                throw new InvalidInputException("Unknown command '" + commandName + "'. Type 'help'.");
        }
        return true;
    }

    private void handleRestaurants(Command command) {
        command.allowOnlyOptions("cuisine", "district");
        String cuisine = command.option("cuisine");
        String district = command.option("district");
        List<Restaurant> matches = catalog.search(cuisine, district);
        String text = formatter.restaurantList(matches);
        out.println(text);
    }

    private void handleMenu(Command command) {
        String restaurantId = command.argument(0, "restaurant id");
        Restaurant restaurant = catalog.getById(restaurantId);
        String text = formatter.menu(restaurant);
        out.println(text);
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
        String itemId = command.argument(0, "menu item id");
        int quantity = command.intArgument(1, "quantity");
        cart.changeQuantity(itemId, quantity);
        showCart();
    }

    private void handleRemove(Command command) {
        String itemId = command.argument(0, "menu item id");
        cart.removeItem(itemId);
        showCart();
    }

    private void handleClear() {
        cart.clear();
        out.println("Cart cleared.");
    }

    private void handleRegister(Command command) {
        command.allowOnlyOptions("name", "email", "district", "street");
        String name = command.requiredOption("name");
        String email = command.requiredOption("email");
        String district = command.requiredOption("district");
        String street = command.requiredOption("street");

        DeliveryAddress address = new DeliveryAddress(district, street);
        Customer customer = customers.register(name, email, address);
        currentCustomer = customer;
        out.println("Registered " + customer.name() + " <" + customer.email() + ">.");
    }

    private void handleLogin(Command command) {
        String email = command.argument(0, "e-mail");
        Customer customer = customers.login(email);
        currentCustomer = customer;
        out.println("Logged in as " + customer.name() + ".");
    }

    private void handleOrder() {
        Order order = Order.place(orderNumbers, currentCustomer, cart);
        String text = formatter.receipt(order);
        out.println(text);
    }

    private void handleOrders() {
        List<Order> customerOrders = Customer.ordersOf(currentCustomer);
        String text = formatter.orderHistory(customerOrders);
        out.println(text);
    }

    private void showCart() {
        String text = formatter.cart(cart);
        out.println(text);
    }

    private void printHelp() {
        out.println("Commands:");
        out.println("  restaurants [--cuisine NAME] [--district NAME]");
        out.println("  menu RESTAURANT_ID | add ITEM_ID QUANTITY | cart");
        out.println("  qty ITEM_ID QUANTITY | remove ITEM_ID | clear");
        out.println("  register --name NAME --email EMAIL --district DISTRICT --street STREET");
        out.println("  login EMAIL | order | orders | exit");
    }
}
