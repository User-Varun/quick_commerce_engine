const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api"
).replace(/\/+$/, "");

const TOKEN_KEY = "quickcart.accessToken";
const PROFILE_KEY = "quickcart.profile";
const CART_KEY = "quickcart.cart";

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

async function request(path, { method = "GET", body, authenticated = true, extraHeaders = {} } = {}) {
  const headers = { Accept: "application/json", ...extraHeaders };
  const token = localStorage.getItem(TOKEN_KEY);

  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (authenticated && token) headers.Authorization = `Bearer ${token}`;

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError("Could not reach the server. Check that the backend is running.");
  }

  const text = await response.text();
  let data = text;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = text;
    }
  }

  if (!response.ok) {
    const message =
      typeof data === "string"
        ? data
        : data?.message || data?.error || `Request failed (${response.status})`;
    throw new ApiError(message, response.status);
  }
  return data;
}

function collectionFrom(data, keys) {
  if (Array.isArray(data)) return data;
  for (const key of keys) {
    if (Array.isArray(data?.[key])) return data[key];
  }
  return [];
}

export function normalizeProduct(row) {
  const item = row?.product || row;
  return {
    id: item?.id ?? item?.productId ?? row?.productId,
    name: item?.name ?? item?.productName ?? row?.name ?? "Unnamed product",
    category: item?.category ?? row?.category ?? "Everyday",
    price: Number(item?.price ?? row?.price ?? 0),
    available:
      item?.active !== false &&
      row?.available !== false &&
      Number(row?.availableQuantity ?? (
        Number(row?.onHandQuantity ?? row?.quantity ?? 1) - Number(row?.reservedQuantity ?? 0)
      )) > 0,
    stock: row?.availableQuantity ?? row?.onHandQuantity ?? row?.quantity ?? null,
  };
}

function normalizeCartItem(row) {
  const product = normalizeProduct(row);
  const productId = product.id ?? row?.productId;
  const cartItemId = row?.itemId ?? row?.id;
  return {
    ...product,
    id: productId ?? cartItemId,
    productId,
    cartItemId,
    quantity: Math.max(1, Number(row?.quantity ?? row?.count ?? 1)),
  };
}

export function getSavedProfile() {
  try {
    return JSON.parse(localStorage.getItem(PROFILE_KEY) || "{}");
  } catch {
    return {};
  }
}

export function saveProfile(profile) {
  localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
}

export function getSavedCart() {
  try {
    const saved = JSON.parse(localStorage.getItem(CART_KEY) || "[]");
    return Array.isArray(saved) ? saved : [];
  } catch {
    return [];
  }
}

export function saveCart(cart) {
  localStorage.setItem(CART_KEY, JSON.stringify(cart));
}

export function getUserIdFromToken() {
  try {
    const token = localStorage.getItem(TOKEN_KEY);
    const payload = token?.split(".")[1];
    if (!payload) return null;
    const claims = JSON.parse(atob(payload.replace(/-/g, "+").replace(/_/g, "/")));
    return claims.userId ?? null;
  } catch {
    return null;
  }
}

export const api = {
  async login(email, password) {
    const result = await request("/auth/login", {
      method: "POST",
      body: { email, password },
      authenticated: false,
    });
    const token = result?.token ?? result?.accessToken;
    if (typeof token !== "string" || !token) {
      throw new ApiError("The server did not return an access token.");
    }
    localStorage.setItem(TOKEN_KEY, token);
  },

  async register(name, email, password) {
    return request("/auth/register", {
      method: "POST",
      body: { name, email, password },
      authenticated: false,
    });
  },

  async products() {
    const data = await request("/customer/products", );
    return collectionFrom(data, ["products", "items", "content"]).map(normalizeProduct);
  },

  async cart() {
    const data = await request("/customer/cart");
    return collectionFrom(data, ["items", "cartItems", "products"]).map(normalizeCartItem);
  },

  async profile() {
    const data = await request("/customer/profile");
    return data?.profile ?? data;
  },

  async addToCart(productId, quantity = 1) {
    return request("/customer/add-to-cart", {
      method: "POST",
      body: { productId: Number(productId), quantity },
    });
  },

  async setCartQuantity(productId, quantity) {
    return request(`/customer/cart/${productId}`, {
      method: "PUT",
      body: { quantity },
    });
  },

  async createOrder(idempotencyKey) {
    return request("/customer/orders", {
      method: "POST",
      extraHeaders: { "Idempotency-Key": idempotencyKey },
    });
  },

  async payOrder(orderId, success = true) {
    return request(`/customer/orders/${orderId}/payment`, {
      method: "POST",
      body: { success },
    });
  },

  async orders() {
    return request("/customer/orders");
  },

  async order(orderId) {
    return request(`/customer/orders/${orderId}`);
  },

  async addAddress({ latitude, longitude, isDefault = true }) {
    return request("/customer/add-address", {
      method: "POST",
      body: {
        lat: Number(latitude),
        lng: Number(longitude),
        isDefault,
      },
    });
  },

  logout() {
    localStorage.removeItem(TOKEN_KEY);
  },

  isAuthenticated() {
    return Boolean(localStorage.getItem(TOKEN_KEY));
  },
};
