# Use-Case Model — Iteration 2 (D1.2)

## 1. Whole-Product UML Use-Case Diagram (Three Actors)

Use cases active in Iteration 2 (`I1 + I2`) are marked with **★**; future Iteration 3+ use cases are unmarked. PlantUML source is stored at [`diagrams/use-cases.puml`](diagrams/use-cases.puml).

```mermaid
flowchart LR
    Customer(["Customer"])
    Owner(["Restaurant Owner"])
    Courier(["Courier"])

    subgraph FoodFlow ["FoodFlow Platform"]
        UC1(["★ UC1: Identify Customer"])
        UC2(["★ UC2: Browse & Filter Restaurants"])
        UC3(["★ UC3: View Menu"])
        UC4(["★ UC4: Manage Cart"])
        UC5(["★ UC5: Place Order"])
        UC6(["★ UC6: Cancel Order"])
        UC7(["★ UC7: Track Customer Orders"])

        UC8(["★ UC8: Identify Restaurant Owner"])
        UC9(["★ UC9: Manage Menu"])
        UC10(["★ UC10: Process Order (Accept / Reject / Ready)"])

        UC11(["★ UC11: Identify Courier"])
        UC12(["★ UC12: Go Online / Offline"])
        UC13(["★ UC13: Deliver Order (Pick Up & Deliver)"])

        UC14(["UC14: Pay Online & Apply Promotion (I3)"])
        UC15(["UC15: Rate & Review Order (I3)"])
    end

    Customer --- UC1
    Customer --- UC2
    Customer --- UC3
    Customer --- UC4
    Customer --- UC5
    Customer --- UC6
    Customer --- UC7
    Customer --- UC14
    Customer --- UC15

    Owner --- UC8
    Owner --- UC9
    Owner --- UC10

    Courier --- UC11
    Courier --- UC12
    Courier --- UC13
```

---

## 2. Brief Use Cases (All Iteration 2 Use Cases)

| ID | Use Case | Primary Actor | Brief Description & Governed Rules |
|---|---|---|---|
| **UC1** | Identify Customer | Customer | Customer registers with a name, unique e-mail containing `@` (`BR-8`), and a delivery address in a known district (`BR-4`), or logs in with an existing e-mail. New customers are persisted immediately (`F1`, `F17`, `BR-18`). |
| **UC2** | Browse & Filter Restaurants | Customer | Customer lists all restaurants or filters by cuisine and/or district (case- and Turkish-diacritic-insensitive), viewing each restaurant's ID, name, cuisine, district, minimum basket, and live `OPEN` / `CLOSED` status at the current system clock (`F2`, `F3`, `F9`, `BR-10`). |
| **UC3** | View Menu | Customer | Customer selects a restaurant and views its menu grouped by category with two-decimal `TL` prices and `[AVAILABLE]` / `[UNAVAILABLE]` indicators (`F4`, `BR-1`, `BR-5`, `BR-17`). |
| **UC4** | Manage Cart | Customer | Identified customer adds available items (`1–20` units, `BR-1`) from a single currently open restaurant (`BR-2`, `BR-10`, `BR-17`), merges duplicate items (`BR-3`), changes quantities, removes items, clears the cart, and views subtotal, distance-based delivery fee, and total (`F5`, `BR-5`, `BR-12`). Refuses unauthenticated sessions, closed restaurants (`BR-10`), and unavailable items (`BR-17`). |
| **UC5** | Place Order | Customer | Identified customer places a cash-on-delivery order from an open restaurant once the cart meets `minimumBasket` and all items remain available, fixing snapshot lines and distance-based delivery fee (`F6`, `F9`, `F10`, `F15`, `F17`, `BR-4..BR-7`, `BR-10..BR-12`, `BR-14`, `BR-17`, `BR-18`). **Fully dressed below.** |
| **UC6** | Cancel Order | Customer | Identified customer cancels one of their own orders while its status is still `PLACED`, transitioning it to terminal `CANCELLED` and persisting the change (`F11`, `F17`, `BR-13`, `BR-14`, `BR-18`). Refused if the order is already `ACCEPTED`, `READY`, `PICKED_UP`, `DELIVERED`, `REJECTED`, or `CANCELLED`. |
| **UC7** | Track Customer Orders | Customer | Identified customer lists all of their persisted orders with order number, restaurant, status (`PLACED` .. `DELIVERED` / `REJECTED` / `CANCELLED`), total, prep time or rejection reason, and assigned courier if any (`F7`, `F16`, `BR-6`, `BR-14`, `BR-18`). |
| **UC8** | Identify Restaurant Owner | Restaurant Owner | Restaurant owner switches into an owner session by providing a valid restaurant ID and matching `ownerPin` (`F8`, `F11`, `BR-9`). Wrong IDs or PINs are refused and logged (`F18`). |
| **UC9** | Manage Menu | Restaurant Owner | Authenticated owner adds a new menu item (name, category, positive price, `BR-1`), changes an existing item's price (`BR-1`), or marks an item available/unavailable (`BR-17`), persisting the updated menu (`F8`, `F17`, `BR-18`) without altering already placed orders (`BR-7`). |
| **UC10** | Process Order | Restaurant Owner | Authenticated owner lists incoming/open orders, accepts a `PLACED` order with a `5–90` min prep time (`BR-13`, triggering automatic courier assignment or queueing per `BR-15`) or rejects it with a reason (`BR-13`), and later marks an `ACCEPTED` order `READY` (`F11`, `F13`, `F16`, `F17`, `BR-13..BR-16`, `BR-18`). **Fully dressed below.** |
| **UC11** | Identify Courier | Courier | Courier switches into a courier session by providing a valid courier ID (`C01..C06`) and matching `pin` (`F12`, `F14`, `BR-9`). |
| **UC12** | Go Online / Offline | Courier | Authenticated courier goes `online` (immediately receiving the oldest waiting `ACCEPTED` order if the waiting queue is non-empty, `BR-15`) or goes `offline` (refused if the courier currently holds an active undelivered job, `BR-16`), persisting the state (`F12`, `F13`, `F17`, `BR-18`). |
| **UC13** | Deliver Order | Courier | Authenticated courier views their assigned job, picks up a `READY` order (`PICKED_UP`), and delivers it (`DELIVERED`), updating the courier's current district to the delivery district and auto-assigning the next waiting order if any (`F13`, `F14`, `F16`, `F17`, `BR-14..BR-16`, `BR-18`). **Fully dressed below.** |

