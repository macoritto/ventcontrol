/** 35000 -> "35.000 Gs." */
export function precio(n: number): string {
  if (!n || n <= 0) return "Consultar";
  return `${Math.round(n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ".")} Gs.`;
}

/** Para armar enlaces del listado conservando los filtros. */
export function enlaceListado(base: Record<string, string | undefined>, cambios: Record<string, string | undefined> = {}): string {
  const p = new URLSearchParams();
  const todo = { ...base, ...cambios };
  for (const [k, v] of Object.entries(todo)) {
    if (v !== undefined && v !== "") p.set(k, v);
  }
  const s = p.toString();
  return s ? `/productos?${s}` : "/productos";
}
