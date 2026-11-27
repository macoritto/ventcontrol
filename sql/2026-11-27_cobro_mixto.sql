-- Cobro de una venta con varios medios (ej. efectivo + transferencia).
-- El sistema crea esta tabla solo la primera vez que se usa. Este archivo es por si prefiere crearla a mano.
-- La venta al contado queda con medio_pago = 'Mixto' y cada parte se guarda aqui.
-- (La entrega de una venta a credito se guarda como varios cobros en la tabla pago.)
CREATE TABLE IF NOT EXISTS venta_cobro_medio (
    id        serial PRIMARY KEY,
    codventa  varchar(30) NOT NULL,
    medio     varchar(20) NOT NULL,
    cuenta_id integer,
    monto     bigint NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_venta_cobro_medio_venta ON venta_cobro_medio (codventa);