---

## 3. Fully Dressed Use Case 1: Place Order (UC5)

- **Scope:** FoodFlow Platform (Three-Tier Console Application)
- **Level:** User goal
- **Primary Actor:** Customer
- **Stakeholders and Interests:**
  - *Customer:* Wants transparent distance-based delivery fees, clear validation messages when a restaurant is closed or minimum basket is not met, an immutable receipt, and durable order history across restarts.
  - *Restaurant Owner:* Wants orders accepted only during opening hours, only for currently available items, and only when the subtotal meets `minimumBasket`.
  - *Platform / Auditor:* Requires every placed order and every refusal to be persisted (`BR-18`) and logged (`F18`).
- **Preconditions:**
  - Reference data (`restaurants.json`, `districts.json`, `couriers.json`) and any persisted runtime state have been loaded cleanly (`BR-18`).
  - The customer has populated a cart with one or more items from a single restaurant (`UC4`, `BR-1`, `BR-2`, `BR-3`).
- **Success Guarantee (Postconditions):**
  - A new `Order` is created with the next unique, strictly increasing order number (`BR-6`) and initial status `PLACED` (`BR-6`, `BR-14`).
  - Every `CartLine` is copied into an immutable `OrderLine` snapshot (`itemId`, `itemName`, `unitPrice`, `quantity`, `lineTotal`) so future menu price/availability edits cannot alter it (`BR-7`, `BR-17`).
  - The distance-based delivery fee (`15.00 TL + 7.00 TL × ceil(distanceKm)`, `BR-12`) and `total = subtotal + deliveryFee` (`BR-5`) are fixed on the order.
  - The customer's cart is emptied (`BR-7`), the new order is saved through the DAL (`BR-18`), and the operation is recorded in `logs/foodflow.log` (`F18`).
- **Trigger:** The customer enters the `order` command.

### Main Success Scenario
1. The customer requests to place an order for their current cart.
2. The system verifies that a customer is identified in the session with a valid delivery address (`BR-4`) and that the cart is not empty (`BR-4`).
3. The system checks the current clock (`Clock`) against the cart restaurant's `openingHours` and confirms the restaurant is currently open (`BR-10`).
4. The system verifies that every menu item in the cart is still marked `available` on the restaurant's live menu (`BR-17`) and that the cart `subtotal` is greater than or equal to the restaurant's `minimumBasket` (`BR-11`).
5. The system looks up the road distance (`km`) between the restaurant's district and the customer's delivery district (`sameDistrictKm` if identical) and calculates `deliveryFee = 15.00 + 7.00 × ceil(km)` and `total = subtotal + deliveryFee` (`BR-5`, `BR-12`).
6. The system copies all cart lines into immutable `OrderLine` snapshots (`BR-7`), allocates the next increasing order number (`BR-6`), creates the `Order` with status `PLACED` (`BR-6`, `BR-14`), and empties the cart (`BR-7`).
7. The system persists the new order and updated order-number sequence via the DAL (`BR-18`), writes an `OK` entry to `logs/foodflow.log` (`F18`), and prints the formatted cash-on-delivery receipt.

