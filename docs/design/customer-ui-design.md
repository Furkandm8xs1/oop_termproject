# Customer Controller & Console UI Design (D4 / D5)

*Owner: Ediz Sivrikaya — reviewed by the team before the `i2-design` tag.*

This document covers the customer side of the design: the UI tier (`foodflow.ui`), the `CustomerController` that receives the customer's system events, and the design sequence diagrams for **Place Order** (one per system operation), **Manage Cart**, **Cancel Order** and **Track Orders**. It completes the domain DCD ([`dcd-domain.md`](dcd-domain.md)), the DAL design ([`dal-design.md`](dal-design.md)) and the architecture rationale ([`architecture.md`](architecture.md)).

## 1. Diagrams

| Part | Content | Source | Export |
|---|---|---|---|
| D4 Part 7 | UI tier: `App`, `ConsoleUI`, `ActiveRole`, `Command`, `ConsoleFormatter`, `InvalidInputException` | [`dcd-ui-tier.puml`](diagrams/dcd-ui-tier.puml) | [`.png`](diagrams/dcd-ui-tier.png) |
| D4 Part 8 | `CustomerController` and the read models `CartSummary`, `RestaurantSummary` | [`dcd-customer-controller.puml`](diagrams/dcd-customer-controller.puml) | [`.png`](diagrams/dcd-customer-controller.png) |
| D5 | `registerCustomer`, `loginCustomer` (UC1) | [`dsd-customer-identify.puml`](diagrams/dsd-customer-identify.puml) | [`.png`](diagrams/dsd-customer-identify.png) |
| D5 | `listRestaurants`, `viewMenu` (UC2, UC3) | [`dsd-customer-browse.puml`](diagrams/dsd-customer-browse.puml) | [`.png`](diagrams/dsd-customer-browse.png) |
| D5 | `addItem` (UC4 Manage Cart) | [`dsd-customer-add-item.puml`](diagrams/dsd-customer-add-item.puml) | [`.png`](diagrams/dsd-customer-add-item.png) |
| D5 | `placeOrder` (UC5) | [`dsd-customer-place-order.puml`](diagrams/dsd-customer-place-order.puml) | [`.png`](diagrams/dsd-customer-place-order.png) |
| D5 | `cancelOrder`, `listMyOrders` (UC6, UC7) | [`dsd-customer-orders.puml`](diagrams/dsd-customer-orders.puml) | [`.png`](diagrams/dsd-customer-orders.png) |

The system operations and their names are the ones of SSD 1 *Place Order* ([`../analysis/diagrams/ssd-place-order.puml`](../analysis/diagrams/ssd-place-order.puml)). Every DSD starts with `ui : ConsoleUI` sending the system event to `ctrl : CustomerController`, shows the repository (DAL) calls through the domain interfaces of Part 4, and logs every operation and every refusal through `AuditLogger` (`F18`).

## 2. Who does what

| Element | Responsibility | GRASP / SOLID |
|---|---|---|
| `ConsoleUI` | Reads a line, parses it, sends the system event to the controller of the active role, prints the formatted result, catches every refusal and shows one line (`BR-9`). | **Low Coupling**, **SRP** — no business rule, no JSON, no DAL. |
| `ActiveRole` | `NONE / CUSTOMER / OWNER / COURIER`: chooses the prompt (`customer ali@x.com >`, `owner R01 >`, `courier C01 >`) and which command set is accepted. | Presentation state only; *who may do what* is checked by the controllers. |
| `Command` | Splits a line into name, arguments and `--options`; checks only the shape (missing argument, not a number, unknown option). | **Pure Fabrication**, **High Cohesion**. |
| `ConsoleFormatter` | Turns results into text: amounts `%.2f TL`, OPEN/CLOSED, `unavailable`, order status and courier. | **SRP** — calculates nothing, prints nothing. |
| `App` | Composition root: creates the clock (`--time`), DAL, services, the three controllers and `ConsoleUI` (see [`dsd-dal-startup-restore.puml`](diagrams/dsd-dal-startup-restore.puml)). | **DIP**, constructor injection. |
| `CustomerController` | Receives UC1–UC7 system events; finds objects through repositories; delegates each rule to its expert; saves (`BR-18`); logs (`F18`). Holds the session: `activeCustomer`, `cart`. | **Controller**, **DIP** (only repository interfaces), thin. |
| `CartSummary`, `RestaurantSummary` | Immutable read models returned to the UI: the cart with its `BR-12` fee and total; a restaurant with its open/closed state at the clock time. | **Low Coupling** — the UI never holds the mutable `Cart` or the `Clock`. |

