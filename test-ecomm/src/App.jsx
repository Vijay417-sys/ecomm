import { useEffect, useState } from "react";
import axios from "axios";
import Navbar from "./Components/Navbar/Navbar";
import { BrowserRouter, Route, Routes, Navigate } from "react-router";
import Home from "./Components/Pages/Home";
import Product from "./Components/Pages/Product";
import Cart from "./Components/Pages/Cart";
import Wishlist from "./Components/Pages/Wishlist";
import Productdetail from "./Components/Pages/ProductDetails";
import Login from "./Components/Pages/Login";
import AdminLayout from "./Components/Admin/AdminLayout";
import AdminDashboard from "./Components/Admin/AdminDashboard";
import AdminOrders from "./Components/Admin/AdminOrders";
import AdminCustomers from "./Components/Admin/AdminCustomers";
import AdminReports from "./Components/Admin/AdminReports";

import { Profile, Orders } from "./Components/Pages/Account";
import Manage from "./Components/Admin/Manage";
import { useNavigate } from "react-router";
import "./App.css";
import { send1 } from "./shop";

const appBase = (import.meta.env.BASE_URL || "/").replace(/\/$/, "");

function Session() {
  const navigate = useNavigate();
  const [auth, updateAuth] = useState(null),
    [authReady, ready] = useState(() => !sessionStorage.accessToken),
    [version, bump] = useState(0),
    [message, notify] = useState(""),
    [busy, lock] = useState(false);
  const [cart, setCart] = useState(null),
    [liked, setLiked] = useState([]),
    [catalog, setCatalog] = useState(null);
  function setAuth(account) {
    updateAuth(account);
    if (!account) {
      sessionStorage.removeItem("checkoutRequest");
      setCart(null);
      setLiked([]);
    }
  }
  useEffect(() => {
    const token = sessionStorage.accessToken;
    if (!token) return;
    axios
      .get("/api/auth/me", { headers: { Authorization: "Bearer " + token } })
      .then((r) => setAuth(r.data))
      .catch(() => sessionStorage.removeItem("accessToken"))
      .finally(() => ready(true));
  }, []);
  useEffect(() => {
    let active = true;
    const id = axios.interceptors.response.use(
      (r) => r,
      (e) => {
        if (e.response?.status === 401 && auth) {
          sessionStorage.removeItem("accessToken");
          setAuth(null);
          notify("Session expired. Sign in again.");
        }
        return Promise.reject(e);
      },
    );
    axios
      .get("/api/categories")
      .then((r) => {
        if (!Array.isArray(r.data?.items)) {
          throw new Error("Invalid catalog response");
        }

        if (active) setCatalog(r.data);
      })
      .catch(() => notify("Catalog unavailable"));
    if (auth)
      Promise.all([axios.get("/api/cart/summary"), axios.get("/api/wishlist")])
        .then(([a, b]) => {
          if (active) {
            setCart(a.data);
            setLiked(b.data);
          }
        })
        .catch(() => notify("Could not refresh saved items"));

    return () => {
      active = false;
      axios.interceptors.response.eject(id);
    };
  }, [auth, version]);
  async function run(fn, msg = "Saved") {
    if (!auth) return navigate("/login");
    if (busy) return;
    lock(true);
    notify("");
    try {
      const outcome = await fn();
      notify(typeof outcome === "string" ? outcome : msg);
    } catch (e) {
      notify(
        e.response?.data?.detail ||
          {
            409: "Conflict. Check stock or duplicate entries.",
            503: "Payment configuration unavailable.",
            502: "Gateway unavailable. Check orders before retrying.",
          }[e.response?.status] ||
          e.message ||
          "Try again",
      );
    } finally {
      bump((v) => v + 1);
      lock(false);
    }
  }
  const adtocart = (p) =>
    run(
      () => axios.post("/api/cart/items", { productId: p.id, quantity: 1 }),
      "Added to cart",
    );
  const like = (id) =>
    run(() =>
      axios[liked.some((p) => p.id === id) ? "delete" : "put"](
        "/api/wishlist/" + id,
      ),
    );
  const price = (p) =>
    catalog?.test ? "₹1 test · regular ₹" + p.price : "₹" + p.price;
  const length = Array.isArray(cart?.items)
    ? cart.items.reduce((n, i) => n + i.quantity, 0)
    : 0;
  return (
    <send1.Provider
      value={{
        auth,
        setAuth,
        authReady,
        cart,
        liked,
        catalog,
        price,
        length,
        adtocart,
        like,
        busy,
        run,
        version,
      }}
    >
      <Navbar />
      {message && (
        <button className="toast" role="status" onClick={() => notify("")}>
          {message} ×
        </button>
      )}
      {catalog?.test && (
        <div className="banner">
          Razorpay test mode · ₹1 per unit · No money moves
        </div>
      )}
      {!authReady ? (
        <p>Loading…</p>
      ) : (
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/home" element={<Home />} />
          <Route path="/product" element={<Product />} />
          <Route path="/product/:id" element={<Productdetail />} />
          {Object.entries({
            cart: <Cart />,
            checkout: <Cart checkout />,
            wishlist: <Wishlist />,
            profile: <Profile />,
            orders: <Orders />,
            "orders/:number": <Orders />,
          }).map(([path, el]) => (
            <Route
              key={path}
              path={"/" + path}
              element={auth ? el : <Navigate replace to="/login" />}
            />
          ))}
          <Route path="/admin/login" element={<Login admin />} />
          <Route path="/admin" element={<AdminLayout />}>
            <Route index element={<AdminDashboard />} />
            <Route path="orders" element={<AdminOrders />} />
            <Route path="customers" element={<AdminCustomers />} />
            <Route path="reports" element={<AdminReports />} />
            <Route path=":section" element={<Manage />} />
          </Route>
          {["login", "register", "forgot-password", "reset-password"].map(
            (mode) => (
              <Route
                key={mode}
                path={"/" + mode}
                element={<Login key={mode} mode={mode} />}
              />
            ),
          )}
          <Route path="*" element={<Navigate to="/" />} />
        </Routes>
      )}
    </send1.Provider>
  );
}
export default function App() {
  return (
    <BrowserRouter basename={appBase}>
      <Session />
    </BrowserRouter>
  );
}
