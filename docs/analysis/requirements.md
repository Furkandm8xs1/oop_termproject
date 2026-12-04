# Functional and Non-Functional Requirements — Iteration 2 (D1.4 & D1.5)

## 1. Functional Requirements Traceability (`F1–F18`)

Every feature from Iteration 1 (`F1–F7`) and Iteration 2 (`F8–F18`) is traced to the use case(s) that realize it and the business rules that constrain it.

| ID | Feature | Priority | Summary | Traced Use Cases | Business Rules |
|---|---|---|---|---|---|
| **F1** | Identify the customer | Must | Register a customer with name, unique e-mail (`@`), district, and street, or log in by e-mail. | UC1 | BR-4, BR-8, BR-9, BR-18 |
| **F2** | Browse restaurants | Must | List all restaurants with ID, name, cuisine, district, minimum basket, and open/closed status at current clock time. | UC2 | BR-10 |
| **F3** | Filter restaurants | Should | Filter restaurants by cuisine and/or district (case- and Turkish-diacritic-insensitive) showing open/closed status. | UC2 | BR-9, BR-10 |
| **F4** | View a menu | Must | Display a restaurant's menu grouped by category with two-decimal `TL` prices and item availability status. | UC3 | BR-1, BR-5, BR-17 |
| **F5** | Manage the cart | Must | Add available items (`1–20`) from an open restaurant, merge duplicate items, update quantities, remove items, clear, and view totals. | UC4 | BR-1, BR-2, BR-3, BR-5, BR-10, BR-12, BR-17 |
| **F6** | Place an order | Must | Place a cash-on-delivery order from an open restaurant meeting minimum basket with all items available, fixing snapshot lines and distance fee. | UC5 | BR-4..BR-7, BR-10..BR-12, BR-14, BR-17, BR-18 |
| **F7** | My orders (history) | Could / Should | List all orders placed by the active customer across sessions. | UC7 | BR-6, BR-14, BR-18 |
| **F8** | Manage the menu | Must | Authenticated owner adds a menu item (name, category, price), changes an item's price, or marks an item available/unavailable. | UC8, UC9 | BR-1, BR-7, BR-17, BR-18 |
| **F9** | Opening hours | Must | Show open/closed status in restaurant listings at the current clock time; refuse carts and orders when a restaurant is closed. | UC2, UC4, UC5 | BR-10 |
| **F10** | Minimum basket | Must | Refuse placing an order unless the cart subtotal is at least the restaurant's `minimumBasket`. | UC5 | BR-11 |
| **F11** | Accept, reject, ready, or cancel | Must | Owner lists new orders, accepts (`5–90` min prep) or rejects (with reason) a `PLACED` order, and marks an `ACCEPTED` order `READY`; customer may cancel a `PLACED` order. | UC6, UC8, UC10 | BR-13, BR-14, BR-18 |
| **F12** | Couriers online / offline | Must | Authenticated courier switches online or offline (refused if holding an active job). | UC11, UC12 | BR-15, BR-16, BR-18 |
| **F13** | Automatic courier assignment | Must | Assign `ACCEPTED` orders to the nearest free online courier (tie-broken by lowest ID), or queue in acceptance order until a courier becomes free. | UC10, UC12, UC13 | BR-15, BR-16, BR-18 |
| **F14** | Pick up and deliver | Must | Assigned courier picks up a `READY` order (`PICKED_UP`) and delivers it (`DELIVERED`), updating courier district to delivery district. | UC11, UC13 | BR-14, BR-15, BR-16, BR-18 |
| **F15** | Distance-based delivery fee | Must | Compute delivery fee from inter-district road distance (`15.00 TL + 7.00 TL × ceil(km)`) and fix it on the placed order. | UC4, UC5 | BR-5, BR-12 |
| **F16** | Multi-actor order status views | Should | Customers see order status and assigned courier; owners list open orders; couriers view their active job. | UC7, UC10, UC13 | BR-14, BR-16, BR-18 |
| **F17** | Persistence via DAL | Must | Persist and restore customers, orders, menu changes, and couriers across restarts via a hand-written DAL without altering reference data files. | UC1, UC5, UC6, UC9, UC10, UC12, UC13 | BR-18 |
| **F18** | Operation & refusal logging | Should | Append every executed system operation and every business-rule/input refusal to `logs/foodflow.log`. | All UCs (`UC1–UC13`) | BR-9 |

