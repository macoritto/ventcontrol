import Link from "next/link";

/** Números de página con "…" cuando son muchas. */
function numeros(actual: number, total: number): (number | "…")[] {
  const r: (number | "…")[] = [];
  const mostrar = new Set<number>([1, total, actual, actual - 1, actual + 1, actual - 2, actual + 2]);
  let anterior = 0;
  for (let i = 1; i <= total; i++) {
    if (!mostrar.has(i)) continue;
    if (i - anterior > 1) r.push("…");
    r.push(i);
    anterior = i;
  }
  return r;
}

export default function Paginacion({ actual, total, enlace }: { actual: number; total: number; enlace: (p: number) => string }) {
  if (total <= 1) return null;
  return (
    <nav className="paginas" aria-label="Páginas">
      {actual > 1 ? <Link href={enlace(actual - 1)}>‹ Anterior</Link> : <span className="gris">‹ Anterior</span>}
      {numeros(actual, total).map((n, i) =>
        n === "…" ? (
          <span key={`g${i}`} className="gris">…</span>
        ) : n === actual ? (
          <span key={n} className="actual" aria-current="page">{n}</span>
        ) : (
          <Link key={n} href={enlace(n)}>{n}</Link>
        ),
      )}
      {actual < total ? <Link href={enlace(actual + 1)}>Siguiente ›</Link> : <span className="gris">Siguiente ›</span>}
    </nav>
  );
}
