# Operations and Database Schema

This document describes the operations and persistence model implemented by V1. `http://localhost:8080` is the local API base; REST paths below include the `/api` prefix. Unless stated otherwise, request/response bodies are JSON.

## Authentication and authorization

| Role | Available operations |
|---|---|
| `CUSTOMER` | `/api/customer/**` and `/api/orders/**` |
| `SYSTEM_ADMIN` | `/api/dark-stores/**` |
| `STORE_MANAGER`, `PACKER`, `DELIVERY_PARTNER` | Role values exist, but no operational REST workflows are implemented for them in V1. |

Registration, login, and refresh are public routes. Other unclassified HTTP routes are denied. Public registration always assigns `CUSTOMER`; `role` supplied in a registration payload is ignored. System-admin accounts must be provisioned outside public registration.

Login returns `username`, `email`, `role`, and an access `token`. The access JWT expires after 15 minutes. Login also sets the `refresh_token` HttpOnly cookie; refresh tokens last 30 days and are rotated on refresh. Issuing a token revokes prior refresh-token records for that user, so the intended model is one active session per user. Although the refresh-token hash is stored, the current refresh path does not compare the presented token against that hash or use an atomic consume operation; concurrent refresh attempts are not guaranteed to be single-use.

Send the access token on authenticated REST requests:

```http
Authorization: Bearer <access-token>
```

## REST operations

### Authentication

| Method and path | Access | Purpose and body |
|---|---|---|
| `POST /api/auth/register` | Public | Create a customer and its empty cart. Body: `{"name":"Sam","email":"sam@example.test","password":"..."}`. A submitted `role` is not used. |
| `POST /api/auth/login` | Public | Authenticate with `{"email":"sam@example.test","password":"..."}`. Returns `username`, `email`, `role`, and `token`; sets the refresh cookie. |
| `POST /api/auth/refresh` | Refresh cookie | Rotate the refresh cookie and return a new access `token`. No access-token bearer header is required. |

### Customer profile, address, catalog, and cart

| Method and path | Access | Purpose and body |
|---|---|---|
| `GET /api/customer/profile` | Customer | Return the authenticated customer's username/email, nullable `defaultAddress`, and saved `addresses`. |
| `POST /api/customer/add-address` | Customer | Add coordinates. Body: `{"lat":12.97,"lng":77.59,"isDefault":false}`. The first saved address becomes default; at most three addresses are allowed. |
| `PUT /api/customer/addresses/{addressId}/default` | Customer | Select one of the authenticated customer's addresses as the default. No body; returns `204`. |
| `DELETE /api/customer/addresses/{addressId}` | Customer | Delete one of the authenticated customer's addresses. If the default is deleted, another saved address is selected when available. Returns `204`. |
| `GET /api/customer/products` | Customer | Return active products from the nearest active dark store whose delivery radius contains the customer's default address. Requires a default address. |
| `GET /api/customer/cart` | Customer | Return the authenticated customer's cart lines. |
| `POST /api/customer/add-to-cart` | Customer | Add/increment a product quantity. Body: `{"productId":12,"quantity":2}`. Product availability is checked against the nearest store for the default address. |
| `PUT /api/customer/cart/{productId}` | Customer | Set cart quantity with `{"quantity":3}`. Quantity `0` removes the line. |

There is no arbitrary address-update endpoint. Product category is currently returned as the fixed value `General`.

### Orders and simulated fulfillment

| Method and path | Access | Purpose and body |
|---|---|---|
| `PUT /api/orders` | Customer | Place an order. Body: `{"orderItems":[{"productId":12,"quantity":2}],"darkStoreId":3,"addressId":5}`. The server uses current product names/prices; client-supplied price fields are not authoritative. |
| `GET /api/orders` | Customer | Return the authenticated customer's order history, newest first, including line-item name/price snapshots. |
| `POST /api/orders/{orderId}/cancel` | Customer, order owner | Cancel only while the order is `PLACED`. Returns the order ID, new status, and update time. |

