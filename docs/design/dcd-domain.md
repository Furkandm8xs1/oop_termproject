# Fully Dressed Design Class Diagram — Domain Tier (D4)

To guarantee **100% readability at 100% zoom** both standalone and inside `Design.pdf` (per Section 5 of the Iteration 2 Brief: *"split a large diagram by package rather than shrinking it"*), the Domain Tier Design Class Diagram (`foodflow.domain.model` and `foodflow.domain.services`) is organized into three focused, large-type UML class diagrams:

1. **Part 1 — Participants, Addresses & Districts:**
   - PlantUML source: [`diagrams/dcd-domain-participants-districts.puml`](diagrams/dcd-domain-participants-districts.puml)
   - Exported PNG: [`diagrams/dcd-domain-participants-districts.png`](diagrams/dcd-domain-participants-districts.png)
2. **Part 2 — Restaurant, Opening Hours, Menu & Cart:**
   - PlantUML source: [`diagrams/dcd-domain-restaurant-cart.puml`](diagrams/dcd-domain-restaurant-cart.puml)
   - Exported PNG: [`diagrams/dcd-domain-restaurant-cart.png`](diagrams/dcd-domain-restaurant-cart.png)
3. **Part 3 — Order Lifecycle, Snapshot Lines & Domain Services (`OrderNumberGenerator`, `DeliveryFeeCalculator`, `CourierDispatcher`):**
   - PlantUML source: [`diagrams/dcd-domain-order-services.puml`](diagrams/dcd-domain-order-services.puml)
   - Exported PNG: [`diagrams/dcd-domain-order-services.png`](diagrams/dcd-domain-order-services.png)

The repository and logger interfaces (Part 4) and the DAL tier (Parts 5–6) are described in [`dal-design.md`](dal-design.md).

Every class adheres strictly to the course DCD conventions:
- Explicit UML visibility markers (`+` public, `-` private, `~` package-private).
- Full parameter names, parameter types, attribute types (including reference types and generic collections such as `List<MenuItem>`, `Map<DayOfWeek, OpeningHours>`, `Map<String, CartLine>`, `List<OrderLine>`), and return types.
- Explicit UML stereotypes (`«abstract»`, `«enumeration»`, `«interface»`, `«Pure Fabrication»`, `«create»`), generalization arrows (`<|--`), and directed reference/dependency arrows (no untyped attributes, no raw `String` status setters).
- Zero imports from `java.io`, `java.sql`, `Scanner`, `System.out`, or Gson; wall-clock time is passed in exclusively via `java.time.Clock`.

---

## 1. GRASP and SOLID Responsibility Mapping (Domain Tier)

Every business rule (`BR-1 .. BR-17`) has a single home class chosen by an explicit GRASP pattern or SOLID principle. The same pattern names appear in the UML notes on the DCDs, in the Design Sequence Diagrams (`D5`), and in the Phase 3 Java comments (`D9`).

