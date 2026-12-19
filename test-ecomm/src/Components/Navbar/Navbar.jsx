import React, { useContext } from "react";
import { send1 } from "../../shop";

import { Link, useLocation } from "react-router";

const Navbar = () => {
  const { auth, setAuth, length } = useContext(send1);
  const location = useLocation();
  const isAdminPage = location.pathname.startsWith("/admin");

  if (isAdminPage) return null;

  return (
    <div>
      <div className="navbar-container">
        <Link to="/home">Home</Link>
        <Link to="/product">Product</Link>
        <Link to="/cart">Cart ({length})</Link>
        <Link to="/wishlist">Wishlist</Link>
        {auth && (
          <>
            <Link to="/orders">Orders</Link>
            <Link to="/profile">{auth.name}</Link>
            {auth.role === "ADMIN" && <Link to="/admin">Admin</Link>}
          </>
        )}
        {auth ? (
          <button
            onClick={() => {
              sessionStorage.removeItem("accessToken");
              setAuth(null);
            }}
          >
            Sign out
          </button>
        ) : (
          <Link to="/login">Sign in</Link>
        )}
      </div>
    </div>
  );
};

export default Navbar;