Checkout verifies that the address belongs to the customer, the products are active in the selected store, and the requested quantities are available. It decrements `on_hand_quantity`, increments `reserved_quantity`, writes the order and item snapshots, and clears the cart in one transaction. Checkout does not currently use an idempotency key or pessimistically lock product rows, so concurrent duplicate/competing checkouts are not guaranteed safe from duplicate orders or overselling.

The scheduled simulator advances an order one step after each configured delay:

```text
PLACED → PACKING → PACKED → OUT_FOR_DELIVERY → DELIVERED
```

The cancellation-rate setting is selected once at checkout; a customer may also cancel while the order remains `PLACED`. Cancellation decreases reserved quantity and restores on-hand quantity. Delivery decreases reserved quantity while leaving on-hand quantity at its already-reduced value. This is simulated fulfillment, not actual staff assignment or delivery.

### System-admin dark-store and product operations

All of these operations require `SYSTEM_ADMIN`.

| Method and path | Purpose and body |
|---|---|
| `GET /api/dark-stores` | List dark stores with ID, name, coordinates, radius, and active state. |
| `GET /api/dark-stores/products` | List products across stores, including store name/ID, on-hand/reserved quantities, price, and active state. |
| `POST /api/dark-stores` | Create an active dark store. Body: `{"name":"Central","latitude":12.97,"longitude":77.59,"deliveryRadiusMeters":5000}`. Radius must be between 100 and 5000 meters. Returns `darkStoreId`. |
| `POST /api/dark-stores/add` | Add a product listing to a store. Body: `{"darkStoreId":3,"name":"Apples","quantity":20,"price":40.0}`. Returns product/store IDs and current listing fields. |

If an active product with the same name already exists in that store, the current add operation returns the existing product rather than updating its stock or price. Store/product update, deactivate, and delete operations are not implemented.

## Live order updates (STOMP/WebSocket)

- WebSocket endpoint: `/ws` (local URL `ws://localhost:8080/ws`).
- The STOMP `CONNECT` frame must include native header `Authorization: Bearer <access-token>`.
- Customers may subscribe to `/user/queue/orders`; other subscriptions and client `SEND` frames are rejected.
- Status events are sent only to the customer who owns the order. Event fields are `orderId`, `status`, and `updatedAt`.
- The frontend loads `GET /api/orders` as its initial/reconnect snapshot; WebSocket events update orders while connected.

## Logical relational schema

Hibernate manages the schema using `spring.jpa.hibernate.ddl-auto=update`. The following describes entity-level fields and relationships; exact SQL types and physical naming follow the configured Hibernate/PostgreSQL dialect.

```mermaid
erDiagram
    USERS ||--o| CUSTOMER_PROFILES : "user_id"
    USERS ||--o{ REFRESH_TOKEN : "user_id"
    CUSTOMER_PROFILES ||--o{ CUSTOMER_ADDRESSES : "customer_id"
    CUSTOMER_PROFILES ||--o| CUSTOMERS_CART : "customer_id"
    CUSTOMER_PROFILES ||--o{ ORDERS : "customer_id"
    CUSTOMERS_CART ||--o{ CART_ITEMS : "cart_id"
    DARK_STORES ||--o{ PRODUCTS : "darkstore_id"
    PRODUCTS ||--o{ CART_ITEMS : "product_id"
    DARK_STORES ||--o{ ORDERS : "darkstore_id"
    CUSTOMER_ADDRESSES ||--o{ ORDERS : "address_id"
    ORDERS ||--o{ ORDER_ITEMS : "order_id"
    PRODUCTS ||--o{ ORDER_ITEMS : "product reference"
```

### Tables/entities

Types below describe the Java/entity values and their usual PostgreSQL mappings. Hibernate's dialect and physical naming strategy determine the exact generated SQL.

