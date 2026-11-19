-- Logos de las marcas (se muestran en la franja "Marcas con las que trabajamos" de la web).
-- El sistema crea esto solo la primera vez que se abre Registros > Logos de marcas. Este script es opcional
-- (sirve para dejarlo listo antes, con un usuario que pueda crear tablas) y se puede correr más de una vez.

CREATE TABLE IF NOT EXISTS public.marca_logo (
    id_marca integer PRIMARY KEY,
    datos    bytea NOT NULL,
    tipo     text NOT NULL DEFAULT 'image/png',
    hash     text NOT NULL,
    fecha    timestamp NOT NULL DEFAULT now()
);

CREATE OR REPLACE VIEW public.marca_logo_web AS
    SELECT m.nombre AS nombre, l.datos AS datos
    FROM public.marca_logo l
    JOIN public.marca m ON m.id_marca = l.id_marca;
