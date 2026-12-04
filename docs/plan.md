Part 1 works as a **customer ordering demo with simulated delivery**, not a real staffed operation:

1. Customer browses, adds to cart, and checks out. Stock is reserved.
2. Mock payment either succeeds or fails. Failure cancels the order and releases stock.
3. On success, a scheduled backend simulator advances the order through `PLACED → PACKING → PACKED → OUT_FOR_DELIVERY → DELIVERED`.
4. The customer page polls and displays the progress; stock is deducted when the simulation reaches delivery.

There are **no packer/driver accounts, assignments, punch-ins, or real pickup/delivery actions** in Part 1. The UI and docs should clearly say fulfillment is simulated; Part 2 replaces that simulator with real worker workflows. I’ve updated the plan to make this distinction explicit.



# Plan: Customer Ordering Part 1 with Role-Isolated Operations

## Problem and proposed approach

Complete and harden the existing customer journey as the first deliverable, then isolate system-administrator and store-manager capabilities behind role-based API boundaries. Packer and delivery-partner workflows will not be implemented in this phase.

The system will support five conceptual roles, but only `CUSTOMER`, `STORE_MANAGER`, and `SYSTEM_ADMIN` will expose usable APIs now. Packer and rider roles remain reserved in the enum and are rejected from role-specific operational endpoints until Part 2.

## Implementation todos

1. **Harden JWT role isolation**
   - Add `role` and role-specific identity claims to access tokens.
   - Configure Spring Security method authorization or explicit request matchers for customer, store-manager, and system-admin API prefixes.
   - Ensure registration remains customer-only; staff accounts require an authorized admin/manager onboarding flow.
   - Remove or lock down current endpoints that allow any authenticated user to change stores, products, or inventory.

2. **Complete customer address CRUD**
   - Replace address-as-coordinate-only behavior with create/list/update/delete operations.
   - Keep exactly one default address per customer.
   - Use the authenticated customer's profile ID rather than a request-provided user ID.
   - Prevent address updates/deletes belonging to another customer.

3. **Finish customer ordering behavior**
   - Verify customer authorization on every browse, cart, checkout, payment, and order-history endpoint.
   - Improve cart reconciliation and checkout error handling.
   - Preserve idempotency, pessimistic inventory locking, failed-payment reservation release, and transaction rollback.
   - Keep frontend order polling, while documenting that WebSockets are deferred to Part 2 or infrastructure work.

4. **Create system-admin operations**
   - Restrict dark-store CRUD and global product catalog CRUD to `SYSTEM_ADMIN`.
   - Add list/get/update/delete behavior around existing create-only endpoints.
   - Validate coordinates and delivery radius, product fields, and inactive/active state.

5. **Create store-manager operations**
   - Restrict store-specific inventory CRUD to `STORE_MANAGER`.
   - Limit inventory actions to the manager's assigned dark store.
   - Add inventory lookup, quantity update, activate/deactivate, and clear validation for missing stores/products.
   - Add manager onboarding APIs only for packer/rider identities that can be stored without implementing assignment workflows.

6. **Fix role and employee model boundaries**
   - Introduce thin role-profile entities or assignment links only where needed for store ownership and future packer/rider reuse.
   - Use `roleId` consistently rather than trusting request fields.
   - Keep Packer and Delivery Partner punch-in, assignment, inventory picking, pickup, and delivery status APIs out of scope.

7. **Test and document Part 1**
   - Add authorization tests proving customer, manager, and admin cannot call one another's protected operations.
   - Add address and inventory CRUD tests plus the existing concurrency suites.
   - Update API documentation/README and list the explicit Part 1/Part 2 boundary.

## Safe explicit cuts

Defer OAuth2, Redis, Elasticsearch, Nginx, Jenkins/JMeter, real payment integration, AWS/VPS deployment, Swagger/OpenAPI tooling, and WebSockets. Defer all Packer and Delivery Partner workflow implementation until Part 2.



---

# Major Project Report Outline

## Recommended report title

**Design and Implementation of a Hyperlocal Quick-Commerce System with Dark-Store Inventory Management**

Alternative subtitle: **Part 1: Customer Ordering and Simulated Fulfillment**

