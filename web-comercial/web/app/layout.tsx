import type { Metadata } from "next";
import Link from "next/link";
import "./globals.css";
import Buscador from "@/components/Buscador";
import { IconoWhatsapp } from "@/components/Iconos";
import { linkWhatsapp, sitio } from "@/lib/config";

// los datos del negocio vienen del entorno: se leen en cada pedido y no al compilar
export const dynamic = "force-dynamic";

export function generateMetadata(): Metadata {
  const s = sitio();
  return {
    metadataBase: new URL(s.url),
    title: { default: `${s.nombre} · Catálogo`, template: `%s · ${s.nombre}` },
    description: s.lema,
    openGraph: { siteName: s.nombre, locale: "es_PY", type: "website" },
  };
}

export default function RootLayout({ children }: { children: React.ReactNode }) {
  const s = sitio();
  const wa = linkWhatsapp(`Hola! Quiero hacer una consulta desde la web de ${s.nombre}.`);
  return (
    <html lang="es">
      <body>
        <header className="encabezado">
          <div className="contenedor encabezado-fila">
            <Link href="/" className="marca">
              <span className="marca-logo">{s.nombre.trim().charAt(0).toUpperCase()}</span>
              <span>{s.nombre}</span>
            </Link>
            <Buscador />
            {wa && (
              <a className="boton boton-wa enc-wa" href={wa} target="_blank" rel="noopener noreferrer">
                <IconoWhatsapp />
                <span>WhatsApp</span>
              </a>
            )}
          </div>
        </header>

        <main>{children}</main>

        <footer className="pie">
          <div className="contenedor pie-fila">
            <div>
              <strong>{s.nombre}</strong>
              <div>{s.lema}</div>
            </div>
            <div>
              {s.direccion && <div>{s.direccion}</div>}
              {s.horario && <div>{s.horario}</div>}
              {s.telefono && <div>Tel.: {s.telefono}</div>}
            </div>
            <div>
              <div>Los precios y la disponibilidad pueden variar.</div>
              <div>Consultá antes de venir por WhatsApp.</div>
            </div>
          </div>
        </footer>

        {wa && (
          <a className="wa-flotante" href={wa} target="_blank" rel="noopener noreferrer" aria-label="Escribinos por WhatsApp">
            <IconoWhatsapp />
          </a>
        )}
      </body>
    </html>
  );
}
