import { useState } from "react";
import { ArrowRight, LockKeyhole, ShoppingBasket, UserRound } from "lucide-react";
import { api } from "../api.js";

export default function AuthScreen({ onAuthenticated }) {
  const [mode, setMode] = useState("login");
  const [form, setForm] = useState({ name: "", email: "", password: "" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  const submit = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      if (mode === "register") {
        await api.register({
          username: form.name.trim(),
          email: form.email.trim(),
          password: form.password,
        });
      }
      const user = await api.login(form.email.trim(), form.password);
      onAuthenticated(user);
    } catch (submitError) {
      setError(submitError.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="auth-page">
      <section className="auth-panel">
        <a className="brand auth-brand" href="#" aria-label="QuickCart home">
          <span className="brand-mark"><ShoppingBasket size={24} /></span>
          <span>quickcart</span>
        </a>
        <div className="auth-copy">
          <p className="eyebrow">YOUR LOCAL QUICK-COMMERCE STORE</p>
          <h1>Everyday essentials,<br /><em>close by.</em></h1>
          <p>Sign in or create a customer account to get started.</p>
        </div>
        <span className="auth-decoration" aria-hidden="true">🥬 🍊 🥑</span>
      </section>

      <section className="auth-form-side">
        <form className="auth-form-card" onSubmit={submit}>
          <p className="eyebrow">CUSTOMER ACCOUNT</p>
          <h2>{mode === "login" ? "Sign in" : "Create account"}</h2>
          <p className="auth-subtitle">
            {mode === "login" ? "Sign in to your customer account." : "Register for a customer account."}
          </p>
          <div className="auth-tabs" role="tablist" aria-label="Account action">
            <button type="button" className={mode === "login" ? "selected" : ""} onClick={() => { setMode("login"); setError(""); }}>
              Sign in
            </button>
            <button type="button" className={mode === "register" ? "selected" : ""} onClick={() => { setMode("register"); setError(""); }}>
              Create account
            </button>
          </div>
          <div className="auth-fields">
            {mode === "register" && (
              <label>
                Name
                <span className="input-wrap">
                  <UserRound size={19} aria-hidden="true" />
                  <input required autoComplete="name" maxLength={80} value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} placeholder="Your name" />
                </span>
              </label>
            )}
            <label>
              Email
              <span className="input-wrap">
                <span className="input-at">@</span>
                <input required type="email" autoComplete="email" value={form.email} onChange={(event) => setForm({ ...form, email: event.target.value })} placeholder="you@example.com" />
              </span>
            </label>
            <label>
              Password
              <span className="input-wrap">
                <LockKeyhole size={19} aria-hidden="true" />
                <input required type="password" autoComplete={mode === "login" ? "current-password" : "new-password"} value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} placeholder="Your password" />
              </span>
            </label>
          </div>
          {error && <p className="form-error" role="alert">{error}</p>}
          <button className="button primary auth-submit" disabled={busy}>
            {busy ? "Please wait…" : mode === "login" ? "Sign in" : "Create account"}
            {!busy && <ArrowRight size={19} />}
          </button>
        </form>
      </section>
    </main>
  );
}
