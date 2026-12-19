import { useContext, useState } from "react";
import { Link, useParams, useNavigate } from "react-router";
import { send1, useData } from "../../shop";
import axios from "axios";
export function Addresses({ select, value }) {
  const { data, error } = useData("addresses"),
    { run, busy } = useContext(send1);
  const [edit, set] = useState({});
  return (
    <section>
      <h2>Delivery addresses</h2>
      {error && "Could not load addresses"}
      {data?.map((a) => (
        <article key={a.id}>
          <label>
            {select && (
              <input
                type="radio"
                checked={value === a.id}
                onChange={() => select(a.id)}
              />
            )}
            {a.details}
          </label>{" "}
          <button onClick={() => set(a)}>Edit</button>{" "}
          <button
            onClick={() => run(() => axios.delete("/api/addresses/" + a.id))}
          >
            Delete
          </button>
        </article>
      ))}
      <form
        key={edit.id}
        onSubmit={(e) => {
          e.preventDefault();
          const form = e.currentTarget;
          run(async () => {
            const r = await axios.post("/api/addresses", {
              id: edit.id,
              details: form.details.value,
            });
            set({});
            form.reset();
            select?.(r.data.id);
          });
        }}
      >
        <textarea
          required
          name="details"
          maxLength={250}
          placeholder="Recipient, phone, street, city, PIN"
          defaultValue={edit.details}
        />
        <button disabled={busy}>Save address</button>
      </form>
    </section>
  );
}
export function Profile() {
  const { auth, setAuth, busy, run } = useContext(send1);
  return (
    <main>
      <h1>My profile</h1>
      <p>{auth.email}</p>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const form = e.currentTarget,
            d = Object.fromEntries(new FormData(form));
          if (!d.password) delete d.password;
          run(async () => {
            await axios.put("/api/users/me", d);
            if (d.password) {
              sessionStorage.removeItem("accessToken");
              setAuth(null);
            } else setAuth({ ...auth, name: d.name });
            form.reset();
          });
        }}
      >
        <label>
          Name
          <input name="name" required defaultValue={auth.name} />
        </label>
        <input
          type="password"
          placeholder="Current password"
          name="currentPassword"
        />
        <input
          type="password"
          placeholder="New password"
          minLength={8}
          name="password"
        />
        <button disabled={busy}>Update profile</button>
      </form>
      <Addresses />
    </main>
  );
}
import { pay, resultMessage } from "../../payment";
export function Orders() {
  const { number } = useParams(),
    { run, busy } = useContext(send1),
    { data, error } = useData("orders" + (number ? "/" + number : ""));
  return (
    <main>
      <h1>{number ? "Order details" : "My orders"}</h1>
      {error ? (
        "Order unavailable"
      ) : !data ? (
        "Loading…"
      ) : number ? (
        <>
          <Order o={data} />
          {data.status === "PENDING" && (
            <p>
              {busy
                ? "Processing checkout…"
                : data.payment.status === "FAILED"
                  ? "Payment failed."
                  : data.payment.status === "AWAITING_CAPTURE"
                    ? "Awaiting payment confirmation."
                    : "Payment pending."}{" "}
              <button
                disabled={busy}
                onClick={() =>
                  run(async () =>
                    resultMessage(
                      (await axios.post("/api/payments/" + number + "/refresh"))
                        .data,
                    ),
                  )
                }
              >
                Refresh payment status
              </button>
            </p>
          )}
        </>
      ) : data.length ? (
        data.map((o) => <Order key={o.id} o={o} />)
      ) : (
        "No orders yet."
      )}
    </main>
  );
}
export function Order({ o, admin = false }) {
  const { run, busy } = useContext(send1),
    navigate = useNavigate(),
    p = o.payment;
  const actions = {
    PENDING: ["CANCELLED"],
    CONFIRMED: ["PROCESSING", "CANCELLED"],
    PROCESSING: ["SHIPPED", "CANCELLED"],
    SHIPPED: ["OUT_FOR_DELIVERY"],
    OUT_FOR_DELIVERY: ["DELIVERED"],
    DELIVERED: ["RETURN_REQUESTED"],
    RETURN_REQUESTED: ["RETURNED"],
  };
  return (
    <article>
      <strong>
        {o.status} · ₹{o.total} · {p.status}
      </strong>
      <p>
        {admin ? o.number : <Link to={"/orders/" + o.number}>{o.number}</Link>}{" "}
        · {new Date(o.createdAt).toLocaleString()}
      </p>
      {admin && (
        <p>
          {o.customer.name} · {o.customer.email}
        </p>
      )}
      <p>{o.address}</p>
      {o.items.map((i) => (
        <p key={i.id}>
          {i.title} × {i.quantity} @ ₹{i.price}
        </p>
      ))}
      {p.failures?.map((id) => (
        <p key={id}>Failed attempt · {id}</p>
      ))}
      <p>
        {p.method} {p.gatewayPayment} {p.paidAt} {p.refundId} {p.refundStatus}{" "}
        {o.returnReason}
      </p>
      <details>
        <summary>Track order</summary>
        {[...o.history]
          .sort((a, b) => a.id - b.id)
          .map((h) => (
            <p key={h.id}>
              {h.status} · {h.createdAt}
            </p>
          ))}
      </details>
      {!admin && o.status === "PENDING" && p.status !== "AWAITING_CAPTURE" && (
        <button
          disabled={busy}
          onClick={() =>
            run(
              () => pay(["/api/payments/" + o.number + "/retry"], navigate),
              "Check payment status",
            )
          }
        >
          Retry payment
        </button>
      )}
      {p.gatewayOrder && <small>Razorpay order · {p.gatewayOrder}</small>}
      {(actions[o.status] || [])
        .filter((s) =>
          admin
            ? s !== "RETURN_REQUESTED"
            : ["CANCELLED", "RETURN_REQUESTED"].includes(s),
        )
        .map((s) => (
          <button
            disabled={busy}
            key={s}
            onClick={() => {
              const reason =
                s === "RETURN_REQUESTED" ? prompt("Reason for return") : "";
              if (reason !== null && confirm("Change status to " + s + "?"))
                run(async () => {
                  await axios.put(
                    "/api/" + (admin ? "admin/" : "") + "orders/" + o.number,
                    null,
                    { params: { status: s, reason } },
                  );
                  if (!admin && s === "CANCELLED")
                    sessionStorage.removeItem("checkoutRequest");
                });
            }}
          >
            {s}
          </button>
        ))}
      {admin &&
        ["CANCELLED", "RETURNED"].includes(o.status) &&
        p.status === "PAID" &&
        !p.refundId && (
          <button
            disabled={busy}
            onClick={() =>
              confirm("Refund entire payment?") &&
              run(() =>
                axios.post("/api/admin/payments/" + o.number + "/refund"),
              )
            }
          >
            Refund
          </button>
        )}
    </article>
  );
}
