# Vision and Scope — Iteration 2 (D1.1)

## 1. Problem Statement
Ordering food from local restaurants often forces customers to call restaurants individually or switch between disconnected apps with inconsistent menus, opaque delivery fees, and no visibility into order preparation or courier progress. Meanwhile, restaurant owners lack a unified way to publish real-time menu availability, enforce opening hours and minimum basket thresholds, and coordinate hand-offs to couriers, while couriers have to be dispatched manually without considering district distances or current workload.

**FoodFlow** solves this as a unified food-ordering and delivery platform where **customers** browse open restaurants and place orders with transparent distance-based fees, **restaurant owners** manage live menus and order preparation, and **couriers** go online to receive automatic nearest-courier dispatches and complete deliveries—with all state persisted reliably across restarts.

---

## 2. Stakeholders, Actors, and Goals

| Stakeholder / Actor | Type | Primary Goals in FoodFlow |
|---|---|---|
| **Customer** | Active Actor (I1 & I2) | Register once; see which restaurants are currently open; browse accurate menus and availability; see honest distance-based delivery fees; place or cancel `PLACED` orders; track order status and assigned courier across restarts. |
| **Restaurant Owner** | Active Actor (New in I2) | Authenticate with restaurant ID and PIN; add menu items, update prices, and toggle item availability without affecting past orders; accept `PLACED` orders with a preparation time (`5–90` min), reject orders with a reason, and mark prepared orders `READY`. |
| **Courier** | Active Actor (New in I2) | Authenticate with courier ID and PIN; switch online/offline when free; automatically receive the nearest accepted order (or oldest waiting order); pick up `READY` orders and deliver them accurately. |
| **Platform Administrator** | Stakeholder (Future) | Maintain reference data (`restaurants.json`, `districts.json`, `couriers.json`), audit operation logs (`logs/foodflow.log`), and ensure damaged persistent state never starts the system partially. |
| **Course Staff** | Evaluator | Verify a design-first workflow, strict three-tier architecture (`ui`, `domain`, `dal`), explicit GRASP/SOLID application, hand-written persistence without ORMs, deterministic `Clock`-based unit tests, and full team comprehension. |

---

## 3. Iteration 2 Scope

Iteration 2 extends the Iteration 1 customer walking skeleton (`F1–F7`, `BR-1..BR-9`) into a complete **three-actor, three-tier persistent system** (`F8–F18`, `BR-10..BR-18`) served from a single running console application where users can switch active roles (`Customer`, `Restaurant Owner`, `Courier`) seamlessly:

1. **Multi-Actor Identification:** Customers register/login by e-mail (`F1`); restaurant owners authenticate by restaurant ID + PIN (`F8`, `F11`); couriers authenticate by courier ID + PIN (`F12`, `F14`).
2. **Live Menu Management (`F8`, `BR-17`):** Owners add menu items, change item prices, and mark items available or unavailable. Unavailable items cannot be added to carts or ordered, while already placed orders retain their historical snapshot prices (`BR-7`).
3. **Opening Hours & Minimum Basket (`F9`, `F10`, `BR-10`, `BR-11`):** Restaurant listings display open/closed status at the current system clock (`--time=...` supported), including overnight intervals past midnight (`11:00-02:00`). Closed restaurants refuse carts and orders; orders below `minimumBasket` are refused.
4. **Distance-Based Delivery Fees (`F15`, `BR-12`):** Delivery fee is computed as `15.00 TL + 7.00 TL × ceil(distanceKm)` between the restaurant's district and customer's delivery district (`sameDistrictKm` inside the same district), replacing flat restaurant delivery fees.
5. **Order Lifecycle & Automatic Courier Dispatch (`F11–F14`, `F16`, `BR-13..BR-16`):**
   - Customers may cancel an order only while `PLACED`.
   - Owners accept `PLACED` orders (`5–90` min prep time) or reject them with a reason, and later mark accepted orders `READY`.
   - Upon `ACCEPTED`, the order is automatically assigned to the nearest free online courier (tie-broken by lowest courier ID) or queued in acceptance order until a courier becomes free.
   - Only the assigned courier picks up a `READY` order (`PICKED_UP`) and delivers it (`DELIVERED`), updating the courier's current district to the delivery district.
6. **Three-Tier Persistence & Audit Logging (`F17`, `F18`, `BR-18`):** Customers, orders, menu changes, and courier states survive restarts via a hand-written Data Access Layer (`dal`), while reference files (`data/*.json`) remain read-only. Every system operation and refusal is logged to `logs/foodflow.log`.

---

## 4. Out of Scope in Iteration 2 (Deferred to Iteration 3+)
- Online card/wallet payments (cash on delivery remains the sole payment method).
- Promotional codes, discounts, customer ratings/reviews, and push notifications.
- Automatic background timer transitions for order preparation (preparation minutes are recorded and displayed, and the owner explicitly marks the order `READY`).
- Graphical or web user interfaces.

---

## 5. Assumptions and Reference Data
- Reference data (`data/restaurants.json`, `data/districts.json`, `data/couriers.json`) is UTF-8 encoded and never mutated at run time; mutable runtime state is persisted separately under `data/state/` via the DAL.
- Missing state files on first run mean a clean initial state; corrupted/damaged state files are reported clearly and prevent start-up (`BR-18`).
- System time defaults to the real clock and can be anchored via `--time=YYYY-MM-DDTHH:mm` for deterministic demos and testing.
