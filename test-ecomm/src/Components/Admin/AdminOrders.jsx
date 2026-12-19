import { useState } from "react";
import { useData } from "../../shop";
import { Order } from "../Pages/Account";
export default function AdminOrders({ payments }) {
  const { data, error } = useData(payments ? "admin/payments" : "admin/orders"),
    [q, set] = useState(""),
    [date, day] = useState(""),
    [status, filter] = useState(""),
    [page, move] = useState(0);
  const key = (o) => (payments ? o.payment.status : o.status);
  const rows =
    data?.filter(
      (o) =>
        (!status || key(o) === status) &&
        o.createdAt.startsWith(date) &&
        JSON.stringify(o).toLowerCase().includes(q.toLowerCase()),
    ) || [];
  return (
    <>
      <h1>{payments ? "Payments" : "Orders"}</h1>
      <div onChange={() => move(0)}>
        <input
          placeholder="Search records"
          onChange={(e) => set(e.target.value)}
        />
        <input type="date" onChange={(e) => day(e.target.value)} />
        <select onChange={(e) => filter(e.target.value)}>
          <option value="">All statuses</option>
          {[...new Set(data?.map(key))].map((k) => (
            <option key={k}>{k}</option>
          ))}
        </select>
      </div>
      {error
        ? "Unavailable"
        : !data
          ? "Loading…"
          : rows.length
            ? rows
                .slice(page * 10, page * 10 + 10)
                .map((o) => <Order key={o.id} o={o} admin />)
            : "No records"}
      <button disabled={!page} onClick={() => move(page - 1)}>
        Previous
      </button>
      <button
        disabled={rows.length <= (page + 1) * 10}
        onClick={() => move(page + 1)}
      >
        Next
      </button>
    </>
  );
}
