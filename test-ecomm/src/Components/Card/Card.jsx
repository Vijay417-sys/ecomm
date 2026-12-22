import { useContext } from "react";
import { Link } from "react-router";
import { send1, imageUrl } from "../../shop";
export default function Card({ items = [] }) {
  const { liked, like, price, busy, adtocart } = useContext(send1);
  return (
    <div className="grid">
      {items.map((product) => (
        <article key={product.id}>
          <Link to={"/product/" + product.id}>
            <img src={imageUrl(product.image)} alt={product.title} />
            <h3>{product.title}</h3>
          </Link>
          <small>
            {product.category}{product.brand && " · " + product.brand}
          </small>
          <p>{price(product)}</p>
          <button disabled={busy || !product.available} onClick={() => adtocart(product)}>
            {product.available ? "Add to cart" : "Unavailable"}
          </button>{" "}
          <button disabled={busy} onClick={() => like(product.id)}>
            {liked.some((x) => x.id === product.id) ? "♥ Remove" : "♡ Save"}
          </button>
        </article>
      ))}
    </div>
  );
}