| Entity/table | Columns (logical types) | Relationships and constraints |
|---|---|---|
| `User` / `users` | `id BIGINT` PK; `username VARCHAR`; `email VARCHAR`; `password_hash VARCHAR`; `role` enum ordinal; `active BOOLEAN`; `role_id BIGINT` | `email` is required and unique. `role_id` is a role-specific ID (customer profile ID for customers), not a foreign key. `role` has no explicit `@Enumerated` mapping and therefore uses JPA's ordinal enum mapping. |
| `CustomerProfile` / `customer_profiles` | `id BIGINT` PK; `user_id BIGINT` FK | One-to-one with `users`; `user_id` is unique and required. Owns addresses, one cart, and orders. |
| `CustomerAddress` / `customer_addresses` | `id BIGINT` PK; `latitude DOUBLE`; `longitude DOUBLE`; `customer_id BIGINT` FK; `is_default BOOLEAN` | Many-to-one to customer profile; `customer_id` is required. Address count (maximum three) and default selection are enforced by service logic, not a database uniqueness constraint. |
| `CustomerCart` / `customers_cart` | `id BIGINT` PK; `customer_id BIGINT` FK | One-to-one with customer profile; `customer_id` is unique and required. |
| `CartItem` / `cart_items` | `id BIGINT` PK; `cart_id BIGINT` FK; `product_id BIGINT` FK; `quantity INTEGER` | Many-to-one to cart and product. Both foreign keys are required. Unique constraint on `(cart_id, product_id)`. |
| `DarkStore` / `dark_stores` | `id BIGINT` PK; `name VARCHAR`; `latitude DECIMAL(9,6)`; `longitude DECIMAL(10,6)`; `delivery_radius_meters INTEGER`; `active BOOLEAN` | Name, coordinates, radius, and active state are required. A store has many products and orders. |
| `Product` / `products` | `id BIGINT` PK; `darkstore_id BIGINT` FK; `name VARCHAR`; `on_hand_quantity INTEGER`; `reserved_quantity INTEGER`; `price DOUBLE`; `active BOOLEAN` | Many-to-one to dark store; `darkstore_id`, quantities, price, and active state are required. No optimistic `@Version` field is present. |
| `Order` / `orders` | `id BIGINT` PK; `customer_id BIGINT` FK; `darkstore_id BIGINT` FK; `address_id BIGINT` FK; `status` enum ordinal; `total_amount DOUBLE`; `next_status_at TIMESTAMP`; `simulation_cancellation BOOLEAN`; `created_at TIMESTAMP`; `status_updated_at TIMESTAMP` | Many-to-one to customer, store, and address; one-to-many to order items. Customer, store, address, status, total, and simulation-cancellation fields are required. `status` uses JPA's default ordinal enum mapping. |
| `OrderItem` / `order_items` | `id BIGINT` PK; `order_id BIGINT` FK; product reference `BIGINT` FK; `product_name VARCHAR`; `quantity INTEGER`; `unit_price DOUBLE` | Many-to-one to order and product; both foreign keys and `product_name` are required. `product_name` and `unit_price` are order-time snapshots for history. |
| `RefreshToken` / `refresh_token` | `id BIGINT` PK; `token_id VARCHAR`; `user_id BIGINT` FK; `token_hash VARCHAR`; `expires_at TIMESTAMP`; `revoked BOOLEAN`; `created_at TIMESTAMP` | Many-to-one to user; `token_id`, `user_id`, `token_hash`, `expires_at`, and `created_at` are required, and `token_id` is unique. The raw refresh token is sent in an HttpOnly cookie; its hash is stored. |

There is no payment entity/table or payment status in V1.

## Explicitly out of scope

No payment processing, payment state machine, real packer/rider pool, staff onboarding, worker punch-in, picking/packing actions, delivery confirmation, store-manager APIs, OAuth2, Redis, Elasticsearch, Nginx, CI/load testing, or production hosting workflow is included.
