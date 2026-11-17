import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { IconoSinFoto, IconoWhatsapp } from "@/components/Iconos";
import ProductoTarjeta from "@/components/ProductoTarjeta";
import { buscar, producto } from "@/lib/api";
import { linkWhatsapp, sitio } from "@/lib/config";
import { precio } from "@/lib/formato";

type Props = { params: Promise<{ codigo: string }> };

async function cargar(params: Props["params"]) {
  const { codigo } = await params;
  return producto(decodeURIComponent(codigo));
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const p = await cargar(params);
  if (!p) return { title: "Producto no encontrado" };
  const descripcion = p.descripcion || `${p.nombre}${p.marca ? ` de ${p.marca}` : ""}. ${precio(p.precio)}.`;
  return {
    title: p.nombre,
    description: descripcion,
    alternates: { canonical: `/productos/${encodeURIComponent(p.codigo)}` },
    openGraph: {
      title: p.nombre,
      description: descripcion,
      images: p.imagen ? [{ url: `/imagenes/${p.imagen}/grande` }] : undefined,
    },
  };
}

export default async function Ficha({ params }: Props) {
  const p = await cargar(params);
  if (!p) notFound();
  const s = sitio();
  const url = `${s.url}/productos/${encodeURIComponent(p.codigo)}`;

  const wa = linkWhatsapp(
    `Hola! Me interesa este producto:\n*${p.nombre}* (cód. ${p.codigo})${p.precio > 0 ? `\nPrecio: ${precio(p.precio)}` : ""}\n${url}\n¿Lo tienen disponible?`,
  );

  const relacionados = p.tipo
    ? (await buscar({ tipo: p.tipo, disponibles: true, tam: 5 })).items.filter((x) => x.codigo !== p.codigo).slice(0, 4)
    : [];

  const jsonLd = {
    "@context": "https://schema.org",
    "@type": "Product",
    name: p.nombre,
    sku: p.codigo,
    description: p.descripcion || undefined,
    brand: p.marca ? { "@type": "Brand", name: p.marca } : undefined,
    image: p.imagen ? [`${s.url}/imagenes/${p.imagen}/grande`] : undefined,
    gtin: p.codigoBarras && /^\d{8,14}$/.test(p.codigoBarras) ? p.codigoBarras : undefined,
    offers:
      p.precio > 0
        ? {
            "@type": "Offer",
            url,
            priceCurrency: "PYG",
            price: p.precio,
            availability: p.disponible ? "https://schema.org/InStock" : "https://schema.org/OutOfStock",
          }
        : undefined,
  };

  return (
    <div className="contenedor">
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(jsonLd).replace(/</g, "\\u003c") }} />
      <nav className="migas" aria-label="Ubicación">
        <Link href="/">Inicio</Link> › <Link href="/productos">Productos</Link>
        {p.tipo && (
          <>
            {" "}› <Link href={`/productos?tipo=${encodeURIComponent(p.tipo)}`}>{p.tipo}</Link>
          </>
        )}
      </nav>

      <div className="ficha">
        <div className="ficha-foto">
          {p.imagen ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={`/imagenes/${p.imagen}/grande`} alt={p.nombre} width={1000} height={800} />
          ) : (
            <div className="sin-foto">
              <IconoSinFoto />
              <span>Sin foto</span>
            </div>
          )}
        </div>

        <div className="ficha-info">
          <h1>{p.nombre}</h1>
          <div className="ficha-meta">
            {p.marca && <Link className="meta" href={`/productos?marca=${encodeURIComponent(p.marca)}`}>{p.marca}</Link>}
            {p.tipo && <Link className="meta" href={`/productos?tipo=${encodeURIComponent(p.tipo)}`}>{p.tipo}</Link>}
          </div>

          <div className="ficha-precio">{precio(p.precio)}</div>
          <span className={`estado ${p.disponible ? "estado-ok" : "estado-no"}`}>
            {p.disponible ? "Disponible" : "Agotado por el momento"}
          </span>

          {p.descripcion && <p className="ficha-desc">{p.descripcion}</p>}

          <dl className="ficha-datos">
            <div><dt>Código</dt><dd>{p.codigo}</dd></div>
            {p.codigoBarras && <div><dt>Código de barras</dt><dd>{p.codigoBarras}</dd></div>}
            {p.unidad && <div><dt>Se vende por</dt><dd>{p.unidad}</dd></div>}
          </dl>

          <div className="ficha-cta">
            {wa ? (
              <a className="boton boton-wa boton-grande" href={wa} target="_blank" rel="noopener noreferrer">
                <IconoWhatsapp />
                Pedir por WhatsApp
              </a>
            ) : (
              s.telefono && <span className="nota">Consultá al {s.telefono}</span>
            )}
            <p className="nota">El precio y la disponibilidad se confirman por WhatsApp antes de la compra.</p>
          </div>
        </div>
      </div>

      {relacionados.length > 0 && (
        <section className="seccion">
          <div className="seccion-cab">
            <h2>También te puede interesar</h2>
          </div>
          <div className="grilla">
            {relacionados.map((r) => (
              <ProductoTarjeta key={r.codigo} p={r} />
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
