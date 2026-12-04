# System Sequence Diagrams and Operation Contracts — Iteration 2 (D2)

Per Deliverable **D2**, each System Sequence Diagram (SSD) treats `:System` as a black box, showing external system events with conceptual parameters (no implementation Java types), return descriptions, and `loop` / `alt` / `opt` frames for extensions. PlantUML sources are stored under [`diagrams/`](diagrams/).

---

## 1. SSD 1 — Place Order (`UC5` & `UC6`)

Source: [`diagrams/ssd-place-order.puml`](diagrams/ssd-place-order.puml)

```mermaid
sequenceDiagram
    actor Customer
    participant System as ":System"

    opt customer not yet identified
        Customer->>System: loginCustomer(email) / registerCustomer(name, email, district, street)
        System-->>Customer: active customer & delivery address
    end

    Customer->>System: listRestaurants(cuisine, district)
    System-->>Customer: restaurants with OPEN/CLOSED status & minimumBasket

    Customer->>System: viewMenu(restaurantId)
    System-->>Customer: categorized menu items with prices & availability

    loop for each desired item
        Customer->>System: addItem(itemId, quantity)
        alt restaurant open & item available & valid quantity & same restaurant (BR-1..3, BR-10, BR-17)
            System-->>Customer: updated cart lines, subtotal & distance-based fee
        else closed restaurant / unavailable item / invalid quantity / different restaurant
            System-->>Customer: refusal message (cart unchanged, logged)
        end
    end

    Customer->>System: placeOrder()
    alt restaurant open & all cart items available & subtotal >= minimumBasket (BR-4..7, BR-10..12, BR-17)
        System-->>Customer: Order #number (status PLACED, fixed distance fee) & receipt
    else missing customer / empty cart / closed / item became unavailable / below minimumBasket
        System-->>Customer: refusal message (cart & order numbers unchanged, logged)
    end

    opt customer cancels before owner accepts/rejects (UC6, BR-13, BR-14)
        Customer->>System: cancelOrder(orderNumber)
        alt order status is PLACED
            System-->>Customer: Order #number status CANCELLED
        else order already ACCEPTED / REJECTED / READY / DELIVERED
            System-->>Customer: refusal message (only PLACED orders can be cancelled)
        end
    end
```

---

## 2. SSD 2 — Process Order (`UC10`: Accept / Reject / Ready)

Source: [`diagrams/ssd-process-order.puml`](diagrams/ssd-process-order.puml)

```mermaid
sequenceDiagram
    actor Owner as "Restaurant Owner"
    participant System as ":System"

    Owner->>System: loginOwner(restaurantId, ownerPin)
    alt valid restaurantId & ownerPin
        System-->>Owner: owner session active
    else invalid credentials (BR-9)
        System-->>Owner: refusal message (logged)
    end

    Owner->>System: listRestaurantOrders()
    System-->>Owner: incoming PLACED and open orders for this restaurant

    alt owner accepts a PLACED order (BR-13, BR-14)
        Owner->>System: acceptOrder(orderNumber, prepMinutes)
        alt order is PLACED & 5 <= prepMinutes <= 90
            opt free online courier exists (BR-15, BR-16)
                Note over System: assigns nearest free online courier (tie -> lowest courierId)
            end
            opt no online courier is free (BR-15)
                Note over System: queues order in FIFO waiting order list
            end
            System-->>Owner: Order #number ACCEPTED (prepMinutes, assigned courier or waiting)
        else order not PLACED or prepMinutes outside 5..90
            System-->>Owner: refusal message (order unchanged, logged)
        end

        Owner->>System: markOrderReady(orderNumber)
        alt order is ACCEPTED
            System-->>Owner: Order #number READY
        else order not ACCEPTED (BR-14)
            System-->>Owner: refusal message (order unchanged, logged)
        end
    else owner rejects a PLACED order (BR-13, BR-14)
        Owner->>System: rejectOrder(orderNumber, reason)
        alt order is PLACED & reason is non-blank
            System-->>Owner: Order #number REJECTED (reason recorded)
        else order not PLACED or blank reason
            System-->>Owner: refusal message (order unchanged, logged)
        end
    end
```

---

## 3. SSD 3 — Deliver Order (`UC13`: Pick Up & Deliver)

Source: [`diagrams/ssd-deliver-order.puml`](diagrams/ssd-deliver-order.puml)