### Extensions (Business Rule Violations & Alternative Flows)
- **2a. No customer is currently identified in the session (`BR-4`, `BR-9`):**
  1. The system refuses the operation, logs the refusal (`F18`), and prompts the user to register or log in as a customer (`UC1`).
  2. No order number is consumed and the cart remains unchanged.
- **2b. The cart is empty (`BR-4`, `BR-9`):**
  1. The system refuses the operation, logs the refusal (`F18`), and informs the customer that the cart is empty.
  2. No order number is consumed.
- **3a. The restaurant is closed at the current clock time (`BR-10`, `BR-9`):**
  1. Whether the current day is missing from `openingHours` (closed all day) or the current time falls outside both today's interval and yesterday's overnight interval (`end < start`), the system refuses to place the order and logs the refusal (`F18`).
  2. The cart and order-number sequence remain unchanged.
- **4a. An item in the cart was marked `unavailable` by the owner after being added (`BR-17`, `BR-9`):**
  1. The system refuses to place the order, names the unavailable item(s), instructs the customer to remove them from the cart, and logs the refusal (`F18`).
  2. No order is created and remaining cart lines stay intact.
- **4b. Cart subtotal is strictly less than the restaurant's `minimumBasket` (`BR-11`, `BR-9`):**
  1. The system refuses to place the order, displays the current subtotal alongside the required `minimumBasket` in `TL`, and logs the refusal (`F18`).
  2. The cart and order-number sequence remain unchanged so the customer can add more items (`UC4`).
- **4c. An item's price was changed by the owner while in the cart (`BR-17`, `BR-5`):**
  1. Because `BR-17` states menu changes affect carts and future orders, the cart evaluates against the live menu price before snapshotting; if the updated subtotal still satisfies `minimumBasket` (`BR-11`), step 5 proceeds using the updated price.
- **7a. Customer later cancels the placed order before owner action (`UC6`, `BR-13`, `BR-14`):**
  1. While the order status is still `PLACED`, the customer issues `cancel <orderNumber>`; the system transitions the order to `CANCELLED`, persists it (`BR-18`), and logs the cancellation (`F18`).
  2. If the order is no longer `PLACED` (e.g., already `ACCEPTED`), cancellation is refused (`BR-13`, `BR-14`).
- **7b. DAL write failure when persisting the order (`BR-18`):**
  1. The system reports the storage error clearly, logs the failure (`F18`), and does not print a false confirmation receipt.
- **\*a. Invalid command arguments or syntax at any step (`BR-9`):**
  1. The system displays a clear one-line error message, logs the refusal (`F18`), and keeps the console loop running.

---

## 4. Fully Dressed Use Case 2: Process Order (UC10 — Accept / Reject / Ready)

- **Scope:** FoodFlow Platform (Three-Tier Console Application)
- **Level:** User goal
- **Primary Actor:** Restaurant Owner
- **Secondary Actors / Collaborators:** Courier (receives automatic assignment upon acceptance, `BR-15`)
- **Stakeholders and Interests:**
  - *Restaurant Owner:* Wants to review incoming `PLACED` orders for their own restaurant only, set realistic preparation times (`5–90` min) or reject unfulfillable orders with a clear reason, and signal couriers when food is `READY`.
  - *Customer:* Wants accurate preparation estimates, clear rejection reasons, and automatic courier dispatch once accepted.
  - *Courier:* Wants fair, deterministic assignment to the nearest free online courier (`BR-15`, `BR-16`).
- **Preconditions:**
  - The restaurant owner is authenticated for their restaurant (`UC8`, valid `restaurantId` and `ownerPin`).
- **Success Guarantee (Postconditions):**
  - Accepted orders transition `PLACED → ACCEPTED` with a recorded preparation time (`5–90` min, `BR-13`, `BR-14`) and are either assigned immediately to the nearest free online courier (`BR-15`, `BR-16`) or placed in the FIFO waiting queue (`BR-15`).
  - Rejected orders transition `PLACED → REJECTED` with a non-blank rejection reason (`BR-13`, `BR-14`).
  - Prepared orders transition `ACCEPTED → READY` (`BR-14`), enabling pickup by the assigned courier (`BR-16`).
  - All status, courier-assignment, and queue updates are persisted via the DAL (`BR-18`) and logged (`F18`).
