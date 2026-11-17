-- Promociones y combos (referencia). El sistema crea estas tablas solo la primera vez que se usan
-- (Promociones.asegurarEsquema); este archivo es para tenerlas documentadas o crearlas a mano.

CREATE TABLE IF NOT EXISTS promocion (
    id            SERIAL PRIMARY KEY,
    nombre        VARCHAR(120) NOT NULL,
    tipo          VARCHAR(10)  NOT NULL,          -- NXM | PORC | PRECIO | COMBO
    producto_cod  VARCHAR(30),                    -- NXM, PORC y PRECIO: producto de la promoción
    lleva         INTEGER,                        -- NXM: el cliente lleva N ...
    paga          INTEGER,                        -- NXM: ... y paga M
    porcentaje    NUMERIC(6,2),                   -- PORC: % de descuento
    cant_min      INTEGER,                        -- PRECIO: cantidad del paquete
    precio        BIGINT,                         -- PRECIO: precio del paquete / COMBO: precio del combo
    desde         DATE,                           -- vigencia (null = sin límite)
    hasta         DATE,
    activa        BOOLEAN NOT NULL DEFAULT TRUE,
    creado        TIMESTAMP DEFAULT now(),
    usuario       VARCHAR(60)
);

CREATE TABLE IF NOT EXISTS promocion_item (       -- productos de un combo
    promocion_id  INTEGER NOT NULL REFERENCES promocion(id) ON DELETE CASCADE,
    producto_cod  VARCHAR(30) NOT NULL,
    cantidad      NUMERIC(12,3) NOT NULL DEFAULT 1
);
