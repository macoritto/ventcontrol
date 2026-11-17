-- Base de la web comercial (la base propia de la web, NO la del sistema del local).
-- Se aplica sola al arrancar la API (spring.sql.init). Es idempotente.

CREATE TABLE IF NOT EXISTS catalogo_producto (
    codigo        text PRIMARY KEY,
    nombre        text NOT NULL,
    descripcion   text,
    precio        bigint NOT NULL DEFAULT 0,
    disponible    boolean NOT NULL DEFAULT true,
    unidad        text,
    codigo_barras text,
    marca         text,
    tipo          text,
    imagen_hash   text,
    visible       boolean NOT NULL DEFAULT true,
    huella        text NOT NULL,
    busqueda      text NOT NULL DEFAULT '',
    actualizado   timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS catalogo_producto_tipo ON catalogo_producto (tipo) WHERE visible;
CREATE INDEX IF NOT EXISTS catalogo_producto_marca ON catalogo_producto (marca) WHERE visible;
CREATE INDEX IF NOT EXISTS catalogo_producto_actualizado ON catalogo_producto (actualizado DESC) WHERE visible;

CREATE TABLE IF NOT EXISTS catalogo_imagen (
    hash   text NOT NULL,
    tam    text NOT NULL,
    datos  bytea NOT NULL,
    creado timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (hash, tam)
);

CREATE TABLE IF NOT EXISTS catalogo_sync (
    id        integer PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    ultima    timestamptz,
    productos integer
);
