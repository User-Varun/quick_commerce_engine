import { useEffect, useState } from "react";
import AuthScreen from "./components/AuthScreen.jsx";
import HomePage from "./components/HomePage.jsx";
import SystemAdminPage from "./components/SystemAdminPage.jsx";
import { api, getSavedUser, saveUser } from "./api.js";

export default function App() {
  const [user, setUser] = useState(api.isAuthenticated() ? getSavedUser() : null);

  useEffect(() => {
    const handleSessionExpired = () => setUser(null);
    window.addEventListener("quickcart:session-expired", handleSessionExpired);
    return () => window.removeEventListener("quickcart:session-expired", handleSessionExpired);
  }, []);

  const handleAuthenticated = (authenticatedUser) => {
    saveUser(authenticatedUser);
    setUser(authenticatedUser);
  };

  const handleLogout = () => {
    api.logout();
    setUser(null);
  };

  if (!user) {
    return <AuthScreen onAuthenticated={handleAuthenticated} />;
  }

  if (user.role === "SYSTEM_ADMIN") {
    return <SystemAdminPage user={user} onLogout={handleLogout} />;
  }

  return <HomePage user={user} onLogout={handleLogout} />;
}
