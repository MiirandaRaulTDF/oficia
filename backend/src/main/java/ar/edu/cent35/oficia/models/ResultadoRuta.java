package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;
import javax.persistence.*;

/** Registro de detalle que conserva orden, explicación y afinidad de un curso recomendado. */
@Entity
@Table(name = "resultado_ruta")
public class ResultadoRuta {
    @Id @GeneratedValue(strategy=GenerationType.AUTO,generator="native") @GenericGenerator(name="native",strategy="native")
    private Integer id;
    private Integer orden;
    @Column(length=3000) private String justificacion;
    private Double puntaje;
    @ManyToOne(optional=false) private Evaluacion evaluacion;
    @ManyToOne(optional=false) private Curso curso;
    public ResultadoRuta() { }
    public ResultadoRuta(Evaluacion evaluacion,Curso curso,Integer orden,String justificacion,Double puntaje){this.evaluacion=evaluacion;this.curso=curso;this.orden=orden;this.justificacion=justificacion;setPuntaje(puntaje);}
    public Integer getId(){return id;} public void setId(Integer id){this.id=id;}
    public Integer getOrden(){return orden;} public void setOrden(Integer orden){if(orden!=null&&orden<1)throw new IllegalArgumentException("El orden debe comenzar en uno");this.orden=orden;}
    public String getJustificacion(){return justificacion;} public void setJustificacion(String justificacion){this.justificacion=justificacion;}
    public Double getPuntaje(){return puntaje;}
    /** Evita persistir puntajes fuera de la escala de matching 0-100. */
    public void setPuntaje(Double puntaje){if(puntaje!=null&&(puntaje<0||puntaje>100))throw new IllegalArgumentException("El puntaje debe estar entre 0 y 100");this.puntaje=puntaje;}
    public Evaluacion getEvaluacion(){return evaluacion;} public void setEvaluacion(Evaluacion evaluacion){this.evaluacion=evaluacion;}
    public Curso getCurso(){return curso;} public void setCurso(Curso curso){this.curso=curso;}
}
