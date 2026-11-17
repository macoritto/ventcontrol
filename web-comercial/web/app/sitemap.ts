import type { MetadataRoute } from "next";
import { mapa } from "@/lib/api";
import { sitio } from "@/lib/config";

export const dynamic = "force-dynamic";

export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  const s = sitio();
  let items: { codigo: string; actualizado: string }[] = [];
  try {
    items = await mapa();
  } catch {
    // sin API se devuelve solo lo fijo
  }
  return [
    { url: `${s.url}/`, changeFrequency: "daily", priority: 1 },
    { url: `${s.url}/productos`, changeFrequency: "daily", priority: 0.8 },
    ...items.map((i) => ({
      url: `${s.url}/productos/${encodeURIComponent(i.codigo)}`,
      lastModified: i.actualizado,
      changeFrequency: "weekly" as const,
      priority: 0.6,
    })),
  ];
}
