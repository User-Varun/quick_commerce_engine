# Quick Commerce Engine

Spring Boot 4 / Java 17 backend and React/Vite customer app for a hyperlocal dark-store ordering demo.

## What works

- JWT registration/login, customer profile bootstrap, saved delivery coordinates, nearest eligible store lookup, product browsing, and cart.
- Checkout validates the selected store's stock and reserves inventory in a database transaction. A required `Idempotency-Key` makes retries return the same order; customer and inventory rows are locked to prevent duplicate checkouts and overselling.
- Mock payment supports `PENDING`, `SUCCESS`, and `FAILED`. Failed payments cancel the order and release stock.
- A background worker simulates packing and delivery status changes. The customer order-history page polls while open and shows the current status.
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

Register and log in using the customer app. Using the returned bearer token, create a dark store (`POST /api/dark-stores`), add products (`POST /api/products`), and add those products to that store's inventory (`POST /api/inventory`). The current admin/store setup endpoints are intentionally minimal and do not yet enforce staff-role permissions. In the customer profile, save latitude/longitude within the store's configured delivery radius.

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

After successful payment, the simulated worker moves orders through `PLACED → PACKING → PACKED → OUT_FOR_DELIVERY → DELIVERED`. Its delay is configurable with `fulfillment.worker-delay-ms`.

## Safe scope cuts for a short deadline

Finish and demo the single customer-to-delivery flow first. Safely defer OAuth2, Redis, Elasticsearch, Nginx/hosting, Jenkins, JMeter, real payment integration, WebSocket notifications (the UI currently polls), and a multi-role staff UI with punch-in, worker pools, and assignment management. These add infrastructure or separate workflows without proving the core checkout and stock-safety requirements.

The background worker is a status simulator, not a real packer/rider assignment system. Also deferred: customer address CRUD beyond saving coordinates, full admin/store-manager CRUD, staff-role authorization, durable event delivery, and deployment hardening. Do not present these as implemented.
