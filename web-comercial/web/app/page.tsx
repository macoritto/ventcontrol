import Link from "next/link";
import Buscador from "@/components/Buscador";
import ProductoTarjeta from "@/components/ProductoTarjeta";
import { buscar, filtros } from "@/lib/api";
import { linkWhatsapp, sitio } from "@/lib/config";

export default async function Inicio() {
  const s = sitio();
  const [f, destacados] = await Promise.all([filtros(), buscar({ disponibles: true, tam: 8 })]);
  const wa = linkWhatsapp(`Hola! Quiero hacer una consulta desde la web de ${s.nombre}.`);

  return (
    <>
      <section className="portada">
        <div className="contenedor">
          <h1>{s.nombre}</h1>
          <p>{s.lema}</p>
          <Buscador />
          {f.tipos.length > 0 && (
            <div className="chips">
              {f.tipos.slice(0, 8).map((t) => (
                <Link key={t.nombre} className="chip" href={`/productos?tipo=${encodeURIComponent(t.nombre)}`}>
                  {t.nombre}
                </Link>
              ))}
            </div>
          )}
        </div>
      </section>

      {f.tipos.length > 0 && (
        <section className="seccion">
          <div className="contenedor">
            <div className="seccion-cab">
              <h2>Categorías</h2>
            </div>
            <div className="categorias">
              {f.tipos.map((t) => (
                <Link key={t.nombre} className="categoria" href={`/productos?tipo=${encodeURIComponent(t.nombre)}`}>
                  {t.nombre}
                  <small>{t.cantidad} {t.cantidad === 1 ? "producto" : "productos"}</small>
                </Link>
              ))}
            </div>
          </div>
        </section>
      )}

      {destacados.items.length > 0 && (
        <section className="seccion">
          <div className="contenedor">
            <div className="seccion-cab">
              <h2>Disponibles ahora</h2>
              <Link className="ver-todos" href="/productos?disponibles=true">Ver todos →</Link>
            </div>
            <div className="grilla">
              {destacados.items.map((p) => (
                <ProductoTarjeta key={p.codigo} p={p} />
              ))}
            </div>
          </div>
        </section>
      )}

      {f.marcas.length > 0 && (
        <section className="seccion">
          <div className="contenedor">
            <div className="seccion-cab">
              <h2>Marcas</h2>
            </div>
            <div className="chips chips-claros" style={{ marginTop: 0 }}>
              {f.marcas.map((m) => (
                <Link key={m.nombre} className="chip" href={`/productos?marca=${encodeURIComponent(m.nombre)}`}>
                  {m.nombre}<small>{m.cantidad}</small>
                </Link>
              ))}
            </div>
          </div>
        </section>
      )}

      <section className="seccion">
        <div className="contenedor">
          <div className="seccion-cab">
            <h2>Visitanos</h2>
          </div>
          <div className="visita">
            {s.direccion && (
              <div className="panel">
                <h3>Dónde estamos</h3>
                <p>{s.direccion}</p>
              </div>
            )}
            {s.horario && (
              <div className="panel">
                <h3>Horario</h3>
                <p>{s.horario}</p>
              </div>
            )}
            {(wa || s.telefono) && (
              <div className="panel">
                <h3>Consultas y pedidos</h3>
                <p>
                  {s.telefono && <>{s.telefono}<br /></>}
                  {wa && <a href={wa} target="_blank" rel="noopener noreferrer">Escribinos por WhatsApp</a>}
                </p>
              </div>
            )}
          </div>
        </div>
      </section>
    </>
  );
}
