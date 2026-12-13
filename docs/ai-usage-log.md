# AI Usage Log — FoodFlow (Team 11)

This log records how AI tools were used under team direction during **Iteration 2** and **Iteration 1**: which tool was used, what we asked it for, what we kept, and what we changed or rejected and why. Every design decision, diagram element, and line of Java code was reviewed, understood, and verified by the team.

---

## Part 1 — Iteration 2 AI Usage Log

### Summary

| Tool | Used For | Not Used For |
|------|----------|--------------|
| Gemini | PlantUML syntax scaffolding for multi-part DCDs/DSDs; checking edge cases in overnight `OpeningHours` and `Clock` injection; Markdown/HTML layout for PDF exports | Deciding domain responsibilities, GRASP/SOLID trade-offs, or reverse-engineering diagrams after coding |
| GitHub Copilot | Boilerplate autocompletion in JUnit 5 test setup, Javadoc one-liners, and explicit `JsonObject` field getters/setters | Writing business rules automatically or generating reflection serialization |
| Claude | Reviewing three-tier dependency boundaries (`ui → domain ← dal`) and checkable FURPS+ wording | Choosing storage format or designing controller boundaries |

### Detailed Iteration 2 Entries

#### 1. Phase 1 — RAD, Numbered Use-Case Extensions & Checkable FURPS+ (Gemini & Claude)
- **Asked:** Formatting templates for fully dressed use cases (`Place Order`, `Process Order`, `Deliver Order`) with step-numbered extensions (`2a`, `3a`, `4b`, ...) and checkable FURPS+ test criteria covering `--time`, persistence, and logging.
- **Kept:** Markdown table structure and numbered extension layout matching the Iteration 1 instructor feedback.
- **Changed / Rejected & Why:** Replaced generic e-commerce wording (payment gateways, push notifications, timers) with exact FoodFlow Iteration 2 rules (`BR-10..BR-18`, cash-on-delivery only, manual `READY` transition, `15.00 + 7.00 * ceil(km)` fee formula). Rejected an AI suggestion to include a background thread for `prepMinutes` because the brief states time does not pass automatically for orders.

#### 2. Phase 2 — PlantUML DCD & DSD Syntax Before Coding (`i2-design`) (Gemini)
- **Asked:** PlantUML syntax (`skinparam`, `alt`/`loop`/`opt` frames, typed parameters, `set separator none`) to lay out our three-tier package architecture, split Domain/DAL/UI DCDs for 100% zoom readability, and draw typed DSDs prior to coding.
- **Kept:** PlantUML frame syntax and multi-part DCD organization (`Part 1`–`Part 8b`) so every attribute type and parameter signature is readable at 100% zoom.
- **Changed / Rejected & Why:** Designed all GRASP/SOLID allocations ourselves (`OrderLine` value snapshot vs. live `MenuItem` in `CartLine` for `BR-7`/`BR-17`; `CourierDispatcher` Pure Fabrication for `BR-15`). Rejected an AI draft that hid collection generic types (`- lines : List`) and added full UML parameter/return types on every operation.

#### 3. Phase 3 — Domain Model, Overnight Opening Hours & `Clock` Injection (Gemini & GitHub Copilot)
- **Asked:** Clean Java `java.time` patterns for evaluating overnight intervals (`11:00-02:00`) using an injected `java.time.Clock` without calling `LocalDateTime.now()` directly, code readability and simplification feedback, plus JUnit 5 boundary test ideas for `BR-10`, `BR-11`, and `BR-17`.
- **Kept:** Separating `isOpenOnSameDay(LocalTime)` and `isOpenCarryOverNextDay(LocalTime)` inside `OpeningHours` and checking `today` plus `today.minus(1)` in `Restaurant.isOpenAt(LocalDateTime)`.
- **Changed / Rejected & Why:** Replaced overly nested stream pipelines and verbose multi-tag Javadocs with straightforward `for` loops, concise single-line Javadocs, and targeted `// GRASP ...` / `// SOLID ...` comments to improve code readability and maintainability. Kept `CartLine` constructor and `changeQuantity` package-private so `BR-1` (`1..20`) cannot be bypassed outside `Cart`.

#### 4. Phase 3 — Hand-Written JSON DAL & Corrupted-State Validation (Gemini & GitHub Copilot)
- **Asked:** Atomic file replacement patterns in `java.nio.file.Files` (`ATOMIC_MOVE` with fallback) and explicit Gson `JsonObject` tree traversal without reflection serialization.
- **Kept:** `JsonFileStore` temp-file-plus-move write pattern and `JsonFieldReader` helper methods for strict missing/wrong-type detection (`BR-18`).
- **Changed / Rejected & Why:** Rejected any use of `gson.toJson(domainObject)` or `gson.fromJson(reader, Order.class)` (forbidden by Section 7). Wrote explicit field-by-field `*JsonMapper` classes (`OrderJsonMapper`, `RestaurantJsonMapper`, `CourierJsonMapper`, `CustomerJsonMapper`, `DistrictJsonMapper`) and local-collection staging in `load()` so corrupted JSON throws `DataAccessException` before mutating in-memory state.

#### 5. Phase 3 & 4 — Courier Dispatch, Multi-Role Console & Final Diagram Alignment (Gemini)
- **Asked:** Reviewing integration across parallel PRs (`OwnerController`, `CourierDispatcher`, `CourierController`, `CustomerController`, `ConsoleUI`), updating `.puml` diagrams where coding refinements occurred, and formatting HTML-to-PDF stylesheets for `RAD.pdf`, `Design.pdf`, and `I2-report.pdf`.
- **Kept:** `ActiveRole` prompt switching in `ConsoleUI`, `Order.reconstitute(...)` factory for restoring persisted orders without re-running cart rules, and print-CSS layout rules preventing table overflow in A4 PDF exports.
- **Changed / Rejected & Why:** Folded the separate `RestaurantOwner` wrapper class from `i2-design` directly into `Restaurant.verifyOwnerPin(String)` to avoid an anemic single-field class, updated `CourierDispatcher.dispatchNextWaitingTo` to dispatch queued orders even if the owner already marked them `READY`, updated the DCD/DSD `.puml` + `.png` files to match the final code 100%, and recorded every change in the Iteration 2 report.

---

## Part 2 — Iteration 1 AI Usage Log (Historical Record)

### Summary

| Tool | Used for | Not used for |
|------|----------|--------------|
| Gemini | Git/GitHub branch workflow help; structuring markdown documents; generating PlantUML syntax (use case, SSD, domain model); drafting the glossary | Design decisions in diagrams |
| GitHub Copilot | Editing the CI workflow (`.github/workflows/ci.yml`) | Application code, documents |
| Claude | Discussing the project scope; proposing the repository/file hierarchy | Final scope and diagram decisions |

### Entries

1. **Git/GitHub branch workflow (Gemini):** Asked how to organize branches, commits, and PRs; accepted branch-per-task workflow; simplified to our team size and CI setup.
2. **Documentation structure (Gemini):** Asked for vision, use-case, and glossary structure matching the handbook; kept numbered glossary layout; wrote definitions and BR references ourselves and rejected non-FoodFlow generic terms.
3. **PlantUML diagrams (Gemini):** Asked for PlantUML syntax for use cases, SSD, and domain model; kept syntax while fixing concepts, multiplicities, and names to match our glossary.
4. **Project scope discussion (Claude):** Discussed Iteration 1 folder organization; kept separate `docs/` and layered package layout while keeping scope decisions our own.
5. **CI workflow (GitHub Copilot):** Used for `.github/workflows/ci.yml` Java 21 + Maven test steps; verified passing builds on GitHub.
