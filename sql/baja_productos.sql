-- Baja logica de productos (VentControl). Es el mismo cambio que hace el programa solo al iniciar sesion.
-- Se puede ejecutar a mano en pgAdmin sobre la base del sistema; es seguro correrlo mas de una vez.
ALTER TABLE public.producto ADD COLUMN IF NOT EXISTS activo boolean NOT NULL DEFAULT true;
ALTER TABLE public.producto ADD COLUMN IF NOT EXISTS publicar_web boolean NOT NULL DEFAULT true;
ALTER TABLE public.producto ADD COLUMN IF NOT EXISTS baja_fecha timestamp;
ALTER TABLE public.producto ADD COLUMN IF NOT EXISTS baja_motivo text;
CREATE OR REPLACE VIEW public.producto_web AS
SELECT p.codprodu AS codigo, p.nomprodu AS nombre, p.descrip AS descripcion, p.venta AS precio,
       p.stock AS stock, p.unidad_medida AS unidad, p.estante AS codigo_barras, p.imagen AS imagen,
       m.nombre AS marca, t.nombre AS tipo
FROM public.producto p
LEFT JOIN public.marca m ON m.id_marca = p.marca
LEFT JOIN public.tipo t ON t.id = p.tipo_id
WHERE p.activo AND p.publicar_web;
