# FoodFlow

FoodFlow is a Java 21 console food-ordering application built for the CSE3063 term project (Iteration 2, Team 11). One console serves three roles — **customer**, **restaurant owner**, and **courier** — so a placed order travels from customer checkout through owner acceptance and nearest-courier dispatch to delivery, with all state persisted across restarts.

Immutable reference data (`restaurants.json`, `districts.json`, `couriers.json`) is read from [`data/`](data/) and never modified at run time. Mutable runtime state is persisted through our hand-written JSON Data Access Layer (`foodflow.dal`) under `data/state/` (`customers.json`, `orders.json`, `menus.json`, `couriers.json`), and every system operation and refusal is logged to `logs/foodflow.log`.

## Features (Iteration 2: F1–F18, BR-1–BR-18)

- **Customer (F1–F7, F10, F15–F16):** Register with name, e-mail, and delivery address (validated against known districts); log in by e-mail; browse restaurants with `OPEN`/`CLOSED` status (`BR-10`); filter by cuisine/district; view live menus with `(unavailable)` markers; manage cart (`BR-1..3`, `BR-17`); enforce minimum basket (`BR-11`) and distance-based delivery fees (`15.00 TL + 7.00 TL * ceil(km)`, `BR-12`); place cash-on-delivery orders with immutable price snapshots (`BR-7`); cancel `PLACED` orders (`BR-13`); view order history with status and courier.
- **Restaurant Owner (F8, F11, F16):** Log in with restaurant ID and PIN; add menu items, update prices, and toggle item availability (`BR-17`); list restaurant orders; accept `PLACED` orders with `5..90` min preparation time (`BR-13`), reject with a reason, or mark `ACCEPTED` orders `READY` (`BR-14`).
- **Courier & Dispatch (F12–F14, F16):** Log in with courier ID and PIN; go online or offline (refused while holding an active job, `BR-16`); automatic assignment of `ACCEPTED` orders to the nearest free online courier (ties broken by lowest courier ID) or FIFO waiting queue (`BR-15`); pick up `READY` orders and deliver `PICKED_UP` orders (moving the courier to the delivery district and dispatching the oldest waiting order).
- **Persistence, Logging & Time (F17–F18, BR-18):** Explicit field-by-field JSON DAL under `data/state/` (no ORM, no reflection dumps), damaged-state validation at start-up, audit logging to `logs/foodflow.log`, and deterministic `--time=YYYY-MM-DDTHH:mm` clock shifting.

## Requirements

- Java 21
- Maven 3.9 or newer
- Docker and Docker Compose v2 (optional)

## Build and test

Run all JUnit 5 tests from the project root:

```bash
mvn -q test
```

Tests use `Clock.fixed(...)`, fake repositories, and `@TempDir`, so they never depend on the real system clock or real `data/state/` files. The same tests run on every push via GitHub Actions (`.github/workflows/ci.yml`).

## Run

Package the executable JAR and run FoodFlow:

```bash
mvn package
java -jar target/foodflow.jar
```

Start with a specific simulated clock time (starts at that moment and keeps ticking normally, as used in the demo):

```bash
java -jar target/foodflow.jar --time=2026-11-20T21:30
```

To reset all persisted runtime state to the first-start state, delete the `data/state/` directory.

### Run with Docker (optional)

```bash
docker compose build
docker compose run --rm foodflow
```

To run only the tests in Docker: `docker compose --profile test run --rm test`.

## Console commands

Type `help` inside the application to list all commands. One console serves all three roles via `login customer`, `login owner`, `login courier`, and `logout`.

