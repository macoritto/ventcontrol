import { API_URL } from "./config";

export type Resumen = {
  codigo: string;
  nombre: string;
  precio: number;
  disponible: boolean;
  marca: string | null;
  tipo: string | null;
  imagen: string | null;
};

export type Detalle = {
  codigo: string;
  nombre: string;
  descripcion: string | null;
  precio: number;
  disponible: boolean;
  unidad: string | null;
  codigoBarras: string | null;
  marca: string | null;
  tipo: string | null;
  imagen: string | null;
};

export type Pagina = { items: Resumen[]; total: number; pagina: number; tam: number; paginas: number };
export type Faceta = { nombre: string; cantidad: number };
export type Filtros = { tipos: Faceta[]; marcas: Faceta[] };

export type Consulta = {
  q?: string;
  tipo?: string;
  marca?: string;
  disponibles?: boolean;
  orden?: string;
  pagina?: number;
  tam?: number;
};

/** El catálogo cambia cada tanto (el local sincroniza cada pocos minutos): se guarda un minuto en caché. */
const REVALIDAR = 60;

async function pedir<T>(ruta: string): Promise<T> {
  const r = await fetch(`${API_URL}${ruta}`, { next: { revalidate: REVALIDAR } });
  if (!r.ok) throw new Error(`La API respondió ${r.status} en ${ruta}`);
  return (await r.json()) as T;
}

export function buscar(c: Consulta): Promise<Pagina> {
  const p = new URLSearchParams();
  if (c.q) p.set("q", c.q);
  if (c.tipo) p.set("tipo", c.tipo);
  if (c.marca) p.set("marca", c.marca);
  if (c.disponibles) p.set("disponibles", "true");
  if (c.orden) p.set("orden", c.orden);
  p.set("pagina", String(c.pagina ?? 1));
  p.set("tam", String(c.tam ?? 24));
  return pedir<Pagina>(`/api/productos?${p.toString()}`);
}

export async function producto(codigo: string): Promise<Detalle | null> {
  const r = await fetch(`${API_URL}/api/productos/${encodeURIComponent(codigo)}`, { next: { revalidate: REVALIDAR } });
  if (r.status === 404) return null;
  if (!r.ok) throw new Error(`La API respondió ${r.status} al pedir el producto`);
  return (await r.json()) as Detalle;
}

export function filtros(): Promise<Filtros> {
  return pedir<Filtros>("/api/filtros");
}

export function mapa(): Promise<{ codigo: string; actualizado: string }[]> {
  return pedir("/api/mapa");
}
