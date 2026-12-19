import React, { useContext } from "react";
import { Link, Outlet, Navigate, useNavigate } from "react-router";
import { send1 } from "../../shop";
import "./AdminLayout.css";

export default function AdminLayout() {
  const { auth, authReady, setAuth } = useContext(send1);
  const navigate = useNavigate();

  if (!authReady) return <p role="status">Checking admin access...</p>;
  if (!auth) return <Navigate to="/admin/login" replace />;
  if (auth.role !== "ADMIN") return <Navigate to="/home" replace />;

  const signOut = () => {
    sessionStorage.removeItem("accessToken");
    setAuth(null);
    navigate("/login");
  };

  return (
    <div className="admin-layout">
      <aside className="admin-sidebar">
        <h2>Admin Panel</h2>

        <Link to="/admin">Dashboard</Link>
        {["products", "categories", "inventory", "coupons", "payments"].map(
          (k) => (
            <Link key={k} to={"/admin/" + k}>
              {k}
            </Link>
          ),
        )}
        <Link to="/home">Store</Link>
        <Link to="/admin/orders">Orders</Link>
        <Link to="/admin/customers">Customers</Link>
        <Link to="/admin/reports">Reports</Link>

        <button onClick={signOut}>Sign out</button>
      </aside>

      <main className="admin-content">
        <header>Administration · {auth.name}</header>
        <Outlet />
      </main>
    </div>
  );
}