## Report structure and content

1. **Abstract**
   - Describe the hyperlocal delivery problem, the customer-to-order solution, the stack, and the tested stock-reservation/idempotency behavior.
   - State that fulfillment is simulated in this phase.

2. **Introduction**
   - Explain online grocery/quick-commerce context, why nearby dark stores and current stock matter, and the motivation for building a small demonstrable system.

3. **Problem Statement**
   - Customers need to discover products available near their address and place reliable orders.
   - Concurrent checkouts must not oversell inventory, and repeated checkout requests should not create duplicate orders.

4. **Objectives**
   - Authenticate customers using JWT.
   - Locate the nearest eligible dark store and present its inventory.
   - Support customer cart and checkout.
   - Reserve stock transactionally, handle mock payment outcomes, and show order history/status.
   - Simulate fulfillment status progression for Part 1.

5. **Scope and Boundaries**
   - **Implemented Part 1:** describe only features confirmed working in code/tests.
   - **Simulated:** mock payment and scheduled fulfillment status progression; this does not represent actual worker assignment or delivery.
   - **Planned Part 2:** staff onboarding and role isolation, store-manager/admin workflows, packer/rider availability and assignments, picking, pickup, and delivery actions.
   - **Other deferred integrations:** WebSockets (the current UI polls), OAuth2, Redis, Elasticsearch, CI/load testing, and deployment.

6. **Requirements Analysis**
   - Functional requirements: customer registration/login, address coordinates, nearest-store browsing, cart changes, checkout, payment outcomes, order history/tracking.
   - Non-functional requirements: consistency, idempotency, security, maintainability, and responsiveness.
   - Identify admin/manager permission boundaries as planned work unless implemented before submission.

7. **System Design**
   - Architecture diagram: React/Vite client → Spring Boot REST API → Spring Security/JWT → service/repository layers → PostgreSQL; H2 used for tests.
   - Module descriptions: auth, customer, product, dark store, inventory, order/payment simulator.
   - Sequence diagram for checkout and mock payment.
   - State diagram for order and payment statuses.
   - ER diagram based on actual entities and relationships.

8. **Implementation**
   - Describe nearest eligible store lookup using distance and delivery-radius filtering.
   - Explain checkout transaction: validate address/cart, lock inventory, validate available quantity, reserve stock, persist order/items, clear cart.
   - Explain idempotency key and database uniqueness constraint.
   - Explain failed payment reservation release and successful payment behavior.
   - Explain scheduled status simulator and customer polling.

9. **Testing and Results**
   - Document actual commands and outcomes: Maven/JUnit tests, H2 context startup, frontend Vite production build.
   - Include concurrency tests for simultaneous orders and repeated idempotency key, plus failed-payment reservation release.
   - Present measurable results from actual runs only; do not invent throughput or load-test data.
   - Add Postman/manual test scenarios if actually executed, with request/response evidence.

10. **Limitations**
    - Simulated fulfillment, no real packer/rider assignments or proof of delivery.
    - Mock payment only.
    - Current order updates use polling rather than WebSockets.
    - Address support is coordinate-based rather than full address CRUD.
    - Role-based staff API isolation, manager store assignment, production operations, and deployment are incomplete unless completed before final submission.

11. **Future Work**
    - Complete system-admin and store-manager role-scoped operations.
    - Add staff onboarding and assigned-store enforcement.
    - Replace simulator with available packer/rider pools and atomic task assignment.
    - Add WebSockets, OAuth2 if required, deployment, observability, load testing, and infrastructure only as project priorities allow.

12. **Conclusion and References**
    - Summarize what the implemented and tested Part 1 demonstrates, then note the planned extension.
    - Cite official framework/documentation sources and any academic/industry references actually consulted.

## Accuracy checks for the report

- Do not claim real-time WebSocket updates: the customer UI polls.
- Do not claim real staff role isolation yet: current security only requires authentication globally; create-only product/store/inventory endpoints are not role-protected.
- Do not claim full address CRUD: the current customer address endpoint saves latitude/longitude.
- Do not claim a real worker pool or actual fulfillment: a scheduled simulator moves status.
- Do not claim production-ready payment or load-test numbers without evidence.