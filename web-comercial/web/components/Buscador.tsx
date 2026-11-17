export default function Buscador({ q, autoFocus }: { q?: string; autoFocus?: boolean }) {
  return (
    <form action="/productos" method="get" className="buscador" role="search">
      <input type="search" name="q" defaultValue={q ?? ""} placeholder="¿Qué estás buscando?" aria-label="Buscar productos" autoFocus={autoFocus} />
      <button type="submit">Buscar</button>
    </form>
  );
}