```mermaid
sequenceDiagram
    actor Courier
    participant System as ":System"

    Courier->>System: loginCourier(courierId, pin)
    System-->>Courier: courier session active (current district, online state)

    Courier->>System: viewCurrentJob()
    alt active job assigned
        System-->>Courier: assigned order details (restaurant, delivery address, status)
    else no active job
        System-->>Courier: no active delivery assigned
    end

    Courier->>System: pickUpOrder(orderNumber)
    alt order is assigned to this courier & status is READY (BR-14, BR-16)
        System-->>Courier: Order #number PICKED_UP
    else assigned to another courier or status is not READY
        System-->>Courier: refusal message (state unchanged, logged)
    end

    Courier->>System: deliverOrder(orderNumber)
    alt order is assigned to this courier & status is PICKED_UP (BR-14, BR-15, BR-16)
        Note over System: status -> DELIVERED; courier district -> delivery district; clear active job
        opt waiting order queue is non-empty (BR-15)
            Note over System: assigns oldest waiting ACCEPTED/READY order to this courier
        end
        System-->>Courier: Order #number DELIVERED (updated district & next job if any)
    else assigned to another courier or status is not PICKED_UP
        System-->>Courier: refusal message (state unchanged, logged)
    end
```

---

## 4. SSD 4 — Manage Menu (`UC9`)

Source: [`diagrams/ssd-manage-menu.puml`](diagrams/ssd-manage-menu.puml)

```mermaid
sequenceDiagram
    actor Owner as "Restaurant Owner"
    participant System as ":System"

    Owner->>System: loginOwner(restaurantId, ownerPin)
    System-->>Owner: owner session active

    loop menu management operations
        alt add new menu item (F8, BR-1, BR-17, BR-18)
            Owner->>System: addMenuItem(name, category, price)
            alt non-blank name/category & price > 0
                System-->>Owner: created MenuItem (new itemId, available = true, persisted)
            else blank text or price <= 0
                System-->>Owner: refusal message (menu unchanged, logged)
            end
        else change item price (F8, BR-1, BR-7, BR-17, BR-18)
            Owner->>System: changeItemPrice(itemId, newPrice)
            alt item belongs to restaurant & newPrice > 0
                System-->>Owner: updated MenuItem price (past orders untouched, persisted)
            else unknown item or newPrice <= 0
                System-->>Owner: refusal message (price unchanged, logged)
            end
        else toggle item availability (F8, BR-17, BR-18)
            Owner->>System: setItemAvailability(itemId, available)
            alt item belongs to restaurant
                System-->>Owner: updated MenuItem availability (persisted)
            else unknown item
                System-->>Owner: refusal message (availability unchanged, logged)
            end
        end
    end
```

---

## 5. SSD 5 — Go Online / Offline (`UC12`)

Source: [`diagrams/ssd-courier-online.puml`](diagrams/ssd-courier-online.puml)

```mermaid
sequenceDiagram
    actor Courier
    participant System as ":System"

    Courier->>System: loginCourier(courierId, pin)
    System-->>Courier: courier session active

    alt courier goes online (F12, F13, BR-15, BR-18)
        Courier->>System: goOnline()
        opt waiting order queue has unassigned orders & courier has no active job (BR-15, BR-16)
            Note over System: assigns oldest waiting order to this courier
        end
        System-->>Courier: courier status ONLINE (and assigned waiting order, if any)
    else courier goes offline (F12, BR-16, BR-18)
        Courier->>System: goOffline()
        alt courier has no active job (BR-16)
            System-->>Courier: courier status OFFLINE (persisted)
        else courier holds an active undelivered order (BR-16)
            System-->>Courier: refusal message (cannot go offline with active job, logged)
        end
    end
```

---

## 6. Conceptual Operation Contracts (Core Iteration 2 Operations)

*(Parameters are untyped per conceptual modelling convention; implementation types belong in the Phase 2 Design Class Diagram.)*

### CO1: `placeOrder()`
- **Cross References:** `UC5: Place Order`
- **Preconditions:**
  - A `Customer` is identified with a valid `DeliveryAddress` in a known `District` (`BR-4`).
  - `Cart` is non-empty and associated with one `Restaurant` (`BR-2`, `BR-4`).
  - `Restaurant` is open at the current `SystemClock` instant (`BR-10`).
  - Every `MenuItem` referenced by a `CartLine` in `Cart` currently has `available = true` (`BR-17`).
  - `Cart.subtotal >= Restaurant.minimumBasket` (`BR-11`).
