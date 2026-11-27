-- Órdenes de trabajo (taller y gomería). La aplicación crea estas tablas sola la primera vez que se abre
-- "Órdenes de trabajo"; este script sirve solo para consultar o preparar la base a mano.

CREATE TABLE IF NOT EXISTS empleado (
    id           serial PRIMARY KEY,
    nombre       varchar(120) NOT NULL,
    ci           varchar(30),
    telefono     varchar(40),
    cargo        varchar(60),
    area         varchar(10) DEFAULT 'AMBOS',      -- TALLER, GOMERIA o AMBOS
    salario      bigint DEFAULT 0,
    comision_pct numeric(5,2) DEFAULT 0,           -- % sobre la mano de obra (solo si Parámetros > comisiones = SI)
    activo       boolean DEFAULT true
);

CREATE TABLE IF NOT EXISTS vehiculo (
    id         serial PRIMARY KEY,
    cliente_id integer,
    patente    varchar(20) NOT NULL,
    marca      varchar(60),
    modelo     varchar(60),
    anio       varchar(10),
    color      varchar(30),
    notas      text,
    activo     boolean DEFAULT true
);

CREATE TABLE IF NOT EXISTS orden_trabajo (
    id          serial PRIMARY KEY,
    numero      integer NOT NULL,
    fecha       timestamp DEFAULT now(),
    area        varchar(10) NOT NULL,              -- TALLER o GOMERIA
    cliente_id  integer,
    vehiculo_id integer,
    km          integer,
    problema    text,
    diagnostico text,
    empleado_id integer,
    estado      varchar(12) NOT NULL DEFAULT 'ABIERTA',  -- ABIERTA, EN PROCESO, TERMINADA, COBRADA, CANCELADA
    total       bigint DEFAULT 0,
    venta_cod   varchar(40),                        -- venta en la que se cobró
    fecha_cobro timestamp,
    usuario_id  integer
);

CREATE TABLE IF NOT EXISTS orden_trabajo_item (
    id           serial PRIMARY KEY,
    orden_id     integer NOT NULL,
    tipo         varchar(10) NOT NULL,              -- REPUESTO o SERVICIO (mano de obra)
    codprodu     varchar(40) NOT NULL,
    descripcion  varchar(200),
    cantidad     numeric(12,2) NOT NULL DEFAULT 1,
    costo        bigint DEFAULT 0,
    precio       bigint NOT NULL DEFAULT 0,
    empleado_id  integer,
    comision_pct numeric(5,2)                       -- si es NULL se usa la del empleado
);

CREATE TABLE IF NOT EXISTS comision_ot (
    id          serial PRIMARY KEY,
    orden_id    integer NOT NULL,
    empleado_id integer NOT NULL,
    base        bigint NOT NULL,
    pct         numeric(5,2) NOT NULL,
    monto       bigint NOT NULL,
    venta_cod   varchar(40),
    fecha       timestamp DEFAULT now(),
    pagada      boolean DEFAULT false,
    fecha_pago  timestamp
);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_indexes WHERE indexname = 'orden_trabajo_estado_idx') THEN
        CREATE INDEX orden_trabajo_estado_idx ON orden_trabajo (estado, area);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_indexes WHERE indexname = 'orden_trabajo_item_orden_idx') THEN
        CREATE INDEX orden_trabajo_item_orden_idx ON orden_trabajo_item (orden_id);
    END IF;
END $$;
