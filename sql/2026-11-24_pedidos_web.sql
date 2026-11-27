-- Pedidos de la tienda online (gestor de envios).
-- El sistema crea estas tablas solo la primera vez que se abre "Pedidos web". Este archivo es por si prefiere crearlas a mano.
CREATE TABLE IF NOT EXISTS public.pedido_web_param (clave varchar(40) PRIMARY KEY, valor varchar(300));

CREATE TABLE IF NOT EXISTS public.pedido_web (
    id serial PRIMARY KEY,
    numero_web bigint NOT NULL UNIQUE,
    token varchar(40),
    pagado_en timestamp,
    recibido timestamp NOT NULL DEFAULT now(),
    cliente varchar(150),
    documento varchar(30),
    telefono varchar(30),
    email varchar(150),
    entrega varchar(10) NOT NULL,
    ciudad varchar(100),
    direccion varchar(250),
    referencia varchar(250),
    notas varchar(400),
    subtotal bigint NOT NULL DEFAULT 0,
    envio bigint NOT NULL DEFAULT 0,
    total bigint NOT NULL DEFAULT 0,
    estado varchar(12) NOT NULL DEFAULT 'NUEVO',
    guia varchar(80),
    pendiente_nube boolean NOT NULL DEFAULT false,
    actualizado timestamp NOT NULL DEFAULT now(),
    usuario_id integer
);

CREATE TABLE IF NOT EXISTS public.pedido_web_item (
    pedido_id integer NOT NULL REFERENCES public.pedido_web(id) ON DELETE CASCADE,
    codigo varchar(80),
    nombre varchar(250),
    cantidad integer NOT NULL,
    precio_unit bigint NOT NULL DEFAULT 0,
    subtotal bigint NOT NULL DEFAULT 0
);
