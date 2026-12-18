# OficIA — Sistema de Reconversión Inteligente

Proyecto local para orientar a personas de distintos rubros de Río Grande hacia formación y oportunidades laborales. El backend está hecho con Java 11 y Spring Boot 2.7; usa MySQL/MariaDB en XAMPP. El frontend es estático (HTML, CSS y JavaScript) y se comunica con la API por HTTP.

**Para estudiar y defender el proyecto:** [docs/informe-oficia.md](docs/informe-oficia.md) explica las tablas, la herencia, dónde está la IA y los prompts, dónde se autentica, cómo se crea un usuario, las bajas lógicas y qué hace cada archivo.

## Organización del proyecto

```text
OficIA/
├── src/main/java/ar/edu/cent35/oficia/
│   ├── configurations/  # seguridad inicial, importación de datos, errores REST
│   ├── controllers/     # 5 controladores: Auth, Persona, Evaluacion, Administracion, Catalogo
│   ├── dtos/            # datos de entrada/salida, independientes de JPA
│   ├── models/          # entidades y relaciones que Hibernate guarda en MySQL
│   ├── repositories/    # consultas a la base de datos con Spring Data JPA
│   ├── security/        # reglas de acceso, sesión y contraseñas
│   └── services/        # reglas de negocio, matching, correo y cuentas
├── src/main/resources/
│   ├── application.properties          # ejecución local MySQL
│   ├── application-google.properties   # cliente OAuth opcional
│   └── data/                           # cursos.json y estadísticas CSV que se importan
├── src/test/java/                      # pruebas unitarias
├── static/                           # sitio, cuenta, administración, CSS y JavaScript
├── database/                           # creación de la base local y notas de persistencia
├── docs/                               # informe-oficia.md y configuración de Google/correo
├── build.gradle                        # dependencias y versión Java
└── gradlew.bat                         # wrapper: no hace falta instalar Gradle
```

El directorio raíz es el proyecto Gradle de backend; `static/` y `database/` son carpetas compañeras. De esta manera IntelliJ abre un único proyecto y el empaquetado también incluye el frontend actual en el JAR.

## Requisitos para ejecutarlo en Windows

- JDK 11. En la PC de desarrollo se encuentra en `C:\Users\miira\.jdks\ms-11.0.32`.
- XAMPP con MySQL/MariaDB iniciado en el puerto 3306. Apache/phpMyAdmin es opcional, pero facilita crear y revisar la base.
- Node.js sólo para servir el frontend por separado en `localhost:5500`; no requiere instalar paquetes con npm. También se puede servir desde Spring Boot.
- IntelliJ IDEA. No es necesario instalar Gradle: se usa el wrapper del repositorio.

### Preparar MySQL

1. Abrí XAMPP e iniciá **MySQL**. En esta revisión local el puerto 3306 no estaba respondiendo, así que este paso es necesario antes de ejecutar el backend.
2. En phpMyAdmin creá una base llamada `oficia_local`, con cotejamiento `utf8mb4_unicode_ci`. El nombre evita mezclar esta copia con bases anteriores.
3. La configuración local supone usuario `root` y contraseña vacía. Si la tuya difiere, definí `MYSQL_USER` y `MYSQL_PASSWORD` en la configuración de ejecución de IntelliJ. `MYSQL_URL` es opcional; por defecto apunta a `jdbc:mysql://localhost:3306/oficia_local`.
4. Hibernate usa `spring.jpa.hibernate.ddl-auto=update`: crea las tablas que falten al iniciar. No borra tablas ni sustituye los respaldos; para cambios importantes, exportá una copia primero.

### Abrir y ejecutar en IntelliJ

1. Abrí `C:\Practicas Profesionalizantes - CENT35\OficIA` como proyecto.
2. En **File > Project Structure**, seleccioná JDK 11 como Project SDK. En **Settings > Build Tools > Gradle**, seleccioná el mismo JDK 11 como Gradle JVM.
3. Iniciá MySQL desde XAMPP.
4. En `src/main/java/ar/edu/cent35/oficia/OficIAApplication.java`, ejecutá `OficIAApplication`. También podés ejecutar `Iniciar_Backend.bat` o usar PowerShell desde esta carpeta:

   ```powershell
   .\gradlew.bat bootRun
   ```

5. Para frontend separado, abrí la carpeta `static/` en Visual Studio Code y usá la extensión *Live Server* (puerto 5500), o bien otra terminal:

   ```powershell
   cd static
   node server.js
   ```

6. **Modo recomendado:** visitá `http://localhost:8080`. Spring Boot sirve la interfaz y la API desde el mismo puerto y no hace falta Node. El frontend separado (`http://localhost:5500`, con `Iniciar_Frontend.bat`) sólo conviene para editar HTML/CSS sin reiniciar Spring; en ese caso definí `OFICIA_FRONTEND_URL=http://localhost:5500` para que los enlaces de Google y de recuperación vuelvan a ese puerto.

Ambas terminales deben seguir abiertas mientras trabajás. Si usás el frontend separado, la sesión del navegador se conserva al llamar al backend `localhost:8080` con credenciales incluidas.

