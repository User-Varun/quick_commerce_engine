import { useCallback, useEffect, useMemo, useState } from "react";
import {
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowUpRight,
  Check,
  ChevronDown,
  CircleUserRound,
  Clock3,
  Leaf,
  LockKeyhole,
  LogOut,
  MapPin,
  Minus,
  Plus,
  Search,
  ShoppingBasket,
  ShoppingCart,
  Sparkles,
  UserRound,
  X,
} from "lucide-react";
import {
  api,
  getSavedCart,
  getSavedProfile,
  saveCart,
  saveProfile,
} from "./api.js";

const money = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  maximumFractionDigits: 2,
});

const categories = [
  { name: "All items", emoji: "✳", color: "mint" },
  { name: "Fruits", emoji: "🍊", color: "peach" },
  { name: "Vegetables", emoji: "🥬", color: "green" },
  { name: "Dairy", emoji: "🥛", color: "lavender" },
  { name: "Bakery", emoji: "🥐", color: "yellow" },
  { name: "Snacks", emoji: "🍿", color: "pink" },
];

const artByCategory = {
  fruit: "🍊",
  fruits: "🍐",
  vegetable: "🥬",
  vegetables: "🥑",
  dairy: "🥛",
  bakery: "🥖",
  snacks: "🥨",
  beverages: "🧃",
  household: "🧺",
};

function productArt(category) {
  const key = String(category || "").toLowerCase();
  return artByCategory[key] || "🛍️";
}

