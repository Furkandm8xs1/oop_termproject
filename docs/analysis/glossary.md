# Glossary — Iteration 2 (D1.3)

All domain terms below are used consistently across the RAD, Use Cases, SSDs, Conceptual Domain Model, Design Class Diagram, and source code. Every business rule (`BR-1 .. BR-18`) is cross-referenced to the domain terms it governs.

| # | Term | Definition | Business Rules | Aliases |
|---|---|---|---|---|
| 1 | **Customer** | A person who browses restaurants, manages a cart, places cash-on-delivery orders, and may cancel own `PLACED` orders; identified by a unique e-mail address. | BR-4, BR-8, BR-13, BR-18 | client, buyer |
| 2 | **E-mail address** | Unique case-insensitive identifier of a customer containing `@` with non-blank local and domain parts and no whitespace. | BR-8 | customer login |
| 3 | **Delivery address** | The target destination (`district` + `street`) of a customer where orders are delivered and courier final location is updated. | BR-4, BR-12, BR-15 | address |
| 4 | **District** | Named city area (Ataşehir, Beşiktaş, Kadıköy, Maltepe, Şişli, Üsküdar) associated with restaurants, customer addresses, and couriers. | BR-12, BR-15 | neighbourhood, area |
| 5 | **Inter-district distance** | Symmetric road distance in kilometres (`km`) between two distinct districts defined in `districts.json`. | BR-12, BR-15 | road distance |
| 6 | **Same-district distance** | Standard road distance in kilometres (`sameDistrictKm = 2.0`) used when two locations are in the same district. | BR-12, BR-15 | intra-district km |
| 7 | **Started kilometre** | Distance rounded **up** to the next whole integer (`ceil(km)`), e.g., `5.2 km → 6 started km`, `2.0 km → 2 started km`. | BR-12 | billed km |
| 8 | **Restaurant** | A food-preparing business with an ID, name, cuisine, district, minimum basket, opening hours, owner PIN, and menu. | BR-2, BR-10, BR-11, BR-12, BR-18 | vendor, shop |
| 9 | **Restaurant owner** | Actor responsible for managing a specific restaurant's menu and processing its incoming orders; authenticated by restaurant ID and owner PIN. | BR-13, BR-14, BR-17 | owner, merchant |
| 10 | **Owner PIN** | Secret passcode associated with a restaurant (`ownerPin` in `restaurants.json`) used to authenticate its owner. | BR-9 | restaurant PIN |
| 11 | **Cuisine** | Culinary category of a restaurant (e.g., Turkish, Italian, American, Japanese) used for browsing and filtering. | - | food style |
| 12 | **Opening hours** | Per-day operating time interval (`MONDAY .. SUNDAY`, `HH:MM-HH:MM`) of a restaurant. Missing days mean closed all day; intervals where end < start (`11:00-02:00`) run past midnight into the next day. | BR-10 | business hours |
| 13 | **Minimum basket** | Minimum cart subtotal (before delivery fee) in TL required by a restaurant to accept an order. | BR-11 | min order subtotal |
| 14 | **Menu** | Ordered collection of menu items offered by a restaurant, grouped by category, reflecting persisted owner additions and edits. | BR-17, BR-18 | dish list |
| 15 | **Menu item** | A dish or drink on a restaurant's menu with a unique ID, name, category, strictly positive unit price, and availability flag. | BR-1, BR-3, BR-7, BR-17, BR-18 | item, dish |
| 16 | **Category** | Section label grouping related menu items on a restaurant menu (e.g., Main, Soup, Burger, Drink, Dessert). | - | menu section |
| 17 | **Price** | Strictly positive monetary amount (`> 0.00 TL`, scale 2) charged for one unit of a menu item. | BR-1, BR-5, BR-7, BR-17 | unit price |
| 18 | **Item availability** | Boolean state (`available` / `unavailable`) of a menu item. Unavailable items cannot be added to a cart or ordered. | BR-17 | in-stock flag |
| 19 | **Cart** | A customer's temporary selection of available menu items from at most one currently open restaurant. | BR-2, BR-3, BR-4, BR-5, BR-7, BR-10, BR-11, BR-17 | basket |
| 20 | **Cart line** | Pairing of one menu item and a quantity (`1..20`) inside a cart; at most one cart line exists per menu item. | BR-1, BR-3, BR-5 | basket line |
| 21 | **Quantity** | Whole number of units on a cart line or order line, constrained between `1` and `20` inclusive. | BR-1, BR-3 | count |
| 22 | **Line total** | Monetary product `unitPrice × quantity` (2 decimals) for a single cart line or order line. | BR-5, BR-7 | item total |
| 23 | **Subtotal** | Sum of all line totals in a cart or order before adding the delivery fee; compared against `minimumBasket`. | BR-5, BR-11 | basket subtotal |
| 24 | **Delivery fee** | Distance-based fee `15.00 TL + 7.00 TL × ceil(distanceKm)` between the restaurant's district and customer's delivery district, fixed upon order placement. | BR-5, BR-12, BR-18 | shipping fee |
| 25 | **Order total** | Sum of `subtotal + deliveryFee`, formatted to two decimals with `TL`. | BR-5, BR-7, BR-12 | total amount |
| 26 | **Order** | Confirmed, persisted purchase created from a customer's valid cart; tracks snapshot lines, fixed totals, lifecycle status, prep time/rejection reason, and assigned courier. | BR-4..BR-7, BR-10..BR-18 | customer order |
| 27 | **Order line** | Immutable snapshot of an ordered item (`itemId`, `itemName`, `unitPrice`, `quantity`, `lineTotal`) copied at placement time so later menu edits never alter past orders. | BR-7, BR-17 | snapshot line |
| 28 | **Order number** | Unique, strictly increasing integer (`1001, 1002, ...`) assigned to each placed order and preserved across restarts. | BR-6, BR-18 | order ID |
| 29 | **Order status** | Lifecycle state of an order: `PLACED`, `ACCEPTED`, `READY`, `PICKED_UP`, `DELIVERED`, `REJECTED`, or `CANCELLED`. `DELIVERED`, `REJECTED`, and `CANCELLED` are final states. | BR-6, BR-13, BR-14, BR-18 | lifecycle state |
| 30 | **Preparation time** | Estimated duration in minutes (`5..90` inclusive) provided by the restaurant owner when accepting a `PLACED` order. | BR-13 | prep minutes |
| 31 | **Rejection reason** | Non-empty explanation provided by the restaurant owner when rejecting a `PLACED` order. | BR-13 | refusal reason |
| 32 | **Courier** | Delivery partner (`C01..C06`) with an ID, name, PIN, current district, online/offline status, and at most one active job. | BR-15, BR-16, BR-18 | rider, driver |
| 33 | **Courier PIN** | Secret passcode (`pin` in `couriers.json`) used by a courier to log in. | BR-9 | rider PIN |
| 34 | **Courier online state** | Availability mode (`online` / `offline`) of a courier. Only online couriers without an active job receive assignments; a courier with an active job cannot go offline. | BR-15, BR-16, BR-18 | duty status |
| 35 | **Active job** | The single undelivered order (`ACCEPTED`, `READY`, or `PICKED_UP`) currently assigned to a courier. | BR-15, BR-16, BR-18 | current delivery |
| 36 | **Waiting order queue** | FIFO order of `ACCEPTED` orders that could not be assigned immediately because no online courier was free; dispatched oldest-first as soon as a courier becomes free. | BR-15, BR-18 | pending dispatch queue |
| 37 | **Receipt** | Formatted order confirmation displaying order number, status, restaurant, customer, delivery address, snapshot lines, subtotal, distance-based fee, and total in `TL`. | BR-5, BR-12 | bill |
| 38 | **Reference data** | Read-only UTF-8 seed files (`data/restaurants.json`, `data/districts.json`, `data/couriers.json`) loaded at start-up and never overwritten at run time. | BR-18 | seed data |
| 39 | **Persisted state** | Mutable runtime state (customers, orders, menu changes, courier states/jobs) saved and restored through the hand-written DAL; damaged state halts start-up cleanly. | BR-18 | runtime state |
| 40 | **Operation log** | Append-only audit file (`logs/foodflow.log`) recording every system operation and every rule/input refusal. | BR-9 | audit log |
| 41 | **System clock** | Time source (`java.time.Clock`) defaulting to real system time or initialized via `--time=YYYY-MM-DDTHH:mm` to evaluate opening hours deterministically. | BR-10 | virtual clock |
