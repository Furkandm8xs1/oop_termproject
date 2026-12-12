# Software Design Document (SDD) — Iteration 2 (`i2-design`)

This directory contains the complete Iteration 2 Phase 2 Design deliverables (**D4**, **D5**, and **D6**) for **FoodFlow (Team 11)**, frozen at the `i2-design` tag prior to Phase 3 Java implementation. Every diagram is stored both as PlantUML source (`.puml`) and as an exported `.png` readable at 100% zoom.

---

## 1. D6 — Three-Tier Package Architecture & Rationale

- **Rationale Document:** [`architecture.md`](architecture.md) (tier boundaries across `foodflow.ui`, `foodflow.domain`, `foodflow.dal`; SOLID Dependency Inversion for domain-owned repository interfaces; Composition Root constructor injection in `App.main` with `java.time.Clock` and zero static mutable state).
- **Package Diagram:** [`diagrams/package-diagram.puml`](diagrams/package-diagram.puml) | [`diagrams/package-diagram.png`](diagrams/package-diagram.png)

---

## 2. D4 — Fully Dressed Design Class Diagrams (DCD)

To ensure 100% readability at 100% zoom, the Design Class Diagram is split cleanly by tier and sub-package, showing every visibility marker, typed attribute/collection, typed parameter, return type, stereotype, and GRASP/SOLID note:

| Part | Tier / Sub-package | Document & Classes Covered | PlantUML Source | Exported PNG |
|---|---|---|---|---|
| **Part 1** | `foodflow.domain` & `.model` | [`dcd-domain.md`](dcd-domain.md) — `Customer`, `CustomerRegistry`, `DeliveryAddress`, `Texts`, `PlatformParticipant`, `Courier`, `District`, `DistrictDistance` | [`dcd-domain-participants-districts.puml`](diagrams/dcd-domain-participants-districts.puml) | [`.png`](diagrams/dcd-domain-participants-districts.png) |
| **Part 2** | `foodflow.domain.model` | [`dcd-domain.md`](dcd-domain.md) — `Restaurant`, `OpeningHours`, `MenuItem`, `Cart`, `CartLine` | [`dcd-domain-restaurant-cart.puml`](diagrams/dcd-domain-restaurant-cart.puml) | [`.png`](diagrams/dcd-domain-restaurant-cart.png) |
| **Part 3** | `foodflow.domain`, `.model` & `.services` | [`dcd-domain.md`](dcd-domain.md) — `Order`, `OrderLine`, `OrderStatus`, `OrderNumberGenerator`, `DeliveryFeeCalculator`, `CourierDispatcher` | [`dcd-domain-order-services.puml`](diagrams/dcd-domain-order-services.puml) | [`.png`](diagrams/dcd-domain-order-services.png) |
| **Part 4** | `foodflow.domain.repositories` | [`dal-design.md`](dal-design.md) — `CustomerRepository`, `RestaurantRepository`, `OrderRepository`, `CourierRepository`, `DistrictRepository`, `AuditLogger` | [`dcd-repository-interfaces.puml`](diagrams/dcd-repository-interfaces.puml) | [`.png`](diagrams/dcd-repository-interfaces.png) |
| **Part 5a** | `foodflow.dal` | [`dal-design.md`](dal-design.md) — `JsonCustomerRepository`, `JsonRestaurantRepository`, `JsonOrderRepository`, `JsonFileStore`, `DataAccessException` | [`dcd-dal-repositories-orders.puml`](diagrams/dcd-dal-repositories-orders.puml) | [`.png`](diagrams/dcd-dal-repositories-orders.png) |
| **Part 5b** | `foodflow.dal` | [`dal-design.md`](dal-design.md) — `JsonCourierRepository`, `JsonDistrictRepository`, `FileAuditLogger` | [`dcd-dal-repositories-delivery.puml`](diagrams/dcd-dal-repositories-delivery.puml) | [`.png`](diagrams/dcd-dal-repositories-delivery.png) |
| **Part 6** | `foodflow.dal` | [`dal-design.md`](dal-design.md) — `CustomerJsonMapper`, `RestaurantJsonMapper`, `OrderJsonMapper`, `CourierJsonMapper`, `DistrictJsonMapper`, `JsonFieldReader` | [`dcd-dal-mappers.puml`](diagrams/dcd-dal-mappers.puml) | [`.png`](diagrams/dcd-dal-mappers.png) |
| **Part 7** | `foodflow` & `foodflow.ui` | [`customer-ui-design.md`](customer-ui-design.md) — `App`, `ConsoleUI`, `ActiveRole`, `Command`, `ConsoleFormatter`, `InvalidInputException` | [`dcd-ui-tier.puml`](diagrams/dcd-ui-tier.puml) | [`.png`](diagrams/dcd-ui-tier.png) |
| **Part 8a** | `foodflow.domain.controllers` | [`customer-ui-design.md`](customer-ui-design.md) — `CustomerController`, `CartSummary`, `RestaurantSummary` | [`dcd-customer-controller.puml`](diagrams/dcd-customer-controller.puml) | [`.png`](diagrams/dcd-customer-controller.png) |
| **Part 8b** | `foodflow.domain.controllers` | `OwnerController` (`UC8–UC10`) & `CourierController` (`UC11–UC13`) | [`dcd-owner-courier-controllers.puml`](diagrams/dcd-owner-courier-controllers.puml) | [`.png`](diagrams/dcd-owner-courier-controllers.png) |

