package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.CatalogoDTO.CursoDTO;
import ar.edu.cent35.oficia.models.Curso;
import ar.edu.cent35.oficia.models.EstadisticaIpiec;
import ar.edu.cent35.oficia.models.Curso.Modalidad;
import ar.edu.cent35.oficia.repositories.CursoRepository;
import ar.edu.cent35.oficia.repositories.EstadisticaIpiecRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Consultas del catálogo (cursos) y de los indicadores IPIEC que fundamentan las rutas. */
@Service
public class CatalogoService {
    private final CursoRepository cursos;
    private final EstadisticaIpiecRepository estadisticasRepo;

    public CatalogoService(CursoRepository cursos,
                           EstadisticaIpiecRepository estadisticasRepo) {
        this.estadisticasRepo = estadisticasRepo;
        this.cursos = cursos;
    }

    /** Lista los cursos activos; texto y modalidad son filtros opcionales. */
    @Transactional(readOnly = true)
    public List<CursoDTO> listar(String texto, String modalidad) {
        Stream<Curso> resultado = cursos.findAllByActivoTrueOrderByNombreAsc().stream();
        if (texto != null && !texto.trim().isEmpty()) {
            String consulta = texto.trim().toLowerCase(Locale.ROOT);
            resultado = resultado.filter(curso -> contiene(curso, consulta));
        }
        if (modalidad != null && !modalidad.trim().isEmpty()) {
            Modalidad filtro = convertirModalidad(modalidad);
            resultado = resultado.filter(curso -> curso.getModalidad() == filtro);
        }
        return resultado.map(CursoDTO::new).collect(Collectors.toList());
    }

    /** Un curso dado de baja no se muestra en el catálogo público. */
    @Transactional(readOnly = true)
    public Optional<CursoDTO> obtenerActivo(Integer id) {
        return cursos.findByIdAndActivoTrue(id).map(CursoDTO::new);
    }

    private Modalidad convertirModalidad(String valor) {
        try {
            return Modalidad.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Modalidad inválida; use PRESENCIAL, VIRTUAL, HIBRIDA o A_DEFINIR");
        }
    }

    /** Busca sin distinguir mayúsculas en nombre, institución, rubro y descripción. */
    private boolean contiene(Curso curso, String consulta) {
        return campo(curso.getNombre(), consulta) || campo(curso.getInstitucionNombre(), consulta)
                || campo(curso.getRubro(), consulta) || campo(curso.getDescripcion(), consulta);
    }

    private boolean campo(String texto, String consulta) {
        return texto != null && texto.toLowerCase(Locale.ROOT).contains(consulta);
    }

    // ---- Estadísticas IPIEC ----


    /** Devuelve indicadores guardados, ordenados desde los más recientes. */
    public List<EstadisticaIpiec> listarIndicadores(){return estadisticasRepo.findAllByOrderByFechaDesc();}

    /** Construye un resumen legible para Gemini y conserva referencias explícitas a fuente/fecha. */
    public String construirContexto(){
        List<EstadisticaIpiec> datos=listarIndicadores();
        if(datos.isEmpty())return "No hay indicadores IPIEC cargados. No afirmar tendencias estadísticas sin datos.";
        Map<String,List<EstadisticaIpiec>> porSerie=datos.stream().collect(Collectors.groupingBy(EstadisticaIpiec::getNombreIndicador,LinkedHashMap::new,Collectors.toList()));
        List<String> resumen=new ArrayList<>();
        for(Map.Entry<String,List<EstadisticaIpiec>> serie:porSerie.entrySet()){
            List<EstadisticaIpiec> puntos=serie.getValue().stream().sorted(Comparator.comparing(EstadisticaIpiec::getFecha,Comparator.nullsLast(Comparator.reverseOrder()))).limit(2).collect(Collectors.toList());
            for(EstadisticaIpiec d:puntos){String dimension=d.getNombreDimension()==null?"":", Dimensión: "+d.getNombreDimension();resumen.add(String.format(Locale.ROOT,"%s: %.2f %s, período %s%s (fuente: %s)",nombreLegible(d.getNombreIndicador()),d.getValor(),d.getUnidad(),d.getPeriodo()==null?"sin fecha":d.getPeriodo(),dimension,d.getFuente()==null?"no especificada":d.getFuente()));}
        }
        return String.join("\n",resumen);
    }

