-- =====================================================================================
-- Normalización (3FN) de curso y estadísticas - noviembre 2026
--
-- ¿Hace falta correrlo? Sólo si tu base oficia_local YA TENÍA datos de la versión anterior.
-- Si es una base de pruebas, es más simple (y lo recomendado) borrarla en phpMyAdmin con
--     DROP DATABASE oficia_local;
-- y arrancar el backend: se vuelve a crear sola e importa los cursos y las estadísticas.
--
-- Cómo correrlo: con el backend APAGADO, UNA sola vez, desde la pestaña SQL de phpMyAdmin
-- con la base oficia_local seleccionada. Exportá un respaldo antes.
-- =====================================================================================

-- 1) curso: columnas que nunca se llenaron (los datos de origen no las traen).
--    La edad se guarda una sola vez, como texto, en edad_destinatarios.
ALTER TABLE curso DROP COLUMN turno, DROP COLUMN edad_minima, DROP COLUMN edad_maxima;

-- 2) estadistica_ipiec: pasa a guardar sólo la medición (indicador_id, dimension_id, fecha, valor).
--    La unidad y la fuente viven ahora en la tabla indicador, y las ramas / niveles de instrucción
--    en dimension_estadistica. Los datos se reimportan solos desde los CSV al arrancar el backend,
--    así que alcanza con borrar la tabla vieja: Hibernate crea las tres tablas nuevas.
DROP TABLE IF EXISTS estadistica_ipiec;

-- 3) institucion: el teléfono de contacto pasa a su propia columna (antes estaba dentro del texto de curso.horario).
--    Al arrancar, el backend mueve solo los teléfonos de curso.horario a institucion.telefono y deja el horario limpio.
--    Hibernate crea la columna solo; si preferís agregarla a mano:
ALTER TABLE institucion ADD COLUMN telefono VARCHAR(80) NULL;

-- 4) curso: se quitó el seguimiento de páginas (scraping). Quedan url_fuente (el enlace del curso) y el resto de los datos.
ALTER TABLE curso DROP COLUMN estado_scraping, DROP COLUMN fecha_ultimo_intento, DROP COLUMN fecha_ultimo_scraping, DROP COLUMN ultimo_error;

-- 5) Se quitaron las ofertas laborales (no se mostraban en la web). Si algún día vuelven, se agrega de nuevo la entidad y Hibernate crea la tabla.
DROP TABLE IF EXISTS oferta_laboral;
