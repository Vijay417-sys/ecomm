import { useContext, useState } from "react";
import axios from "axios";
import { useData, send1 } from "../../shop";
import { Order } from "../Pages/Account";
export default function AdminCustomers() {
  const { data, error } = useData("admin/users"),
    { data: orders } = useData("admin/orders"),
    [q, set] = useState(""),
    { run, auth } = useContext(send1);
  return (
    <>
      <h1>Customers</h1>
      <input
        placeholder="Search customers"
        onChange={(e) => set(e.target.value)}
      />
      {error
        ? "Unavailable"
        : !data
          ? "Loading…"
          : data
              .filter((u) =>
                (u.name + u.email).toLowerCase().includes(q.toLowerCase()),
              )
              .map((u) => (
                <article key={u.id}>
                  {u.name} · {u.email} · {u.registered} · {u.role} ·{" "}
                  {u.enabled ? "Enabled" : "Disabled"}
                  {String(u.id) !== auth.userId &&
                    ["Toggle access", "Change role"].map((k, i) => (
                      <button
                        key={k}
                        onClick={() =>
                          confirm(k + " for " + u.email + "?") &&
                          run(() =>
                            axios.put("/api/admin/users/" + u.id, null, {
                              params: {
                                enabled: i ? u.enabled : !u.enabled,
                                role: i
                                  ? u.role === "ADMIN"
                                    ? "USER"
                                    : "ADMIN"
                                  : u.role,
                              },
                            }),
                          )
                        }
                      >
                        {k}
                      </button>
                    ))}
                  <details>
                    <summary>Orders</summary>
                    {orders
                      ?.filter((o) => o.customer.id === u.id)
                      .map((o) => (
                        <Order key={o.id} o={o} admin />
                      ))}
                  </details>
                </article>
              ))}
    </>
  );
}
