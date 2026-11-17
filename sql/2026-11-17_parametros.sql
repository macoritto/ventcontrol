-- Parámetros del sistema (referencia). La aplicación crea esta tabla y carga los valores iniciales sola
-- la primera vez que se usa; este script solo sirve para consultar o preparar la base a mano.
CREATE TABLE IF NOT EXISTS parametro (
    clave               varchar(80) PRIMARY KEY,
    valor               text,
    imagen              bytea,              -- solo la fila 'empresa.logo' usa esta columna (logo en PNG)
    usuariomodificacion varchar(60),
    fechamodificacion   timestamp
);

-- Claves que usa el sistema (valor inicial entre paréntesis):
--   empresa.nombre, empresa.ruc, empresa.direccion, empresa.ciudad, empresa.telefono, empresa.correo, empresa.lema
--   moneda.nombre (Guaraníes), moneda.simbolo (Gs.), moneda.decimales (0), ticket.pie (GRACIAS POR SU PREFERENCIA!!)
--   iva.tasa1 (5), iva.tasa2 (10), ventas.dias_credito (30), stock.minimo (5)
--   timbrado.numero, timbrado.vigencia_desde, timbrado.vigencia_hasta, timbrado.establecimiento (001), timbrado.punto_expedicion (001)
--   empresa.logo  (imagen)
