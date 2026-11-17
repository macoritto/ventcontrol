-- Usuario de SOLO LECTURA para el sincronizador de la web. Se corre una vez, en la base del sistema del local
-- (con un usuario administrador de Postgres, por ejemplo postgres). Cambiar la clave antes de ejecutar.
--
-- Puede leer únicamente la vista pública del catálogo y las fotos. No ve costos, clientes, ventas ni usuarios,
-- y no puede modificar nada.

CREATE ROLE web_sync LOGIN PASSWORD 'CAMBIAR-ESTA-CLAVE';

-- reemplazar macocar por el nombre de tu base
GRANT CONNECT ON DATABASE macocar TO web_sync;
GRANT USAGE ON SCHEMA public TO web_sync;

-- la vista usa los permisos de su dueño, por eso no hace falta dar acceso a la tabla producto
GRANT SELECT ON public.producto_web TO web_sync;
GRANT SELECT ON public.producto_imagen TO web_sync;
