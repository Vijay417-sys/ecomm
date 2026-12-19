import { useState, useContext } from "react";
import { useParams } from "react-router";
import axios from "axios";
import { send1, useData } from "../../shop";
import AdminOrders from "./AdminOrders";
export default function Manage() {
  const { section } = useParams();
  return section === "payments" ? (
    <AdminOrders payments />
  ) : (
    <Editor key={section} section={section} />
  );
}
const fields = {
  products:
    "title sku brand categoryId price stock description images active featured",
  categories: "name active",
  coupons: "code discount percent minimum cap maxUses expires active",
};
function Editor({ section }) {
  const [q, search] = useState(""),
    [category, filter] = useState(""),
    [page, move] = useState(0),
    [item, edit] = useState(null);
  const path = "admin/" + section,
    { run, busy } = useContext(send1),
    { data: groups } = useData("admin/categories"),
    { data, error } = useData(
      path +
        (section === "products"
          ? "?" + new URLSearchParams({ q, page, category })
          : ""),
    );
  const rows =
    data?.items ||
    data
      ?.slice?.()
      .reverse()
      .filter((r) => JSON.stringify(r).toLowerCase().includes(q.toLowerCase()))
      .slice(page * 12, page * 12 + 12) ||
    [];
  function save(e) {
    e.preventDefault();
    const f = e.target;
    const d = { id: item.id };
    for (const key of fields[section].split(" ")) {
      const input = f.elements.namedItem(key);
      d[key] = input.type === "checkbox" ? input.checked : input.value;
    }
    if (d.images) d.images = d.images.split(/\s+/).filter(Boolean);
    run(async () => {
      await axios.post("/api/" + path, d);
      edit(null);
    });
  }
  return (
    <>
      <h1>{section}</h1>
      <input
        placeholder="Search"
        value={q}
        onChange={(e) => {
          search(e.target.value);
          move(0);
        }}
      />
      {section === "products" && (
        <select
          onChange={(e) => {
            filter(e.target.value);
            move(0);
          }}
        >
          <option value="">All categories</option>
          {groups?.map((g) => (
            <option key={g.id}>{g.name}</option>
          ))}
        </select>
      )}
      {fields[section] && (
        <button onClick={() => edit({ active: true })}>Add new</button>
      )}
      {item && (
        <form className="row" key={item.id} onSubmit={save}>
          {fields[section].split(" ").map((k) => (
            <label key={k}>
              {k}
              {k === "categoryId" ? (
                <select required name={k} defaultValue={item.groupRef?.id}>
                  {groups?.map((g) => (
                    <option value={g.id} key={g.id}>
                      {g.name}
                    </option>
                  ))}
                </select>
              ) : k === "images" ? (
                <>
                  <textarea
                    required
                    name="images"
                    placeholder="HTTPS image URLs"
                    defaultValue={item.images?.map((i) => i.url).join(" ")}
                  />
                  <input
                    type="file"
                    accept="image/png,image/jpeg"
                    onChange={(e) => {
                      const f = e.target.form,
                        body = new FormData();
                      body.append("file", e.target.files[0]);
                      run(async () => {
                        const r = await axios.post("/api/admin/images", body);
                        f.elements.images.value = (
                          f.elements.images.value +
                          " " +
                          r.data.url
                        ).trim();
                      });
                    }}
                  />
                </>
              ) : ["active", "percent", "featured"].includes(k) ? (
                <input type="checkbox" name={k} defaultChecked={item[k]} />
              ) : (
                <input
                  required
                  name={k}
                  defaultValue={item[k]}
                  min="0"
                  step={["stock", "maxUses"].includes(k) ? 1 : ".01"}
                  type={
                    k === "expires"
                      ? "date"
                      : "price stock discount minimum cap maxUses"
                            .split(" ")
                            .includes(k)
                        ? "number"
                        : "text"
                  }
                />
              )}
            </label>
          ))}
          <button disabled={busy}>Save</button>
          <button type="button" onClick={() => edit(null)}>
            Close
          </button>
        </form>
      )}
      {error ? (
        "Unavailable"
      ) : !data ? (
        "Loading…"
      ) : !rows.length ? (
        "No records"
      ) : (
        <div className="scroll">
          <table>
            <thead>
              <tr>
                <th>Record</th>
                <th>Details</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((r) => (
                <tr key={r.id}>
                  <td>{r.title || r.code || r.name || r.product?.title}</td>
                  <td>
                    {r.product
                      ? r.createdAt +
                        " · " +
                        r.reason +
                        " · " +
                        r.delta +
                        " → " +
                        r.balance
                      : (r.active ? "Active" : "Inactive") +
                        " " +
                        (r.sku
                          ? r.sku + " · ₹" + r.price + " · Stock " + r.stock
                          : r.code
                            ? r.discount + " · " + r.expires
                            : "")}
                  </td>
                  <td>
                    {fields[section] && (
                      <>
                        <button onClick={() => edit(r)}>Edit</button>
                        <button
                          onClick={() =>
                            confirm("Archive or delete record?") &&
                            run(() => axios.delete("/api/" + path + "/" + r.id))
                          }
                        >
                          Delete
                        </button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <button disabled={!page} onClick={() => move(page - 1)}>
        Previous
      </button>
      <button
        disabled={rows.length < 12 || page + 1 >= data?.pages}
        onClick={() => move(page + 1)}
      >
        Next
      </button>
    </>
  );
}
