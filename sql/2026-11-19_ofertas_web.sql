-- Ofertas en la web: la vista producto_web publica el % de la promocion de descuento (tipo PORC) vigente de cada producto.
-- El programa hace este mismo cambio solo al iniciar sesion; este archivo es para correrlo a mano en pgAdmin si hace falta.
-- Requiere que existan las tablas promocion/promocion_item (se crean solas la primera vez que se abre Promociones y combos)
-- y la tabla producto_imagen (la crea el programa al iniciar).
CREATE OR REPLACE VIEW public.producto_web AS
SELECT p.codprodu AS codigo, p.nomprodu AS nombre, p.descrip AS descripcion, p.venta AS precio,
       p.stock AS stock, p.unidad_medida AS unidad, p.estante AS codigo_barras, p.imagen AS imagen,
       m.nombre AS marca, t.nombre AS tipo, pi.hash AS imagen_hash,
       po.pct AS oferta_pct, po.hasta AS oferta_hasta
FROM public.producto p
LEFT JOIN public.marca m ON m.id_marca = p.marca
LEFT JOIN public.tipo t ON t.id = p.tipo_id
LEFT JOIN public.producto_imagen pi ON pi.nombre = p.imagen
LEFT JOIN (SELECT producto_cod, max(porcentaje) AS pct,
                  (array_agg(hasta ORDER BY porcentaje DESC, hasta DESC NULLS FIRST))[1] AS hasta
           FROM public.promocion
           WHERE activa AND tipo = 'PORC' AND porcentaje > 0 AND porcentaje < 100
             AND (desde IS NULL OR desde <= CURRENT_DATE) AND (hasta IS NULL OR hasta >= CURRENT_DATE)
           GROUP BY producto_cod) po ON po.producto_cod = CAST(p.codprodu AS TEXT)
WHERE p.activo AND p.publicar_web;
