const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api"
).replace(/\/+$/, "");

const TOKEN_KEY = "quickcart.accessToken";
const USER_KEY = "quickcart.user";
let refreshRequest = null;

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

function parseResponseBody(text) {
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}

function getErrorMessage(data, status) {
  return typeof data === "string"
    ? data
    : data?.message || data?.error || `Request failed (${status})`;
}

async function refreshAccessToken() {
  if (!refreshRequest) {
    refreshRequest = (async () => {
      let response;
      try {
        response = await fetch(`${API_BASE_URL}/auth/refresh`, {
          method: "POST",
          credentials: "include",
          headers: { Accept: "application/json" },
        });
      } catch {
        throw new ApiError("Could not reach the server. Check that the backend is running.");
      }

      const data = parseResponseBody(await response.text());
      if (!response.ok) {
        throw new ApiError(getErrorMessage(data, response.status), response.status);
      }
      if (typeof data?.token !== "string" || !data.token) {
        throw new ApiError("The server returned an invalid refresh response.");
      }

      localStorage.setItem(TOKEN_KEY, data.token);
    })().finally(() => {
      refreshRequest = null;
    });
  }

  return refreshRequest;
}

async function refreshSession() {
  try {
    await refreshAccessToken();
  } catch (refreshError) {
    if (refreshError.status === 400 || refreshError.status === 401) {
      api.logout();
      window.dispatchEvent(new Event("quickcart:session-expired"));
      throw new ApiError("Your session expired. Please sign in again.", 401);
    }
    throw refreshError;
  }
}

async function request(
  path,
  {
    method = "GET",
    body,
    authenticated = false,
    retryUnauthorized = true,
  } = {},
) {
  const tokenUsed = authenticated ? localStorage.getItem(TOKEN_KEY) : null;
  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      credentials: "include",
      headers: {
        Accept: "application/json",
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        ...(authenticated
          ? { Authorization: `Bearer ${tokenUsed || ""}` }
          : {}),
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
  } catch {
    throw new ApiError("Could not reach the server. Check that the backend is running.");
  }

  if (response.status === 401 && authenticated && retryUnauthorized) {
    const currentToken = localStorage.getItem(TOKEN_KEY);
    if (!currentToken || currentToken === tokenUsed) {
      await refreshSession();
    }
    return request(path, { method, body, authenticated, retryUnauthorized: false });
  }

  const data = parseResponseBody(await response.text());
  if (!response.ok) {
    throw new ApiError(getErrorMessage(data, response.status), response.status);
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
      role: typeof result.role === "string" ? result.role : null,
      token: result.token,
    };
  },

  createDarkStore({ name, latitude, longitude, deliveryRadiusMeters }) {
    return request("/dark-stores", {
      method: "POST",
      body: { name, latitude, longitude, deliveryRadiusMeters },
      authenticated: true,
    });
  },

  getAdminDarkStores() {
    return request("/dark-stores", { authenticated: true });
  },

  getAdminProducts() {
    return request("/dark-stores/products", { authenticated: true });
  },

  addProductToDarkStore({ darkStoreId, name, quantity, price }) {
    return request("/dark-stores/add", {
      method: "POST",
      body: { darkStoreId, name, quantity, price },
      authenticated: true,
    });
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

  cancelOrder(orderId) {
    return request(`/orders/${orderId}/cancel`, {
      method: "POST",
      authenticated: true,
    });
  },

  async getFreshAccessToken() {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) throw new ApiError("You are not signed in.", 401);

    try {
      const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
      if (typeof payload.exp === "number" && payload.exp * 1000 <= Date.now() + 60_000) {
        await refreshSession();
        return localStorage.getItem(TOKEN_KEY);
      }
    } catch (error) {
      if (error instanceof ApiError) throw error;
      await refreshSession();
      return localStorage.getItem(TOKEN_KEY);
    }
    return token;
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
      ? { ...user, role: typeof user.role === "string" ? user.role : null }
      : null;
  } catch {
    return null;
  }
}

export function saveUser({ username, email, role }) {
  localStorage.setItem(USER_KEY, JSON.stringify({ username, email, role }));
}
