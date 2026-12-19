import { useState } from "react";
import { useData } from "../../shop";
import { sales } from "../../sales";
export default function AdminReports() {
  const [group, set] = useState("Monthly"),
    a = useData("admin/reports"),
    b = useData("admin/orders"),
    c = useData("admin/users");
  if (a.error || b.error || c.error) return "Reports unavailable";
  if (!a.data || !b.data || !c.data) return "Loading…";
  const rows =
    group === "Products"
      ? a.data.catalog.map((p) => ({
          sku: p.sku,
          title: p.title,
          stock: p.stock,
          sold: p.sold,
        }))
      : group === "Customers"
        ? c.data.map((u) => ({
            email: u.email,
            orders: b.data.filter((o) => o.customer.id === u.id).length,
          }))
        : group === "Transactions"
          ? b.data.map((o) => ({
              number: o.number,
              status: o.status,
              amount: o.total,
              ...o.payment,
            }))
          : sales(b.data, group);
  const keys = Object.keys(rows[0] || {}),
    values = rows.map((r) => keys.map((k) => String(r[k] ?? "")));
  const csv = [keys, ...values]
    .map((row) =>
      row
        .map(
          (v) =>
            '"' + v.replace(/^[=+@\-\t\r]/, "'$&").replaceAll('"', '""') + '"',
        )
        .join(","),
    )
    .join("\r\n");
  return (
    <>
      <h1>Reports</h1>
      <select value={group} onChange={(e) => set(e.target.value)}>
        {[
          "Daily",
          "Weekly",
          "Monthly",
          "Yearly",
          "Products",
          "Customers",
          "Transactions",
        ].map((k) => (
          <option key={k}>{k}</option>
        ))}
      </select>{" "}
      <a
        download={group + ".csv"}
        href={"data:text/csv;charset=utf-8," + encodeURIComponent(csv)}
      >
        Export CSV
      </a>
      <div className="scroll">
        {!rows.length ? (
          "No data"
        ) : (
          <table>
            <thead>
              <tr>
                {keys.map((k) => (
                  <th key={k}>{k}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {values.map((row, i) => (
                <tr key={i}>
                  {row.map((v, j) => (
                    <td key={j}>{v}</td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  );
}
