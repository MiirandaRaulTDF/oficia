# ---------- Etapa 1: compilar el JAR (backend + frontend adentro) ----------
FROM eclipse-temurin:11-jdk AS build
WORKDIR /app
COPY backend/ ./backend/
COPY frontend/ ./frontend/
WORKDIR /app/backend
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew bootJar -x test --no-daemon

# ---------- Etapa 2: imagen liviana para correrlo ----------
FROM eclipse-temurin:11-jre
WORKDIR /app
COPY --from=build /app/backend/build/libs/oficia-1.0.0.jar app.jar
ENV SPRING_PROFILES_ACTIVE=railway
EXPOSE 8080
# Memoria acotada para planes chicos de Railway. El puerto lo toma Spring de la variable PORT.
CMD ["java", "-Xmx380m", "-XX:+UseSerialGC", "-jar", "app.jar"]
