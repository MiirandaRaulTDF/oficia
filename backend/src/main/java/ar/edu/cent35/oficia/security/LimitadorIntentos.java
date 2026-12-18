package ar.edu.cent35.oficia.security;

import ar.edu.cent35.oficia.configurations.ApiExceptionHandler.DemasiadosIntentosException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite simple de intentos por dirección IP para login, recuperación y correo.
 * Guarda en memoria las horas de los últimos intentos de cada clave ("accion:ip")
 * y descarta las que quedaron fuera de la ventana. Al reiniciar el servidor se
 * vacía: alcanza para un despliegue local de una sola instancia.
 */
@Component
public class LimitadorIntentos {
    /** Tope de claves distintas para que el propio mapa no se use para agotar memoria. */
    private static final int MAXIMO_CLAVES = 10_000;

    private final Map<String, Deque<Long>> intentos = new ConcurrentHashMap<>();
    private final int loginFallidos;
    private final int recuperaciones;
    private final int correos;
    private final int evaluaciones;
    private final int registros;
    private final int ventanaMinutos;
    /** Contador global de evaluaciones: protege la cuota de las IA aunque los intentos vengan de muchas IP. */
    private final int evaluacionesGlobales;
    private final Deque<Long> globalEvaluaciones = new ArrayDeque<>();
    private volatile long ultimaLimpieza = System.currentTimeMillis();

    public LimitadorIntentos(@Value("${oficia.limite.login-fallidos:10}") int loginFallidos,
                             @Value("${oficia.limite.recuperaciones:5}") int recuperaciones,
                             @Value("${oficia.limite.correos:5}") int correos,
                             @Value("${oficia.limite.evaluaciones:30}") int evaluaciones,
                             @Value("${oficia.limite.evaluaciones-globales-por-hora:300}") int evaluacionesGlobales,
                             @Value("${oficia.limite.registros:40}") int registros,
                             @Value("${oficia.limite.ventana-minutos:15}") int ventanaMinutos) {
        this.loginFallidos = loginFallidos;
        this.recuperaciones = recuperaciones;
        this.correos = correos;
        this.evaluaciones = evaluaciones;
        this.evaluacionesGlobales = evaluacionesGlobales;
        this.registros = registros;
        this.ventanaMinutos = ventanaMinutos;
    }

    /** Cada orientación pedida consume cuota de IA: tope por IP y tope global por hora. */
    public void consumirEvaluacion(String ip) {
        // Todo el chequeo y el registro bajo un mismo candado: una ráfaga concurrente no puede pasarse de los topes.
        synchronized (globalEvaluaciones) {
            long ahora = System.currentTimeMillis();
            while (!globalEvaluaciones.isEmpty() && globalEvaluaciones.peekFirst() < ahora - 3_600_000L) {
                globalEvaluaciones.pollFirst();
            }
            if (globalEvaluaciones.size() >= evaluacionesGlobales) {
                throw new DemasiadosIntentosException("OficIA recibió muchas consultas en esta hora. Probá de nuevo en un rato.");
            }
            verificar("evaluacion", ip, evaluaciones);
            registrar("evaluacion", ip);
            globalEvaluaciones.addLast(ahora);
        }
    }

    /** Confirmar o reenviar un código de registro: tope por IP, además del tope que ya tiene cada correo. */
    public void consumirRegistro(String ip) {
        verificar("registro", ip, registros);
        registrar("registro", ip);
    }

    /** Antes de comprobar la clave: frena ataques de fuerza bruta desde una misma IP. */
    public void verificarLogin(String ip) {
        verificar("login", ip, loginFallidos);
    }

    /** Sólo los intentos fallidos cuentan; un ingreso correcto no suma. */
    public void registrarLoginFallido(String ip) {
        registrar("login", ip);
    }

    /** Cada pedido de enlace cuenta, exista o no la cuenta, para no revelar cuáles existen. */
    public void consumirRecuperacion(String ip) {
        verificar("recuperacion", ip, recuperaciones);
        registrar("recuperacion", ip);
    }

    /** Evita que el formulario de correo se use para mandar mensajes en cantidad. */
    public void consumirCorreo(String ip) {
        verificar("correo", ip, correos);
        registrar("correo", ip);
    }

    private void verificar(String accion, String ip, int maximo) {
        if (cantidadReciente(accion + ":" + ip) >= maximo) {
            throw new DemasiadosIntentosException("Hiciste demasiados intentos seguidos. Esperá "
                    + ventanaMinutos + " minutos y probá de nuevo.");
        }
    }

    private void registrar(String accion, String ip) {
        limpiarVencidas();
        Deque<Long> lista = intentos.computeIfAbsent(accion + ":" + ip, clave -> new ArrayDeque<>());
        synchronized (lista) {
            lista.addLast(System.currentTimeMillis());
        }
    }

    /**
     * Quita las claves cuyos intentos ya salieron de la ventana. Si aun así el mapa supera el tope
     * (muchas IP distintas a la vez) se descartan las más viejas, sin borrar el límite de quien está activo.
     */
    private void limpiarVencidas() {
        long ahora = System.currentTimeMillis();
        boolean lleno = intentos.size() > MAXIMO_CLAVES;
        if (!lleno && ahora - ultimaLimpieza < 60_000L) return;
        ultimaLimpieza = ahora;
        long limite = ahora - ventanaMinutos * 60_000L;
        intentos.entrySet().removeIf(entrada -> {
            Deque<Long> lista = entrada.getValue();
            synchronized (lista) {
                return lista.isEmpty() || lista.peekLast() < limite;
            }
        });
        if (intentos.size() > MAXIMO_CLAVES) {
            java.util.List<Map.Entry<String, Long>> instantanea = new java.util.ArrayList<>();
            intentos.forEach((clave, lista) -> instantanea.add(new java.util.AbstractMap.SimpleEntry<>(clave, ultimoIntento(lista))));
            instantanea.sort(Map.Entry.comparingByValue());
            int sobrantes = instantanea.size() - MAXIMO_CLAVES / 2;
            for (int i = 0; i < sobrantes; i++) intentos.remove(instantanea.get(i).getKey());
        }
    }

    private long ultimoIntento(Deque<Long> lista) {
        synchronized (lista) {
            return lista.isEmpty() ? 0L : lista.peekLast();
        }
    }

    private int cantidadReciente(String clave) {
        Deque<Long> lista = intentos.get(clave);
        if (lista == null) return 0;
        long limite = System.currentTimeMillis() - ventanaMinutos * 60_000L;
        synchronized (lista) {
            while (!lista.isEmpty() && lista.peekFirst() < limite) lista.pollFirst();
            return lista.size();
        }
    }
}
