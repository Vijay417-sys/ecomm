import { useContext } from "react";
import { Link } from "react-router";
import { send1, imageUrl } from "../../shop";
export default function Card({ items = [] }) {
  const { liked, like, price, busy, adtocart } = useContext(send1);
  return (
    <div className="grid">
      {items.map((p) => (
        <article key={p.id}>
          <Link to={"/product/" + p.id}>
            <img src={imageUrl(p.image)} alt={p.title} />
            <h3>{p.title}</h3>
          </Link>
          <small>
            {p.category}{p.brand && " · " + p.brand}
          </small>
          <p>{price(p)}</p>
          <button disabled={busy || !p.available} onClick={() => adtocart(p)}>
            {p.available ? "Add to cart" : "Unavailable"}
          </button>{" "}
          <button disabled={busy} onClick={() => like(p.id)}>
            {liked.some((x) => x.id === p.id) ? "♥ Remove" : "♡ Save"}
          </button>
        </article>
      ))}
    </div>
  );
}