| Role | Command | Description |
| --- | --- | --- |
| Everyone | `restaurants [--cuisine NAME] [--district NAME]` | Lists restaurants with `OPEN`/`CLOSED` status at the current clock time. |
| Everyone | `menu RESTAURANT_ID` | Shows a restaurant's menu grouped by category (marks unavailable items). |
| Everyone | `couriers` | Lists all couriers, their current districts, and availability. |
| Everyone | `register --name NAME --email EMAIL --district DISTRICT --street STREET` | Registers a customer and logs them in. |
| Everyone | `login customer EMAIL` | Logs in as a registered customer. |
| Everyone | `login owner RESTAURANT_ID PIN` | Logs in as a restaurant owner. |
| Everyone | `login courier COURIER_ID PIN` | Logs in as a courier. |
| Everyone | `logout`, `help`, `exit` | Ends the current role session, prints help, or exits. |
| Customer | `add ITEM_ID QTY`, `qty ITEM_ID QTY`, `remove ITEM_ID`, `clear`, `cart` | Manages the shopping cart and displays subtotal + BR-12 fee + total. |
| Customer | `order`, `orders`, `cancel ORDER_NUMBER` | Places an order, views order history, or cancels a `PLACED` order. |
| Owner | `orders` | Lists orders for the logged-in restaurant. |
| Owner | `accept ORDER_NUMBER PREP_MIN` | Accepts a `PLACED` order (`5..90` min) and dispatches a courier or queues it. |
| Owner | `reject ORDER_NUMBER --reason TEXT` | Rejects a `PLACED` order with a non-blank reason. |
| Owner | `ready ORDER_NUMBER` | Marks an `ACCEPTED` order as `READY`. |
| Owner | `additem --name NAME --category CAT --price PRICE` | Adds a new menu item to the restaurant's menu. |
| Owner | `price ITEM_ID NEW_PRICE` | Changes the live price of a menu item (does not alter placed orders). |
| Owner | `available ITEM_ID`, `unavailable ITEM_ID` | Marks a menu item available or unavailable. |
| Courier | `online`, `offline`, `job` | Toggles online status (refused with active job) or views current assigned order. |
| Courier | `pickup ORDER_NUMBER`, `deliver ORDER_NUMBER` | Picks up a `READY` order and delivers a `PICKED_UP` order. |

See [`docs/sample-run.txt`](docs/sample-run.txt) for a full recorded demo session including persistence across restart and `--time`.

## Three-Tier Architecture (`ui` → `domain` ← `dal`)

Dependencies point strictly inward toward the domain (**SOLID — DIP**): `foodflow.domain.repositories` owns the repository and logger interfaces, and `foodflow.dal` implements them.

```text
src/main/java/foodflow/
├── App.java                          # Composition root: --time Clock, DAL load(), DI wiring
├── ui/                               # ConsoleUI, ActiveRole, Command, ConsoleFormatter, InvalidInputException
├── domain/                           # Entities, business rules BR-1..BR-17, services, controllers, interfaces
│   ├── Customer, DeliveryAddress, Order, OrderStatus, OrderNumberGenerator, CustomerRegistry, Texts
│   ├── model/                        # PlatformParticipant, Restaurant, OpeningHours, MenuItem, Cart, CartLine, OrderLine, Courier, District, DistrictDistance
│   ├── repositories/                 # CustomerRepository, RestaurantRepository, OrderRepository, CourierRepository, DistrictRepository, AuditLogger
│   ├── services/                     # DeliveryFeeCalculator (BR-12), CourierDispatcher (BR-15)
│   └── controllers/                  # CustomerController, OwnerController, CourierController, CartSummary, RestaurantSummary
└── dal/                              # Hand-written JSON DAL (no ORM, no reflection dumps)
    ├── JsonFileStore, JsonFieldReader, DataAccessException
    ├── CustomerJsonMapper, RestaurantJsonMapper, OrderJsonMapper, CourierJsonMapper, DistrictJsonMapper
    └── JsonCustomerRepository, JsonRestaurantRepository, JsonOrderRepository, JsonCourierRepository, JsonDistrictRepository, FileAuditLogger
```

## Repository layout

```text
src/main/java/          # Application source (ui, domain, dal)
src/test/java/          # JUnit 5 tests (148 tests covering BR-1..BR-18 and DAL round trips)
data/                   # Immutable reference data (restaurants.json, districts.json, couriers.json)
data/state/             # Runtime JSON state (gitignored: customers, orders, menus, couriers)
logs/foodflow.log       # Operation & refusal audit log (gitignored)
docs/analysis/          # Iteration 2 RAD sources, SSDs, conceptual domain model (.puml + .png)
docs/design/            # Iteration 2 DCDs, DSDs, package diagram & architecture rationale (.puml + .png)
docs/sample-run.txt     # Full Iteration 2 demo script transcript
pom.xml                 # Maven build (Java 21, Gson, JUnit 5)
Dockerfile, docker-compose.yml
```

## Documentation

- **Analysis (D1–D3):** [`docs/analysis/README.md`](docs/analysis/README.md) (Vision, Use Cases, Glossary, Requirements, SSDs & Contracts, Conceptual Domain Model)
- **Design (D4–D6):** [`docs/design/README.md`](docs/design/README.md) (3-Tier Architecture Rationale, DCDs, DSDs, DAL Design, Customer & UI Design)
- **Iteration Plan & Risks:** [`docs/iteration-plan.md`](docs/iteration-plan.md)
- **Sample Run (Demo Transcript):** [`docs/sample-run.txt`](docs/sample-run.txt)
- **AI Usage Log:** [`docs/ai-usage-log.md`](docs/ai-usage-log.md)
