# Conceptual Domain Model — Iteration 2 (D3)

Per Deliverable **D3**, this conceptual domain class diagram captures the real-world concepts, domain attributes, named associations, multiplicities, and generalization relationships of FoodFlow in Iteration 2. It contains **no operations, no Java data types, and no software/UI/DAL classes**.

PlantUML source is stored at [`diagrams/domain-model.puml`](diagrams/domain-model.puml).

```mermaid
classDiagram
    direction TB

    class PlatformParticipant {
        <<abstract>>
    }

    class Customer {
        name
        email
    }

    class RestaurantOwner {
        ownerPin
    }

    class Courier {
        id
        name
        pin
        onlineStatus
    }

    class District {
        name
        sameDistrictKm
    }

    class DistrictDistance {
        distanceKm
    }

    class DeliveryAddress {
        street
    }

    class Restaurant {
        id
        name
        cuisine
        minimumBasket
    }

    class OpeningHours {
        dayOfWeek
        openTime
        closeTime
    }

    class MenuItem {
        id
        name
        category
        price
        available
    }

    class Cart {
        subtotal
    }

    class CartLine {
        quantity
        lineTotal
    }

    class Order {
        number
        status
        placedAt
        preparationMinutes
        rejectionReason
        subtotal
        deliveryFee
        total
    }

    class OrderLine {
        itemId
        itemName
        unitPrice
        quantity
        lineTotal
    }

    class OrderStatus {
        <<enumeration>>
        PLACED
        ACCEPTED
        READY
        PICKED_UP
        DELIVERED
        REJECTED
        CANCELLED
    }

    PlatformParticipant <|-- Customer
    PlatformParticipant <|-- RestaurantOwner
    PlatformParticipant <|-- Courier

    Customer "1" --> "1" DeliveryAddress : has
    DeliveryAddress "*" --> "1" District : located in
    Restaurant "*" --> "1" District : located in
    Courier "*" --> "1" District : currently in
    District "2" -- "*" DistrictDistance : connected by

    RestaurantOwner "1" --> "1" Restaurant : manages
    Restaurant "1" *-- "0..7" OpeningHours : open during
    Restaurant "1" *-- "1..*" MenuItem : offers

    Customer "1" --> "0..1" Cart : fills
    Cart "*" --> "0..1" Restaurant : is for
    Cart "1" *-- "0..*" CartLine : contains
    CartLine "*" --> "1" MenuItem : refers to

    Customer "1" --> "0..*" Order : places
    Order "*" --> "1" Restaurant : ordered from
    Order "*" --> "1" DeliveryAddress : delivered to
    Order "1" *-- "1..*" OrderLine : consists of
    Order "*" --> "0..1" Courier : assigned to
    Courier "0..1" --> "0..1" Order : active job
    Order "*" --> "1" OrderStatus : has status
```

---

## Conceptual Model Notes & Business Rule Alignment

1. **Generalization (`PlatformParticipant` → `Customer`, `RestaurantOwner`, `Courier`):**
   - Models the three human roles interacting with FoodFlow as specializations of a single conceptual participant supertype while keeping their distinct authentication and domain attributes (`email` for `Customer`, `ownerPin` for `RestaurantOwner`, `id`/`pin`/`onlineStatus` for `Courier`).
2. **District & Distance Network (`BR-12`, `BR-15`):**
   - `Restaurant`, `DeliveryAddress`, and `Courier` are each associated with `1` `District`.
   - `DistrictDistance` captures the symmetric road distance (`distanceKm`) between pairs of distinct `District`s, while `District.sameDistrictKm` (`2.0 km`) applies within the same district. Both customer delivery fees (`BR-12`) and nearest-courier dispatch (`BR-15`) depend on these conceptual associations.
3. **Opening Hours (`0..7`, `BR-10`):**
   - A `Restaurant` has `0..7` `OpeningHours` entries (at most one per day of the week). A day with `0` entries means the restaurant is closed all day; an entry where `closeTime` is earlier than `openTime` (`11:00–02:00`) spans past midnight into the following day.
4. **Live Menu vs. Immutable Order Snapshot (`BR-7`, `BR-17`):**
   - `CartLine` points to a live `MenuItem` (`refers to`), so owner price changes and `available` toggles affect carts and future orders (`BR-17`).
   - `OrderLine` intentionally has **no association to `MenuItem`**. It is an independent snapshot copying `itemId`, `itemName`, `unitPrice`, `quantity`, and `lineTotal` at placement time (`BR-7`, `BR-17`).
5. **Order Lifecycle & Single Active Courier Job (`BR-13..BR-16`):**
   - `Order` transitions strictly through `OrderStatus` values (`BR-14`).
   - An `Order` is assigned to `0..1` `Courier` (`0` while `PLACED`, `REJECTED`, `CANCELLED`, or waiting in the FIFO queue; `1` once dispatched).
   - Conversely, a `Courier` holds `0..1` `active job` (undelivered `Order`), enforcing `BR-16` ("at most one active job").
