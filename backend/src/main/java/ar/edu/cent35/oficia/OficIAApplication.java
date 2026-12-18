package ar.edu.cent35.oficia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Punto de entrada. Spring descubre automáticamente controladores, servicios y repositorios debajo de este paquete. */
@SpringBootApplication
public class OficIAApplication {
    /** Inicia el contenedor Spring Boot y el servidor embebido. */
    public static void main(String[] args) { SpringApplication.run(OficIAApplication.class, args); }
}
