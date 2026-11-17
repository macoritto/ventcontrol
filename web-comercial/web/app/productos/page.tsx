import type { Metadata } from "next";
import Link from "next/link";
import Paginacion from "@/components/Paginacion";
import ProductoTarjeta from "@/components/ProductoTarjeta";
import { buscar, filtros } from "@/lib/api";
import { enlaceListado } from "@/lib/formato";

type Busqueda = { [k: string]: string | string[] | undefined };

function uno(v: string | string[] | undefined): string | undefined {
  const x = Array.isArray(v) ? v[0] : v;
  return x && x.trim() ? x.trim() : undefined;
}

const ORDENES: { valor: string; texto: string }[] = [
  { valor: "", texto: "Relevancia" },
  { valor: "nombre", texto: "Nombre (A-Z)" },
  { valor: "precio_asc", texto: "Menor precio" },
  { valor: "precio_desc", texto: "Mayor precio" },
  { valor: "nuevos", texto: "Más recientes" },
];

export async function generateMetadata({ searchParams }: { searchParams: Promise<Busqueda> }): Promise<Metadata> {
  const sp = await searchParams;
  const q = uno(sp.q);
  const tipo = uno(sp.tipo);
  const marca = uno(sp.marca);
  const titulo = q ? `Resultados para "${q}"` : tipo ?? marca ?? "Productos";
  return { title: titulo, robots: q ? { index: false, follow: true } : undefined };
}

export default async function Listado({ searchParams }: { searchParams: Promise<Busqueda> }) {
  const sp = await searchParams;
  const q = uno(sp.q);
  const tipo = uno(sp.tipo);
  const marca = uno(sp.marca);
  const orden = uno(sp.orden);
  const disponibles = uno(sp.disponibles) === "true";
  const pagina = Math.max(1, parseInt(uno(sp.pagina) ?? "1", 10) || 1);

  const [f, r] = await Promise.all([filtros(), buscar({ q, tipo, marca, orden, disponibles, pagina, tam: 24 })]);

  const base = { q, tipo, marca, orden, disponibles: disponibles ? "true" : undefined };
  const titulo = q ? `Resultados para “${q}”` : tipo ?? marca ?? "Todos los productos";
  const hayFiltros = Boolean(q || tipo || marca || orden || disponibles);

  return (
    <div className="contenedor">
      <div className="listado">
        <aside className="panel filtros">
          <input type="checkbox" id="filtros-abrir" className="filtros-check" />
            <label htmlFor="filtros-abrir" className="filtros-boton">Filtros y orden</label>
            <form className="filtros-cuerpo" action="/productos" method="get">
              <label htmlFor="f-q">Buscar</label>
              <input id="f-q" type="text" name="q" defaultValue={q ?? ""} placeholder="Nombre, marca o código" />

              <label htmlFor="f-tipo">Categoría</label>
              <select id="f-tipo" name="tipo" defaultValue={tipo ?? ""}>
                <option value="">Todas</option>
                {f.tipos.map((t) => (
                  <option key={t.nombre} value={t.nombre}>{t.nombre} ({t.cantidad})</option>
                ))}
              </select>

              <label htmlFor="f-marca">Marca</label>
              <select id="f-marca" name="marca" defaultValue={marca ?? ""}>
                <option value="">Todas</option>
                {f.marcas.map((m) => (
                  <option key={m.nombre} value={m.nombre}>{m.nombre} ({m.cantidad})</option>
                ))}
              </select>

              <label htmlFor="f-orden">Ordenar por</label>
              <select id="f-orden" name="orden" defaultValue={orden ?? ""}>
                {ORDENES.map((o) => (
                  <option key={o.valor} value={o.valor}>{o.texto}</option>
                ))}
              </select>

              <label className="check">
                <input type="checkbox" name="disponibles" value="true" defaultChecked={disponibles} />
                Solo disponibles
              </label>

              <div className="acciones">
                <button type="submit">Aplicar</button>
                {hayFiltros && <Link href="/productos">Limpiar</Link>}
              </div>
            </form>

        </aside>

        <section>
          <div className="resultados-cab">
            <h1>{titulo}</h1>
            <span>{r.total} {r.total === 1 ? "producto" : "productos"}</span>
          </div>

          {r.items.length === 0 ? (
            <div className="vacio panel">
              <h2>No encontramos productos</h2>
              <p>Probá con otras palabras o <Link href="/productos">mirá todo el catálogo</Link>.</p>
            </div>
          ) : (
            <div className="grilla">
              {r.items.map((p) => (
                <ProductoTarjeta key={p.codigo} p={p} />
              ))}
            </div>
          )}

          <Paginacion
            actual={r.pagina}
            total={r.paginas}
            enlace={(n) => enlaceListado(base, { pagina: n > 1 ? String(n) : undefined })}
          />
        </section>
      </div>
    </div>
  );
}
