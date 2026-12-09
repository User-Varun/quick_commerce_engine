const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api"
).replace(/\/+$/, "");

const TOKEN_KEY = "quickcart.accessToken";
const USER_KEY = "quickcart.user";

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

async function request(path, { method = "GET", body, authenticated = false } = {}) {
  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers: {
        Accept: "application/json",
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        ...(authenticated
          ? { Authorization: `Bearer ${localStorage.getItem(TOKEN_KEY) || ""}` }
          : {}),
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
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
      // Some endpoints return plain text messages.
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

function post(path, body) {
  return request(path, { method: "POST", body });
}

export const api = {
  async register({ username, email, password }) {
    return post("/auth/register", {
      name: username,
      email,
      password,
    });
  },

  async login(email, password) {
    const result = await post("/auth/login", { email, password });
    if (
      typeof result?.username !== "string" ||
      typeof result?.email !== "string" ||
      typeof result?.token !== "string" ||
      !result.token
    ) {
      throw new ApiError("The server returned an invalid login response.");
    }

    localStorage.setItem(TOKEN_KEY, result.token);
    return {
      username: result.username,
      email: result.email,
      token: result.token,
    };
  },

  getCustomerProfile() {
    return request("/customer/profile", { authenticated: true });
  },

  getNearbyProducts() {
    return request("/customer/products", { authenticated: true });
  },

  getCart() {
    return request("/customer/cart", { authenticated: true });
  },

  addToCart(productId, quantity = 1) {
    return request("/customer/add-to-cart", {
      method: "POST",
      body: { productId, quantity },
      authenticated: true,
    });
  },

  setCartQuantity(productId, quantity) {
    return request(`/customer/cart/${productId}`, {
      method: "PUT",
      body: { quantity },
      authenticated: true,
    });
  },

  addAddress(lat, lng) {
    return request("/customer/add-address", {
      method: "POST",
      body: { lat, lng, isDefault: false },
      authenticated: true,
    });
  },

  setDefaultAddress(addressId) {
    return request(`/customer/addresses/${addressId}/default`, {
      method: "PUT",
      authenticated: true,
    });
  },

  deleteAddress(addressId) {
    return request(`/customer/addresses/${addressId}`, {
      method: "DELETE",
      authenticated: true,
    });
  },

  placeOrder(orderItems, darkStoreId, addressId) {
    return request("/orders", {
      method: "PUT",
      body: {
        orderItems,
        darkStoreId,
        addressId,
      },
      authenticated: true,
    });
  },

  getOrders() {
    return request("/orders", { authenticated: true });
  },

  logout() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },

  isAuthenticated() {
    return Boolean(localStorage.getItem(TOKEN_KEY));
  },
};

export function getSavedUser() {
  try {
    const user = JSON.parse(localStorage.getItem(USER_KEY) || "null");
    return user && typeof user.username === "string" && typeof user.email === "string"
      ? user
      : null;
  } catch {
    return null;
  }
}

export function saveUser({ username, email }) {
  localStorage.setItem(USER_KEY, JSON.stringify({ username, email }));
}
