import { useData } from "../../shop";
import { Order } from "../Pages/Account";
import { sales } from "../../sales";
export default function AdminDashboard() {
  const stats = useData("admin/dashboard"),
    orders = useData("admin/orders"),
    users = useData("admin/users");
  if ([stats, orders, users].some((r) => r.error))
    return "Dashboard unavailable";
  if (!stats.data || !orders.data || !users.data) return "Loading…";
  const { catalog, ...cards } = stats.data;
  for (const s of ["PENDING", "DELIVERED", "CANCELLED"])
    cards[s] = orders.data.filter((o) => o.status === s).length;
  const months = sales(orders.data, "Monthly");
  return (
    <>
      <h1>Dashboard</h1>
      <div className="grid">
        {Object.entries(cards).map(([k, v]) => (
          <article key={k}>
            {k}
            <h2>
              {k === "revenue" ? "₹" : ""}
              {v}
            </h2>
          </article>
        ))}
      </div>
      <h2>Monthly revenue</h2>
      {months.map((m) => (
        <p key={m.period}>
          {m.period}{" "}
          <progress
            value={m.amount}
            max={Math.max(1, ...months.map((x) => x.amount))}
          />{" "}
          ₹{m.amount}
        </p>
      ))}
      <h2>Top sellers</h2>
      {[...catalog]
        .sort((a, b) => b.sold - a.sold)
        .slice(0, 5)
        .map((p) => (
          <p key={p.id}>
            {p.title} · {p.sold} sold
          </p>
        ))}
      <h2>Low stock</h2>
      {catalog
        .filter((p) => p.stock < 5)
        .map((p) => (
          <p key={p.id}>
            {p.title} · {p.stock}
          </p>
        ))}
      <h2>New customers</h2>
      {[...users.data]
        .sort((a, b) => b.id - a.id)
        .slice(0, 5)
        .map((u) => (
          <p key={u.id}>
            {u.name} · {u.registered}
          </p>
        ))}
      <h2>Recent orders</h2>
      {orders.data.slice(0, 4).map((o) => (
        <Order key={o.id} o={o} admin />
      ))}
    </>
  );
}
