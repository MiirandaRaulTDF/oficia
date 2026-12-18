-- ============================================================================
-- OficIA: migración única del modelo de datos (noviembre 2026)
--
-- CUÁNDO USARLO: sólo si ya tenés una base `oficia_local` con datos que querés
-- conservar. Si no, dejá que Hibernate (ddl-auto=update) cree todo de cero.
-- ANTES: exportá un respaldo (phpMyAdmin > Exportar, o mysqldump).
-- CÓMO: con el backend APAGADO, una sola vez. Si falla, restaurá el respaldo.
-- NO FUE PROBADO contra una base MySQL real: revisalo línea por línea.
--
-- QUÉ HACE:
--   1) sector_industrial -> sector_laboral
--   2) nombre, apellido, localidad y avisos pasan de `usuario` a `persona`
--   3) la recuperación de contraseña pasa de `persona` a `usuario`
--   4) los datos de orientación pasan de `persona` a la nueva `perfil_laboral`
--   5) se eliminan empresa, institucion_educativa y consulta (no se usaban)
--   6) curso.rubro / curso.tipo se reemplazan por sector_id / categoria_id
-- ============================================================================
USE oficia_local;

-- 1) Nombre correcto de la tabla de rubros.
RENAME TABLE sector_industrial TO sector_laboral;

-- 2) Datos personales: de usuario a persona.
ALTER TABLE persona
    ADD COLUMN nombre VARCHAR(100) NOT NULL DEFAULT '',
    ADD COLUMN apellido VARCHAR(100) NOT NULL DEFAULT '',
    ADD COLUMN localidad VARCHAR(120) NULL,
    ADD COLUMN recibir_notificaciones BIT(1) NOT NULL DEFAULT b'0';
UPDATE persona p JOIN usuario u ON u.id = p.id
SET p.nombre = COALESCE(u.nombre, ''), p.apellido = COALESCE(u.apellido, ''),
    p.localidad = u.localidad, p.recibir_notificaciones = u.recibir_notificaciones;

-- 3) Recuperación de contraseña: de persona a usuario (es un dato de la cuenta).
ALTER TABLE usuario
    ADD COLUMN recuperacion_hash VARCHAR(64) NULL,
    ADD COLUMN recuperacion_vence DATETIME(6) NULL,
    ADD COLUMN recuperacion_solicitada DATETIME(6) NULL;
UPDATE usuario u JOIN persona p ON p.id = u.id
SET u.recuperacion_hash = p.recuperacion_hash, u.recuperacion_vence = p.recuperacion_vence,
    u.recuperacion_solicitada = p.recuperacion_solicitada;

-- 4) Perfil laboral: tabla nueva con una fila por persona.
CREATE TABLE perfil_laboral (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    anios_experiencia INT NULL,
    sector_previo VARCHAR(255) NULL,
    nivel_educativo VARCHAR(255) NULL,
    disponibilidad_horaria VARCHAR(255) NULL,
    situacion_actual VARCHAR(255) NULL,
    intereses VARCHAR(300) NULL,
    comentario_libre VARCHAR(1200) NULL,
    persona_tmp INT NULL
) ENGINE=InnoDB;
INSERT INTO perfil_laboral (anios_experiencia, sector_previo, nivel_educativo, disponibilidad_horaria,
                            situacion_actual, intereses, comentario_libre, persona_tmp)
SELECT anios_experiencia, sector_previo, nivel_educativo, disponibilidad_horaria,
       situacion_actual, intereses, comentario_libre, id
FROM persona;
ALTER TABLE persona ADD COLUMN perfil_id INT NULL;
UPDATE persona p JOIN perfil_laboral f ON f.persona_tmp = p.id SET p.perfil_id = f.id;
ALTER TABLE persona ADD CONSTRAINT fk_persona_perfil FOREIGN KEY (perfil_id) REFERENCES perfil_laboral (id);