function App() {
  const [authenticated, setAuthenticated] = useState(api.isAuthenticated());
  const [screen, setScreen] = useState("home");
  const [products, setProducts] = useState([]);
  const [orders, setOrders] = useState([]);
  const [checkingOut, setCheckingOut] = useState(false);
  const [payingOrderId, setPayingOrderId] = useState(null);
  const [cart, setCart] = useState(getSavedCart());
  const [profile, setProfile] = useState(getSavedProfile());
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState("All items");
  const [loadingProducts, setLoadingProducts] = useState(false);
  const [notice, setNotice] = useState(null);
  const [productMessage, setProductMessage] = useState("");
  const [pendingAdds, setPendingAdds] = useState(() => new Set());

  const notify = useCallback((message, tone = "success") => {
    setNotice({ message, tone });
    window.clearTimeout(notify.timeout);
    notify.timeout = window.setTimeout(() => setNotice(null), 4200);
  }, []);

  const updateCart = useCallback((update) => {
    setCart((currentCart) => {
      const nextCart = typeof update === "function" ? update(currentCart) : update;
      saveCart(nextCart);
      return nextCart;
    });
  }, []);

  const loadProducts = useCallback(async () => {
    setLoadingProducts(true);
    setProductMessage("");
    try {
      setProducts(await api.products());
    } catch (error) {
      setProductMessage(
        `${error.message} The customer product-list endpoint is not available yet.`,
      );
    } finally {
      setLoadingProducts(false);
    }
  }, []);

  const loadCustomerData = useCallback(async () => {
    const [remoteCart, remoteProfile] = await Promise.allSettled([
      api.cart(),
      api.profile(),
    ]);

    if (remoteCart.status === "fulfilled") updateCart(remoteCart.value);
    else if (getSavedCart().length) {
      notify("Showing your saved cart on this device; live cart is not available.", "info");
    }

    if (remoteProfile.status === "fulfilled" && remoteProfile.value) {
      const current = getSavedProfile();
      const user = remoteProfile.value.user || remoteProfile.value;
      const next = {
        ...current,
        name: user.name ?? user.username ?? current.name ?? "",
        email: user.email ?? current.email ?? "",
        latitude: user.latitude ?? current.latitude ?? "",
        longitude: user.longitude ?? current.longitude ?? "",
      };
      setProfile(next);
      saveProfile(next);
    }
  }, [notify, updateCart]);

  const loadOrders = useCallback(async () => {
    try {
      setOrders(await api.orders());
    } catch (error) {
      notify(`Could not load order history: ${error.message}`, "info");
    }
  }, [notify]);

  useEffect(() => {
    if (authenticated) loadProducts();
  }, [authenticated, loadProducts]);

  useEffect(() => {
    if (authenticated) loadCustomerData();
  }, [authenticated, loadCustomerData]);

  useEffect(() => {
    if (authenticated) loadOrders();
  }, [authenticated, loadOrders]);

  useEffect(() => {
    if (!authenticated || screen !== "orders") return undefined;
    const timer = window.setInterval(loadOrders, 5000);
    return () => window.clearInterval(timer);
  }, [authenticated, screen, loadOrders]);

  const cartCount = cart.reduce((total, item) => total + item.quantity, 0);
  const filteredProducts = useMemo(() => {
    const normalizedQuery = query.trim().toLowerCase();
    return products.filter((product) => {
      const matchesCategory =
        category === "All items" ||
        product.category.toLowerCase() === category.toLowerCase();
      const matchesSearch =
        !normalizedQuery ||
        `${product.name} ${product.category}`.toLowerCase().includes(normalizedQuery);
      return matchesCategory && matchesSearch && product.available;
    });
  }, [category, products, query]);

  const handleAdd = async (product) => {
    if (pendingAdds.has(product.id)) return;
    setPendingAdds((current) => new Set(current).add(product.id));
    try {
      await api.addToCart(product.id);

      // Update local cart only if backend succeeds
      updateCart((currentCart) => mergeCartItem(currentCart, product));

      notify(`${product.name} added to your cart.`);
    } catch (error) {
      notify(error.message || "Unable to add product to cart.", "error");
    } finally {
      setPendingAdds((current) => {
        const next = new Set(current);
        next.delete(product.id);
        return next;
      });
    }
  };

  const handleQuantity = async (item, change) => {
    const productId = item.productId ?? item.id;
    if (productId == null) {
      notify("This cart item cannot be synchronized with the server.", "error");
      return;
    }
    const nextQuantity = Math.max(0, item.quantity + change);
    try {
      await api.setCartQuantity(productId, nextQuantity);
    } catch (error) {
      notify(`Could not update cart: ${error.message}`, "error");
      return;
    }

    updateCart((currentCart) =>
      currentCart.flatMap((entry) => {
        if (!sameCartItem(entry, item)) return [entry];
        const quantity = entry.quantity + change;
        return quantity > 0 ? [{ ...entry, quantity }] : [];
      }),
    );
  };

  const handleLogout = () => {
    api.logout();
    setAuthenticated(false);
    setScreen("home");
    notify("You have been signed out.");
  };

  const handleCheckout = async () => {
    setCheckingOut(true);
    try {
      const keyName = "quickcart.checkoutIdempotencyKey";
      const key = sessionStorage.getItem(keyName) ||
        window.crypto?.randomUUID?.() ||
        `${Date.now()}-${Math.random()}`;
      sessionStorage.setItem(keyName, key);
      const order = await api.createOrder(key);
      sessionStorage.removeItem(keyName);
      updateCart([]);
      setScreen("orders");
      try {
        await api.payOrder(order.id, true);
      } catch (error) {
        await loadOrders();
        notify(`Order #${order.id} was placed, but payment is still pending: ${error.message}`, "info");
        return;
      }
      await loadOrders();
      notify(`Payment confirmed for order #${order.id}.`);
    } catch (error) {
      notify(`Checkout failed: ${error.message}`, "error");
    } finally {
      setCheckingOut(false);
    }
  };

  const handlePayOrder = async (orderId) => {
    setPayingOrderId(orderId);
    try {
      await api.payOrder(orderId, true);
      await loadOrders();
      notify(`Payment confirmed for order #${orderId}.`);
    } catch (error) {
      notify(`Payment failed: ${error.message}`, "error");
    } finally {
      setPayingOrderId(null);
    }
  };

  if (!authenticated) {
    return (
      <AuthScreen
        onAuthenticated={(user) => {
          setProfile(user);
          saveProfile(user);
          setAuthenticated(true);
        }}
        notify={notify}
      />
    );
  }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <a className="brand" href="#" onClick={() => setScreen("home")}>
          <span className="brand-mark"><ShoppingBasket size={22} strokeWidth={2.5} /></span>
          <span>quick<span className="brand-light">cart</span><small>GOOD THINGS, QUICKLY.</small></span>
        </a>

        <div className="sidebar-label">YOUR SPACE</div>
        <nav className="side-nav" aria-label="Main navigation">
          <button className={screen === "home" ? "nav-link active" : "nav-link"} onClick={() => setScreen("home")}>
            <ShoppingBasket size={18} /> Shop <ArrowRight className="nav-arrow" size={15} />
          </button>
          <button className={screen === "cart" ? "nav-link active" : "nav-link"} onClick={() => setScreen("cart")}>
            <ShoppingCart size={18} /> My cart
            {cartCount > 0 && <span className="nav-count">{cartCount}</span>}
          </button>
          <button className={screen === "orders" ? "nav-link active" : "nav-link"} onClick={() => setScreen("orders")}>
            <Clock3 size={18} /> Order history
          </button>
          <button className={screen === "profile" ? "nav-link active" : "nav-link"} onClick={() => setScreen("profile")}>
            <CircleUserRound size={18} /> My profile
          </button>
        </nav>

        <div className="sidebar-bottom">
          <div className="delivery-card">
            <span className="delivery-icon"><Clock3 size={18} /></span>
            <strong>At your door, soon.</strong>
            <p>Fresh picks, thoughtfully delivered.</p>
            <span className="delivery-time"><span /> Delivery in 15–30 min</span>
          </div>
          <div className="sidebar-account">
            <div className="avatar">{(profile.name || profile.email || "Q").slice(0, 1).toUpperCase()}</div>
            <div className="account-name"><strong>{profile.name || "Your account"}</strong><span>Customer account</span></div>
            <button className="icon-button logout-button" title="Sign out" onClick={handleLogout}><LogOut size={17} /></button>
          </div>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div className="location-pill"><MapPin size={16} /><span>Delivering to</span><strong>{profile.address || "Your location"}</strong><ChevronDown size={14} /></div>
          <button className="mobile-brand" onClick={() => setScreen("home")}><span className="brand-mark"><ShoppingBasket size={19} /></span> quickcart</button>
          <div className="top-actions">
            <button className="profile-shortcut" onClick={() => setScreen("profile")} aria-label="Open profile"><CircleUserRound size={22} /></button>
            <button className="cart-shortcut" onClick={() => setScreen("cart")}><ShoppingCart size={17} /><span>Cart</span><b>{cartCount}</b></button>
          </div>
        </header>

        {screen === "home" && (
          <HomeScreen
            products={filteredProducts}
            totalProducts={products.length}
            query={query}
            onQueryChange={setQuery}
            category={category}
            onCategoryChange={setCategory}
            loading={loadingProducts}
            message={productMessage}
            onReload={loadProducts}
            onAdd={handleAdd}
            pendingAdds={pendingAdds}
            cart={cart}
            onOpenCart={() => setScreen("cart")}
          />
        )}
        {screen === "cart" && <CartScreen cart={cart} checkingOut={checkingOut} onCheckout={handleCheckout} onQuantity={handleQuantity} onShop={() => setScreen("home")} />}
        {screen === "orders" && <OrdersScreen orders={orders} payingOrderId={payingOrderId} onPayOrder={handlePayOrder} onRefresh={loadOrders} onShop={() => setScreen("home")} />}
        {screen === "profile" && <ProfileScreen profile={profile} onSave={async (next) => {
          setProfile(next);
          saveProfile(next);
          if (next.latitude && next.longitude) {
            try {
              await api.addAddress(next);
              notify("Profile saved and delivery coordinates sent to your account.");
            } catch (error) {
              notify(`Profile saved on this device. Address sync failed: ${error.message}`, "info");
            }
          } else {
            notify("Profile saved on this device. Add map coordinates to sync your address.");
          }
        }} />}
      </main>
      {notice && <div className={`toast ${notice.tone}`} role="status"><span>{notice.tone === "success" ? <Check size={17} /> : <Sparkles size={17} />}</span>{notice.message}<button onClick={() => setNotice(null)} aria-label="Dismiss"><X size={15} /></button></div>}
    </div>
  );
}

