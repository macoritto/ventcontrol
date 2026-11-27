-- Pasa a la categoría (tipo) DETAILING todos los productos de las marcas VONIXX, DETAILPRO, VINTEX y AMERICA.
-- Si el tipo DETAILING no existe, lo crea. Se puede ejecutar más de una vez sin problema.
-- Ejecutar sobre la base del sistema (la de ventcontrol) con pgAdmin o psql.

-- PASO 1 (opcional): ver qué productos se van a cambiar, con su tipo actual
SELECT p.codprodu AS codigo, p.nomprodu AS producto, m.nombre AS marca, t.nombre AS tipo_actual
FROM producto p
JOIN marca m ON m.id_marca = p.marca
LEFT JOIN tipo t ON t.id = p.tipo_id
WHERE upper(trim(m.nombre)) IN ('VONIXX', 'DETAILPRO', 'VINTEX', 'AMERICA', 'AMÉRICA')
ORDER BY m.nombre, p.nomprodu;

-- PASO 2: crear el tipo (si falta) y mover los productos
DO $$
DECLARE
    v_id     tipo.id%TYPE;
    v_cambio integer;
BEGIN
    SELECT id INTO v_id FROM tipo WHERE upper(trim(nombre)) = 'DETAILING' LIMIT 1;
    IF v_id IS NULL THEN
        SELECT coalesce(max(id), 0) + 1 INTO v_id FROM tipo;
        INSERT INTO tipo (id, nombre) VALUES (v_id, 'DETAILING');
        RAISE NOTICE 'Tipo DETAILING creado con id %', v_id;
    ELSE
        RAISE NOTICE 'El tipo DETAILING ya existía (id %)', v_id;
    END IF;

    UPDATE producto p
       SET tipo_id = v_id
      FROM marca m
     WHERE m.id_marca = p.marca
       AND upper(trim(m.nombre)) IN ('VONIXX', 'DETAILPRO', 'VINTEX', 'AMERICA', 'AMÉRICA')
       AND p.tipo_id IS DISTINCT FROM v_id;
    GET DIAGNOSTICS v_cambio = ROW_COUNT;
    RAISE NOTICE 'Productos movidos a DETAILING: %', v_cambio;
END $$;

-- PASO 3 (opcional): verificar cuántos quedaron en DETAILING por marca
SELECT m.nombre AS marca, count(*) AS productos
FROM producto p
JOIN marca m ON m.id_marca = p.marca
JOIN tipo t ON t.id = p.tipo_id
WHERE upper(t.nombre) = 'DETAILING'
GROUP BY m.nombre
ORDER BY m.nombre;