| Domain Element | Sub-package | Rules Enforced | GRASP / SOLID Justification |
|---|---|---|---|
| `PlatformParticipant` (`«abstract»`) | `model` | `F18` actor identity | **SOLID — LSP & OCP:** `Customer`, `RestaurantOwner`, and `Courier` substitute uniformly wherever an authenticated session participant or `AuditLogger` actor label (`roleName() + ":" + participantId()`) is required. |
| `Customer` | `model` | `BR-4`, `BR-8` | **GRASP — Information Expert; SOLID — SRP:** Owns customer `email` and `DeliveryAddress`; validates single-`@` non-whitespace e-mail format and non-null address at construction. |
| `RestaurantOwner` | `model` | `BR-9` (owner auth) | **GRASP — Information Expert:** Encapsulates owner identity (`restaurantId`) and PIN verification. |
| `Courier` | `model` | `BR-15` (district update), `BR-16` | **GRASP — Information Expert; SOLID — SRP:** Owns `online`, `currentDistrict`, and `activeOrderNumber` (`Integer`, null when free). Enforces at-most-one-active-job (`assignOrder`), refuses `goOffline()` while `activeOrderNumber != null` (`BR-16`), and updates `currentDistrict` to `deliveryDistrict` in `completeDelivery` (`BR-15`). |
| `Restaurant` | `model` | `BR-10`, `BR-11`, `F8`, `BR-17` | **GRASP — Information Expert & Creator; SOLID — SRP:** Aggregate root owning `openingHours`, `minimumBasket`, `ownerPin`, and `menu`. Checks `isOpenAt(Clock)` (`BR-10`), `meetsMinimumBasket(BigDecimal)` (`BR-11`), `verifyOwnerPin(String)`, and creates new `MenuItem` instances with unique sequential IDs (`addMenuItem`, **Creator**). |
| `OpeningHours` | `model` | `BR-10` | **GRASP — Information Expert; SOLID — SRP:** Value object encapsulating daily operating intervals (`openTime`, `closeTime`) and overnight wrap-around past midnight (`closeTime < openTime`, e.g., `11:00-02:00` via `isOvernight()` and `isOpenCarryOverNextDay(LocalTime)`). |
| `MenuItem` | `model` | `BR-1` (price), `BR-17` | **GRASP — Information Expert:** Validates strictly positive two-decimal `BigDecimal` price on construction and in `changePrice(BigDecimal)` (`BR-1`), and owns the live `available` flag (`setAvailable(boolean)`, `BR-17`). |
| `Cart` & `CartLine` | `model` | `BR-1` (qty), `BR-2`, `BR-3`, `BR-5`, `BR-10`, `BR-17` | **GRASP — Information Expert, Creator & High Cohesion:** `Cart` creates and mutates `CartLine` instances (`~` package-private constructor and `changeQuantity` prevent external rule bypass), enforces single-restaurant (`BR-2`), merges duplicate items up to `20` (`BR-1`, `BR-3`), rejects closed restaurants (`BR-10`) and unavailable items (`BR-17`), and computes `subtotal()` and `totalWithFee(BigDecimal)` (`BR-5`). |
| `Order` & `OrderStatus` | `model` | `BR-4`, `BR-5`, `BR-6`, `BR-7`, `BR-10`, `BR-11`, `BR-13`, `BR-14`, `BR-16`, `BR-17` | **GRASP — Information Expert; SOLID — SRP:** `Order.place(...)` validates all checkout rules atomically before allocating an order number. Lifecycle methods (`accept`, `reject`, `cancel`, `markReady`, `pickUp`, `deliver`) strictly enforce `BR-13` (`5..90` min prep time, non-blank rejection reason, cancel only while `PLACED`) and `BR-14` (`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED | REJECTED | CANCELLED`). No raw status setter exists. |
| `OrderLine` | `model` | `BR-7`, `BR-17` | **GRASP — Information Expert (Snapshot Pattern):** Immutable copy of `itemId`, `itemName`, `unitPrice`, `quantity`, and `lineTotal` captured via `OrderLine.snapshotOf(CartLine)` at placement time; holds **zero reference** to `MenuItem`. |
| `DeliveryFeeCalculator` | `services` | `BR-12` | **GRASP — Pure Fabrication; SOLID — DIP & OCP:** Computes `15.00 + 7.00 × ceil(distanceKm)` via `DistrictRepository` (`sameDistrictKm = 2.0`), keeping `Cart` and `Order` decoupled from district-graph lookups and allowing future fee formulas without editing `Order`. |
| `CourierDispatcher` | `services` | `BR-15`, `BR-16` | **GRASP — Pure Fabrication & Low Coupling; SOLID — DIP & SRP:** Coordinates `CourierRepository`, `OrderRepository`, and `DistrictRepository` to assign `ACCEPTED` orders to the nearest free online courier (ties broken by lowest `courierId`) or enqueue them in the persisted FIFO waiting list (`assignOrQueue`), and dispatches the oldest waiting order as soon as a courier goes online or finishes delivery (`dispatchNextWaitingOrder`). |
| `OrderNumberGenerator` | `services` | `BR-6`, `BR-18` | **GRASP — Pure Fabrication:** Instance-level sequential counter starting at `1001` (or `maxPersistedOrderNumber + 1` on restart), eliminating static mutable state across JUnit tests. |

---

## 2. Key Domain Design Decisions (With Alternatives Evaluated)

### Decision A — `BR-7` & `BR-17`: Live `MenuItem` Reference in `CartLine` vs. Value Snapshot in `OrderLine`
- **Alternative 1 (Rejected):** Have both `CartLine` and `OrderLine` point directly to the live `MenuItem` object. While shorter, calling `menuItem.changePrice(newPrice)` in Iteration 2 (`F8`) would silently mutate the unit price and total of historical receipts, violating `BR-7` and `BR-17`.
- **Alternative 2 (Chosen):** `CartLine` keeps a reference (`- item : MenuItem`) so owner price changes and `available = false` toggles immediately apply to active carts and future checkouts (`BR-17`), whereas `Order.place(...)` invokes `OrderLine.snapshotOf(cartLine)` to copy `itemId`, `itemName`, `unitPrice`, `quantity`, and `lineTotal` into immutable `OrderLine` fields (`BR-7`, `BR-17`).

### Decision B — `BR-15`: Who Assigns Couriers? (`Order` vs. `CourierDispatcher` Pure Fabrication)
- **Alternative 1 (Rejected — Placing dispatch inside `Order.accept(...)` or `OwnerController`):** Putting nearest-courier lookup inside `Order` would force a domain entity to depend on `CourierRepository`, `DistrictRepository`, and the FIFO waiting queue (**High Coupling**, **SRP violation**). Putting the distance-comparison and tie-breaking loop inside `OwnerController` and duplicating waiting-queue dispatch inside `CourierController` (`goOnline` / `deliverOrder`) would create bloated controllers and duplicated business rules.
- **Alternative 2 (Chosen — `CourierDispatcher` as a GRASP Pure Fabrication in `foodflow.domain.services`):** `CourierDispatcher` depends only on the narrow domain interfaces `CourierRepository`, `OrderRepository`, and `DistrictRepository` (**SOLID — DIP & ISP**). Both `OwnerController.acceptOrder(...)` (`assignOrQueue`) and `CourierController.goOnline()` / `deliverOrder(...)` (`dispatchNextWaitingOrder`) delegate to this single cohesive domain service (**Low Coupling**, **High Cohesion**, **SRP**).
