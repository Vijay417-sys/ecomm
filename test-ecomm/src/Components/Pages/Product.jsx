import { useContext } from "react";
import { useSearchParams } from "react-router";
import { send1, useData } from "../../shop";
import Card from "../Card/Card";
export function Results({ query, limit, exclude }) {
  const { data, error } = useData("products?" + query);
  const [params, set] = useSearchParams();
  const page = Number(params.get("page") || 0);
  if (!data)
    return <p role="status">{error ? "Products unavailable" : "Loading…"}</p>;
  if (!Array.isArray(data?.items)) {
    return <p role="status">Products unavailable</p>;
  }

  const items = data.items
    .filter((p) => p.id !== exclude)
    .slice(0, limit);
  return (
    <>
      {items.length ? <Card items={items} /> : <p>No matching items.</p>}
      {!limit && data.pages > 1 && (
        <div>
          {[-1, 1].map((i) => (
            <button
              key={i}
              disabled={page + i < 0 || page + i >= data.pages}
              onClick={() => {
                params.set("page", page + i);
                set(params);
              }}
            >
              {i < 0 ? "Previous" : "Next"}
            </button>
          ))}
        </div>
      )}
    </>
  );
}
export function Search() {
  const { catalog } = useContext(send1);
  const [params] = useSearchParams();
  return (
    <form
      action="/product"
      className="row"
      key={params.toString() + catalog?.items?.length}
    >
      <input
        placeholder="Search products"
        name="q"
        defaultValue={params.get("q") || ""}
      />
      <select name="category" defaultValue={params.get("category") || ""}>
        <option value="">All categories</option>
        {catalog?.items?.map((c) => (
          <option key={c.id}>{c.name}</option>
        ))}
      </select>
      {["min", "max"].map((k) => (
        <input
          key={k}
          type="number"
          min="0"
          step=".01"
          name={k}
          placeholder={k + " ₹"}
          defaultValue={params.get(k) || ""}
        />
      ))}
      <select name="sort" defaultValue={params.get("sort") || "latest"}>
        <option value="latest">Latest</option>
        <option value="sales">Best sellers</option>
        <option value="asc">Price ↑</option>
        <option value="price">Price ↓</option>
      </select>
      <button>Search</button>
    </form>
  );
}
export default function Product() {
  const [params] = useSearchParams();
  for (const k of ["min", "max"]) if (!params.get(k)) params.delete(k);
  return (
    <main>
      <h1>Shop</h1>
      <Search />
      <Results query={params.toString()} />
    </main>
  );
}
