import { useContext, useState } from "react";
import { send1, useData, imageUrl } from "../../shop";
import { Link, useNavigate } from "react-router";
import axios from "axios";
import { pay, checkoutRequest } from "../../payment";
import { Addresses } from "./Account";
export default function Cart({ checkout }) {
  const { run, busy, price, auth } = useContext(send1),
    [addressId, select] = useState(null),
    [code, set] = useState(""),
    navigate = useNavigate(),
    { data, error } = useData("cart/summary?code=" + encodeURIComponent(code));
  return (
    <main>
      <h1>{checkout ? "Checkout" : "My cart"}</h1>
      {error ? (
        <button onClick={() => set("")}>
          Summary unavailable · clear coupon
        </button>
      ) : !data ? (
        "Loading…"
      ) : !data.items.length ? (
        <Link to="/product">Your cart is empty. Browse products</Link>
      ) : (
        <>
          {data.items.map(({ product, quantity: q }) => (
            <article className="row" key={product.id}>
              <img
                style={{ width: 72, height: 72 }}
                src={imageUrl(product.image)}
                alt={product.title}
              />
              {product.title} · {price(product)} × {q}
              {!checkout && (
                <>
                  {[-1, 1].map((i) => (
                    <button
                      key={i}
                      disabled={busy || q + i < 1 || q + i > product.stock}
                      onClick={() =>
                        run(() =>
                          axios.put("/api/cart/items/" + product.id, {
                            quantity: q + i,
                          }),
                        )
                      }
                    >
                      {i === 1 ? "+" : "−"}
                    </button>
                  ))}
                  <button
                    disabled={busy}
                    onClick={() =>
                      run(() => axios.delete("/api/cart/items/" + product.id))
                    }
                  >
                    Remove
                  </button>
                </>
              )}
            </article>
          ))}
          {checkout && (
            <>
              <Addresses select={select} value={addressId} />
              {!data.test && (
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    set(e.target.code.value);
                  }}
                >
                  <input name="code" placeholder="Coupon" />
                  <button>Apply</button>
                </form>
              )}
              <label>
                <input type="radio" checked readOnly /> Razorpay · choose method
                in Checkout
              </label>
            </>
          )}
          <h3>
            Subtotal ₹{data.subtotal} · Total ₹{data.total}
          </h3>
          {checkout ? (
            <button
              disabled={busy || !addressId}
              onClick={() =>
                run(
                  () =>
                    pay(
                      checkoutRequest(auth.userId, data, addressId, code),
                      navigate,
                    ),
                  "Check order status",
                )
              }
            >
              {busy ? "Please wait…" : `Pay ₹${data.total}`}
            </button>
          ) : (
            <Link to="/checkout">Checkout →</Link>
          )}
        </>
      )}
    </main>
  );
}
