package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.CatalogoDTO.CursoDTO;
import ar.edu.cent35.oficia.dtos.CatalogoDTO.EstadisticaDTO;
import ar.edu.cent35.oficia.services.CatalogoService;
import ar.edu.cent35.oficia.services.GeminiService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Lectura pública: cursos, estadísticas IPIEC y estado de la API. */
@RestController
@RequestMapping("/api")
public class CatalogoController {
    private final CatalogoService catalogo;
    private final GeminiService gemini;

    public CatalogoController(CatalogoService catalogo, GeminiService gemini) {
        this.catalogo = catalogo;
        this.gemini = gemini;
    }

    /** Cursos activos; q busca texto y modalidad filtra por tipo de cursada. */
    @GetMapping("/cursos")
    public List<CursoDTO> cursos(@RequestParam(required = false) String q,
                                 @RequestParam(required = false) String modalidad) {
        return catalogo.listar(q, modalidad);
    }

    /** Un curso activo por ID; si está dado de baja responde 404. */
    @GetMapping("/cursos/{id}")
    public ResponseEntity<CursoDTO> curso(@PathVariable Integer id) {
        return catalogo.obtenerActivo(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    /** Indicadores IPIEC importados de los CSV, con período y fuente. */
    @GetMapping("/estadisticas")
    public List<EstadisticaDTO> estadisticas() {
        return catalogo.listarIndicadores().stream().map(EstadisticaDTO::new).collect(Collectors.toList());
    }

    /** Diagnóstico: informa si la clave de Gemini está cargada, nunca su valor. */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> estado = new LinkedHashMap<>();
        estado.put("status", "ok");
        estado.put("mensaje", "OficIA API disponible");
        estado.put("geminiKeyConfigurada", gemini.estaConfigurado());
        estado.put("geminiModelo", gemini.getModelo());
        return estado;
    }
}