---

## 2. Business Rules Traceability (`BR-1 .. BR-18`)

| ID | Business Rule Specification | Traced Use Cases | Traced Features |
|---|---|---|---|
| **BR-1** | Every menu item has a strictly positive price (`price > 0`); every cart line has a quantity between `1` and `20` inclusive. | UC3, UC4, UC9 | F4, F5, F8 |
| **BR-2** | A cart contains items from **one restaurant only**; adding from another restaurant is refused until the cart is emptied. | UC4 | F5 |
| **BR-3** | Adding an item already in the cart increases its quantity on the same line (up to `20`); never two lines for the same item. | UC4 | F5 |
| **BR-4** | An order can be placed only with a non-empty cart and an identified customer who has a valid delivery address (`district` in `districts.json` + non-blank `street`). | UC1, UC5 | F1, F6 |
| **BR-5** | Order total = subtotal (sum of line totals) + distance-based delivery fee (`BR-12`); all amounts use two decimals (`HALF_UP`) and `TL`. | UC4, UC5 | F5, F6, F15 |
| **BR-6** | Every placed order receives a unique, strictly increasing order number (`1001, 1002, ...`) and starts in status `PLACED`. | UC5, UC7 | F6, F7 |
| **BR-7** | Placing an order snapshots item ID, name, unit price, quantity, and line total into `OrderLine`s and empties the cart; later menu edits never change placed orders. | UC5, UC9 | F6, F8 |
| **BR-8** | Each customer is uniquely identified (case-insensitively) by an e-mail address containing a single `@` with non-blank local/domain parts and no whitespace. | UC1 | F1 |
| **BR-9** | Invalid commands, bad arguments, failed authentication, or domain rule refusals never terminate the running console session; a clear message is shown and logged. | All UCs (`UC1–UC13`) | F1–F18 |
| **BR-10** | A restaurant accepts carts and orders only while **open** at the current clock time (`openingHours` for current day, or previous day's overnight interval `end < start`, e.g., `11:00-02:00`; missing day = closed all day). | UC2, UC4, UC5 | F2, F3, F5, F6, F9 |
| **BR-11** | An order can be placed only if its `subtotal >= restaurant.minimumBasket`. | UC5 | F6, F10 |
| **BR-12** | `deliveryFee = 15.00 + 7.00 × ceil(distanceKm)` between restaurant district and customer delivery district (`sameDistrictKm` if equal); fixed when order is placed (`restaurants.json` `deliveryFee` is ignored). | UC4, UC5 | F5, F6, F15 |
| **BR-13** | Restaurant owner may **accept** a `PLACED` order with preparation time `5–90` minutes inclusive, or **reject** a `PLACED` order with a non-blank reason. Customer may **cancel** an order only while `PLACED`. | UC6, UC10 | F11 |
| **BR-14** | Order status transitions strictly follow `PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED`, `PLACED → REJECTED`, or `PLACED → CANCELLED`. `DELIVERED`, `REJECTED`, and `CANCELLED` are terminal states. | UC5, UC6, UC10, UC13 | F6, F11, F14, F16 |
| **BR-15** | When an order becomes `ACCEPTED`, it is assigned to the **nearest online courier without an active job** (courier district → restaurant district; ties broken by lowest courier ID). If none is free, it waits in FIFO acceptance order and is assigned as soon as a courier goes online or finishes a delivery. Upon `DELIVERED`, the courier's current district becomes the order's delivery district. | UC10, UC12, UC13 | F12, F13, F14 |
| **BR-16** | A courier holds **at most one active job** (undelivered assigned order). Only the assigned courier may pick up (`READY` required) and deliver that order. A courier with an active job cannot go offline. | UC10, UC12, UC13 | F12, F13, F14, F16 |
| **BR-17** | Menu additions, price edits, and availability toggles affect only carts and future orders. Unavailable items cannot be added to a cart; if an item already in a cart becomes unavailable, `placeOrder` is refused until that item is removed. Placed orders keep their snapshot prices and fees. | UC3, UC4, UC5, UC9 | F4, F5, F6, F8 |
| **BR-18** | Customers, orders (with status, fee, prep/rejection info, and courier), menu changes, and couriers (online state, current district, active job) are persisted via the DAL and restored on start-up. Missing state means initial empty state; damaged/corrupted state is reported clearly and aborts start-up without loading partial data. | UC1, UC5, UC6, UC9, UC10, UC12, UC13 | F17 |

---

## 3. Non-Functional Requirements — Supplementary Specification (FURPS+)

Every requirement below is **checkable** and specifies its concrete verification procedure.

| Category | ID | Checkable Requirement | How It Is Checked / Verified |
|---|---|---|---|
| **Functionality** | NFR-F1 | **Audit Logging (`F18`):** Every executed system operation and every domain/input refusal appends a structured UTF-8 line (`timestamp \| actor \| operation \| status \| detail`) to `logs/foodflow.log`. | Execute valid and invalid commands (e.g., closed restaurant refusal, wrong courier pickup) and inspect `logs/foodflow.log` to verify both `OK` and `REFUSED` entries exist. |
| **Usability** | NFR-U1 | **Multi-Actor Console Session:** A single running console process supports Customer, Restaurant Owner, and Courier workflows with clear role-switching commands, actor-aware prompt (e.g., `customer ali@x.com >`, `owner R01 >`, `courier C01 >`), and `help`. | Run the Week 14 demo script switching across Owner `R01`, Couriers `C01`/`C06`, and Customer in one continuous session (`docs/sample-run.txt`). |
| **Usability** | NFR-U2 | **Graceful Refusals (`BR-9`):** Invalid syntax, wrong PINs, or business rule violations print a single-line human-readable refusal message without Java stack traces and never exit the loop. | Enter malformed numbers, wrong PINs, out-of-range prep times (`4`, `91`), and illegal transitions; verify session continues cleanly. |
| **Reliability (Persistence)** | NFR-R1 | **Crash/Restart Durability (`F17`, `BR-18`):** Customers, placed/updated orders, owner menu edits, courier online states, districts, and active jobs are persisted atomically after each state-changing command and restored identically on restart, while `data/*.json` reference files remain untouched (`git diff data/` is empty). | Run the demo through delivery, quit, restart the app, verify customer order history, modified `R01` menu, and courier `C01` district/state match pre-exit values, and run `git status data/`. |
| **Reliability (Integrity)** | NFR-R2 | **Damaged State Protection (`BR-18`):** Missing state files initialize a clean first-run state; truncated, syntactically broken, or invariant-violating state files abort start-up with a clear error message and non-zero exit status (`1`), never starting with half-loaded data. | Automated DAL JUnit test writing corrupted JSON into a `@TempDir` state directory and asserting `DataAccessException` on start-up. |
| **Performance** | NFR-P1 | **Interactive Response Time:** Cold start-up (loading reference files + persisted state) finishes in `< 1000 ms`, and each console command (including DAL persistence and courier distance calculation) completes in `< 100 ms` for up to 1,000 orders. | Measure execution duration during automated DAL round-trip tests and interactive CLI execution. |
| **Supportability (`--time`)** | NFR-S1 | **Deterministic Clock Injection:** Passing `--time=2026-11-20T21:30` anchors the application's `java.time.Clock` at that instant (advancing normally thereafter); omitting `--time` uses the system clock. Domain classes never call `LocalDateTime.now()` without an injected `Clock`. | Run with `--time=2026-11-21T01:30` vs `--time=2026-11-23T01:30` to verify `R03` overnight Friday/Saturday hours (`BR-10`), and verify JUnit tests use `Clock.fixed(...)`. |
| **Supportability (Portability)** | NFR-S2 | **Cross-Platform UTF-8 & Build Portability:** Builds and passes `mvn -q test` out-of-the-box on Windows, macOS, and Linux with Java 21, preserving Turkish characters (`Ataşehir`, `Beşiktaş`, `Kadıköy`, `Şişli`, `Üsküdar`) across console I/O, JSON files, and logs. | Verified automatically on Linux in GitHub Actions CI and locally on Windows PowerShell in UTF-8 mode. |
| **+ Design Constraints** | NFR-C1 | **Three-Tier Architecture & Hand-Written DAL:** Strict separation across `ui`, `domain`, and `dal` (`ui → domain ← dal`); zero ORM frameworks (Hibernate/JPA/Spring Data/MyBatis) and zero reflection object dumps (`gson.toJson(domainObj)` forbidden); explicit field-by-field mapping in `dal`. | Static import check on `domain` (`no java.io, java.sql, gson, Scanner, System.out`) and code inspection of `dal` mapper classes. |
