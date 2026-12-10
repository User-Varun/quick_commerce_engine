import { useEffect, useState } from "react";
import { LogOut, PackagePlus, RefreshCw, ShoppingBasket, Store } from "lucide-react";
import { api } from "../api.js";

export default function SystemAdminPage({ user, onLogout }) {
  const [storeForm, setStoreForm] = useState({
    name: "",
    latitude: "",
    longitude: "",
    deliveryRadiusMeters: "5000",
  });
  const [productForm, setProductForm] = useState({
    darkStoreId: "",
    name: "",
    quantity: "0",
    price: "",
  });
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [stores, setStores] = useState([]);
  const [products, setProducts] = useState([]);
  const [loadingOverview, setLoadingOverview] = useState(true);

  async function loadOverview() {
    setLoadingOverview(true);
    setError("");
    try {
      const [allStores, allProducts] = await Promise.all([
        api.getAdminDarkStores(),
        api.getAdminProducts(),
      ]);
      if (!Array.isArray(allStores) || !Array.isArray(allProducts)) {
        throw new Error("The server returned invalid store or product data.");
      }
      setStores(allStores);
      setProducts(allProducts);
    } catch (requestError) {
      setError(requestError.message || "Could not load stores and products.");
    } finally {
      setLoadingOverview(false);
    }
  }

  useEffect(() => {
    loadOverview();
  }, []);

  useEffect(() => {
    if (!error && !notice) return undefined;
    const timeout = window.setTimeout(() => {
      setError("");
      setNotice("");
    }, 5000);
    return () => window.clearTimeout(timeout);
  }, [error, notice]);

  async function createStore(event) {
    event.preventDefault();
    setBusy("store");
    setError("");
    setNotice("");

    try {
      const result = await api.createDarkStore({
        name: storeForm.name.trim(),
        latitude: Number(storeForm.latitude),
        longitude: Number(storeForm.longitude),
        deliveryRadiusMeters: Number(storeForm.deliveryRadiusMeters),
      });
      setProductForm((current) => ({
        ...current,
        darkStoreId: String(result.darkStoreId),
      }));
      setStoreForm({
        name: "",
        latitude: "",
        longitude: "",
        deliveryRadiusMeters: "5000",
      });
      await loadOverview();
      setNotice(`Dark store #${result.darkStoreId} created.`);
    } catch (requestError) {
      setError(requestError.message || "Could not create the dark store.");
    } finally {
      setBusy("");
    }
  }

  async function addProduct(event) {
    event.preventDefault();
    setBusy("product");
    setError("");
    setNotice("");

    try {
      const result = await api.addProductToDarkStore({
        darkStoreId: Number(productForm.darkStoreId),
        name: productForm.name.trim(),
        quantity: Number(productForm.quantity),
        price: Number(productForm.price),
      });
      setProductForm((current) => ({ ...current, name: "", quantity: "0", price: "" }));
      await loadOverview();
      setNotice(`Product "${result.name}" added to dark store #${result.darkstoreId}.`);
    } catch (requestError) {
      setError(requestError.message || "Could not add the product.");
    } finally {
      setBusy("");
    }
  }

  return (
    <main className="admin-page">
      <header className="admin-header">
        <div className="admin-brand">
          <span className="home-brand-mark"><ShoppingBasket size={24} /></span>
          <span>quickcart <b>admin</b></span>
        </div>
        <div className="admin-user">
          <span>{user.username}</span>
          <button type="button" className="admin-signout" onClick={onLogout}>
            <LogOut size={17} />
            Sign out
          </button>
        </div>
      </header>

      <section className="admin-content">
        <div className="admin-heading">
          <p className="home-eyebrow">SYSTEM ADMINISTRATION</p>
          <h1>Store setup</h1>
          <p className="inventory-subtitle">
            Create dark stores and add products to a store using the available admin endpoints.
          </p>
        </div>

        {(error || notice) && (
          <p className={error ? "form-error admin-feedback" : "home-notice admin-feedback"} role="status">
            {error || notice}
          </p>
        )}

        <div className="admin-form-grid">
          <form className="admin-card" onSubmit={createStore}>
            <div className="admin-card-heading">
              <span className="account-icon"><Store size={23} /></span>
              <div>
                <h2>Create dark store</h2>
                <p>Set the store location and delivery radius.</p>
              </div>
            </div>
            <label>
              Store name
              <input
                required
                maxLength={120}
                value={storeForm.name}
                onChange={(event) => setStoreForm({ ...storeForm, name: event.target.value })}
                placeholder="Downtown store"
              />
            </label>
            <div className="admin-field-row">
              <label>
                Latitude
                <input
                  required
                  type="number"
                  min="-90"
                  max="90"
                  step="any"
                  value={storeForm.latitude}
                  onChange={(event) => setStoreForm({ ...storeForm, latitude: event.target.value })}
                  placeholder="12.9716"
                />
              </label>
              <label>
                Longitude
                <input
                  required
                  type="number"
                  min="-180"
                  max="180"
                  step="any"
                  value={storeForm.longitude}
                  onChange={(event) => setStoreForm({ ...storeForm, longitude: event.target.value })}
                  placeholder="77.5946"
                />
              </label>
            </div>
            <label>
              Delivery radius (meters)
              <input
                required
                type="number"
                min="100"
                max="5000"
                step="1"
                value={storeForm.deliveryRadiusMeters}
                onChange={(event) => setStoreForm({ ...storeForm, deliveryRadiusMeters: event.target.value })}
              />
            </label>
            <button className="button primary admin-submit" disabled={busy !== ""}>
              {busy === "store" ? "Creating…" : "Create store"}
            </button>
          </form>

          <form className="admin-card" onSubmit={addProduct}>
            <div className="admin-card-heading">
              <span className="account-icon"><PackagePlus size={23} /></span>
              <div>
                <h2>Add product to store</h2>
                <p>Create a product listing with its initial stock.</p>
              </div>
            </div>
            <label>
              Dark store ID
              <select
                required
                value={productForm.darkStoreId}
                onChange={(event) => setProductForm({ ...productForm, darkStoreId: event.target.value })}
              >
                <option value="">Select a dark store</option>
                {stores.map((store) => (
                  <option key={store.id} value={store.id}>
                    #{store.id} · {store.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Product name
              <input
                required
                maxLength={120}
                value={productForm.name}
                onChange={(event) => setProductForm({ ...productForm, name: event.target.value })}
                placeholder="Product name"
              />
            </label>
            <div className="admin-field-row">
              <label>
                Initial quantity
                <input
                  required
                  type="number"
                  min="0"
                  step="1"
                  value={productForm.quantity}
                  onChange={(event) => setProductForm({ ...productForm, quantity: event.target.value })}
                />
              </label>
              <label>
                Price (₹)
                <input
                  required
                  type="number"
                  min="0"
                  step="0.01"
                  value={productForm.price}
                  onChange={(event) => setProductForm({ ...productForm, price: event.target.value })}
                  placeholder="0.00"
                />
              </label>
            </div>
            <button className="button primary admin-submit" disabled={busy !== ""}>
              {busy === "product" ? "Adding…" : "Add product"}
            </button>
          </form>
        </div>

        <section className="admin-overview">
          <div className="admin-overview-heading">
            <div>
              <p className="home-eyebrow">CURRENT SETUP</p>
              <h2>Dark stores</h2>
            </div>
            <button
              type="button"
              className="admin-refresh"
              onClick={loadOverview}
              disabled={loadingOverview}
            >
              <RefreshCw size={16} />
              {loadingOverview ? "Refreshing…" : "Refresh"}
            </button>
          </div>
          {loadingOverview ? (
            <p className="admin-empty">Loading stores and products…</p>
          ) : stores.length === 0 ? (
            <p className="admin-empty">No dark stores yet. Create one above to get started.</p>
          ) : (
            <div className="admin-table-wrap">
              <table className="admin-table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Name</th>
                    <th>Coordinates</th>
                    <th>Radius</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {stores.map((store) => (
                    <tr key={store.id}>
                      <td>#{store.id}</td>
                      <td>{store.name}</td>
                      <td>{store.latitude}, {store.longitude}</td>
                      <td>{store.deliveryRadiusMeters} m</td>
                      <td>{store.active ? "Active" : "Inactive"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="admin-overview-heading admin-products-heading">
            <div>
              <p className="home-eyebrow">STORE CATALOG</p>
              <h2>Products</h2>
            </div>
            <span className="inventory-count">{products.length} total</span>
          </div>
          {!loadingOverview && products.length === 0 ? (
            <p className="admin-empty">No products have been added to any store yet.</p>
          ) : (
            <div className="admin-table-wrap">
              <table className="admin-table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Product</th>
                    <th>Dark store</th>
                    <th>On hand</th>
                    <th>Reserved</th>
                    <th>Price</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {products.map((product) => (
                    <tr key={product.id}>
                      <td>#{product.id}</td>
                      <td>{product.name}</td>
                      <td>#{product.darkStoreId} · {product.darkStoreName}</td>
                      <td>{product.onHandQuantity}</td>
                      <td>{product.reservedQuantity}</td>
                      <td>₹{Number(product.price).toFixed(2)}</td>
                      <td>{product.active ? "Active" : "Inactive"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </section>
    </main>
  );
}
