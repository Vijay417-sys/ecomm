import { useContext, useState } from "react";
import { Link, useNavigate, useSearchParams, useLocation } from "react-router";
import axios from "axios";
import { send1 } from "../../shop";
import "./Auth.css";

function safeNext(value) {
  if (!value || !value.startsWith("/product?") || /[\\\r\n]/.test(value))
    return "/home";
  const url = new URL(value, "https://app.invalid");
  return url.origin === "https://app.invalid" && url.pathname === "/product"
    ? url.pathname + url.search
    : "/home";
}
export default function Login({ mode = "login", admin = false }) {
  const { setAuth } = useContext(send1);
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const next = safeNext(params.get("next"));
  const suffix = "?next=" + encodeURIComponent(next);
  const [error, setError] = useState("");
  const [message, setMessage] = useState(
    params.get("registered") ? "Account created. Please sign in." : "",
  );
  const [busy, setBusy] = useState(false);
  const register = mode === "register",
    forgot = mode === "forgot-password",
    reset = mode === "reset-password";
  const title = admin
    ? "Admin sign in"
    : register
      ? "Create account"
      : forgot
        ? "Forgot password?"
        : reset
          ? "Reset password"
          : "Sign in";
  async function submit(event) {
    event.preventDefault();
    const values = Object.fromEntries(new FormData(event.currentTarget));
    setError("");
    setMessage("");
    if ((register || reset) && values.password !== values.confirm) {
      setError("Passwords do not match.");
      return;
    }
    if (
      values.password &&
      new TextEncoder().encode(values.password).length > 72
    ) {
      setError("Password must fit within 72 UTF-8 bytes.");
      return;
    }
    setBusy(true);
    try {
      if (register) {
        await axios.post("/api/auth/register", {
          name: values.name.trim(),
          email: values.email.trim(),
          password: values.password,
        });
        navigate("/login" + suffix + "&registered=1");
      } else if (forgot) {
        await axios.post("/api/auth/forgot-password", {
          email: values.email.trim(),
        });
        setMessage(
          "If an account exists for that email, a reset link will be sent.",
        );
      } else if (reset) {
        await axios.post("/api/auth/reset-password", {
          token: new URLSearchParams(location.hash.slice(1)).get("token") || "",
          password: values.password,
        });
        setMessage("Password updated. You can now sign in.");
      } else {
        const response = await axios.post(
          admin ? "/api/auth/admin-login" : "/api/auth/login",
          {
            email: values.email.trim(),
            password: values.password,
          },
        );
        const token = response.data.accessToken;
        const account = await axios.get("/api/auth/me", {
          headers: { Authorization: `Bearer ${token}` },
        });
        const isAdmin = account.data.role === "ADMIN";
        sessionStorage.setItem("accessToken", token);
        setAuth({ ...account.data, accessToken: token, isAdmin });
        navigate(isAdmin ? "/admin" : next, { replace: true });
      }
    } catch (err) {
      const status = err.response?.status;
      setError(
        status === 401
          ? "Invalid email or password."
          : status === 409
            ? "That email is already registered."
            : status === 400
              ? reset
                ? "This reset link is invalid or expired. Request a new one."
                : "Check your details. Passwords must have at least 8 characters."
              : "The server could not complete your request. Please try again.",
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <main className="auth-page">
      <h1>{title}</h1>
      <form onSubmit={submit}>
        {register && (
          <label>
            Name
            <input name="name" required maxLength={100} autoComplete="name" />
          </label>
        )}
        {!reset && (
          <label>
            Email
            <input
              name="email"
              type="email"
              required
              maxLength={254}
              autoComplete="email"
            />
          </label>
        )}
        {!forgot && (
          <label>
            Password
            <input
              name="password"
              type="password"
              required
              minLength={register || reset ? 8 : 1}
              autoComplete={
                register || reset ? "new-password" : "current-password"
              }
            />
          </label>
        )}
        {(register || reset) && (
          <label>
            Confirm password
            <input
              name="confirm"
              type="password"
              required
              autoComplete="new-password"
            />
          </label>
        )}
        <button disabled={busy}>
          {busy ? "Please wait…" : forgot ? "Send reset link" : title}
        </button>
      </form>
      {error && <p role="alert">{error}</p>}
      {message && <p role="status">{message}</p>}
      <nav>
        {mode === "login" ? (
          <>
            {!admin && <Link to="/admin/login">Admin sign in</Link>}
            <Link to={"/register" + suffix}>Create account</Link>
            <Link to={"/forgot-password" + suffix}>Forgot password?</Link>
          </>
        ) : (
          <Link to={"/login" + suffix}>Sign in</Link>
        )}
        {reset && (
          <Link to={"/forgot-password" + suffix}>
            Request another reset link
          </Link>
        )}
      </nav>
    </main>
  );
}
