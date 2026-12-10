# Quick Commerce Engine — V1

A hyperlocal quick-commerce demo built with a Spring Boot REST API, PostgreSQL, and a React/Vite frontend. Customers can browse products from the nearest eligible dark store, manage a cart and saved delivery coordinates, place orders, and follow simulated fulfillment through live STOMP/WebSocket updates. A small system-admin interface can list and create dark stores and add products to a store.

V1 simulates fulfillment; it does not dispatch real packers or delivery partners. It does not include online/mock payment processing.

## What V1 includes

- Customer registration and login with JWT access tokens and an HttpOnly refresh-token cookie.
- Customer profile, up to three saved coordinate addresses, default-address selection, nearby inventory, and cart operations.
- Checkout that validates the customer address and store/product association, snapshots item names/prices, and updates reserved stock in a database transaction.
- Customer order history and cancellation while an order is still `PLACED`.
- A scheduled fulfillment simulator: `PLACED → PACKING → PACKED → OUT_FOR_DELIVERY → DELIVERED`, with optional cancellation selected at checkout.
- Customer-private order status events over STOMP/WebSocket; REST history is used for initial load and recovery.
- System-admin-only endpoints and UI for listing/creating dark stores and listing/adding products.

## Technology

- Backend: Java 17, Spring Boot, Spring Security, Spring Data JPA, PostgreSQL, JWT, STOMP/WebSocket.
- Frontend: React, Vite, `@stomp/stompjs`.
- Backend tests: Maven/JUnit with an in-memory H2 database.

## Run locally

Prerequisites: Java 17, Node.js/npm, and Docker Compose.

1. Start PostgreSQL from the repository root:

   ```sh
   docker compose up -d postgres
   ```

   The backend's local datasource settings are configured to connect to this Compose database. To use another PostgreSQL instance, override the `spring.datasource.*` settings with your environment.

2. Start the backend:

   ```sh
   cd backend
   ./mvnw spring-boot:run
   ```

   The API listens on `http://localhost:8080`.

3. In a second terminal, start the frontend:

   ```sh
   cd frontend
   npm install
   npm run dev
   ```

   Open `http://localhost:5173`. The frontend defaults to `http://localhost:8080/api` and `ws://localhost:8080/ws`. Set `VITE_API_BASE_URL` or `VITE_WS_URL` in the frontend environment to override these URLs.

The backend permits the local frontend origin `http://localhost:5173`; update the CORS and WebSocket origin settings if you change it. The refresh cookie is configured as `Secure` and `SameSite=None`; non-local deployments should use HTTPS.

### Admin access

Public registration always creates a `CUSTOMER`; clients cannot grant themselves staff roles. There is no admin-account creation endpoint or built-in admin seed. A `SYSTEM_ADMIN` account must be provisioned through a trusted bootstrap/database process. After signing in with that account, the admin UI opens automatically. The server independently enforces the admin role on admin APIs.

### Build and test

```sh
cd backend
./mvnw test
```

```sh
cd frontend
npm run build
```

## Runtime configuration

The simulator settings in `backend/src/main/resources/application.properties` are:

| Property | Default | Meaning |
|---|---:|---|
| `orders.simulation.poll-interval-ms` | `1000` | How often the scheduled worker checks for due orders. |
| `orders.simulation.step-delay-ms` | `10000` | Delay before each simulated status transition. |
| `orders.simulation.cancellation-rate` | `0.0` | Probability from `0.0` to `1.0` that an order is marked for simulated cancellation at checkout. |
| `app.frontend-origin` | `http://localhost:5173` | Allowed WebSocket frontend origin. |

Use environment-managed credentials and strong, separate JWT signing secrets outside local development. Do not commit real credentials or signing keys.

## Documentation

See [Operations and Database Schema](docs/OPERATIONS_AND_SCHEMA.md) for the implemented HTTP/WebSocket operations, access roles, request shapes, data model, and V1 limitations.

## V1 boundaries and known limitations

- Fulfillment is simulated; there are no packer/rider accounts, punch-in flows, assignments, picking, or delivery confirmations.
- No payment endpoint, payment state, or payment table is implemented.
- Admin functionality is limited to listing and creating stores and listing/adding products. There is no edit/deactivate/delete UI or store-manager API.
- Address operations support adding coordinates, changing the default, and deleting; there is no address-edit endpoint.
- Checkout is transactional, but it does not currently implement a backend idempotency key or pessimistic product-row locking. Duplicate submissions and competing checkouts are not guaranteed to be deduplicated or protected from overselling.
- Redis, Elasticsearch, OAuth2, Nginx, CI/CD, load testing, and production deployment configuration are not included.
