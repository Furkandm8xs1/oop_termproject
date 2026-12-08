# Data Access Layer Design — Repository Interfaces, DAL Classes & State Files (D4 / D5 / D6)

*Owner: Furkan Ali Çetin — reviewed by the team before the `i2-design` tag.*

This document explains the persistence part of the FoodFlow Iteration 2 design: the repository interfaces the **domain** owns, the classes of the **`foodflow.dal`** tier that implement them, the JSON state files, and how the objects are created at start-up. It completes the Domain DCD ([`dcd-domain.md`](dcd-domain.md), Parts 1–3) and the architecture rationale ([`architecture.md`](architecture.md)).

## 1. Diagrams

| Part | Content | Source | Export |
|---|---|---|---|
| D4 Part 4 | Repository and logger **interfaces** in `foodflow.domain.repositories` (all operations, typed) | [`dcd-repository-interfaces.puml`](diagrams/dcd-repository-interfaces.puml) | [`.png`](diagrams/dcd-repository-interfaces.png) |
| D4 Part 5a | `JsonCustomerRepository`, `JsonRestaurantRepository`, `JsonOrderRepository`, `JsonFileStore`, `DataAccessException` | [`dcd-dal-repositories-orders.puml`](diagrams/dcd-dal-repositories-orders.puml) | [`.png`](diagrams/dcd-dal-repositories-orders.png) |
| D4 Part 5b | `JsonCourierRepository`, `JsonDistrictRepository`, `FileAuditLogger` | [`dcd-dal-repositories-delivery.puml`](diagrams/dcd-dal-repositories-delivery.puml) | [`.png`](diagrams/dcd-dal-repositories-delivery.png) |
| D4 Part 6 | Field-by-field JSON mappers and `JsonFieldReader` | [`dcd-dal-mappers.puml`](diagrams/dcd-dal-mappers.puml) | [`.png`](diagrams/dcd-dal-mappers.png) |
| D5 | Start-up: composition root, `--time` clock, loading and the damaged-state check | [`dsd-dal-startup-restore.puml`](diagrams/dsd-dal-startup-restore.puml) | [`.png`](diagrams/dsd-dal-startup-restore.png) |
| D5 | What happens in the DAL when an order is saved and loaded | [`dsd-dal-order-persistence.puml`](diagrams/dsd-dal-order-persistence.puml) | [`.png`](diagrams/dsd-dal-order-persistence.png) |

The interface lifelines in the use-case DSDs (`orderRepo : OrderRepository`, `restRepo : RestaurantRepository`, `courierRepo : CourierRepository`, `districtRepo : DistrictRepository`, `logger : AuditLogger`) use exactly the operations of Part 4. The two DAL DSDs above show what happens *behind* those interfaces.

## 2. Repository Interfaces (domain tier)

| Interface | Used by | Operations (see Part 4 for types) |
|---|---|---|
| `CustomerRepository` | `CustomerController`, `JsonOrderRepository` (to link orders to customers on load) | `findByEmail`, `existsByEmail`, `findAll`, `save` |
| `RestaurantRepository` | `CustomerController`, `OwnerController` | `findById`, `findByItemId`, `findAll`, `save` |
| `OrderRepository` | all three controllers, `CourierDispatcher` | `findByNumber`, `findByRestaurantId`, `findByCustomerEmail`, `findAll`, `save`, `maxOrderNumber`, `enqueueWaitingOrder`, `dequeueWaitingOrder`, `waitingOrderNumbers` |
| `CourierRepository` | `CourierController`, `CourierDispatcher` | `findById`, `findAll`, `save` |
| `DistrictRepository` | `CustomerController` (district check, `BR-4`), `DeliveryFeeCalculator`, `CourierDispatcher` | `findByName`, `isKnownDistrict`, `findAll`, `distanceKm` |
| `AuditLogger` | all three controllers | `logOperation`, `logRefusal` |

