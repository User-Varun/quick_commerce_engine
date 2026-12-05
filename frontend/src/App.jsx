import { useState } from "react";
import AuthScreen from "./components/AuthScreen.jsx";
import HomePage from "./components/HomePage.jsx";
import { api, getSavedUser, saveUser } from "./api.js";

export default function App() {
  const [user, setUser] = useState(api.isAuthenticated() ? getSavedUser() : null);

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

  return <HomePage user={user} onLogout={handleLogout} />;
}
