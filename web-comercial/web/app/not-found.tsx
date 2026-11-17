import Link from "next/link";

export default function NoEncontrado() {
  return (
    <div className="contenedor">
      <div className="vacio panel" style={{ marginTop: 32 }}>
        <h2>No encontramos lo que buscabas</h2>
        <p>
          La página no existe o el producto ya no está publicado. <Link href="/productos">Ver el catálogo</Link>.
        </p>
      </div>
    </div>
  );
}
