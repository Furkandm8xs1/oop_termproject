# Iteration Plan, Roles, and Risk List

## 1. Iteration 2 Roles and Equal 5-Member Ownership (Team 11)

Work is divided into **five equal slices** so that every member owns an equal share of **Analysis (Phase 1)**, **UML Design (Phase 2)**, and **Java Implementation + JUnit Tests (Phase 3)**, and every member merges reviewed pull requests and can explain 100% of the system in the Week 14 demo.

| Member | Iteration 2 Role | Phase 1–2 (Analysis & Design) | Phase 3–4 (Implementation, Tests & Delivery) |
|---|---|---|---|
| **Mustafa Örnek** (`@mstfornek`) | Domain — Restaurant, Menu & Cart Lead | **D1** Glossary (`glossary.md`); **D4** Core Domain classes in DCD (`Restaurant`, `OpeningHours`, `MenuItem`, `Cart`, `OrderLine` + GRASP/SOLID notes). | `OpeningHours` (`BR-10` incl. overnight intervals with `Clock`), `minimumBasket` (`BR-11`), live `MenuItem` price/availability rules (`F8`, `BR-17`); **D8** JUnit tests for `BR-10, BR-11, BR-17`. |
| **Necip Toksöz** (`@Necip-tksz1314`) | Domain — Order Lifecycle & Owner Lead | **D1** Vision & Use Cases (`vision.md`, `use-cases.md`); **D3** Conceptual Domain Model; **D5** `Process Order` & `Manage Menu` Sequence Diagrams; **D6** Package Diagram & `RAD.pdf`/`Design.pdf`. | `Order` state machine (`BR-13, BR-14`: `accept` 5–90 min, `reject` with reason, `markReady`, customer `cancel` while `PLACED`), `RestaurantOwner` auth & `OwnerController`; **D8** JUnit tests for `BR-13, BR-14`. |
| **Semih** | Domain — Distance Fee & Courier Dispatch Lead | **D1** Functional & `FURPS+` traceability (`requirements.md`); **D5** `Deliver Order` & `Go Online/Offline` Design Sequence Diagrams; **D9** GRASP/SOLID & Javadoc check. | `District` distance fee (`F15`, `BR-12`), `Courier` online/offline & single active job (`F12, F14, BR-16`), nearest-courier dispatcher & FIFO waiting queue (`F13`, `BR-15`), `CourierController`; **D8** JUnit tests for `BR-12, BR-15, BR-16`. |
| **Furkan Ali Çetin** (`@Furkandm8xs1`) | Data Access Layer (DAL) & Wiring Lead | **D4** Repository interfaces (`domain`, DIP) & DAL classes/mappers in DCD; **D5** DAL lifelines across Sequence Diagrams; **D6** DIP & wiring rationale. | Hand-written JSON `dal` tier (explicit field-by-field mappers for Customers, Orders, Menus, Couriers; `BR-18` restore & damaged-state check), `districts.json` & `couriers.json` loaders, `--time` `Clock` & composition root wiring; **D8** DAL round-trip tests. |
| **Ediz Sivrikaya** (`@edizsivrikaya`) | Console UI, Customer Controller & Logging Lead | **D2** 5 SSDs & conceptual contracts (`ssds-and-contracts.md`); **D4/D5** UI & `Place Order` Design Sequence Diagram. | `CustomerController`, multi-actor `ConsoleUI` & `ConsoleFormatter` (Customer / Owner / Courier role switching, `F1–F16`, `BR-9`), audit logger `logs/foodflow.log` (`F18`), UI/Controller tests (`D8`), `docs/sample-run.txt` & **D10** Report. |

---

## 2. Iteration 2 Timeline and Checkpoints (1 Dec – 13 Dec 2026)

