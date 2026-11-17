"use client";

export default function Error({ reset }: { error: Error; reset: () => void }) {
  return (
    <div className="contenedor">
      <div className="vacio panel" style={{ marginTop: 32 }}>
        <h2>No pudimos cargar el catálogo</h2>
        <p>Probá de nuevo en unos segundos.</p>
        <button className="boton boton-claro" onClick={() => reset()}>
          Reintentar
        </button>
      </div>
    </div>
  );
}
