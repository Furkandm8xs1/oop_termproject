# FoodFlow

FoodFlow is a Java 21 console food-ordering application built for the CSE3063 term project (Iteration 2, Team 11). Customers can browse restaurants and menus, manage a shopping cart, and place cash-on-delivery orders; restaurants can manage order lifecycles; and couriers are automatically dispatched to deliver orders.

Restaurant, district, and courier data is read from UTF-8 JSON files under [`data/`](data/). Orders, the FIFO waiting queue, courier states, and operation logs are persisted across sessions in `data/orders.json`, `data/couriers.json`, and `data/audit.log`.

## Features

- Register a customer (name, email, delivery address) and log in by email.
- List restaurants, filtered by cuisine and/or district.
- Show a restaurant's menu.
- Add items to a cart, change quantities, remove items, or clear the cart.
- Place a cash-on-delivery order, receive a receipt, view order history, or cancel a `PLACED` order.
- Restaurant order management: list restaurant orders, accept (`5..90` min prep time), reject with a reason, or mark orders `READY`.
- Automated courier dispatch: assigns the nearest available courier based on district distance, or places the order in a FIFO waiting queue when all couriers are busy.
- Courier operations: list couriers, view assigned active order, pick up `READY` orders, deliver `PICKED_UP` orders (auto-updating courier location and dispatching queued orders), and toggle availability.
- Persistent storage (`data/orders.json`, `data/couriers.json`) and operation/refusal audit logging (`data/audit.log`).

## Requirements

- Java 21
- Maven 3.9 or newer
- Docker and Docker Compose v2 (optional, only to run in a container)

## Build and test

Run all JUnit tests from the project root:

```bash
mvn test
```

Maven prints `BUILD SUCCESS` when all tests pass. Test sources are in `src/test/java` and test data is in `src/test/resources`. The same tests run on every push through GitHub Actions (`.github/workflows/ci.yml`).

## Run

Package the application (this also runs the tests) and start the executable JAR:

```bash
mvn package
java -jar target/foodflow.jar
```

By default, data is loaded from `data/restaurants.json`, `data/districts.json`, and `data/couriers.json`. To use another restaurant file, pass its path as an argument:

```bash
java -jar target/foodflow.jar /path/to/restaurants.json
```

### Run with Docker (optional)

```bash
docker compose build
docker compose run --rm foodflow
```

The image build compiles the sources, runs the tests, and produces the JAR. FoodFlow waits for keyboard input, so use `docker compose run --rm foodflow` rather than `docker compose up`. To run only the tests in Docker: `docker compose --profile test run --rm test`.

## Console commands

Type `help` after starting the application to list all commands. Example end-to-end session:

```text
register --name Ali Yılmaz --email ali@example.com --district Üsküdar --street Bağlarbaşı
restaurants --cuisine Turkish --district Kadıköy
menu R01
add R01-02 1
order
accept 1001 20
couriers
ready 1001
pickup C1 1001
deliver C1 1001
exit
```

| Command | Description |
| --- | --- |
| `restaurants [--cuisine CUISINE] [--district DISTRICT]` | Lists restaurants, optionally filtered. |
| `menu RESTAURANT_ID` | Shows the menu of a restaurant. |
| `add ITEM_ID QUANTITY` | Adds an item to the cart. |
| `cart` | Shows the cart lines and totals. |
| `qty ITEM_ID QUANTITY` | Changes the quantity of a cart item. |
| `remove ITEM_ID` | Removes an item from the cart. |
| `clear` | Empties the cart. |
| `register --name NAME --email EMAIL --district DISTRICT --street STREET` | Creates a customer and logs in. |
| `login EMAIL` | Logs in as an existing customer. |
| `order` | Places a cash-on-delivery order for the cart and prints the receipt. |
| `orders` | Lists the logged-in customer's orders. |
| `cancel ORDER_NUMBER` | Cancels a `PLACED` order belonging to the logged-in customer. |
| `restaurant-orders RESTAURANT_ID` | Lists all orders placed at the given restaurant. |
| `accept ORDER_NUMBER PREP_MIN` | Accepts a `PLACED` order (`5..90` min) and dispatches the nearest courier (or enqueues). |
| `reject ORDER_NUMBER --reason TEXT` | Rejects a `PLACED` order with a mandatory reason. |
| `ready ORDER_NUMBER` | Marks an `ACCEPTED` order as `READY` for courier pickup. |
| `couriers` | Lists all couriers, their current districts, and availability. |
| `courier-order COURIER_ID` | Shows the active order assigned to a courier. |
| `pickup COURIER_ID ORDER_NUMBER` | Marks a `READY` order as `PICKED_UP` by its assigned courier. |
| `deliver COURIER_ID ORDER_NUMBER` | Marks a `PICKED_UP` order as `DELIVERED`, frees the courier, and dispatches queued orders. |
| `courier-avail COURIER_ID true\|false` | Sets a courier's availability status. |
| `help`, `exit` | Shows help or quits. |