- **Trigger:** Authenticated restaurant owner lists orders or enters an `accept`, `reject`, or `ready` command.

### Main Success Scenario (Accept → Dispatch → Mark Ready)
1. The restaurant owner requests the list of open/incoming orders for their restaurant (`F11`, `F16`).
2. The system displays the restaurant's orders with order numbers, items, totals, statuses, and any assigned couriers.
3. The owner selects a `PLACED` order of their restaurant and submits `accept` with a preparation time in minutes.
4. The system verifies that the order belongs to this restaurant, its status is `PLACED` (`BR-13`, `BR-14`), and the preparation time is between `5` and `90` minutes inclusive (`BR-13`).
5. The system changes the order status to `ACCEPTED`, records the preparation time, finds the nearest online courier without an active job measured by road distance from the courier's current district to the restaurant's district (breaking ties by lowest courier ID, `BR-15`, `BR-16`), and assigns that courier to the order.
6. The system persists the updated order and courier active job via the DAL (`BR-18`), logs the operation (`F18`), and confirms acceptance along with the assigned courier's ID and name.
7. Once food preparation finishes, the owner marks the `ACCEPTED` order as `READY`.
8. The system verifies the order belongs to this restaurant and is currently `ACCEPTED` (`BR-14`), updates its status to `READY`, persists the state (`BR-18`), logs the event (`F18`), and confirms that the order is `READY` for courier pickup.

### Extensions (Business Rule Violations & Alternative Flows)
- **1a. User is not logged in as a restaurant owner or enters wrong `restaurantId` / `ownerPin` (`BR-9`):**
  1. The system refuses access, logs the failed attempt (`F18`), and leaves session state unchanged.
- **3a. Owner chooses to reject a `PLACED` order instead of accepting (`BR-13`, `BR-14`):**
  1. Owner submits `reject` with the order number and a rejection reason.
  2. System verifies the order belongs to this restaurant, its status is `PLACED` (`BR-13`, `BR-14`), and the rejection reason is non-blank (`BR-13`).
  3. System transitions the order to terminal `REJECTED`, records the reason, persists via the DAL (`BR-18`), logs the operation (`F18`), and confirms rejection (use case ends).
- **3a1. Rejection reason is missing or blank (`BR-13`, `BR-9`):**
  1. System refuses the rejection, informs the owner that a reason is required, logs the refusal (`F18`), and keeps the order in `PLACED`.
- **4a. Order ID does not exist or belongs to a different restaurant (`BR-9`):**
  1. System refuses the command, logs the refusal (`F18`), and leaves the order untouched.
- **4b. Order is not in `PLACED` status (e.g., already `CANCELLED` by customer, `ACCEPTED`, `READY`, `REJECTED`, or `DELIVERED` — `BR-13`, `BR-14`):**
  1. System refuses the transition, reports the order's current status, logs the refusal (`F18`), and makes no changes.
- **4c. Preparation time is `< 5` or `> 90` minutes, or not an integer (`BR-13`, `BR-9`):**
  1. System refuses acceptance (e.g., `4` or `91` minutes), states that preparation time must be `5–90` minutes, logs the refusal (`F18`), and keeps the order `PLACED` without triggering courier assignment.
- **5a. Two or more free online couriers are at the exact same shortest distance to the restaurant (`BR-15`):**
  1. System deterministically selects the courier with the lexicographically lowest courier ID (e.g., `C01` over `C06`) and continues at step 6.
- **5b. No online courier is currently free (all couriers are offline or already hold an active job — `BR-15`, `BR-16`):**
  1. System still transitions the order to `ACCEPTED` and records the preparation time, leaves its assigned courier empty, places the order into the FIFO waiting queue in acceptance order (`BR-15`), persists the state (`BR-18`), logs the event (`F18`), and informs the owner that the order is waiting for the next free courier.
  2. Step 7 (`ACCEPTED → READY`) remains allowed even while waiting for a courier (`BR-14`).
- **8a. Owner tries to mark an order `READY` when its status is not `ACCEPTED` (e.g., still `PLACED`, already `READY`, `PICKED_UP`, `DELIVERED`, `REJECTED`, or `CANCELLED` — `BR-14`):**
  1. System refuses the illegal state transition, reports the current status, logs the refusal (`F18`), and leaves the order unchanged.

