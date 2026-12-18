# Base de datos local

1. Iniciá MySQL/MariaDB desde XAMPP.
2. No hace falta crear nada a mano: la URL tiene `createDatabaseIfNotExist=true`, así que Hibernate crea la base `oficia_local` y las tablas al arrancar.
3. Usá la base `oficia_local`. El backend local espera usuario `root`, contraseña vacía y puerto `3306`.
4. Si esas credenciales cambian, definí `MYSQL_USER`, `MYSQL_PASSWORD` y opcionalmente `MYSQL_URL` en IntelliJ.
5. Hibernate aplica `spring.jpa.hibernate.ddl-auto=update`; `AppConfig.cargarDatosIniciales` importa los cursos JSON y las estadísticas CSV al iniciar, de forma idempotente.

No se incluye un dump de tablas porque la estructura la generan las entidades JPA. `update` agrega/ajusta esquema para el prototipo, pero no reemplaza backups ni migraciones versionadas para un sistema productivo.

## Migración del modelo (noviembre 2026)

Si tu base `oficia_local` ya tiene datos de la versión anterior, leé y ejecutá **una sola vez** `migracion-modelo.sql` con el backend apagado y después de exportar un respaldo. Mueve nombre/apellido/localidad a `persona`, crea `perfil_laboral`, elimina `institucion_educativa` y `consulta`, fusiona `empresa`, `fuente_scraping` y `curso_etiquetas` en otras tablas y elimina `habilidad` y `curso_habilidad` (repetían sector y categoría del curso), renombra `sector_industrial` a `sector_laboral` y completa las relaciones de `curso`. Si es sólo una base de pruebas, es más simple borrarla (`DROP DATABASE oficia_local;` en phpMyAdmin) y arrancar el backend: se vuelve a crear sola.

## Normalización de curso y estadísticas (noviembre 2026)

Se sacaron de `curso` las columnas `turno`, `edad_minima` y `edad_maxima` (nunca se llenaban) y `estadistica_ipiec` se dividió en tres tablas: `indicador` (tema, serie, unidad, fuente, periodicidad), `dimension_estadistica` (rama o nivel de instrucción, con los nombres equivalentes unificados) y `estadistica_ipiec` (sólo la medición: indicador, dimensión, fecha y valor). Como `ddl-auto=update` nunca borra columnas ni tablas viejas, si tu base ya tenía datos corré **una sola vez** `migracion-normalizacion.sql` con el backend apagado, o más simple: `DROP DATABASE oficia_local;` y arrancá el backend.

También se agregó `institucion.telefono`: el teléfono de contacto que estaba escrito dentro de `curso.horario` pasa a su propia columna (al arrancar el backend los teléfonos se mueven solos y el horario queda limpio). `migracion-normalizacion.sql` incluye el `ALTER TABLE` correspondiente.

Se quitó el scraping: `curso` ya no tiene `estado_scraping`, `fecha_ultimo_intento`, `fecha_ultimo_scraping` ni `ultimo_error` (solo se conserva `url_fuente`, el enlace al curso). El `.sql` incluye el `ALTER TABLE`; con `DROP DATABASE oficia_local;` no hace falta nada más.

También se quitaron las ofertas laborales: ya no existe la tabla `oferta_laboral` (ni el endpoint `/api/ofertas`, ni la pestaña «Ofertas» del panel). Si tu base ya la tenía, el paso 5 de `migracion-normalizacion.sql` la borra (`DROP TABLE IF EXISTS oferta_laboral;`).
