-- Elimina las marcas que no tienen ningún producto asignado (VentControl).
-- Correr en pgAdmin / DBeaver sobre la base del sistema. Hacer un backup antes.
--
-- Qué hace:
--   * Una marca "tiene producto" si algún registro de public.producto la usa, incluso un producto dado de baja
--     (así no se pierde la marca de algo que se puede reactivar).
--   * No toca la marca PREDETERMINADO, que el sistema usa por defecto al cargar productos.
--   * Borra también los logos de esas marcas (tabla marca_logo).
--   * Si alguna otra tabla usa una de esas marcas, Postgres frena y no se borra nada.

-- 1) VISTA PREVIA: marcas que se van a eliminar. Correr esto primero y revisar la lista.
SELECT m.id_marca, m.nombre
FROM public.marca m
WHERE upper(trim(m.nombre)) <> 'PREDETERMINADO'
  AND NOT EXISTS (SELECT 1 FROM public.producto p WHERE p.marca = m.id_marca)
ORDER BY m.nombre;

-- 2) ELIMINAR (todo o nada). Se muestra cuántas se borraron.
BEGIN;

DO $$
DECLARE
    borradas integer;
BEGIN
    -- logos de las marcas que se van a borrar (la tabla puede no existir todavía)
    IF to_regclass('public.marca_logo') IS NOT NULL THEN
        DELETE FROM public.marca_logo l
        WHERE EXISTS (
            SELECT 1 FROM public.marca m
            WHERE m.id_marca = l.id_marca
              AND upper(trim(m.nombre)) <> 'PREDETERMINADO'
              AND NOT EXISTS (SELECT 1 FROM public.producto p WHERE p.marca = m.id_marca)
        );
    END IF;

    DELETE FROM public.marca m
    WHERE upper(trim(m.nombre)) <> 'PREDETERMINADO'
      AND NOT EXISTS (SELECT 1 FROM public.producto p WHERE p.marca = m.id_marca);
    GET DIAGNOSTICS borradas = ROW_COUNT;

    RAISE NOTICE 'Marcas eliminadas: %', borradas;
END $$;

COMMIT;
