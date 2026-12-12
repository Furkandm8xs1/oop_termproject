# Three-Tier Architecture Rationale (D6)

*Reference diagram: [`diagrams/package-diagram.puml`](diagrams/package-diagram.puml)*

## 1. Tier Responsibilities

FoodFlow Iteration 2 enforces a strict **three-tier architecture** (`foodflow.ui`, `foodflow.domain`, `foodflow.dal`). Every class has a single responsibility (**SOLID — SRP**) and uses plain, readable Java without reflection dumps, ORM frameworks, or train-wreck call chains.

- **UI Tier (`foodflow.ui` & `foodflow.App`):** Owns console input/output (`ConsoleUI`), command tokenization (`Command`, `InvalidInputException`), output formatting (`ConsoleFormatter`), graceful error presentation (`BR-9`), and the `foodflow.App` composition root (`main`). `ConsoleUI` contains **no business rules**, **no JSON/file logic**, and **never calls the DAL directly**.
- **Domain Tier (`foodflow.domain`):** Owns all conceptual entities from the Domain Model (`Customer`, `DeliveryAddress`, `Order`, `OrderStatus`, `OrderNumberGenerator` in `foodflow.domain`; `PlatformParticipant`, `Courier`, `Restaurant`, `OpeningHours`, `MenuItem`, `District`, `DistrictDistance`, `Cart`, `CartLine`, `OrderLine` in `foodflow.domain.model`) and enforces all business rules (`BR-1`–`BR-17`). Three thin **GRASP Controllers** (`CustomerController`, `OwnerController`, `CourierController`) receive system events from `ConsoleUI`, while cross-entity logic lives in focused domain services (`CourierDispatcher` for `BR-15`, `DeliveryFeeCalculator` for `BR-12`, `OrderNumberGenerator` for `BR-6`). The domain contains **no `System.out`, `Scanner`, `java.io`, `java.sql`, Gson, file paths, or real system clock calls** (`java.time.Clock` is injected).
- **Data Access Layer (`foodflow.dal`):** Implements persistence (`BR-18`) and operation/refusal logging (`F18`). Concrete classes (`JsonCustomerRepository`, `JsonRestaurantRepository`, `JsonOrderRepository`, `JsonCourierRepository`, `JsonDistrictRepository`, `FileAuditLogger`) read the immutable reference files (`data/restaurants.json`, `data/districts.json`, `data/couriers.json`) without modifying them, and persist mutable runtime state (customers, orders and the FIFO waiting-order queue, menu edits, courier online states/districts/jobs) under `data/state/` using explicit field-by-field mapping (no ORM, no `gson.toJson(domainObject)`). Corrupted state files throw `DataAccessException` and abort start-up before partial data is loaded (`BR-18`). Inside the DAL, responsibilities are split once more (**SRP**): `JsonFileStore` is the only class that touches files (UTF-8 read, atomic write), one mapper per aggregate (`CustomerJsonMapper`, `RestaurantJsonMapper`, `OrderJsonMapper`, `CourierJsonMapper`, `DistrictJsonMapper`) translates fields, and `JsonFieldReader` detects missing or wrongly typed fields. The DAL contains **no business rules** and **no console I/O**. Details, state-file formats and DAL decisions: [`dal-design.md`](dal-design.md).

## 2. Repository Interfaces & SOLID Principles (DIP, ISP, SRP, LSP)

Narrow, per-aggregate repository interfaces (`CustomerRepository`, `RestaurantRepository`, `OrderRepository`, `CourierRepository`, `DistrictRepository`) and `AuditLogger` live in **`foodflow.domain`**, while their concrete JSON classes live in **`foodflow.dal`** (**Interface Segregation — ISP** and **Dependency Inversion — DIP**):

```text
foodflow.ui  ──▶  foodflow.domain  ◀──  foodflow.dal
```

1. **Protected Variations & Replaceable Storage (DIP):** `domain` never imports `dal` or Gson; switching from JSON files to SQLite/PostgreSQL JDBC requires only new `dal` implementations. Later porting of the domain core to Python in Iteration 4 is likewise cleanly isolated from I/O.
2. **Deterministic Unit Testing:** Controllers and domain services are tested with lightweight in-memory fake repositories and `Clock.fixed(...)`, never touching real state files or the real wall clock.
3. **Behavioral Consistency (LSP):** `Courier` specializes `PlatformParticipant` consistently while `Restaurant` directly encapsulates `ownerPin` verification (`verifyOwnerPin`), avoiding an artificial single-field owner wrapper class.

## 3. Object Creation and Wiring (Composition Root)

All collaborators are passed through constructors (**Dependency Injection**) and wired in one place — **`foodflow.App.main` (Composition Root)**:
1. Creates the `java.time.Clock` (system clock by default, or offset to start at `--time=YYYY-MM-DDTHH:mm`).
2. Creates the `dal` repositories and `FileAuditLogger(logFile, clock)`, calls `load()` on every repository in the order districts → restaurants → couriers → customers → orders (orders link to customers), which validates the reference files plus the `data/state/` files (`BR-18`) before any controller exists, and seeds `OrderNumberGenerator` from `orderRepository.maxOrderNumber() + 1` (or `1001` when no orders exist) so order numbers remain strictly increasing across restarts (`BR-6`, `BR-18`).
3. Creates `DeliveryFeeCalculator`, `CourierDispatcher`, and the three controllers (`CustomerController`, `OwnerController`, `CourierController`), injecting their repositories, services, and `Clock`.
4. Creates and runs `ConsoleUI` with the three controllers, keeping the entire application free of static mutable state.