function sameCartItem(left, right) {
  if (left.productId != null && right.productId != null) {
    return left.productId === right.productId;
  }
  if (left.cartItemId != null && right.cartItemId != null) {
    return left.cartItemId === right.cartItemId;
  }
  return left.id === right.id || left.name === right.name;
}

function mergeCartItem(cart, product) {
  const existing = cart.find(
    (item) =>
      item.productId === product.id ||
      item.id === product.id ||
      item.name === product.name,
  );
  if (existing) {
    return cart.map((item) =>
      sameCartItem(item, existing)
        ? { ...item, id: product.id, productId: product.id, quantity: item.quantity + 1 }
        : item,
    );
  }
  return [...cart, { ...product, productId: product.id, quantity: 1 }];
}

function AuthScreen({ onAuthenticated, notify }) {
  const [mode, setMode] = useState("login");
  const [form, setForm] = useState({ name: "", email: "", password: "" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  const changeMode = (nextMode) => {
    setMode(nextMode);
    setError("");
  };

  const submit = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      if (mode === "register") {
        await api.register(form.name.trim(), form.email.trim(), form.password);
        await api.login(form.email.trim(), form.password);
        onAuthenticated({ name: form.name.trim(), email: form.email.trim() });
        notify("Your QuickCart account is ready.");
      } else {
        await api.login(form.email.trim(), form.password);
        onAuthenticated({ ...getSavedProfile(), email: form.email.trim() });
        notify("Welcome back.");
      }
    } catch (submitError) {
      setError(submitError.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <section className="auth-visual">
        <a className="brand auth-brand" href="#"><span className="brand-mark"><ShoppingBasket size={22} strokeWidth={2.5} /></span><span>quick<span className="brand-light">cart</span><small>GOOD THINGS, QUICKLY.</small></span></a>
        <div className="auth-art">
          <div className="auth-orbit orbit-one" /><div className="auth-orbit orbit-two" />
          <div className="produce produce-one">🥑</div><div className="produce produce-two">🍊</div><div className="produce produce-three">🥬</div>
          <div className="produce produce-four">🍋</div><div className="produce produce-five">🍅</div>
          <div className="auth-art-label"><Leaf size={17} /> A little fresher, every day</div>
        </div>
        <div className="auth-visual-copy"><span>THE GOOD STUFF,</span><strong>right on time.</strong><p>Fresh finds and daily favorites, delivered before you know it.</p><div className="auth-dots"><i /><i /><i /></div></div>
      </section>
      <section className="auth-form-side">
        <div className="auth-form-wrap">
          <button className="mobile-back" onClick={() => changeMode(mode === "register" ? "login" : "register")}><ArrowLeft size={17} /> {mode === "register" ? "Sign in" : "Create account"}</button>
          <div className="auth-kicker"><span /> YOUR NEIGHBORHOOD, IN A BAG</div>
          <h1>{mode === "login" ? <>Welcome <span>back.</span></> : <>Make yourself <span>at home.</span></>}</h1>
          <p className="auth-subtitle">{mode === "login" ? "The good stuff is just a sign-in away." : "Create an account and let the good stuff come to you."}</p>
          <div className="auth-tabs"><button className={mode === "login" ? "selected" : ""} onClick={() => changeMode("login")}>Sign in</button><button className={mode === "register" ? "selected" : ""} onClick={() => changeMode("register")}>Create account</button></div>
          <form onSubmit={submit} className="auth-form">
            {mode === "register" && <label>Your name<div className="input-wrap"><UserRound size={18} /><input autoComplete="name" required maxLength={80} placeholder="What should we call you?" value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} /></div></label>}
            <label>Email address<div className="input-wrap"><span className="input-at">@</span><input type="email" autoComplete="email" required placeholder="you@example.com" value={form.email} onChange={(event) => setForm({ ...form, email: event.target.value })} /></div></label>
            <label>Password<div className="input-wrap"><LockKeyhole size={17} /><input type="password" autoComplete={mode === "login" ? "current-password" : "new-password"} required  placeholder="your password" value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} /></div></label>
            {error && <div className="form-error" role="alert">{error}</div>}
            <button className="button primary auth-submit" disabled={busy}>{busy ? "One moment…" : mode === "login" ? <>Sign in to QuickCart <ArrowRight size={17} /></> : <>Create my account <ArrowRight size={17} /></>}</button>
          </form>
          <div className="auth-assurance"><LockKeyhole size={14} /> Your details stay safe and secure</div>
          <p className="auth-terms">By continuing, you agree to our Terms of Service and Privacy Policy.</p>
        </div>
        <div className="auth-footer">© 2025 QuickCart <span>Made for everyday good things</span></div>
      </section>
    </div>
  );
}