Conventions:
- `find…` returns `null` when nothing matches; the **caller** (a controller) turns that into a refusal. The DAL never decides a business rule.
- Every mutating operation (`save`, `enqueueWaitingOrder`, `dequeueWaitingOrder`) writes its state file immediately, so the state survives a crash or `exit` (`F17`, `BR-18`).
- `dequeueWaitingOrder()` removes and returns the **oldest** waiting order, or `null` when the queue is empty. Choosing *which courier* gets it is `CourierDispatcher`'s job (`BR-15`).

## 3. Files

| File | Kind | Written by FoodFlow? | Content |
|---|---|---|---|
| `data/restaurants.json` | reference | **never** | restaurants, `ownerPin`, `openingHours`, `minimumBasket`, menu with `available` |
| `data/districts.json` | reference | **never** | district names, `sameDistrictKm`, symmetric distances |
| `data/couriers.json` | reference | **never** | `C01 … C06`: name, start district, PIN |
| `data/state/customers.json` | state | yes | registered customers |
| `data/state/orders.json` | state | yes | all orders + FIFO `waitingQueue` |
| `data/state/menus.json` | state | yes | full menu of every restaurant whose menu was changed |
| `data/state/couriers.json` | state | yes | online flag, current district, active order of every courier |
| `logs/foodflow.log` | log | appended | one line per operation or refusal (`F18`) |

`data/state/` and `logs/` are listed in `.gitignore`. Deleting `data/state/` resets the system to its first-start state.

### 3.1 State file formats (explicit fields only)

```json
// data/state/customers.json
{ "customers": [
  { "name": "Ali Yılmaz", "email": "ali@example.com",
    "district": "Kadıköy", "street": "Moda Caddesi 5" } ] }
```

```json
// data/state/orders.json
{ "orders": [
  { "number": 1001, "status": "PICKED_UP", "customerEmail": "ali@example.com",
    "restaurantId": "R01", "restaurantName": "Kebapçı Mehmet", "restaurantDistrict": "Kadıköy",
    "lines": [ { "itemId": "R01-02", "itemName": "Adana Kebap", "unitPrice": "220.00",
                 "quantity": 1, "lineTotal": "220.00" } ],
    "subtotal": "220.00", "deliveryFee": "29.00", "total": "249.00",
    "placedAt": "2026-11-20T21:34:10", "preparationMinutes": 20,
    "rejectionReason": null, "assignedCourierId": "C01" } ],
  "waitingQueue": [ 1003, 1005 ] }
```

```json
// data/state/menus.json  (only restaurants whose menu changed)
{ "menus": [
  { "restaurantId": "R01", "items": [
    { "id": "R01-01", "name": "Lahmacun", "category": "Main", "price": "150.00", "available": true },
    { "id": "R01-04", "name": "Künefe", "category": "Dessert", "price": "110.00", "available": false } ] } ] }
```

```json
// data/state/couriers.json
{ "couriers": [
  { "id": "C01", "online": true, "currentDistrict": "Kadıköy", "activeOrderNumber": 1001 },
  { "id": "C06", "online": true, "currentDistrict": "Kadıköy", "activeOrderNumber": null } ] }
```

*(The names and prices above are illustrative; the real values come from the I2 data files.)*

## 4. BR-18 — "Nothing yet" vs. "Damaged"

| Situation | Behaviour |
|---|---|
| A **state** file does not exist | `JsonFileStore.readOptional` returns `null` → the repository starts empty / from the reference data (couriers offline in their start district). |
| A **reference** file does not exist | `readRequired` throws `DataAccessException` → start-up stops. |
| Malformed JSON, a missing or wrongly typed field, an unknown `OrderStatus`, a negative money value | `JsonFieldReader` / the mapper throws `DataAccessException` naming the file and field. |
| Broken references: an order whose `customerEmail` is not a customer, a queue entry without an order, a courier id not in `couriers.json`, a duplicate id | the repository's `load()` throws `DataAccessException`. |

