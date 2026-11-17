import { API_URL } from "@/lib/config";

/**
 * Fotos de los productos. En producción el servidor web (Caddy) las pide directo a la API; esta ruta cubre el
 * desarrollo local y cualquier instalación sin ese atajo.
 */
export async function GET(_req: Request, { params }: { params: Promise<{ hash: string; tam: string }> }) {
  const { hash, tam } = await params;
  if (!/^[0-9a-f]{64}$/.test(hash) || (tam !== "grande" && tam !== "mini")) {
    return new Response("No encontrada", { status: 404 });
  }
  const r = await fetch(`${API_URL}/api/imagenes/${hash}/${tam}`);
  if (!r.ok) return new Response("No encontrada", { status: 404 });
  return new Response(r.body, {
    headers: {
      "Content-Type": "image/jpeg",
      "Cache-Control": "public, max-age=31536000, immutable",
    },
  });
}