## Business rules (summary)

- A cart may contain items from one restaurant only.
- Item quantity must be between 1 and 20; adding an item that is already in the cart increases its quantity.
- Placing an order requires a logged-in customer and a non-empty cart.
- The order total is the subtotal plus the restaurant's delivery fee (money is handled with `BigDecimal`).
- Orders follow strict lifecycle transitions: `PLACED` -> `ACCEPTED` -> `READY` -> `PICKED_UP` -> `DELIVERED` (or `REJECTED` / `CANCELLED` from `PLACED`).
- Accepting an order requires preparation time between 5 and 90 minutes; rejecting requires a non-blank reason.
- Accepted orders are automatically assigned to the nearest available courier; if none are available, orders wait in a FIFO queue.
- Only the assigned courier can pick up a `READY` order and deliver a `PICKED_UP` order.

The full list of business rules (BR ids) is in [`docs/glossary.md`](docs/glossary.md) and [`docs/use-cases.md`](docs/use-cases.md).

## Architecture

The code is split into three packages; dependencies point inwards towards the domain (SOLID DIP & GRASP).

```text
src/main/java/foodflow/
├── App.java                      # Wires objects, loads JSON data and starts the UI
├── domain/                       # Core entities, value objects and business rules
│   ├── model/                    # District, DistrictDistance, PlatformParticipant, Courier
│   ├── repositories/             # Domain-owned interfaces (OrderRepository, CourierRepository, DistrictRepository, AuditLogger)
│   ├── services/                 # CourierDispatcher, DeliveryFeeCalculator
│   └── controllers/              # CourierController
├── infrastructure/               # JSON persistence & file audit logger (Gson)
└── ui/                           # ConsoleUI, Command parser and ConsoleFormatter
```

- **ui**: `Command` parses and validates a typed line; `ConsoleUI` dispatches commands to domain objects and controllers; `ConsoleFormatter` formats output.
- **domain**: holds all entities, domain models, repository interfaces, domain services, controllers, and business rules.
- **infrastructure**: implements JSON persistence (`JsonRestaurantLoader`, `JsonOrderRepository`, `JsonCourierRepository`, `JsonDistrictRepository`) and audit logging (`FileAuditLogger`).

## Repository layout

```text
src/main/java/          # Application source
src/test/java/          # JUnit tests
src/test/resources/     # JSON data used by tests
data/restaurants.json   # Restaurant and menu data
data/districts.json     # Districts and inter-district distance matrix
data/couriers.json      # Courier profiles and live availability state
data/orders.json        # Persisted orders and FIFO waiting queue
data/audit.log          # Timestamped operation and rule-refusal log
docs/                   # Vision, glossary, use cases, supplementary spec (FURPS+),
│                       # iteration plan, diagrams (PlantUML) and AI usage log
pom.xml                 # Maven build
Dockerfile, docker-compose.yml   # Optional container setup
```

## Documentation

- [Vision](docs/vision.md)
- [Glossary](docs/glossary.md)
- [Use cases](docs/use-cases.md)
- [Supplementary specification (FURPS+)](docs/supplementary-spec.md)
- [Iteration plan and risks](docs/iteration-plan.md)
- [AI usage log](docs/ai-usage-log.md)
- Diagrams: [`docs/diagrams/`](docs/diagrams/)
