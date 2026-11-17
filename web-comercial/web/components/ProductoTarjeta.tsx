import Link from "next/link";
import type { Resumen } from "@/lib/api";
import { precio } from "@/lib/formato";
import { IconoSinFoto } from "./Iconos";

export default function ProductoTarjeta({ p }: { p: Resumen }) {
  return (
    <Link href={`/productos/${encodeURIComponent(p.codigo)}`} className={`tarjeta${p.disponible ? "" : " agotado"}`}>
      {!p.disponible && <span className="etiqueta">Agotado</span>}
      <div className="tarjeta-foto">
        {p.imagen ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={`/imagenes/${p.imagen}/mini`} alt={p.nombre} width={400} height={300} loading="lazy" />
        ) : (
          <div className="sin-foto">
            <IconoSinFoto />
            <span>Sin foto</span>
          </div>
        )}
      </div>
      <div className="tarjeta-cuerpo">
        {p.tipo && <span className="tarjeta-tipo">{p.tipo}</span>}
        <span className="tarjeta-nombre">{p.nombre}</span>
        <span className="tarjeta-precio">{precio(p.precio)}</span>
      </div>
    </Link>
  );
}
