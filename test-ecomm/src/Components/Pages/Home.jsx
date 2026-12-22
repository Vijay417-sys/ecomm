import { Link } from "react-router";
import { useContext } from "react";
import { send1 } from "../../shop";
import { Results, Search } from "./Product";
import "./Home.css";
export default function Home() {
  const { catalog } = useContext(send1);
  return (
    <main className="shop-home">
      <p className="eyebrow">YOUR EVERYDAY FINDS</p>
      <h1>Explore the collection</h1>
      <Search />
      <div className="row">
        {catalog?.items?.map((c) => (
          <Link
            key={c.id}
            to={"/product?category=" + encodeURIComponent(c.name)}
          >
            {c.name}
          </Link>
        ))}
      </div>
      {Object.entries({
        featured: "Featured",
        latest: "Latest arrivals",
        sales: "Best sellers",
      }).map(([k, title]) => (
        <section key={k}>
          <h2>{title}</h2>
          <Results query={"sort=" + k} limit={4} />
        </section>
      ))}
    </main>
  );
}