- **Postconditions:**
  - A new `Order` `o` was created with the next increasing `number` (`BR-6`) and `o.status = PLACED` (`BR-6`, `BR-14`).
  - For each `CartLine` in `Cart`, an immutable `OrderLine` snapshot was created copying `itemId`, `itemName`, `unitPrice`, `quantity`, and `lineTotal` (`BR-7`, `BR-17`).
  - `o.deliveryFee` was set to `15.00 + 7.00 × ceil(distanceKm)` between `Restaurant.district` and `DeliveryAddress.district` (`BR-12`), and `o.total = o.subtotal + o.deliveryFee` (`BR-5`).
  - `Cart` lines and restaurant association were cleared (`BR-7`).
  - `o` was persisted (`BR-18`) and the operation was recorded in the `OperationLog` (`F18`).

### CO2: `acceptOrder(orderNumber, prepMinutes)`
- **Cross References:** `UC10: Process Order`
- **Preconditions:**
  - A `RestaurantOwner` is authenticated for `Restaurant` `r`.
  - `Order` `o` with `orderNumber` exists, belongs to `r`, and has `o.status = PLACED` (`BR-13`, `BR-14`).
  - `5 <= prepMinutes <= 90` (`BR-13`).
- **Postconditions:**
  - `o.status` became `ACCEPTED` and `o.preparationMinutes` became `prepMinutes` (`BR-13`, `BR-14`).
  - If at least one `Courier` had `online = true` and no active job, `o` was associated with the free online `Courier` `c` minimizing road distance from `c.currentDistrict` to `r.district` (ties broken by lowest `c.id`), and `o` became `c`'s active job (`BR-15`, `BR-16`).
  - Otherwise, `o` was appended to the FIFO waiting order queue (`BR-15`).
  - Updated `Order` and `Courier` states were persisted (`BR-18`) and logged (`F18`).

### CO3: `rejectOrder(orderNumber, reason)` & `cancelOrder(orderNumber)`
- **Cross References:** `UC10: Process Order`, `UC6: Cancel Order`
- **Preconditions:**
  - `Order` `o` exists and has `o.status = PLACED` (`BR-13`, `BR-14`).
  - For `rejectOrder`: caller is authenticated owner of `o`'s restaurant and `reason` is non-blank (`BR-13`).
  - For `cancelOrder`: caller is the `Customer` who placed `o` (`BR-13`).
- **Postconditions:**
  - For `rejectOrder`: `o.status` became `REJECTED` and `o.rejectionReason` became `reason` (`BR-13`, `BR-14`).
  - For `cancelOrder`: `o.status` became `CANCELLED` (`BR-13`, `BR-14`).
  - Updated `Order` state was persisted (`BR-18`) and logged (`F18`).

### CO4: `markOrderReady(orderNumber)` & `pickUpOrder(orderNumber)`
- **Cross References:** `UC10: Process Order`, `UC13: Deliver Order`
- **Preconditions:**
  - For `markOrderReady`: caller is authenticated owner of `o`'s restaurant and `o.status = ACCEPTED` (`BR-14`).
  - For `pickUpOrder`: caller is the `Courier` assigned to `o` and `o.status = READY` (`BR-14`, `BR-16`).
- **Postconditions:**
  - `o.status` became `READY` (for `markOrderReady`) or `PICKED_UP` (for `pickUpOrder`) (`BR-14`).
  - Updated `Order` state was persisted (`BR-18`) and logged (`F18`).

### CO5: `deliverOrder(orderNumber)`
- **Cross References:** `UC13: Deliver Order`
- **Preconditions:**
  - Caller is the `Courier` `c` assigned to `Order` `o`, and `o.status = PICKED_UP` (`BR-14`, `BR-16`).
- **Postconditions:**
  - `o.status` became `DELIVERED` (`BR-14`).
  - `c.currentDistrict` became `o.deliveryAddress.district` (`BR-15`), and `o` was cleared as `c`'s active job (`BR-16`).
  - If the waiting order queue was non-empty, the oldest waiting `Order` `w` was removed from the queue and assigned as `c`'s new active job (`BR-15`, `BR-16`).
  - All modified `Order` and `Courier` states were persisted (`BR-18`) and logged (`F18`).
