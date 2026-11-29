# QuickCart customer app

React 19 customer storefront built with Vite. Start it with:

```sh
npm install
npm run dev
```

Set `VITE_API_BASE_URL` in `.env` to the backend API root (defaults to
`http://localhost:8080/api`). The current backend supports
`POST /auth/register`, `POST /auth/login`, `POST /customer/add-to-cart`, and
`POST /customer/add-address`.

The storefront also calls `GET /products`, `GET /customer/cart`, and
`GET /customer/profile` for catalog, cart, and profile hydration. Product
search filters the loaded catalog in the browser. Until those read endpoints
are implemented, the app clearly reports unavailable data and persists the
customer's cart/profile locally; adding items and syncing address coordinates
still uses the existing backend routes where possible.