function HomeScreen({ products, totalProducts, query, onQueryChange, category, onCategoryChange, loading, message, onReload, onAdd, pendingAdds, cart, onOpenCart }) {
  return (
    <div className="page-wrap">
      <section className="hero-banner">
        <div className="hero-copy"><div className="hero-eyebrow"><span /> FRESHNESS, ON THE WAY</div><h1>Your daily good,<br /><em>delivered.</em></h1><p>Little joys and kitchen essentials, picked fresh and at your door in no time.</p><button className="button hero-button" onClick={() => document.getElementById("shop-products")?.scrollIntoView({ behavior: "smooth" })}>Shop the good stuff <ArrowRight size={16} /></button></div>
        <div className="hero-decoration"><div className="hero-shape"><span className="hero-fruit fruit-a">🍐</span><span className="hero-fruit fruit-b">🍊</span><span className="hero-fruit fruit-c">🥬</span><span className="hero-sticker"><Sparkles size={17} /> PICKED<br />WITH CARE</span></div><div className="hero-caption">TODAY’S LITTLE PICK-ME-UP</div></div>
        <div className="hero-bottom-line"><span>GOOD THINGS, JUST AROUND THE CORNER</span><span>01 — FRESH PICKS</span></div>
      </section>

      <section className="value-row"><div><span className="value-icon green-icon"><Leaf size={18} /></span><span><strong>Fresh, always</strong><small>Picked with a little extra care</small></span></div><i /><div><span className="value-icon orange-icon"><Clock3 size={18} /></span><span><strong>Quick to your door</strong><small>Your time matters. We get it.</small></span></div><i /><div><span className="value-icon purple-icon"><Sparkles size={18} /></span><span><strong>All the good stuff</strong><small>Everyday favorites, all in one place</small></span></div></section>

      <section className="product-section" id="shop-products">
        <div className="section-heading"><div><div className="section-kicker">A FEW OF OUR FAVORITES</div><h2>Find your <em>everyday.</em></h2></div><button className="text-button" onClick={() => { onCategoryChange("All items"); onQueryChange(""); }}>See everything <ArrowUpRight size={16} /></button></div>
        <div className="catalog-tools"><div className="category-list">{categories.map((item) => <button key={item.name} className={`category-chip ${category === item.name ? "chosen" : ""}`} onClick={() => onCategoryChange(item.name)}><span className={item.color}>{item.emoji}</span>{item.name}</button>)}</div><label className="search-box"><Search size={17} /><input placeholder="Search anything good…" value={query} onChange={(event) => onQueryChange(event.target.value)} /><kbd>⌘ K</kbd></label></div>
        {message && <div className="backend-message" role="status"><div><Sparkles size={18} /><span><strong>Waiting on the product shelf</strong><small>{message}</small></span></div><button onClick={onReload}>Try again <ArrowRight size={15} /></button></div>}
        {loading ? <div className="empty-products"><span className="loader" /> Loading fresh picks…</div> : products.length > 0 ? <div className="product-grid">{products.map((product) => <ProductCard key={product.id} product={product} cart={cart} adding={pendingAdds.has(product.id)} onAdd={() => onAdd(product)} />)}</div> : <div className="empty-products"><div className="empty-emoji">{query ? "🔎" : "🧺"}</div><strong>{query ? "No matches just yet." : totalProducts ? "Nothing in this shelf right now." : "Your fresh picks are on their way."}</strong><p>{query ? "Try a different search or category." : "Once products are available from the backend, they’ll show up here."}</p><button className="text-button" onClick={() => { onCategoryChange("All items"); onQueryChange(""); }}>Browse all items <ArrowRight size={15} /></button></div>}
      </section>
      <footer className="page-footer"><span>© 2025 QUICKCART</span><span>GOOD THINGS, QUICKLY. <Leaf size={13} /></span></footer>
    </div>
  );
}