## Configuración de servicios externos

### Gemini

La clave se configura fuera del código, con la variable `GEMINI_API_KEY` (y, opcionalmente, una segunda clave de respaldo en `GEMINI_API_KEY_2`: si la primera falla después de reintentar, se prueba la segunda y recién si también falla se usa el plan local), desde **Run > Edit Configurations > Environment variables** en IntelliJ. El modelo predeterminado es `gemini-3.5-flash-lite`; puede cambiarse con `GEMINI_MODEL`. La clave no se escribe en Java, en `application.properties`, ni en el frontend. Gemini 3.5 Flash-Lite figura como modelo estable en la [documentación oficial de modelos de Gemini](https://ai.google.dev/gemini-api/docs/models/gemini-3.5-flash-lite).

`GET http://localhost:8080/api/health` confirma si la variable tiene un valor, pero eso no demuestra que la clave o la cuota sean válidas. En una evaluación, `modo_analisis: "GEMINI"` significa que se usó la API; `modo_analisis: "LOCAL"` significa que se aplicó el motor de respaldo. La pantalla identifica cuál ocurrió. El motor local no debe presentarse como un análisis hecho por IA.

### Cuenta inicial de administración

No hay una contraseña maestra guardada en JavaScript. Configurá `OFICIA_ADMIN_EMAIL` y `OFICIA_ADMIN_PASSWORD` en la ejecución de IntelliJ; la contraseña inicial debe tener entre 12 y 72 caracteres. Al iniciar, Spring crea una cuenta `ADMINISTRADOR` sólo si ese correo todavía no existe. Si ya existe como cuenta común, no se eleva su permiso automáticamente.

### Inicio con Google (opcional)

La cuenta con correo y contraseña funciona sin configurar Google. Para habilitar el botón de Google:

1. Creá un cliente OAuth de tipo aplicación web en Google Cloud y agregá como redirect URI autorizado `http://localhost:8080/login/oauth2/code/google`.
2. En IntelliJ activá el perfil `google` (`SPRING_PROFILES_ACTIVE=google`) y definí `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET` como variables de entorno. Con el modo recomendado no hace falta cambiar `OFICIA_FRONTEND_URL` (su valor por defecto es `http://localhost:8080`); sólo usá `http://localhost:5500` si trabajás con el frontend separado.
3. Reiniciá el backend. El endpoint `/api/auth/google/estado` indica si se mostró habilitado.

Google exige que el `redirect_uri` coincida exactamente con uno registrado en la consola; en entornos públicos se requiere HTTPS. El backend sólo vincula cuentas cuando Google informa que el correo fue verificado. La aplicación solicita identidad, perfil y correo: no accede a Drive, Gmail u otros datos. Consultá las reglas de [OAuth web de Google](https://developers.google.com/identity/protocols/oauth2/web-server).

### Correo y avisos de cursos

Para enviar rutas o avisos, configurá `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` y `SMTP_FROM`. La persona puede activar o retirar el consentimiento en su perfil. Si SMTP está configurado, una alta nueva de curso desde administración puede generar un aviso a cuentas activas con intereses coincidentes. No es un sistema de notificaciones push ni una búsqueda programada de cursos: requiere que se incorpore un curso y que el servidor tenga correo configurado.

## Flujo funcional

1. `POST /api/evaluaciones` valida el cuestionario, reúne el catálogo y estadísticas importadas del IPIEC, ejecuta el matching y trata de pedir a Gemini la ruta. Guarda `Evaluacion` y sus `ResultadoRuta`; si el usuario tiene una sesión real, también asocia la evaluación a su cuenta. El visitante puede usar la app sin registrarse.
2. Con cuenta, `GET /api/evaluaciones` muestra sólo su propio historial. Puede dar de baja una ruta desde su perfil; la operación es lógica y conserva trazabilidad.
3. La exportación/impresión permite **Guardar como PDF** en el navegador. Exportar no borra la evaluación ni es una baja. Eliminar una ruta del historial sí invoca el endpoint de baja lógica. El envío por correo usa el ID de la ruta guardada: el navegador ya no manda HTML, así el servidor no puede usarse para enviar contenido arbitrario.
4. La cuenta puede editar el perfil, habilidades y consentimiento. La contraseña se codifica con BCrypt; la API nunca devuelve el hash.
5. El panel de administración usa la misma sesión de Spring Security y exige rol `ADMINISTRADOR` en el backend. Permite gestionar cuentas y cursos.


## Rutas principales

| Método | Ruta | Acceso y propósito |
|---|---|---|
| `GET` | `/api/health` | Público; estado de API y configuración de Gemini |
| `GET` | `/api/cursos` | Público; cursos activos |
| `GET` | `/api/estadisticas` | Público; estadísticas IPIEC importadas |
| `POST` | `/api/evaluaciones` | Público; genera y guarda una ruta |
| `GET` | `/api/auth/me` | Sesión; devuelve el perfil actual |
| `POST` | `/api/auth/login` | Público; inicia sesión por correo y contraseña |
| `POST` | `/api/personas` | Público; registra una cuenta |
| `GET`, `PUT`, `DELETE` | `/api/personas/me` | Sesión; lee, edita o da de baja la cuenta propia |
| `GET` | `/api/evaluaciones` y `/api/evaluaciones/{id}` | Sesión; consulta el historial o una ruta propia |
| `DELETE` | `/api/evaluaciones/{id}` | Sesión; baja lógica de una ruta propia |
| `POST` | `/api/enviar-resultado` | Recibe `evaluacion_id` (y `email` si no hay sesión). El servidor arma el correo con la ruta guardada; sin cuenta sólo se envía una ruta creada en esa misma sesión. Requiere SMTP |
| `GET` | `/api/admin/usuarios` | Sólo administración; lista perfiles sin sus hashes |
| `PATCH` | `/api/admin/usuarios/{id}/estado` | Sólo administración; suspende o reactiva con baja lógica |
| `GET`, `POST`, `PUT`, `DELETE` | `/api/admin/cursos` | Sólo administración; ABM con bajas lógicas |

## Verificación

Desde PowerShell, en la carpeta raíz y usando JDK 11:

```powershell
.\gradlew.bat clean test bootJar
```

Son 17 pruebas (unitarias y de integración con H2): corren sin conexión a MySQL. Para iniciar toda la app y comprobar creación de tablas, sí hace falta iniciar MySQL en XAMPP. Para llamar a la API: `http://localhost:8080/api/health`.

## Por qué falló el despliegue de Railway anterior

El log del 23 de octubre indica que Railway sí llegó a ejecutar `oficia.jar`; no era un error de compilación de Java. La aplicación falló al abrir conexión PostgreSQL: el JAR estaba cargando `postgresql-42.3.8.jar` y la autenticación SCRAM se detuvo con `iteration must be >= 4096`. Como la conexión no entregó los metadatos de la base, Hibernate informó después que no podía resolver el dialecto. Ese mensaje era consecuencia del fallo inicial de conexión, no la causa.

El perfil `railway` ahora fija PgJDBC `42.7.14` y toma `SPRING_DATASOURCE_URL`, usuario y contraseña del entorno. La página oficial de PgJDBC publica `42.7.14` para Java 8 o posterior, por lo que es compatible con Java 11. Esto corrige el problema visible en el log, pero **no significa que el servicio remoto ya esté desplegado o comprobado**: el perfil todavía necesita variables correctas, credenciales vigentes de Neon y un nuevo build/deploy en Railway.

## Seguridad y repositorio

Login, recuperación y envío de correo tienen un límite de intentos por dirección IP (por defecto 10 logins fallidos, 5 recuperaciones y 5 correos cada 15 minutos; al superarlo se responde 429). Se configura con `OFICIA_LIMITE_LOGIN`, `OFICIA_LIMITE_RECUPERACION` y `OFICIA_LIMITE_CORREOS`. El contador vive en memoria: alcanza para una sola instancia local.

No guardes claves de Gemini, Google, SMTP, la base ni la contraseña de administración en Git. Se leen de variables de entorno; `.gitignore` excluye `.env`, logs y builds. El proyecto de Tamizaje no se modifica y tampoco se publicó ningún cambio remoto en GitHub, Railway o Neon.
# Configurar Google y el correo

La [guía paso a paso de Google, recuperación y reportes](docs/configurar-google-y-correo.md)
explica qué crear en Google Cloud, qué variables cargar en IntelliJ y cómo comprobar
un acceso y un correo reales. Revisada el 30 de octubre de 2026.

## Antes de publicar en Railway y Neon

Estas tareas no hacen falta mientras OficIA corre en local con XAMPP, pero conviene hacerlas antes del despliegue:

1. Rotar las claves que se compartieron durante el desarrollo (Gemini, Groq, secreto de Google OAuth y contraseña de administración) y cargar las nuevas solo como variables de entorno.
2. Activar el perfil `railway` (`SPRING_PROFILES_ACTIVE=railway`): habilita la cookie de sesión segura y toma las cabeceras del proxy. En local la cookie segura debe quedar desactivada porque XAMPP usa http.
3. Definir `OFICIA_FRONTEND_URL` con la URL pública y, si el front se sirve desde otro dominio, `OFICIA_CORS_ALLOWED_ORIGINS`. Las peticiones que cambian datos desde un origen distinto se rechazan.
4. En Google Cloud, agregar la URI de redirección `https://<dominio>/login/oauth2/code/google`.
5. Probar el arranque contra una base Neon de prueba. Los scripts de `database/` son de MySQL; en PostgreSQL las tablas las crea Hibernate (`ddl-auto=update`).
6. Revisar los límites de uso (`oficia.limite.*` en `application.properties`): las orientaciones tienen tope por IP y tope global por hora para cuidar la cuota de las IA.
7. Los registros pendientes de confirmar viven en memoria: se pierden si el servicio se reinicia (la persona vuelve a pedir el código).
