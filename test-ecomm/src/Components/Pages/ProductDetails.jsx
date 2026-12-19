import { useParams } from "react-router";
import { useData, imageUrl } from "../../shop";
import Card from "../Card/Card";
import { Results } from "./Product";
export default function ProductDetails() {
  const { id } = useParams(),
    { data: p, error } = useData("products/" + id);
  if (!p) return <main>{error ? "Product unavailable" : "Loading…"}</main>;
  return (
    <main>
      <Card items={[p]} />
      <p>{p.description}</p>
      <p>{p.stock} in stock</p>
      {p.images.slice(1).map((i) => (
        <img key={i.id} src={imageUrl(i.url)} alt={p.title} />
      ))}
      <h2>Related products</h2>
      <Results
        query={"category=" + encodeURIComponent(p.category)}
        exclude={p.id}
        limit={4}
      />
    </main>
  );
}