function ProductCard({ product, cart, adding, onAdd }) {
  const amount = cart.find(
    (item) =>
      item.productId === product.id ||
      item.id === product.id ||
      item.name === product.name,
  )?.quantity || 0;
  const categoryClass = String(product.category).toLowerCase().replace(/[^a-z]+/g, "-");
  return (
    <article className="product-card">
      <div className={`product-art art-${categoryClass}`}><span className="product-emoji">{productArt(product.category)}</span><span className="product-badge">FRESH PICK</span><button className="favorite-button" title="Favorite coming soon"><Sparkles size={15} /></button></div>
      <div className="product-details"><span className="product-category">{product.category}</span><h3>{product.name}</h3><div className="product-card-bottom"><div><strong>{money.format(product.price)}</strong><small> / each</small></div><button className={amount ? "add-button added" : "add-button"} onClick={onAdd} disabled={adding} aria-label={`Add ${product.name} to cart`}>{adding ? "Adding…" : amount ? <><Check size={15} /> {amount}</> : <><Plus size={16} /> Add</>}</button></div></div>
    </article>
  );
}

function CartScreen({ cart, checkingOut, onCheckout, onQuantity, onShop }) {
  const subtotal = cart.reduce((total, item) => total + item.price * item.quantity, 0);
  return (
    <div className="page-wrap inner-page">
      <div className="breadcrumb"><button onClick={onShop}>Shop</button><span>/</span><strong>My cart</strong></div>
      <div className="inner-heading"><div><div className="section-kicker">YOUR LITTLE HAUL</div><h1>Your <em>cart.</em></h1><p>{cart.length ? `${cart.reduce((sum, item) => sum + item.quantity, 0)} lovely thing${cart.reduce((sum, item) => sum + item.quantity, 0) === 1 ? "" : "s"} in here.` : "A little space for your everyday good."}</p></div><span className="inner-heading-icon"><ShoppingCart size={27} /></span></div>
      {cart.length ? <div className="cart-layout"><div className="cart-items">{cart.map((item) => <article className="cart-row" key={item.id}><div className="cart-art">{productArt(item.category)}</div><div className="cart-item-name"><span>{item.category}</span><strong>{item.name}</strong><small>{money.format(item.price)} / each</small></div><div className="quantity-control"><button aria-label={`Remove one ${item.name}`} onClick={() => onQuantity(item, -1)}><Minus size={14} /></button><strong>{item.quantity}</strong><button aria-label={`Add one ${item.name}`} onClick={() => onQuantity(item, 1)}><Plus size={14} /></button></div><strong className="line-total">{money.format(item.price * item.quantity)}</strong></article>)}</div><aside className="order-summary"><span className="section-kicker">THE LITTLE DETAILS</span><h2>Order summary</h2><div className="summary-line"><span>Subtotal</span><strong>{money.format(subtotal)}</strong></div><div className="summary-line"><span>Delivery</span><span className="free-delivery">Mock checkout</span></div><div className="summary-total"><span>Total</span><strong>{money.format(subtotal)}</strong></div><button className="button primary checkout-button" disabled={checkingOut} onClick={onCheckout}>{checkingOut ? "Placing order…" : <>Pay and place order <ArrowRight size={17} /></>}</button><div className="checkout-note"><LockKeyhole size={14} /> Mock payment · stock is reserved at checkout</div></aside></div> : <div className="cart-empty"><div className="empty-emoji">🧺</div><h2>Nothing in your cart. Yet.</h2><p>There’s always room for one more good thing.</p><button className="button primary" onClick={onShop}>Find your everyday <ArrowRight size={16} /></button></div>}
      <footer className="page-footer"><span>© 2025 QUICKCART</span><span>GOOD THINGS, QUICKLY. <Leaf size={13} /></span></footer>
    </div>
  );
}