Where each customer rule lives (one class per rule):

| Rule | Home | Shown in |
|---|---|---|
| BR-1, BR-2, BR-3 | `Cart` / `CartLine` | `dsd-customer-add-item` |
| BR-4 (district in `districts.json`) | `CustomerController` via `DistrictRepository.isKnownDistrict` | `dsd-customer-identify` |
| BR-4 (non-empty cart), BR-6, BR-7, BR-11 | `Order.place(...)` with `Restaurant.meetsMinimumBasket`, `OrderNumberGenerator`, `OrderLine.snapshotOf` | `dsd-customer-place-order` |
| BR-5 / BR-12 | `Cart.subtotal / totalWithFee`, `DeliveryFeeCalculator` | `dsd-customer-add-item`, `dsd-customer-place-order` |
| BR-8 | `Customer` (format), `CustomerRepository.existsByEmail` checked by the controller (uniqueness) | `dsd-customer-identify` |
| BR-9 | `ConsoleUI.run()` catch block, `Command` | all |
| BR-10 | `Restaurant.isOpenAt(clock)` | `dsd-customer-browse`, `dsd-customer-add-item` |
| BR-13, BR-14 (cancel) | `Order.cancel(customerEmail)` | `dsd-customer-orders` |
| BR-17 | `Cart.addItem` / `Cart.validateReadyForCheckout` (`MenuItem.isAvailable`) | `dsd-customer-add-item`, `dsd-customer-place-order` |

## 3. Design Decisions (Customer & UI)

### Decision H — Where does the customer session live?
- **Rejected — in `ConsoleUI`** (as in Iteration 1): the UI would hold the `Cart` and decide when a customer is logged in, so business state would leak into the UI tier and could not be tested without the console.
- **Chosen — in `CustomerController`** (`- activeCustomer : Customer`, `- cart : Cart`): the controller that receives the customer's system events also remembers whose events they are (**GRASP Controller**). The cart is not persisted: `BR-18` lists customers, orders, menus and couriers only.

### Decision I — What does the controller return to the UI?
- **Rejected — the live `Cart`:** the UI could call `addItem` or `clear` on it and bypass the controller, logging and persistence.
- **Chosen — immutable read models** `CartSummary` (lines, subtotal, `BR-12` fee, total) and `RestaurantSummary` (with `open` already evaluated by `Restaurant.isOpenAt(clock)`). `Order` and `Restaurant` are returned directly where the UI only reads them (receipt, menu). **Low Coupling**; the `Clock` stays in the domain.

### Decision J — How is the restaurant of an item found?
- **Rejected — `CustomerController` loops over `findAll()`:** a search loop inside the controller makes it thicker.
- **Chosen — `RestaurantRepository.findByItemId(itemId : String) : Restaurant`** (item ids are unique across restaurants, I1 assumption). The controller only *finds* and *delegates*.

### Decision K — Cart operations need a logged-in customer
- The `BR-12` fee depends on the customer's delivery district, so `addItem`, `placeOrder`, `cancelOrder` and `listMyOrders` are refused with "Log in as a customer first" when no customer is active. Browsing (`listRestaurants`, `viewMenu`) is allowed without login.

### Decision L — One console, three roles
- **Chosen — `login customer EMAIL`, `login owner R01 PIN`, `login courier C01 PIN`, `logout`, `register ...`**: `ConsoleUI` keeps `activeRole` and sends each command to the controller of that role. Each controller keeps its own session and refuses operations without one, so the rules never depend on the UI's state.

## 4. Cross-Part Interface & Signature Alignment

| Part | Alignment Detail | Status |
|---|---|---|
| D4 Part 4 `RestaurantRepository` and Part 5a `JsonRestaurantRepository` | `+ findByItemId(itemId : String) : Restaurant` (Decision J) | Aligned in `dcd-repository-interfaces` & `dcd-dal-repositories-orders` |
| `dsd-dal-startup-restore.puml` | `ConsoleUI(customerController : CustomerController, ownerController : OwnerController, courierController : CourierController, formatter : ConsoleFormatter, in : BufferedReader, out : PrintStream)` | Aligned |
| `dsd-dal-startup-restore.puml` | Three typed `<<create>>` messages, one per controller, with all constructor parameters | Aligned |
| D4 Part 8b `OwnerController`, `CourierController` | Full typed class boxes and operations in [`dcd-owner-courier-controllers.puml`](diagrams/dcd-owner-courier-controllers.puml) | Aligned |
