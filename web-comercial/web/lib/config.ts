/** Datos del negocio. Se leen del entorno en cada pedido, así que se cambian sin volver a compilar. */
export function sitio() {
  const url = (process.env.SITE_URL || "http://localhost:3000").replace(/\/+$/, "");
  return {
    nombre: process.env.SITE_NAME || "Mi Negocio",
    lema: process.env.SITE_TAGLINE || "Todo lo que necesitás, al mejor precio",
    url,
    whatsapp: (process.env.WHATSAPP || "").replace(/\D+/g, ""),
    telefono: process.env.PHONE || "",
    direccion: process.env.ADDRESS || "",
    horario: process.env.HOURS || "",
  };
}

export const API_URL = (process.env.API_URL || "http://localhost:8080").replace(/\/+$/, "");

export function linkWhatsapp(texto: string): string | null {
  const n = sitio().whatsapp;
  if (!n) return null;
  return `https://wa.me/${n}?text=${encodeURIComponent(texto)}`;
}
