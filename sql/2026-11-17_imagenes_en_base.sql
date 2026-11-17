-- Fotos de productos dentro de la base (el programa lo crea solo al iniciar; este script es por si se prefiere hacerlo a mano).
-- La columna producto.imagen sigue guardando el nombre de la foto, que es la clave de esta tabla.
CREATE TABLE IF NOT EXISTS public.producto_imagen (
    nombre  text PRIMARY KEY,
    codprodu text,
    tipo    text NOT NULL DEFAULT 'image/jpeg',
    datos   bytea NOT NULL,
    hash    text NOT NULL,
    bytes   integer NOT NULL,
    fecha   timestamp NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS producto_imagen_cod ON public.producto_imagen (codprodu);