-- Habilidades: de persona_habilidades a perfil_laboral_habilidades.
CREATE TABLE perfil_laboral_habilidades (
    perfil_laboral_id INT NOT NULL,
    habilidades VARCHAR(255) NULL,
    CONSTRAINT fk_perfil_habilidades FOREIGN KEY (perfil_laboral_id) REFERENCES perfil_laboral (id)
) ENGINE=InnoDB;
INSERT INTO perfil_laboral_habilidades (perfil_laboral_id, habilidades)
SELECT f.id, h.habilidades
FROM persona_habilidades h JOIN perfil_laboral f ON f.persona_tmp = h.persona_id;
ALTER TABLE perfil_laboral DROP COLUMN persona_tmp;
DROP TABLE persona_habilidades;

-- Columnas que ya no van en las tablas de origen.
ALTER TABLE usuario DROP COLUMN nombre, DROP COLUMN apellido, DROP COLUMN localidad, DROP COLUMN recibir_notificaciones;
ALTER TABLE persona
    DROP COLUMN recuperacion_hash, DROP COLUMN recuperacion_vence, DROP COLUMN recuperacion_solicitada,
    DROP COLUMN anios_experiencia, DROP COLUMN sector_previo, DROP COLUMN nivel_educativo,
    DROP COLUMN disponibilidad_horaria, DROP COLUMN situacion_actual, DROP COLUMN intereses,
    DROP COLUMN comentario_libre;

-- Roles que ya no existen en el código.
UPDATE usuario SET tipo = 'PERSONA' WHERE tipo IN ('OPERARIO', 'EMPRESA', 'INSTITUCION_EDUCATIVA');

-- 5) Tablas eliminadas. Primero se sueltan las claves foráneas que las apuntaban.
--    (Los nombres de las claves los generó Hibernate: se buscan en information_schema.)
SET @fk := (SELECT CONSTRAINT_NAME FROM information_schema.KEY_COLUMN_USAGE
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'curso'
              AND COLUMN_NAME = 'institucion_educativa_id' AND REFERENCED_TABLE_NAME IS NOT NULL LIMIT 1);
SET @sql := IF(@fk IS NULL, 'SELECT 1', CONCAT('ALTER TABLE curso DROP FOREIGN KEY ', @fk));
PREPARE paso FROM @sql; EXECUTE paso; DEALLOCATE PREPARE paso;
ALTER TABLE curso DROP COLUMN institucion_educativa_id;

SET @fk := (SELECT CONSTRAINT_NAME FROM information_schema.KEY_COLUMN_USAGE
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'oferta_laboral'
              AND COLUMN_NAME = 'empresa_id' AND REFERENCED_TABLE_NAME IS NOT NULL LIMIT 1);
SET @sql := IF(@fk IS NULL, 'SELECT 1', CONCAT('ALTER TABLE oferta_laboral DROP FOREIGN KEY ', @fk));
PREPARE paso FROM @sql; EXECUTE paso; DEALLOCATE PREPARE paso;
ALTER TABLE oferta_laboral DROP COLUMN empresa_id;

DROP TABLE IF EXISTS empresa;
DROP TABLE IF EXISTS institucion_educativa;
DROP TABLE IF EXISTS consulta;

-- 6) curso.rubro / curso.tipo repetían lo que dicen sector y categoría.
INSERT INTO sector_laboral (nombre, descripcion)
SELECT DISTINCT TRIM(c.rubro), 'Rubro migrado desde el catálogo de cursos'
FROM curso c LEFT JOIN sector_laboral s ON LOWER(s.nombre) = LOWER(TRIM(c.rubro))
WHERE c.rubro IS NOT NULL AND TRIM(c.rubro) <> '' AND s.id IS NULL;
UPDATE curso c JOIN sector_laboral s ON LOWER(s.nombre) = LOWER(TRIM(c.rubro))
SET c.sector_id = s.id
WHERE c.sector_id IS NULL AND c.rubro IS NOT NULL AND TRIM(c.rubro) <> '';

INSERT INTO categoria_curso (nombre, descripcion)
SELECT DISTINCT TRIM(c.tipo), 'Categoría migrada desde el catálogo de cursos'
FROM curso c LEFT JOIN categoria_curso k ON LOWER(k.nombre) = LOWER(TRIM(c.tipo))
WHERE c.tipo IS NOT NULL AND TRIM(c.tipo) <> '' AND k.id IS NULL;
UPDATE curso c JOIN categoria_curso k ON LOWER(k.nombre) = LOWER(TRIM(c.tipo))
SET c.categoria_id = k.id
WHERE c.categoria_id IS NULL AND c.tipo IS NOT NULL AND TRIM(c.tipo) <> '';