---

## 5. Fully Dressed Use Case 3: Deliver Order (UC13 — Pick Up & Deliver)

- **Scope:** FoodFlow Platform (Three-Tier Console Application)
- **Level:** User goal
- **Primary Actor:** Courier
- **Preconditions:**
  - The courier is authenticated (`UC11`, valid `courierId` and `pin`), is `online` (`UC12`), and has been assigned an active order (`BR-15`, `BR-16`).
- **Success Guarantee (Postconditions):**
  - The assigned order transitions `READY → PICKED_UP` upon pickup and `PICKED_UP → DELIVERED` upon delivery (`BR-14`).
  - Upon `DELIVERED`, the courier's current district is updated to the order's delivery district (`BR-15`) and the courier's active job is cleared (`BR-16`).
  - If any accepted orders are waiting without a courier, the oldest waiting order is immediately assigned to this newly freed courier (`BR-15`, `BR-16`).
  - All order, courier, and waiting-queue changes are persisted via the DAL (`BR-18`) and logged (`F18`).
- **Trigger:** Authenticated courier views their job or issues `pickup` / `deliver`.

### Main Success Scenario
1. The courier views their current active job (`F16`), seeing the order number, restaurant name & district, customer delivery address, and current order status (`READY`).
2. The courier travels to the restaurant and submits `pickup` with the order number.
3. The system verifies that the order exists, is assigned to this specific courier (`BR-16`), and is currently in status `READY` (`BR-14`, `BR-16`).
4. The system transitions the order status from `READY` to `PICKED_UP` (`BR-14`), persists the state via the DAL (`BR-18`), logs the pickup (`F18`), and confirms pickup to the courier.
5. Upon reaching the customer's address, the courier submits `deliver` with the order number.
6. The system verifies that the order is assigned to this courier (`BR-16`) and is currently in status `PICKED_UP` (`BR-14`).
7. The system transitions the order status to terminal `DELIVERED` (`BR-14`), updates the courier's current district to the order's delivery district (`BR-15`), clears the courier's active job (`BR-16`), checks the waiting order queue (`BR-15`), persists all updates via the DAL (`BR-18`), logs the delivery (`F18`), and confirms completion.

### Extensions (Business Rule Violations & Alternative Flows)
- **1a. Courier has no active job assigned (`F16`):**
  1. System informs the courier that no active delivery is currently assigned (use case ends until an order is dispatched).
- **3a. Order number does not exist (`BR-9`):**
  1. System refuses pickup with a clear message, logs the refusal (`F18`), and changes nothing.
- **3b. Order is assigned to a different courier or unassigned (`BR-16`):**
  1. System refuses pickup (e.g., `C06` attempting to pick up an order assigned to `C01`), states which courier owns the assignment, logs the refusal (`F18`), and leaves order/courier states unchanged.
- **3c. Order is not in `READY` status when `pickup` is requested (e.g., still `ACCEPTED` in kitchen, or already `PICKED_UP` / `DELIVERED` — `BR-14`, `BR-16`):**
  1. System refuses pickup, states that an order must be marked `READY` by the restaurant before pickup, logs the refusal (`F18`), and leaves the status unchanged.
- **6a. Another courier (not the assigned courier) attempts `deliver` (`BR-16`):**
  1. System refuses delivery, logs the refusal (`F18`), and leaves the order in `PICKED_UP`.
- **6b. Assigned courier attempts `deliver` before `pickup` (status is still `ACCEPTED` or `READY`, or already `DELIVERED` — `BR-14`, `BR-16`):**
  1. System refuses the transition, informs the courier that the order must be `PICKED_UP` first, logs the refusal (`F18`), and leaves the status unchanged.
- **7a. Waiting order queue is non-empty when the courier finishes delivery (`BR-15`, `BR-16`):**
  1. Immediately after updating the courier's current district to the just-completed delivery district and freeing their active job, the system dequeues the **oldest** waiting `ACCEPTED` (or `READY` unassigned) order in acceptance order and assigns it to this courier (`BR-15`, `BR-16`).
  2. System persists both the completed order and the newly assigned active job (`BR-18`), logs both events (`F18`), and notifies the courier of their new assignment.
- **\*a. Courier attempts `offline` while holding an active job (`ACCEPTED`, `READY`, or `PICKED_UP` — `BR-16`):**
  1. System refuses to take the courier offline until the active order reaches `DELIVERED`, logs the refusal (`F18`), and keeps the courier `online`.