    /**
     * Dos o tres datos de Río Grande escritos para la persona: el mercado de trabajo
     * del aglomerado y, si su rubro tiene una rama equivalente en el IPIEC, cuántas
     * personas trabajan registradas en esa rama y cómo cambió en un año.
     */
    public List<String> resumenParaPersona(String rubro) {
        List<EstadisticaIpiec> datos = listarIndicadores();
        List<String> lineas = new ArrayList<>();
        EstadisticaIpiec desocupacion = ultimo(datos, "tasa_desocupacion", null);
        EstadisticaIpiec empleo = ultimo(datos, "tasa_empleo", null);
        if (desocupacion != null && empleo != null) {
            lineas.add(String.format(Locale.ROOT, "En el aglomerado Ushuaia-Río Grande la desocupación fue de **%s %%** y la tasa de empleo de **%s %%** (%s, %s).",
                    numero(desocupacion.getValor()), numero(empleo.getValor()), desocupacion.getPeriodo(), fuente(desocupacion)));
        }
        String rama = ramaParaRubro(rubro);
        if (rama != null) {
            EstadisticaIpiec actual = ultimo(datos, "asalariados_registrados", rama);
            if (actual != null) {
                String linea = String.format(Locale.ROOT, "En la rama **%s** había **%s personas** con empleo privado registrado (%s).",
                        rama, entero(actual.getValor()), actual.getPeriodo());
                EstadisticaIpiec anterior = mismoPeriodoAnioAnterior(datos, actual, rama);
                if (anterior != null && anterior.getValor() != null && anterior.getValor() > 0) {
                    double cambio = (actual.getValor() - anterior.getValor()) * 100.0 / anterior.getValor();
                    linea += String.format(Locale.ROOT, " Es un %s de %s %% respecto del mismo trimestre del año anterior.",
                            cambio >= 0 ? "aumento" : "descenso", numero(Math.abs(cambio)));
                }
                lineas.add(linea);
            }
        }
        return lineas;
    }

    /** Equivalencia entre los rubros del formulario y las ramas que publica el IPIEC. */
    private String ramaParaRubro(String rubro) {
        String r = rubro == null ? "" : java.text.Normalizer.normalize(rubro, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        if (r.contains("cocin") || r.contains("gastr") || r.contains("turis") || r.contains("hotel")) return "Hoteles y restaurantes";
        // Administración o estética no tienen una rama propia: el dato general alcanza.
        if (r.contains("comercio") || r.contains("venta")) return "Comercio y reparaciones";
        if (r.contains("industri") || r.contains("manufact") || r.contains("electron") || r.contains("textil")) return "Industria manufacturera";
        if (r.contains("constru")) return "Construcción";
        if (r.contains("logist") || r.contains("transporte")) return "Transporte y almacenamiento";
        if (r.contains("salud") || r.contains("cuidado")) return "Salud y servicios sociales";
        if (r.contains("pesca")) return "Pesca y acuicultura";
        return null;
    }

    private EstadisticaIpiec ultimo(List<EstadisticaIpiec> datos, String columna, String dimension) {
        return datos.stream()
                .filter(d -> d.getNombreIndicador() != null && d.getNombreIndicador().endsWith(columna))
                .filter(d -> dimension == null || dimension.equals(d.getNombreDimension()))
                .filter(d -> d.getFecha() != null && d.getValor() != null)
                .max(Comparator.comparing(EstadisticaIpiec::getFecha)).orElse(null);
    }

    private EstadisticaIpiec mismoPeriodoAnioAnterior(List<EstadisticaIpiec> datos, EstadisticaIpiec actual, String rama) {
        java.time.LocalDate fecha = actual.getFecha().minusYears(1);
        return datos.stream()
                .filter(d -> actual.getIndicador().getId().equals(d.getIndicador().getId()))
                .filter(d -> rama.equals(d.getNombreDimension()))
                .filter(d -> fecha.equals(d.getFecha()))
                .findFirst().orElse(null);
    }

    private String numero(Double valor) {
        return String.format(Locale.ROOT, "%.1f", valor).replace('.', ',');
    }

    private String entero(Double valor) {
        return String.format(new Locale("es", "AR"), "%,d", Math.round(valor));
    }

    private String fuente(EstadisticaIpiec dato) {
        return dato.getFuente() == null ? "IPIEC" : dato.getFuente();
    }

    /** Convierte nombres de columnas importados a explicaciones sencillas, evitando códigos internos. */
    private String nombreLegible(String indicador){String s=indicador==null?"Indicador laboral":indicador.toLowerCase(Locale.ROOT);if(s.contains("personal_total"))return "Personal en establecimientos industriales";if(s.contains("variacion_anual"))return "Variación anual del empleo industrial";if(s.contains("tasa_desocupacion"))return "Tasa de desocupación";if(s.contains("tasa_actividad"))return "Tasa de actividad";if(s.contains("tasa_empleo"))return "Tasa de empleo";if(s.contains("tasa_subocupacion"))return "Tasa de subocupación";if(s.contains("asalariados_registrados"))return "Empleo privado registrado";if(s.contains("porcentaje_sobre_desocupados"))return "Participación por nivel educativo entre personas desocupadas";if(s.contains("cantidad_empresas"))return "Cantidad de empresas registradas";return indicador;}
}