-- Verificá antes de borrar:  SELECT COUNT(*) FROM curso WHERE rubro IS NOT NULL AND sector_id IS NULL;  (debe dar 0)
-- Si da 0, descomentá:
-- ALTER TABLE curso DROP COLUMN rubro, DROP COLUMN tipo;

-- ---------------------------------------------------------------------------
-- Ronda 3: motor_generacion ahora es un enum (EvaluacionIA.Motor: GEMINI o LOCAL).
-- Se guarda el mismo texto, así que no hay cambios de columna; sólo se normalizan
-- valores viejos que no pertenezcan al enum para que Hibernate pueda leerlos.
-- ---------------------------------------------------------------------------
UPDATE evaluacionia SET motor_generacion = 'LOCAL'
WHERE motor_generacion IS NOT NULL AND motor_generacion NOT IN ('GEMINI', 'LOCAL');

-- ---------------------------------------------------------------------------
-- Ronda 4: sectores como colección, e Institucion / Empresa como tablas.
-- ORDEN (importante):
--   1. Hacer una copia de seguridad de oficia_local.
--   2. Si todavía no corriste los bloques anteriores de este archivo, corrélos primero
--      (el bloque inicial elimina las tablas viejas `empresa` e `institucion_educativa`,
--      que tenían otra estructura y chocarían con las nuevas).
--   3. Arrancar el backend UNA vez: Hibernate crea institucion, empresa, evaluacionia_sectores
--      y agrega curso.institucion_id y oferta_laboral.empresa_id (no borra nada).
--   4. Apagar el backend y correr este bloque. Es repetible: no duplica filas.
--   5. Arrancar de nuevo y verificar las consultas de control del final.
-- ---------------------------------------------------------------------------

-- Sectores recomendados: de texto "A, B" a una fila por sector (máximo dos, con su orden).
INSERT INTO evaluacionia_sectores (evaluacionia_id, orden, sectores)
SELECT e.id, 0, TRIM(SUBSTRING_INDEX(e.sectores_recomendados, ',', 1))
FROM evaluacionia e
WHERE e.sectores_recomendados IS NOT NULL AND TRIM(e.sectores_recomendados) <> ''
  AND NOT EXISTS (SELECT 1 FROM evaluacionia_sectores s WHERE s.evaluacionia_id = e.id AND s.orden = 0);

INSERT INTO evaluacionia_sectores (evaluacionia_id, orden, sectores)
SELECT e.id, 1, TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(e.sectores_recomendados, ',', 2), ',', -1))
FROM evaluacionia e
WHERE e.sectores_recomendados LIKE '%,%'
  AND NOT EXISTS (SELECT 1 FROM evaluacionia_sectores s WHERE s.evaluacionia_id = e.id AND s.orden = 1);

-- Instituciones: un registro por nombre distinto y cada curso apunta a la suya.
INSERT INTO institucion (nombre)
SELECT DISTINCT TRIM(c.institucion_nombre)
FROM curso c LEFT JOIN institucion i ON LOWER(i.nombre) = LOWER(TRIM(c.institucion_nombre))
WHERE c.institucion_nombre IS NOT NULL AND TRIM(c.institucion_nombre) <> '' AND i.id IS NULL;
UPDATE curso c JOIN institucion i ON LOWER(i.nombre) = LOWER(TRIM(c.institucion_nombre))
SET c.institucion_id = i.id
WHERE c.institucion_id IS NULL AND c.institucion_nombre IS NOT NULL;

-- Empresas: igual, para las ofertas laborales.
INSERT INTO empresa (nombre)
SELECT DISTINCT TRIM(o.empresa_nombre)
FROM oferta_laboral o LEFT JOIN empresa e ON LOWER(e.nombre) = LOWER(TRIM(o.empresa_nombre))
WHERE o.empresa_nombre IS NOT NULL AND TRIM(o.empresa_nombre) <> '' AND e.id IS NULL;
UPDATE oferta_laboral o JOIN empresa e ON LOWER(e.nombre) = LOWER(TRIM(o.empresa_nombre))
SET o.empresa_id = e.id
WHERE o.empresa_id IS NULL AND o.empresa_nombre IS NOT NULL;

