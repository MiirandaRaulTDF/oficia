package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;
import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.*;

/** Cabecera de una orientación: quién la pidió, cuándo, qué motor la redactó y el plan resultante. Sus cursos están en ResultadoRuta. */
@Entity
@Table(name = "evaluacion")
public class Evaluacion {
    /** Quién redactó el plan: Gemini, o el respaldo local por reglas cuando la IA no está disponible. */
    public enum Motor { GEMINI, LOCAL }

    @Id @GeneratedValue(strategy=GenerationType.AUTO,generator="native") @GenericGenerator(name="native",strategy="native") private Integer id;
    @Column(nullable=false) private LocalDateTime fecha;
    /** Plan personalizado en Markdown tal como se le mostró a la persona (también se reenvía por correo). */
    @Column(columnDefinition = "TEXT") private String planPersonalizado;
    /** Áreas sugeridas (máximo dos): lista simple en tabla propia, con el orden en que se mostraron. */
    @ElementCollection @OrderColumn(name="orden") private List<String> sectores=new ArrayList<>();
    /** Identifica si el plan fue generado por Gemini o por el respaldo local auditable. */
    @Enumerated(EnumType.STRING) @Column(length=40) private Motor motorGeneracion;
    /** Mensaje seguro para explicar una caída de Gemini sin exponer claves ni detalles internos. */
    @Column(length=700) private String advertenciaMotor;
    @Column(nullable=false) private boolean activo=true;
    private LocalDateTime fechaBaja;
    @ManyToOne private Persona persona;
    // Set y no List: al traer sectores y resultados juntos la consulta los multiplica y una lista mostraba cada curso repetido.
    @OneToMany(mappedBy="evaluacion",cascade=CascadeType.ALL,orphanRemoval=true) private Set<ResultadoRuta> resultados=new LinkedHashSet<>();

    public Evaluacion(){fecha=LocalDateTime.now();}
    /** Mantiene sincronizadas ambas caras de la relación cabecera detalle. */
    public void agregarResultado(ResultadoRuta resultado){if(resultado!=null){resultado.setEvaluacion(this);resultados.add(resultado);}}
    public Integer getId(){return id;} public void setId(Integer v){id=v;}
    public LocalDateTime getFecha(){return fecha;} public void setFecha(LocalDateTime v){fecha=v;}
    public String getPlanPersonalizado(){return planPersonalizado;} public void setPlanPersonalizado(String v){planPersonalizado=v;}
    public List<String> getSectores(){return sectores;} public void setSectores(List<String> v){sectores=v==null?new ArrayList<>():v;}
    public Motor getMotorGeneracion(){return motorGeneracion;} public void setMotorGeneracion(Motor v){motorGeneracion=v;}
    public String getAdvertenciaMotor(){return advertenciaMotor;} public void setAdvertenciaMotor(String v){advertenciaMotor=v;}
    public boolean isActivo(){return activo;} public void setActivo(boolean v){activo=v;fechaBaja=v?null:LocalDateTime.now();}
    public LocalDateTime getFechaBaja(){return fechaBaja;} public void setFechaBaja(LocalDateTime v){fechaBaja=v;}
    public Persona getPersona(){return persona;} public void setPersona(Persona v){persona=v;}
    public Set<ResultadoRuta> getResultados(){return resultados;} public void setResultados(Collection<ResultadoRuta> v){resultados=v==null?new LinkedHashSet<>():new LinkedHashSet<>(v);for(ResultadoRuta r:resultados)r.setEvaluacion(this);}
}
