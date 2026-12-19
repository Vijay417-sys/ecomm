import { useContext } from "react";
import { send1 } from "../../shop";
import Card from "../Card/Card";
export default function Wishlist() {
  const { liked } = useContext(send1);
  return (
    <main>
      <h1>Wishlist ({liked.length})</h1>
      <Card items={liked} />
    </main>
  );
}