---

## 3. D5 — Design Sequence Diagrams (DSD)

Every use case and every system operation of **Place Order**, **Process Order**, and **Deliver Order** is modeled with typed lifelines (`name : Type`), typed messages, `alt` / `loop` / `opt` frames, DAL repository calls, and GRASP/SOLID notes:

| Actor / Area | Use Case(s) | System Operations Covered | PlantUML Source | Exported PNG |
|---|---|---|---|---|
| **Customer** | `UC1` Identify Customer | `registerCustomer`, `loginCustomer` | [`dsd-customer-identify.puml`](diagrams/dsd-customer-identify.puml) | [`.png`](diagrams/dsd-customer-identify.png) |
| **Customer** | `UC2`, `UC3` Browse & Menu | `listRestaurants`, `viewMenu` | [`dsd-customer-browse.puml`](diagrams/dsd-customer-browse.puml) | [`.png`](diagrams/dsd-customer-browse.png) |
| **Customer** | `UC4` Manage Cart | `addItem` (plus `changeQuantity`, `removeItem`, `clearCart`, `viewCart`) | [`dsd-customer-add-item.puml`](diagrams/dsd-customer-add-item.puml) | [`.png`](diagrams/dsd-customer-add-item.png) |
| **Customer** | `UC5` Place Order | `placeOrder` | [`dsd-customer-place-order.puml`](diagrams/dsd-customer-place-order.puml) | [`.png`](diagrams/dsd-customer-place-order.png) |
| **Customer** | `UC6`, `UC7` Cancel & Track | `cancelOrder`, `listMyOrders` | [`dsd-customer-orders.puml`](diagrams/dsd-customer-orders.puml) | [`.png`](diagrams/dsd-customer-orders.png) |
| **Restaurant Owner** | `UC8`, `UC10` Auth & Orders | `loginOwner`, `listRestaurantOrders` | [`dsd-login-owner.puml`](diagrams/dsd-login-owner.puml) | [`.png`](diagrams/dsd-login-owner.png) |
| **Restaurant Owner** | `UC10` Process Order | `acceptOrder` (incl. `BR-15` courier dispatch / FIFO queue) | [`dsd-accept-order.puml`](diagrams/dsd-accept-order.puml) | [`.png`](diagrams/dsd-accept-order.png) |
| **Restaurant Owner** | `UC10` Process Order | `rejectOrder` | [`dsd-reject-order.puml`](diagrams/dsd-reject-order.puml) | [`.png`](diagrams/dsd-reject-order.png) |
| **Restaurant Owner** | `UC10` Process Order | `markOrderReady` | [`dsd-mark-order-ready.puml`](diagrams/dsd-mark-order-ready.puml) | [`.png`](diagrams/dsd-mark-order-ready.png) |
| **Restaurant Owner** | `UC9` Manage Menu | `addMenuItem`, `changeItemPrice`, `setItemAvailability` | [`dsd-manage-menu.puml`](diagrams/dsd-manage-menu.puml) | [`.png`](diagrams/dsd-manage-menu.png) |
| **Courier** | `UC11`, `UC13` Auth & Job | `loginCourier`, `getAssignedOrder` | [`dsd-login-courier.puml`](diagrams/dsd-login-courier.puml) | [`.png`](diagrams/dsd-login-courier.png) |
| **Courier** | `UC12` Availability | `setAvailability` (`online`, `offline`) | [`dsd-courier-status.puml`](diagrams/dsd-courier-status.puml) | [`.png`](diagrams/dsd-courier-status.png) |
| **Courier** | `UC13` Deliver Order | `pickUpOrder`, `deliverOrder` | [`dsd-deliver-order.puml`](diagrams/dsd-deliver-order.puml) | [`.png`](diagrams/dsd-deliver-order.png) |
| **DAL & Startup** | `F17`, `BR-18`, `--time` | `App.main` composition root wiring & state restore | [`dsd-dal-startup-restore.puml`](diagrams/dsd-dal-startup-restore.puml) | [`.png`](diagrams/dsd-dal-startup-restore.png) |
| **DAL & Startup** | `F17`, `BR-18` | `JsonOrderRepository.save` & `load` field-by-field mapping | [`dsd-dal-order-persistence.puml`](diagrams/dsd-dal-order-persistence.puml) | [`.png`](diagrams/dsd-dal-order-persistence.png) |