function OrdersScreen({ orders, payingOrderId, onPayOrder, onRefresh, onShop }) {
  return (
    <div className="page-wrap inner-page">
      <div className="breadcrumb"><button onClick={onShop}>Shop</button><span>/</span><strong>Order history</strong></div>
      <div className="inner-heading"><div><div className="section-kicker">FROM CART TO YOUR DOOR</div><h1>Your <em>orders.</em></h1><p>Order updates refresh automatically while this page is open.</p></div><button className="button" onClick={onRefresh}>Refresh</button></div>
      {orders.length ? <div className="cart-items">{orders.map((order) => <article className="cart-row" key={order.id}><div className="cart-art"><ShoppingBasket size={22} /></div><div className="cart-item-name"><span>ORDER #{order.id} · PAYMENT {order.paymentStatus}</span><strong>{order.status.replaceAll("_", " ")}</strong><small>{order.items.map((item) => `${item.quantity} × ${item.name}`).join(", ")}</small>{order.paymentStatus === "PENDING" && <button className="text-button" disabled={payingOrderId === order.id} onClick={() => onPayOrder(order.id)}>{payingOrderId === order.id ? "Processing…" : "Retry mock payment"}</button>}</div><strong className="line-total">{money.format(order.totalAmount)}</strong></article>)}</div> : <div className="cart-empty"><div className="empty-emoji">🧾</div><h2>No orders just yet.</h2><p>Your first good thing is only a few taps away.</p><button className="button primary" onClick={onShop}>Browse products <ArrowRight size={16} /></button></div>}
      <footer className="page-footer"><span>ORDER STATUS</span><span>PLACED → PACKING → PACKED → OUT FOR DELIVERY → DELIVERED</span></footer>
    </div>
  );
}

function ProfileScreen({ profile, onSave }) {
  const [form, setForm] = useState({
    name: profile.name || "",
    email: profile.email || "",
    phone: profile.phone || "",
    address: profile.address || "",
    latitude: profile.latitude || "",
    longitude: profile.longitude || "",
  });

  useEffect(() => {
    setForm({
      name: profile.name || "",
      email: profile.email || "",
      phone: profile.phone || "",
      address: profile.address || "",
      latitude: profile.latitude || "",
      longitude: profile.longitude || "",
    });
  }, [profile]);

  const setField = (field) => (event) => setForm((current) => ({ ...current, [field]: event.target.value }));
  return (
    <div className="page-wrap inner-page">
      <div className="breadcrumb"><span>YOUR ACCOUNT</span><span>/</span><strong>Profile</strong></div>
      <div className="inner-heading"><div><div className="section-kicker">A LITTLE ABOUT YOU</div><h1>Your <em>profile.</em></h1><p>Keep your details close. Your next delivery will thank you.</p></div><span className="inner-heading-icon"><CircleUserRound size={28} /></span></div>
      <form className="profile-card" onSubmit={(event) => { event.preventDefault(); onSave(form); }}>
        <div className="profile-card-title"><div className="profile-avatar-large">{(form.name || "Q").slice(0, 1).toUpperCase()}</div><div><h2>Personal details</h2><p>Just the basics to make things feel like yours.</p></div></div>
        <div className="profile-fields"><label>Full name<input required maxLength={80} value={form.name} onChange={setField("name")} placeholder="Your name" /></label><label>Email address<input type="email" required value={form.email} onChange={setField("email")} placeholder="you@example.com" /></label><label>Phone number <span className="optional">OPTIONAL</span><input type="tel" value={form.phone} onChange={setField("phone")} placeholder="+91 00000 00000" /></label></div>
        <div className="profile-divider" />
        <div className="profile-card-title address-title"><span className="address-icon"><MapPin size={19} /></span><div><h2>Delivery address</h2><p>We use map coordinates to find your nearest store.</p></div></div>
        <label className="address-field">Address label<input value={form.address} onChange={setField("address")} placeholder="Home, office, or somewhere lovely" /></label>
        <div className="profile-fields coordinates"><label>Latitude<input type="number" step="any" min="-90" max="90" value={form.latitude} onChange={setField("latitude")} placeholder="e.g. 12.9716" /></label><label>Longitude<input type="number" step="any" min="-180" max="180" value={form.longitude} onChange={setField("longitude")} placeholder="e.g. 77.5946" /></label></div>
        <div className="profile-save-row"><span><LockKeyhole size={14} /> Saved to your device; address coordinates can sync to your account.</span><button className="button primary" type="submit">Save changes <Check size={16} /></button></div>
      </form>
      <footer className="page-footer"><span>© 2025 QUICKCART</span><span>GOOD THINGS, QUICKLY. <Leaf size={13} /></span></footer>
    </div>
  );
}

export default App;
