# OficIA

Orientación laboral y vocacional con IA para Río Grande, Tierra del Fuego.
Prácticas Profesionalizantes II, CENT 35.

## Estructura

```
OficIA/
├─ backend/      Java 11 + Spring Boot 2.7 + Gradle (API, seguridad, base de datos, IA)
│  ├─ src/main/java/ar/edu/cent35/oficia/   controllers, services, models, repositories, dtos, security
│  ├─ src/main/resources/                   application*.properties y datos (cursos, estadísticas)
│  ├─ src/test/                             pruebas automáticas
│  ├─ database/                             scripts SQL (MySQL)
│  └─ docs/                                 documentación
├─ frontend/     HTML, CSS y JavaScript (lo que ve el usuario)
├─ Dockerfile    arma todo en un solo servicio (lo usa Railway)
├─ Iniciar_Backend.bat / Iniciar_Frontend.bat   atajos para trabajar en local (Windows)
```

El frontend se empaqueta dentro del JAR del backend: en producción un solo servicio entrega
la web y la API desde el mismo dominio.

## Correr en local

1. MySQL (XAMPP) encendido.
2. Variables de entorno en IntelliJ (ver `backend/.env.example`): `GEMINI_API_KEY`, `OFICIA_ADMIN_EMAIL`, `OFICIA_ADMIN_PASSWORD`, etc.
3. Doble clic en `Iniciar_Backend.bat` (o `gradlew bootRun` dentro de `backend/`) y abrir http://localhost:8080

## Despliegue

Railway (servicio) + Neon (PostgreSQL). Las claves se cargan como variables en cada plataforma, nunca en el repositorio.
Detalle del proyecto técnico en `backend/README-tecnico.md`.
