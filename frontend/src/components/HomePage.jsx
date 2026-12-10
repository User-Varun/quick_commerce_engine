import { useEffect, useMemo, useRef, useState } from "react";
import { Client } from "@stomp/stompjs";
import {
  MapPin,
  ClipboardList,
  LogOut,
  Minus,
  Plus,
  Search,
  ShoppingBasket,
  ShoppingCart,
  Trash2,
  UserRound,
  X,
} from "lucide-react";
import { api } from "../api.js";

const currency = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  maximumFractionDigits: 0,
});

const categoryImages = {
  bakery: "🍞",
  dairy: "🥛",
  fruits: "🍎",
  vegetables: "🥬",
};

function getCategoryImage(category) {
  return categoryImages[category?.toLowerCase()] || "🛍️";
}

export default function HomePage({ user, onLogout }) {
  const [query, setQuery] = useState("");
  const [profile, setProfile] = useState(null);
  const [products, setProducts] = useState([]);
  const [cart, setCart] = useState([]);
  const [loading, setLoading] = useState(true);
  const [contentView, setContentView] = useState("store");
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const [orders, setOrders] = useState([]);
  const [loadingOrders, setLoadingOrders] = useState(false);
  const [ordersError, setOrdersError] = useState("");
  const [ordersLive, setOrdersLive] = useState(false);
  const ordersRef = useRef([]);
  const ordersRequestRef = useRef(null);
  const [addressForm, setAddressForm] = useState({ lat: "", lng: "" });
  const [busyProduct, setBusyProduct] = useState(null);
  const [busyAddress, setBusyAddress] = useState(false);
  const [savingAddress, setSavingAddress] = useState(false);
  const [placingOrder, setPlacingOrder] = useState(false);
  const [placedOrder, setPlacedOrder] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    if (!error && !notice) return undefined;
    const timeout = window.setTimeout(() => {
      setError("");
      setNotice("");
    }, 5000);
    return () => window.clearTimeout(timeout);
  }, [error, notice]);

  async function loadData(showLoading = false) {
    if (showLoading) setLoading(true);
    setError("");

    try {
      const [customerProfile, customerCart] = await Promise.all([
        api.getCustomerProfile(),
        api.getCart(),
      ]);
      setProfile(customerProfile);
      setCart(customerCart);
      setProducts(
        customerProfile.defaultAddress ? await api.getNearbyProducts() : [],
      );
      return true;
    } catch (requestError) {
      setError(requestError.message || "Unable to load your customer data.");
      return false;
    } finally {
      if (showLoading) setLoading(false);
    }
  }

  async function cancelOrder(orderId) {
    setError("");
    setNotice("");
    try {
      const update = await api.cancelOrder(orderId);
      setOrders((currentOrders) => currentOrders.map((order) =>
        order.orderId === update.orderId
          ? { ...order, status: update.status, statusUpdatedAt: update.updatedAt }
          : order,
      ));
      setNotice(`Order #${orderId} cancelled.`);
    } catch (requestError) {
      setError(requestError.message || "Could not cancel this order.");
    }
  }

  async function loadOrders({ showLoading = false } = {}) {
    if (ordersRequestRef.current) return ordersRequestRef.current;

    const showInitialLoading = showLoading && ordersRef.current.length === 0;
    if (showInitialLoading) setLoadingOrders(true);
    setOrdersError("");
    const request = (async () => {
      try {
        const customerOrders = await api.getOrders();
        if (!Array.isArray(customerOrders)) {
          throw new Error("The server returned an invalid order history.");
        }
        setOrders((currentOrders) => {
          const currentById = new Map(currentOrders.map((order) => [order.orderId, order]));
          return customerOrders.map((order) => {
            const current = currentById.get(order.orderId);
            if (!current) return order;
            const currentTimestamp = Date.parse(current.statusUpdatedAt || current.createdAt);
            const responseTimestamp = Date.parse(order.statusUpdatedAt || order.createdAt);
            return currentTimestamp > responseTimestamp
              ? {
                  ...order,
                  status: current.status,
                  statusUpdatedAt: current.statusUpdatedAt,
                  updatedAt: current.updatedAt,
                }
              : order;
          });
        });
      } catch (requestError) {
        setOrdersError(requestError.message || "Unable to load your order history.");
      } finally {
        if (showInitialLoading) setLoadingOrders(false);
      }
    })();

    ordersRequestRef.current = request;
    try {
      await request;
    } finally {
      ordersRequestRef.current = null;
    }
  }

  useEffect(() => {
    loadData(true);
  }, []);

  useEffect(() => {
    ordersRef.current = orders;
  }, [orders]);

  useEffect(() => {
    if (contentView !== "orders") return undefined;

    loadOrders({ showLoading: true });
    const client = new Client({
      brokerURL: import.meta.env.VITE_WS_URL || "ws://localhost:8080/ws",
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      beforeConnect: async () => {
        const token = await api.getFreshAccessToken();
        client.connectHeaders = { Authorization: `Bearer ${token}` };
      },
      onConnect: () => {
        setOrdersLive(true);
        loadOrders();
        client.subscribe("/user/queue/orders", (message) => {
          try {
            const update = JSON.parse(message.body);
            if (!ordersRef.current.some((order) => order.orderId === update.orderId)) {
              loadOrders();
              return;
            }
            setOrders((currentOrders) => currentOrders.map((order) =>
              order.orderId === update.orderId
                ? { ...order, status: update.status, statusUpdatedAt: update.updatedAt }
                : order,
            ));
          } catch {
            setOrdersError("Received an invalid live order update.");
          }
        });
      },
      onDisconnect: () => setOrdersLive(false),
      onWebSocketClose: () => setOrdersLive(false),
      onStompError: () => setOrdersLive(false),
    });

    client.activate();
    return () => {
      setOrdersLive(false);
      void client.deactivate();
    };
  }, [contentView]);

  const filteredProducts = useMemo(() => {
    const search = query.trim().toLowerCase();
    if (!search) return products;
    return products.filter((product) =>
      `${product.name} ${product.category}`.toLowerCase().includes(search),
    );
  }, [products, query]);

  const cartQuantities = useMemo(
    () => new Map(cart.map((item) => [item.productId, item.quantity])),
    [cart],
  );
  const cartCount = cart.reduce((total, item) => total + item.quantity, 0);
  const cartTotal = cart.reduce((total, item) => total + item.price * item.quantity, 0);
  const addresses = profile?.addresses || [];
  const defaultAddress = profile?.defaultAddress;

  async function addProduct(productId) {
    setBusyProduct(productId);
    setError("");
    setNotice("");
    try {
      await api.addToCart(productId);
      setCart(await api.getCart());
      setNotice("Cart updated.");
    } catch (requestError) {
      setError(requestError.message || "Could not add this product to your cart.");
    } finally {
      setBusyProduct(null);
    }
  }

  async function changeQuantity(productId, quantity) {
    setBusyProduct(productId);
    setError("");
    setNotice("");
    try {
      await api.setCartQuantity(productId, quantity);
      setCart(await api.getCart());
    } catch (requestError) {
      setError(requestError.message || "Could not update your cart.");
    } finally {
      setBusyProduct(null);
    }
  }

  async function saveAddress(event) {
    event.preventDefault();
    const lat = Number(addressForm.lat);
    const lng = Number(addressForm.lng);
    if (!Number.isFinite(lat) || lat < -90 || lat > 90 ||
        !Number.isFinite(lng) || lng < -180 || lng > 180) {
      setError("Enter a valid latitude and longitude.");
      return;
    }

    setSavingAddress(true);
    setError("");
    setNotice("");
    try {
      await api.addAddress(lat, lng);
      if (await loadData()) {
        setAddressForm({ lat: "", lng: "" });
        setNotice("Address saved.");
      }
    } catch (requestError) {
      setError(requestError.message || "Could not save your address.");
    } finally {
      setSavingAddress(false);
    }
  }

  async function selectDefaultAddress(addressId) {
    setBusyAddress(true);
    setError("");
    setNotice("");
    try {
      await api.setDefaultAddress(addressId);
      if (await loadData()) setNotice("Default delivery address updated.");
    } catch (requestError) {
      setError(requestError.message || "Could not update the delivery address.");
    } finally {
      setBusyAddress(false);
    }
  }

  async function deleteAddress(addressId) {
    if (!window.confirm("Delete this saved address?")) return;

    setBusyAddress(true);
    setError("");
    setNotice("");
    try {
      await api.deleteAddress(addressId);
      if (await loadData()) setNotice("Address deleted.");
    } catch (requestError) {
      setError(requestError.message || "Could not delete the address.");
    } finally {
      setBusyAddress(false);
    }
  }

  async function placeOrder() {
    if (!defaultAddress) {
      setError("Add a default delivery address before placing your order.");
      return;
    }
    if (!cart.length) {
      setError("Your cart is empty.");
      return;
    }

    const darkStoreId = products[0]?.darkStoreId;
    if (!darkStoreId) {
      setError("Could not determine the nearest dark store.");
      return;
    }

    setPlacingOrder(true);
    setError("");
    setNotice("");
    setPlacedOrder(null);
    try {
      const response = await api.placeOrder(
        cart.map((item) => ({
          productId: item.productId,
          quantity: item.quantity,
          unitPrice: item.price,
        })),
        darkStoreId,
        defaultAddress.id,
      );
      setPlacedOrder(response);
      setCart([]);
      setNotice(`Order #${response.orderId} placed successfully.`);
      await loadData();
      if (contentView === "orders") await loadOrders();
    } catch (requestError) {
      setError(requestError.message || "Could not place your order.");
    } finally {
      setPlacingOrder(false);
    }
  }

  return (
    <main className="home-page">
      <header className="home-header">
        <a
          className="home-brand"
          href="/"
          aria-label="QuickCart home"
          onClick={(event) => {
            event.preventDefault();
            setContentView("store");
            setProfileMenuOpen(false);
          }}
        >
          <span className="home-brand-mark"><ShoppingBasket size={25} /></span>
          <span>quickcart</span>
        </a>

        <button
          className="delivery-location"
          type="button"
          onClick={() => setContentView("profile")}
        >
          <MapPin size={22} aria-hidden="true" />
          <span>
            <small>Delivering to</small>
            <strong>
              {defaultAddress
                ? `${defaultAddress.latitude.toFixed(4)}, ${defaultAddress.longitude.toFixed(4)}`
                : "Add an address"}
            </strong>
          </span>
        </button>

        <label className="home-search">
          <Search size={22} aria-hidden="true" />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search nearby products"
            aria-label="Search nearby products"
          />
          {query && (
            <button type="button" onClick={() => setQuery("")} aria-label="Clear search">
              <X size={18} />
            </button>
          )}
        </label>

        <div className="home-header-actions">
          <div className="home-profile">
            <button
              className={`home-profile-button ${profileMenuOpen ? "selected" : ""}`}
              type="button"
              onClick={() => setProfileMenuOpen((isOpen) => !isOpen)}
              aria-haspopup="menu"
              aria-expanded={profileMenuOpen}
              aria-label="Open account menu"
            >
              <UserRound size={21} />
            </button>
            {profileMenuOpen && (
              <div className="home-profile-menu" role="menu">
                <button
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setContentView("profile");
                    setProfileMenuOpen(false);
                  }}
                >
                  <UserRound size={17} />
                  Profile
                </button>
                <button
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setContentView("orders");
                    setProfileMenuOpen(false);
                  }}
                >
                  <ClipboardList size={17} />
                  Orders
                </button>
                <button
                  type="button"
                  role="menuitem"
                  className="home-profile-signout"
                  onClick={() => {
                    setProfileMenuOpen(false);
                    onLogout();
                  }}
                >
                  <LogOut size={17} />
                  Sign out
                </button>
              </div>
            )}
          </div>
          <button
            className={`home-cart-button ${contentView === "cart" ? "selected" : ""}`}
            type="button"
            onClick={() => setContentView(contentView === "cart" ? "store" : "cart")}
            aria-pressed={contentView === "cart"}
            aria-label={`Show cart, ${cartCount} items`}
          >
            <ShoppingCart size={21} />
            <span>Cart</span>
            <b>{cartCount}</b>
          </button>
        </div>
      </header>

      <section className="home-content-area">
        {(error || notice) && (
          <div className={error ? "home-feedback form-error" : "home-feedback home-notice"} role="status">
            {error || notice}
          </div>
        )}

        {placedOrder && contentView === "cart" && (
          <div className="placed-order-card">
            <strong>Order #{placedOrder.orderId} confirmed</strong>
            <span>
              Status: {placedOrder.status} | Total: {currency.format(placedOrder.totalAmount)}
            </span>
          </div>
        )}

        {contentView === "profile" ? (
          <section className="account-content">
            <div className="account-heading">
              <span className="account-icon"><UserRound size={23} /></span>
              <div>
                <p className="home-eyebrow">YOUR ACCOUNT</p>
                <h1>{profile?.username || user.username}</h1>
                <p className="inventory-subtitle">{profile?.email || user.email}</p>
              </div>
              <button type="button" className="account-signout" onClick={onLogout}>Sign out</button>
            </div>

            <div className="address-heading">
              <div>
                <h2>Saved addresses</h2>
                <p className="inventory-subtitle">Choose where your order should be delivered.</p>
              </div>
              <span className="inventory-count">{addresses.length} / 3 addresses</span>
            </div>

            {loading ? (
              <div className="nearby-empty-state" role="status">Loading your saved addresses...</div>
            ) : (
              <>
                {addresses.length > 0 ? (
                  <div className="saved-address-grid">
                    {addresses.map((savedAddress, index) => (
                      <article
                        className={`saved-address-card ${savedAddress.isDefault ? "is-default" : ""}`}
                        key={savedAddress.id}
                      >
                        <div className="saved-address-icon"><MapPin size={20} /></div>
                        <div className="saved-address-details">
                          <strong>Saved address {index + 1}</strong>
                          <span>
                            {savedAddress.latitude.toFixed(5)}, {savedAddress.longitude.toFixed(5)}
                          </span>
                        </div>
                        <div className="saved-address-actions">
                          {savedAddress.isDefault ? (
                            <span className="default-address-badge">Default</span>
                          ) : (
                            <button
                              type="button"
                              className="address-select-button"
                              disabled={busyAddress}
                              onClick={() => selectDefaultAddress(savedAddress.id)}
                            >
                              {busyAddress ? "Updating..." : "Deliver here"}
                            </button>
                          )}
                          <button
                            type="button"
                            className="address-delete-button"
                            disabled={busyAddress}
                            onClick={() => deleteAddress(savedAddress.id)}
                            aria-label={`Delete saved address ${index + 1}`}
                            title="Delete address"
                          >
                            <Trash2 size={16} />
                          </button>
                        </div>
                      </article>
                    ))}
                  </div>
                ) : (
                  <div className="nearby-empty-state">
                    <MapPin size={30} />
                    <strong>No saved addresses yet</strong>
                    <p>Add a delivery location to see nearby store inventory.</p>
                  </div>
                )}

                {addresses.length < 3 && (
                  <form className="add-address-form" onSubmit={saveAddress}>
                    <div className="address-heading">
                      <div>
                        <h2>Add another address</h2>
                        <p className="inventory-subtitle">You can save up to 3 delivery locations.</p>
                      </div>
                      <Plus size={22} />
                    </div>
                    <div className="address-inputs">
                      <label>
                        Latitude
                        <input
                          type="number"
                          step="any"
                          min="-90"
                          max="90"
                          required
                          value={addressForm.lat}
                          onChange={(event) => setAddressForm({ ...addressForm, lat: event.target.value })}
                        />
                      </label>
                      <label>
                        Longitude
                        <input
                          type="number"
                          step="any"
                          min="-180"
                          max="180"
                          required
                          value={addressForm.lng}
                          onChange={(event) => setAddressForm({ ...addressForm, lng: event.target.value })}
                        />
                      </label>
                      <button className="button primary" type="submit" disabled={savingAddress}>
                        {savingAddress ? "Saving..." : "Save address"}
                      </button>
                    </div>
                  </form>
                )}
              </>
            )}
          </section>
        ) : contentView === "orders" ? (
          <section className="cart-content">
            <div className="cart-content-heading">
              <div>
                <p className="home-eyebrow">YOUR ACCOUNT</p>
                <h1>Orders</h1>
                <p className="inventory-subtitle">
                  Simulated fulfillment · {ordersLive ? "Live updates connected" : "Connecting to live updates…"}
                </p>
              </div>
              <ClipboardList size={30} />
            </div>
            {loadingOrders && orders.length === 0 ? (
              <div className="nearby-empty-state" role="status">Loading your orders...</div>
            ) : orders.length ? (
              <>
                {ordersError && (
                  <p className="form-error orders-refresh-error" role="status">
                    Could not refresh order history: {ordersError}
                  </p>
                )}
                <div className="order-history-list">
                  {orders.map((order) => (
                    <article className="order-history-card" key={order.orderId}>
                      <div className="order-history-heading">
                        <strong>Order #{order.orderId}</strong>
                        <span>{order.status}</span>
                      </div>
                      <small>{new Date(order.createdAt).toLocaleString()}</small>
                      <ul>
                        {order.orderItems.map((item, itemIndex) => (
                          <li key={`${item.productId}-${itemIndex}`}>
                            <span>{item.productName} × {item.quantity}</span>
                            <strong>{currency.format(item.unitPrice * item.quantity)}</strong>
                          </li>
                        ))}
                      </ul>
                      <div className="order-history-total">
                        <span>Total</span>
                        <strong>{currency.format(order.totalAmount)}</strong>
                      </div>
                      {order.status === "PLACED" && (
                        <button
                          type="button"
                          className="order-cancel-button"
                          onClick={() => cancelOrder(order.orderId)}
                        >
                          Cancel order
                        </button>
                      )}
                    </article>
                  ))}
                </div>
              </>
            ) : ordersError ? (
              <div className="nearby-empty-state">
                <strong>Could not load your orders</strong>
                <p>{ordersError}</p>
                <button
                  type="button"
                  className="button primary"
                  onClick={() => loadOrders({ showLoading: true })}
                >
                  Try again
                </button>
              </div>
            ) : (
              <div className="nearby-empty-state">
                <ClipboardList size={30} />
                <strong>No orders to show yet</strong>
                <p>Your completed checkouts will appear here.</p>
                <button type="button" className="button primary" onClick={() => setContentView("store")}>
                  Browse products
                </button>
              </div>
            )}
          </section>
        ) : contentView === "cart" ? (
          <section className="cart-content">
            <div className="cart-content-heading">
              <div>
                <p className="home-eyebrow">YOUR ORDER</p>
                <h1>Shopping cart</h1>
                <p className="inventory-subtitle">{cartCount} items in your cart</p>
              </div>
              <ShoppingCart size={30} />
            </div>
            {loading ? (
              <div className="nearby-empty-state" role="status">Loading your cart...</div>
            ) : cart.length ? (
              <div className="full-cart">
                <div className="full-cart-items">
                  {cart.map((item) => (
                    <article className="full-cart-item" key={item.itemId}>
                      <span className={`cart-item-image category-${item.category.toLowerCase()}`}>
                        {getCategoryImage(item.category)}
                      </span>
                      <div className="full-cart-product">
                        <p>{item.category}</p>
                        <h2>{item.name}</h2>
                        <span>{currency.format(item.price)} each</span>
                      </div>
                      <span className="cart-quantity">
                        <button
                          type="button"
                          disabled={busyProduct === item.productId}
                          onClick={() => changeQuantity(item.productId, item.quantity - 1)}
                          aria-label={`Remove one ${item.name}`}
                        >
                          <Minus size={16} />
                        </button>
                        <b>{item.quantity}</b>
                        <button
                          type="button"
                          disabled={busyProduct === item.productId}
                          onClick={() => changeQuantity(item.productId, item.quantity + 1)}
                          aria-label={`Add one ${item.name}`}
                        >
                          <Plus size={16} />
                        </button>
                      </span>
                      <strong className="full-cart-line-total">
                        {currency.format(item.price * item.quantity)}
                      </strong>
                    </article>
                  ))}
                </div>
                <div className="full-cart-summary">
                  <span>Subtotal</span>
                  <strong>{currency.format(cartTotal)}</strong>
                  <small>Delivery and taxes are calculated at checkout.</small>
                  <button
                    type="button"
                    className="button primary place-order-button"
                    disabled={placingOrder || !defaultAddress}
                    onClick={placeOrder}
                  >
                    {placingOrder ? "Placing order..." : "Place order"}
                  </button>
                </div>
              </div>
            ) : (
              <div className="nearby-empty-state">
                <ShoppingCart size={30} />
                <strong>Your cart is empty</strong>
                <p>Browse nearby products and add something you need.</p>
                <button type="button" className="button primary" onClick={() => setContentView("store")}>
                  Browse products
                </button>
              </div>
            )}
          </section>
        ) : (
          <section className="nearby-inventory">
            <div className="inventory-heading">
              <div>
                <p className="home-eyebrow">NEARBY DARKSTORE</p>
                <h1>Available near you</h1>
                <p className="inventory-subtitle">
                  {defaultAddress
                    ? "Products currently available at the nearest store."
                    : "Add or select a delivery address to see nearby products."}
                </p>
              </div>
              <span className="inventory-count">{products.length} items</span>
            </div>

            {loading ? (
              <div className="nearby-empty-state" role="status">Loading nearby inventory...</div>
            ) : !defaultAddress ? (
              <div className="nearby-empty-state">
                <MapPin size={30} />
                <strong>Choose a delivery address</strong>
                <p>Open your profile to select or add a saved address.</p>
                <button type="button" className="button primary" onClick={() => setContentView("profile")}>
                  View addresses
                </button>
              </div>
            ) : filteredProducts.length ? (
              <div className="nearby-product-grid">
                {filteredProducts.map((product) => {
                  const quantity = cartQuantities.get(product.productId) || 0;
                  const available = product.availableQuantity > 0;
                  return (
                    <article className="nearby-product-card" key={product.productId}>
                      <div className={`nearby-product-image category-${product.category.toLowerCase()}`}>
                        <span aria-hidden="true">{getCategoryImage(product.category)}</span>
                        <small>{available ? `${product.availableQuantity} available` : "Out of stock"}</small>
                      </div>
                      <div className="nearby-product-details">
                        <p>{product.category}</p>
                        <h2>{product.name}</h2>
                        <div className="nearby-product-footer">
                          <span><strong>{currency.format(product.price)}</strong></span>
                          <button
                            type="button"
                            disabled={!available || busyProduct === product.productId}
                            onClick={() => addProduct(product.productId)}
                            aria-label={`Add ${product.name} to cart`}
                          >
                            <Plus size={19} />
                            {busyProduct === product.productId
                              ? "Adding..."
                              : quantity
                                ? `Add (${quantity})`
                                : "Add"}
                          </button>
                        </div>
                      </div>
                    </article>
                  );
                })}
              </div>
            ) : (
              <div className="nearby-empty-state">
                <Search size={30} />
                <strong>{products.length ? "No matching products" : "No products available"}</strong>
                <p>{products.length ? "Try searching for another item." : "The nearest store has no inventory yet."}</p>
              </div>
            )}
          </section>
        )}
      </section>
    </main>
  );
}