| Phase & Dates | Milestone & Activities | Deliverables / Evidence | Leads & Reviewers |
|---|---|---|---|
| **Phase 1: Analysis**<br>Tue 1 – Fri 4 Dec | Read Iteration 2 brief; assign equal 5-member slices; complete RAD sources (Vision, 3-actor Use-Case Model, 3 fully dressed use cases with `BR-1..BR-18` extensions, Glossary, Functional F1–F18 & FURPS+ traceability), 5 SSDs, and updated Conceptual Domain Model. | `docs/iteration-plan.md`<br>Commits in `docs/analysis/` (`vision.md`, `glossary.md`, `use-cases.md`, `requirements.md`, `ssds-and-contracts.md`, `domain-model.md`, `diagrams/*.puml`) | All 5 Members (each owns 1 analysis artifact + peer review) |
| **Phase 2: Design**<br>Sat 5 – Tue 8 Dec | Draw Fully Dressed Design Class Diagram (DCD) across `ui`, `domain`, `dal` with full types & visibilities; Design Sequence Diagrams per use case/system operation; 3-tier Package Diagram; attach GRASP & SOLID notes. **No I2 feature code before this tag.** | `docs/design/` sources & exported diagrams<br>**Compulsory Git tag `i2-design` on `main` by Tue 8 Dec, 23:59** | All 5 Members (DCD & DSDs split by slice) |
| **Phase 3: Implementation & Testing**<br>Wed 9 – Sat 12 Dec | Implement 3-tier architecture (`ui` → `domain` ← `dal`) following DCD & sequence diagrams; hand-written JSON DAL with explicit field mapping (`BR-18`); `java.time.Clock` injection (`--time`); `BR-10..BR-18`; `logs/foodflow.log`; Javadoc & GRASP/SOLID code comments; unit tests (`BR-10..BR-16` + DAL round trip). Keep diagrams synced in the same PR when design evolves. | Reviewed Pull Requests on `main` from **all 5 members**<br>Passing `mvn test` in GitHub Actions CI | All 5 Members (1+ peer review per PR) |
| **Phase 4: Final Delivery**<br>Sun 13 Dec, 17:00 | Verify 100% diagram-to-code alignment; run full demo scenario (`docs/sample-run.txt`); export `docs/RAD.pdf`, `docs/Design.pdf`, and `docs/I2-report.pdf`; submit peer evaluations. | **Git tag `iteration-2` on `main`**<br>Google Classroom submission | All 5 Members |
| **Demo Week**<br>Week of 14 Dec | 15-minute live demo + individual oral questions on all tiers, diagrams, GRASP/SOLID decisions, and DAL flow. | Live demo & individual Q&A | All 5 Members |

---

## 3. Top-6 Risks for Iteration 2 & Mitigations

| # | Risk | Likelihood / Impact | Mitigation Strategy |
|---|---|---|---|
| **R1** | Code diverges from the `i2-design` DCD and sequence diagrams during implementation. | High / High | Update the corresponding `.puml` diagram and exported image **in the exact same Pull Request** whenever a class, method signature, or collaboration changes, and log the reason for D10. |
| **R2** | Business rules (`BR-10` opening hours, `BR-11` minimum basket, `BR-15` courier assignment) leak into `ConsoleUI` or the `dal` tier. | Medium / High | Enforce strict 3-tier boundaries: `ui` only parses/formats, `dal` only maps/persists, and every `BR-x` has a single GRASP Information Expert or Pure Fabrication home in `domain`. |
| **R3** | Forbidden reflection serialization (`gson.toJson(domainObject)`) accidentally used in the DAL, or partial state loaded from a corrupted file (`BR-18`). | Low / High | Write explicit field-by-field JSON mappers (`JsonObject` / DAL-private records) and validate all state files before committing them into memory on start-up. |
| **R4** | Time-dependent tests (`BR-10` overnight hours like `11:00-02:00`) become flaky if tied to the system clock. | Medium / High | Never call `LocalDateTime.now()` directly in `domain`; inject `java.time.Clock` into controllers/domain methods and use `Clock.fixed(...)` in JUnit tests and `--time=...` in `App`. |
| **R5** | Courier assignment (`BR-15`) creates high coupling between `Order`, `Courier`, and `District` distances. | Medium / Medium | Evaluate design alternatives in Phase 2 (e.g., dedicated `CourierDispatcher` / domain service with Low Coupling & High Cohesion) before coding. |
| **R6** | Multi-actor commands (Customer, Owner, Courier) bloat `ConsoleUI` into a God class, or merge conflicts arise across 5 contributors. | High / Medium | Delegate system operations to 3 focused GRASP Controllers (`CustomerController`, `OwnerController`, `CourierController`), assign distinct class ownership across the 5 members, and keep PRs small. |

---

## 4. Iteration 1 Retrospective Summary (Carried Forward)

- **Keep:** Clean separation between UI, domain rules, and JSON file handling; fast unit tests running automatically via GitHub Actions CI on every Pull Request.
- **Problem:** Branch protection review waits and documentation drifting slightly behind code edits at the end of the iteration.
- **Action Applied in Iteration 2:** Design-first workflow (`docs/analysis/` by 4 Dec, `i2-design` tag by 8 Dec), balanced 5-member vertical/layer slices, and mandatory diagram/doc updates inside every implementation PR.