Every `load()` builds its objects in **local** collections and assigns its fields only at the end. `App` calls all `load()` methods **before** it creates any controller; if one fails, `App` prints the message on `System.err` and exits with code 1. Therefore the program never runs with partial data.

## 5. Design Decisions (DAL)

### Decision C — Where do the repository interfaces live? (`ui → domain ← dal`)
- **Alternative 1 (rejected) — interfaces in `dal` (`ui → domain → dal`):** simpler package graph, but then `Order`, `CourierDispatcher` and the controllers would import the DAL package; a change in storage would ripple into the domain, and unit tests would need the JSON classes.
- **Alternative 2 (chosen) — interfaces in `foodflow.domain.repositories` (SOLID — DIP):** the domain states *what* it needs; `foodflow.dal` depends on the domain and implements it. Controllers can be tested with in-memory fakes and `Clock.fixed(...)`; a JDBC DAL could be added without editing the domain (**Protected Variations**, **OCP**).

### Decision D — JSON trees + hand-written mappers vs. DTO records vs. reflection
- **Rejected — `gson.toJson(order)` / `ObjectOutputStream`:** forbidden by the brief (Section 7), and it would couple the file format to private field names.
- **Rejected — one DTO record per file read by Gson reflection:** allowed, but needs a DTO class for every nested shape and still a mapper to the domain; damaged-field messages are less precise.
- **Chosen — `JsonObject` trees + one mapper class per aggregate (`CustomerJsonMapper`, `RestaurantJsonMapper`, `OrderJsonMapper`, `CourierJsonMapper`, `DistrictJsonMapper`):** every stored field is written and read explicitly; `JsonFieldReader` gives one consistent damaged-state check (**High Cohesion**). Repositories manage collections and files, mappers translate fields (**SRP**).

### Decision E — Reference data stays untouched; state is stored as an overlay
- Menu changes are stored in `data/state/menus.json` and replace the reference menu of that restaurant on load; courier online state, district and job are stored in `data/state/couriers.json` and combined with name/PIN from `data/couriers.json`. The reference files are never written (`git diff data/*.json` stays empty).

### Decision F — Orders link to `Customer` objects, other references by id
- An `Order` holds a reference to its `Customer` (`- customer : Customer`), so `orders.json` stores `customerEmail` and `JsonOrderRepository` resolves it through `CustomerRepository` while loading (customers are loaded first).
- Restaurant name/district and courier are stored as ids/snapshots in the order, so a later menu or courier change cannot alter a placed order (`BR-7`, `BR-12`, `BR-17`).

### Decision G — One file per aggregate, atomic writes
- **Alternative (rejected) — one big `state.json`:** one write per command keeps all aggregates consistent, but every small change rewrites everything, and the four member slices would edit the same mapper.
- **Chosen — one file per aggregate, each written atomically** (temp file + `ATOMIC_MOVE`). A single file is never half-written.
- **Accepted risk:** a command that changes two aggregates (e.g. `acceptOrder` saves the order and the assigned courier) performs two writes directly after each other; a crash exactly between them could leave the two files out of step. The window is a few milliseconds and is recorded in the risk list; a database DAL with transactions (I3+) would remove it.

## 6. Wiring Order in the Composition Root (`App.main`)

1. `createClock(args)` — system clock, or `Clock.offset(...)` starting at `--time=YYYY-MM-DDTHH:mm`.
2. Create `JsonFileStore`, the five mappers and the five `Json…Repository` objects (paths: `data/…`, `data/state/…`).
3. `load()` in the order **districts → restaurants → couriers → customers → orders** (orders need customers).
4. `new OrderNumberGenerator(orderRepo.maxOrderNumber() + 1)` (or `1001` without orders).
5. Create `FileAuditLogger(logs/foodflow.log, clock)`, `DeliveryFeeCalculator`, `CourierDispatcher`, then the three controllers, all typed with the domain interfaces.
6. Create `ConsoleUI` with the controllers and call `run()`.

See [`dsd-dal-startup-restore.puml`](diagrams/dsd-dal-startup-restore.puml).