-- Controles (los tres deben dar 0):
-- SELECT COUNT(*) FROM curso WHERE institucion_nombre IS NOT NULL AND TRIM(institucion_nombre) <> '' AND institucion_id IS NULL;
-- SELECT COUNT(*) FROM oferta_laboral WHERE empresa_nombre IS NOT NULL AND TRIM(empresa_nombre) <> '' AND empresa_id IS NULL;
-- SELECT COUNT(*) FROM evaluacionia e WHERE e.sectores_recomendados IS NOT NULL AND TRIM(e.sectores_recomendados) <> ''
--   AND NOT EXISTS (SELECT 1 FROM evaluacionia_sectores s WHERE s.evaluacionia_id = e.id);
-- Si dan 0, y después de probar la aplicación, podés descomentar:
-- ALTER TABLE curso DROP COLUMN institucion_nombre;
-- ALTER TABLE oferta_laboral DROP COLUMN empresa_nombre;
-- ALTER TABLE evaluacionia DROP COLUMN sectores_recomendados;

-- ============================================================================
-- Ronda de nombres (noviembre 2026): evaluacionia -> evaluacion
--   * la tabla deja de llamarse "evaluacionia" (el nombre no decía qué guarda)
--   * respuesta_json guardaba en realidad el plan en texto: pasa a plan_personalizado
--   * perfil_json y contexto_estadistico se escribían pero nunca se leían: se eliminan
-- SI TU BASE ES SOLO DE PRUEBAS, es más simple hacer DROP DATABASE oficia_local y dejar
-- que Hibernate cree todo de nuevo al arrancar (no hace falta correr nada de esto).
-- ============================================================================
RENAME TABLE evaluacionia TO evaluacion;
RENAME TABLE evaluacionia_sectores TO evaluacion_sectores;
ALTER TABLE evaluacion_sectores CHANGE evaluacionia_id evaluacion_id INT NOT NULL;
ALTER TABLE evaluacion CHANGE respuesta_json plan_personalizado LONGTEXT NULL;
ALTER TABLE evaluacion DROP COLUMN perfil_json, DROP COLUMN contexto_estadistico;

-- ============================================================================
-- Fusiones (noviembre 2026): de 18 a 15 tablas
--   * empresa          -> columna oferta_laboral.empresa (texto)
--   * fuente_scraping  -> columnas de curso (estado_scraping, fecha_ultimo_intento,
--                         fecha_ultimo_scraping, ultimo_error)
--   * curso_etiquetas  -> se elimina: rubro y tipo ya estan en habilidad / curso_habilidad
-- SI TU BASE ES SOLO DE PRUEBAS, hace DROP DATABASE oficia_local y arranca el backend:
-- no hace falta correr nada de esto. Si queres conservar datos: apaga el backend, arranca
-- UNA vez (Hibernate agrega las columnas nuevas), apagalo, y ejecuta este bloque.
-- ============================================================================
UPDATE oferta_laboral o JOIN empresa e ON e.id = o.empresa_id SET o.empresa = e.nombre;
-- La columna vieja empresa_id queda sin uso (es inofensiva); se borran las tablas sin chequear las claves foraneas.
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE empresa;

UPDATE curso c JOIN fuente_scraping f ON f.curso_id = c.id
SET c.estado_scraping = CASE WHEN f.activo = 1 THEN f.estado ELSE 'INACTIVA' END,
    c.fecha_ultimo_intento = f.fecha_ultimo_intento,
    c.fecha_ultimo_scraping = f.fecha_ultimo_scraping,
    c.ultimo_error = f.ultimo_error;
DROP TABLE fuente_scraping;

DROP TABLE curso_etiquetas;
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- Ultima fusion: habilidad y curso_habilidad se eliminan. Solo repetian el sector y la
-- categoria de cada curso (que ya estan en curso.sector_id y curso.categoria_id).
-- Con DROP DATABASE oficia_local no hace falta correr esto.
-- ============================================================================
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS curso_habilidad;
DROP TABLE IF EXISTS habilidad;
SET FOREIGN_KEY_CHECKS = 1;
