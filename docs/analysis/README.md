# Requirements Analysis Document (RAD) & Analysis Models — Iteration 2

This directory contains the complete Iteration 2 Phase 1 Analysis deliverables (**D1**, **D2**, and **D3**) for **FoodFlow (Team 11)**, prepared prior to Phase 2 Design (`i2-design`) and Phase 3 Implementation.

## Contents

1. **D1 — Requirements Analysis Document (RAD) Sources**
   - [`vision.md`](vision.md): Problem statement, stakeholders and active Iteration 2 actors (*Customer*, *Restaurant Owner*, *Courier*), Iteration 2 scope (`F1–F18`, `BR-1..BR-18`), out-of-scope items, and reference-data/clock assumptions.
   - [`use-cases.md`](use-cases.md): Whole-product 3-actor UML use-case model, brief specifications for all 13 Iteration 2 use cases (`UC1–UC13`), and **fully dressed specifications** with numbered business-rule failure extensions for:
     - `UC5: Place Order`
     - `UC10: Process Order (Accept / Reject / Ready)`
     - `UC13: Deliver Order (Pick Up & Deliver)`
   - [`glossary.md`](glossary.md): 41 domain terms across Iteration 1 and Iteration 2 with definitions, aliases, and `BR-1 .. BR-18` cross-references.
   - [`requirements.md`](requirements.md): Traceability matrices mapping `F1–F18` and `BR-1 .. BR-18` to `UC1–UC13`, plus checkable `FURPS+` non-functional requirements (persistence, damaged-state protection, console usability, `logs/foodflow.log`, `--time` `Clock` injection, portability, and 3-tier DAL constraints).

2. **D2 — System Sequence Diagrams (SSDs) & Conceptual Contracts**
   - [`ssds-and-contracts.md`](ssds-and-contracts.md): Black-box `:System` sequence diagrams (with `loop` / `alt` / `opt` extension frames) and untyped conceptual operation contracts for:
     - [`diagrams/ssd-place-order.puml`](diagrams/ssd-place-order.puml) — *Place Order* (& *Cancel Order*)
     - [`diagrams/ssd-process-order.puml`](diagrams/ssd-process-order.puml) — *Process Order (Accept / Reject / Ready)*
     - [`diagrams/ssd-deliver-order.puml`](diagrams/ssd-deliver-order.puml) — *Deliver Order (Pick Up & Deliver)*
     - [`diagrams/ssd-manage-menu.puml`](diagrams/ssd-manage-menu.puml) — *Manage Menu*
     - [`diagrams/ssd-courier-online.puml`](diagrams/ssd-courier-online.puml) — *Go Online / Offline*

3. **D3 — Conceptual Domain Model**
   - [`domain-model.md`](domain-model.md) & [`diagrams/domain-model.puml`](diagrams/domain-model.puml): Conceptual domain class diagram updated for `RestaurantOwner`, `Courier`, `District`, `DistrictDistance`, `OpeningHours`, `OrderStatus`, and `PlatformParticipant` generalization (strictly conceptual: no operations, no Java types, no software/DAL/UI classes).
