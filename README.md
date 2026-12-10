# Quick Commerce Engine

Spring Boot 4 / Java 17 backend and React/Vite customer app for a hyperlocal dark-store ordering demo.

## What works

- JWT registration/login, customer profile bootstrap, saved delivery coordinates, nearest eligible store lookup, product browsing, and cart.
- Checkout validates the selected store's stock and reserves inventory in a database transaction. A required `Idempotency-Key` makes retries return the same order; customer and inventory rows are locked to prevent duplicate checkouts and overselling.
- Mock payment supports `PENDING`, `SUCCESS`, and `FAILED`. Failed payments cancel the order and release stock.
- A background worker simulates packing and delivery status changes. The customer order-history page receives live status updates over authenticated WebSocket/STOMP.
- Maven tests use an in-memory H2 database. A concurrent test verifies idempotency and inventory reservation.

## Run locally

Start PostgreSQL:

```sh
docker compose up -d postgres
```

Run the backend:

```sh
cd backend
./mvnw test
./mvnw spring-boot:run
```

Run the customer app in another terminal:

```sh
cd frontend
npm install
npm run dev
```

The Vite app expects the API at `http://localhost:8080/api` by default; set `VITE_API_BASE_URL` to override it.

## Local demo setup

Public registration always creates a customer account. System-admin accounts must be provisioned through a trusted process. After a system admin signs in, the frontend opens a small admin page that lists dark stores and products and supports creating stores and adding products. The page uses `GET /api/dark-stores`, `GET /api/dark-stores/products`, `POST /api/dark-stores`, and `POST /api/dark-stores/add`; all require `ROLE_SYSTEM_ADMIN`. The product form is prefilled with the ID when a store is created. Customers can then save latitude/longitude within that store's configured delivery radius.

Customer endpoints:

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/auth/register`, `/api/auth/login` | Customer account and JWT |
| `POST` | `/api/customer/add-address` | Save coordinates (`lat`, `lng`, `isDefault`) |
| `GET` | `/api/customer/products` | Available inventory at the nearest eligible store |
| `GET` / `POST` / `PUT` | `/api/customer/cart`, `/api/customer/add-to-cart`, `/api/customer/cart/{productId}` | View, add, or update/remove cart items (`quantity: 0` removes) |
| `POST` | `/api/customer/orders` | Checkout; send `Idempotency-Key` header |
| `POST` | `/api/customer/orders/{id}/payment` | Mock payment, e.g. `{"success":true}` |
| `GET` | `/api/customer/orders` | Order history |
| `GET` | `/api/customer/orders/{id}` | Order status and items |

After checkout, the simulated worker moves orders through `PLACED → PACKING → PACKED → OUT_FOR_DELIVERY → DELIVERED`. Each step's delay is configurable with `orders.simulation.step-delay-ms` (default 10 seconds); the worker checks for due orders every `orders.simulation.poll-interval-ms` (default 1 second). Set `orders.simulation.cancellation-rate` between `0.0` and `1.0` to choose a simulated cancellation outcome once at checkout (default `0.0`); customers may also cancel while an order is still `PLACED`. Cancellation restores reserved inventory. Delivery clears the reservation while keeping the already-decremented on-hand quantity. The schedule is persisted on each order, so pending progress survives application restarts.

The Orders view loads an initial snapshot through `GET /api/orders` and receives subsequent events from `/ws`, subscribing to `/user/queue/orders`. STOMP `CONNECT` requires the current bearer access token. Set `VITE_WS_URL` to the WebSocket endpoint when the backend is not at `ws://localhost:8080/ws`. Order status messages are sent only to the owning customer's private queue.

## Safe scope cuts for a short deadline

Finish and demo the single customer-to-delivery flow first. Safely defer OAuth2, Redis, Elasticsearch, Nginx/hosting, Jenkins, JMeter, real payment integration, and a multi-role staff UI with punch-in, worker pools, and assignment management. These add infrastructure or separate workflows without proving the core checkout and stock-safety requirements.

The background worker is a status simulator, not a real packer/rider assignment system. WebSocket events are transient notifications; REST order history is the recovery snapshot if the customer is disconnected. Also deferred: customer address CRUD beyond saving coordinates, full admin/store-manager CRUD, staff-role authorization, durable event delivery, and deployment hardening. Do not present these as implemented.
