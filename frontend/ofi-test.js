/*
 * OficIA · Test vocacional del modo juvenil (estudiantes del secundario).
 * Una pregunta por hoja, en 5 partes: ubicarse, qué te gusta hacer, vos y la escuela, tu realidad y cómo venís con la decisión.
 * Las actividades siguen el modelo de intereses de Holland (el que usan los inventarios de orientación vocacional en Argentina);
 * las preguntas de contexto (quedarse o irse, trabajar y estudiar, lo que frena) salen de cómo trabajan los equipos de orientación.
 * No hay cuenta ni se guarda nada: las respuestas viajan a /api/orientacion-juvenil y el resultado se muestra acá.
 * El servidor valida todos los identificadores contra listas cerradas; los textos de las preguntas viven sólo en este archivo.
 */
(function () {
  "use strict";
  var host = document.querySelector("[data-test-juvenil]");
  if (!host) return;

  var LOCAL = ["localhost", "127.0.0.1"].indexOf(window.location.hostname) >= 0 && window.location.port !== "8080";
  var API = (LOCAL || window.location.protocol === "file:" ? "http://localhost:8080/api" : window.location.origin + "/api") + "/orientacion-juvenil";

  var icono = function (n) { return window.OficIAIcons ? window.OficIAIcons.svg(n) : ""; };
  var esc = function (v) { return String(v == null ? "" : v).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; }); };
  var movimiento = function () {
    return document.documentElement.getAttribute("data-motion") !== "off" && !window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  };
  var esperar = function (ms) { return new Promise(function (r) { setTimeout(r, movimiento() ? ms : 0); }); };

  var PARTES = ["Para ubicarnos", "Lo que te gusta hacer", "Vos y la escuela", "Tu realidad", "Cómo venís con esto"];

  var ESCALA = [
    { v: 2, l: "Me encanta", i: "heart" },
    { v: 1, l: "Puede ser", i: "sparkles" },
    { v: 0, l: "No es lo mío", i: "x" }
  ];
  var ACTIVIDADES = {
    i1: "Armar, arreglar o hacer funcionar cosas con las manos: una bici, un circuito, un mueble.",
    i2: "Estar al aire libre moviéndote: construir, cuidar plantas o animales, hacer deporte.",
    i3: "Investigar por qué pasan las cosas: experimentos, datos, descubrir cómo funciona algo.",
    i4: "Resolver problemas de lógica o de matemática que cuestan, como un desafío.",
    i5: "Dibujar, diseñar, sacar fotos, editar videos o hacer música.",
    i6: "Escribir, actuar, bailar o inventar historias.",
    i7: "Explicarle algo a alguien hasta que lo entienda, o ayudarlo a resolver un problema.",
    i8: "Cuidar o acompañar a otras personas cuando lo necesitan.",
    i9: "Organizar un evento o liderar un grupo para que algo salga bien.",
    i10: "Armar tu propio proyecto: vender algo, convencer, negociar.",
    i11: "Ordenar información: planillas, archivos, inventarios, que todo quede prolijo.",
    i12: "Llevar cuentas o seguir pasos con mucha precisión, sin errores."
  };
  // Las actividades se alternan para que dos del mismo estilo no queden seguidas.
  var ORDEN_ACT = ["i1", "i5", "i7", "i3", "i9", "i11", "i2", "i6", "i8", "i4", "i10", "i12"];

  var PASOS = [
    { id: "anio", parte: 0, tipo: "unica", texto: "¿Qué año estás cursando?", ayuda: "Lo uso para no sugerirte propuestas pensadas para otra edad.", opciones: [
      ["3_anio", "3.º año"], ["4_anio", "4.º año"], ["5_anio", "5.º año"], ["6_anio", "6.º año o último"], ["ya_egrese", "Ya terminé el secundario"]] },
    { id: "modalidad", parte: 0, tipo: "unica", texto: "¿Qué tipo de secundaria hacés?", opciones: [
      ["tecnica", "Técnica"], ["bachiller", "Bachiller o común"], ["economia", "Economía y administración"], ["arte", "Arte o música"], ["otra", "Otra / no sé"]] }
  ];
  ORDEN_ACT.forEach(function (id) {
    PASOS.push({ id: id, parte: 1, tipo: "escala", texto: ACTIVIDADES[id], pista: "¿Qué tal te cae esto?" });
  });
  PASOS.push(
    { id: "materias", parte: 2, tipo: "multi", max: 3, texto: "¿Qué materias disfrutás más?", ayuda: "Elegí hasta 3. No importa si te va mejor o peor: contá las que te gustan.", opciones: [
      ["matematica", "Matemática"], ["lengua", "Lengua y Literatura"], ["naturales", "Biología / Naturales"], ["fisicoquimica", "Física y Química"],
      ["sociales", "Historia / Ciencias Sociales"], ["arte", "Plástica, Música o Artes"], ["educ_fisica", "Educación Física"], ["informatica", "Informática o Programación"],
      ["taller", "Taller o prácticas técnicas"], ["ingles", "Inglés"], ["economia", "Economía o Administración"]] },
    { id: "fortalezas", parte: 2, tipo: "multi", max: 2, texto: "¿En qué sentís que te destacás?", ayuda: "Elegí hasta 2. Pensá en lo que otros te dicen que se te da bien.", opciones: [
      ["manos", "Hacer cosas con las manos"], ["analizar", "Entender rápido cómo funcionan las cosas"], ["creativo", "Se me ocurren ideas distintas"],
      ["escuchar", "Escuchar y acompañar a los demás"], ["convencer", "Organizar al grupo y convencer"], ["orden", "Ser ordenado/a y cuidar los detalles"]] },
    { id: "valores", parte: 2, tipo: "multi", max: 2, texto: "De un trabajo, ¿qué te importa más?", ayuda: "Elegí hasta 2. Cada persona prioriza distinto y todas las respuestas valen.", opciones: [
      ["ayudar", "Ayudar a otras personas"], ["estabilidad", "Tener estabilidad"], ["plata", "Ganar bien"], ["creatividad", "Crear cosas propias"],
      ["aventura", "Vivir experiencias nuevas"], ["independencia", "Trabajar con independencia"], ["reconocimiento", "Que valoren lo que hago"], ["tiempo_libre", "Tener tiempo para mí"]] },
    { id: "lugar", parte: 3, tipo: "unica", texto: "Cuando termines el secundario, ¿dónde te imaginás?", ayuda: "En Río Grande no se dan todas las carreras, y está bien pensar en irse. No hay respuesta mejor.", opciones: [
      ["quedarme", "Quedarme en Río Grande"], ["irme_y_volver", "Irme a estudiar y volver"], ["irme", "Irme a vivir a otro lado"], ["no_se", "Todavía no lo sé"]] },
    { id: "trabajo", parte: 3, tipo: "unica", texto: "¿Y con el trabajo?", opciones: [
      ["solo_estudiar", "Dedicarme sólo a estudiar"], ["estudiar_y_trabajar", "Estudiar y trabajar a la vez"], ["trabajar_ya", "Trabajar apenas termine"], ["no_se", "Todavía no lo sé"]] },
    { id: "tipoEstudio", parte: 3, tipo: "unica", texto: "¿Qué tipo de estudio te imaginás?", opciones: [
      ["carrera_larga", "Una carrera larga (universidad o profesorado)"], ["tecnicatura", "Una tecnicatura de 2 o 3 años"],
      ["curso_corto", "Cursos o talleres cortos para salir a trabajar"], ["no_se", "No sé todavía"]] },
    { id: "certeza", parte: 4, tipo: "unica", texto: "¿Qué tan claro lo tenés hoy?", ayuda: "Cualquier respuesta sirve. Es muy común sentirse así a esta edad.", opciones: [
      ["claro", "Ya sé qué quiero"], ["ideas", "Tengo 2 o 3 ideas"], ["perdido", "Estoy perdido/a, ni idea"]] },
    { id: "frenos", parte: 4, tipo: "multi", max: 3, exclusiva: "ninguno", texto: "¿Qué te frena o te preocupa para decidir?", ayuda: "Elegí hasta 3.", opciones: [
      ["miedo_equivocarme", "Miedo a equivocarme"], ["presion_familiar", "Lo que esperan en mi casa"], ["poca_info", "No conozco las opciones"],
      ["plata", "La plata"], ["poca_oferta", "En Río Grande no hay lo que quiero"], ["ninguno", "Nada, voy tranquilo/a"]] },
    { id: "comentario", parte: 4, tipo: "texto", max: 300, texto: "Último dato: ¿querés contarme algo más?", ayuda: "Es opcional. Un sueño, un trabajo que te llama la atención, algo que querés evitar. No escribas datos personales: este texto también lo lee la IA." }
  );

  var ESTILO_ICONO = { R: "wrench", I: "search", A: "palette", S: "heart", E: "megaphone", C: "table" };

  var respuestas = {};
  var i = 0;
  var estado = "intro";   // intro | pregunta | cargando | resultado | error
  var ultimoPuntero = false;
  var avanzando = false;
  var CONTADOR = PASOS.length;
  // Mouse o dedo: pasa sola a la siguiente pregunta. Teclado: espera el botón.
  host.addEventListener("pointerdown", function () { ultimoPuntero = true; });
  host.addEventListener("keydown", function () { ultimoPuntero = false; });

  function vacio(p) { var r = respuestas[p.id]; return p.tipo === "multi" ? !(r && r.length) : p.tipo === "texto" ? false : r == null || r === ""; }

  /* ------------------------------------------------------------------ pantallas */

  function pintarIntro() {
    estado = "intro";
    host.innerHTML =
      '<div class="tj__hoja tj__hoja--intro is-in-next">' +
        '<div class="tj__mascota" aria-hidden="true">' + (window.OfiUI ? OfiUI.mascota("contenta", "ofi--lg") : "") + "</div>" +
        '<h2 class="tj__titulo" tabindex="-1">Antes de empezar</h2>' +
        '<ul class="tj__lista">' +
          "<li>" + icono("clock") + "<span>Son " + CONTADOR + " preguntas cortas, unos 5 minutos.</span></li>" +
          "<li>" + icono("shield-check") + "<span>No hace falta cuenta y no se guarda nada. Tus respuestas se envían a un servicio de inteligencia artificial sólo para redactar tu resultado.</span></li>" +
          "<li>" + icono("compass") + "<span>No es un examen ni una decisión. Es una guía para ordenar lo que te gusta y ver opciones reales de Río Grande.</span></li>" +
        "</ul>" +
        '<button type="button" class="tj__btn tj__btn--grande" data-empezar>Empezar el test ' + icono("arrow-up-right") + "</button>" +
      "</div>";
    host.querySelector("[data-empezar]").addEventListener("click", function () { i = 0; estado = "pregunta"; pintarPregunta(1); });
  }

  function barra() {
    var seg = "";
    for (var k = 0; k < PARTES.length; k++) {
      var cuantas = PASOS.filter(function (p) { return p.parte === k; });
      var hechas = cuantas.filter(function (p) { return PASOS.indexOf(p) < i; }).length;
      var pct = Math.round(100 * hechas / cuantas.length);
      seg += '<span class="tj__seg' + (PASOS[i].parte === k ? " is-act" : "") + '"><i style="--p:' + pct + '%"></i></span>';
    }
    return '<div class="tj__barra" aria-hidden="true">' + seg + "</div>";
  }

  function opcionesHTML(p) {
    var r = respuestas[p.id];
    if (p.tipo === "escala") {
      return '<fieldset class="tj__escala"><legend class="oh-sr">' + esc(p.texto) + "</legend>" + ESCALA.map(function (o, k) {
        return '<label class="tj__op tj__op--e' + o.v + '" style="--k:' + k + '"><input type="radio" name="' + p.id + '" value="' + o.v + '"' + (r === o.v ? " checked" : "") + " />" +
          '<span class="tj__op-in">' + icono(o.i) + "<b>" + o.l + "</b></span></label>";
      }).join("") + "</fieldset>";
    }
    if (p.tipo === "unica") {
      return '<fieldset class="tj__opts"><legend class="oh-sr">' + esc(p.texto) + "</legend>" + p.opciones.map(function (o, k) {
        return '<label class="tj__op" style="--k:' + k + '"><input type="radio" name="' + p.id + '" value="' + o[0] + '"' + (r === o[0] ? " checked" : "") + " />" +
          '<span class="tj__op-in"><b>' + esc(o[1]) + "</b>" + icono("check") + "</span></label>";
      }).join("") + "</fieldset>";
    }
    if (p.tipo === "multi") {
      var marcadas = r || [];
      return '<fieldset class="tj__opts tj__opts--multi"><legend class="oh-sr">' + esc(p.texto) + " Elegí hasta " + p.max + ".</legend>" + p.opciones.map(function (o, k) {
        return '<label class="tj__op" style="--k:' + k + '"><input type="checkbox" name="' + p.id + '" value="' + o[0] + '"' + (marcadas.indexOf(o[0]) >= 0 ? " checked" : "") + " />" +
          '<span class="tj__op-in"><b>' + esc(o[1]) + "</b>" + icono("check") + "</span></label>";
      }).join("") + '</fieldset><p class="tj__cuenta" data-cuenta aria-live="polite"></p>';
    }
    return '<label class="oh-sr" for="tj-texto">' + esc(p.texto) + '</label><textarea id="tj-texto" class="tj__texto" maxlength="' + p.max + '" rows="4" placeholder="Por ejemplo: me gustaría trabajar con animales, pero no sé si hay algo así acá…">' + esc(respuestas[p.id] || "") + '</textarea><p class="tj__cuenta" data-cuenta></p>';
  }

  function pintarPregunta(dir) {
    var p = PASOS[i];
    var ultimo = i === CONTADOR - 1;
    host.innerHTML =
      '<div class="tj__cab"><span class="tj__parte">Parte ' + (p.parte + 1) + " de " + PARTES.length + " · " + esc(PARTES[p.parte]) + '</span><span class="tj__num">' + (i + 1) + " / " + CONTADOR + "</span></div>" +
      barra() +
      '<div class="tj__hoja ' + (dir > 0 ? "is-in-next" : "is-in-prev") + '" data-hoja>' +
        (p.pista ? '<p class="tj__pista">' + esc(p.pista) + "</p>" : "") +
        '<h2 class="tj__q' + (p.tipo === "escala" ? " tj__q--act" : "") + '" tabindex="-1" data-q>' + esc(p.texto) + "</h2>" +
        (p.ayuda ? '<p class="tj__ayuda">' + esc(p.ayuda) + "</p>" : "") +
        opcionesHTML(p) +
      "</div>" +
      '<div class="tj__pie">' +
        '<button type="button" class="tj__btn tj__btn--suave" data-atras' + (i === 0 ? " hidden" : "") + ">" + icono("chevron-left") + "Atrás</button>" +
        '<button type="button" class="tj__btn" data-sig>' + (ultimo ? "Ver mi resultado " : "Siguiente ") + icono(ultimo ? "sparkles" : "chevron-right") + "</button>" +
      "</div>" +
      '<p class="oh-sr" role="status" data-vivo></p>';
    enganchar(p);
    actualizarSiguiente(p);
    var q = host.querySelector("[data-q]");
    if (q) q.focus({ preventScroll: true });
    var vivo = host.querySelector("[data-vivo]");
    if (vivo) vivo.textContent = "Pregunta " + (i + 1) + " de " + CONTADOR;
  }

  function actualizarSiguiente(p) {
    var sig = host.querySelector("[data-sig]");
    if (!sig) return;
    var falta = vacio(p);
    sig.disabled = falta;
    sig.title = falta ? "Elegí una opción para seguir" : "";
    var cuenta = host.querySelector("[data-cuenta]");
    if (cuenta && p.tipo === "multi") {
      var n = (respuestas[p.id] || []).length;
      cuenta.textContent = n + " de " + p.max + " elegidas";
      host.querySelectorAll('input[type="checkbox"]').forEach(function (c) { c.disabled = !c.checked && n >= p.max; });
    }
    if (cuenta && p.tipo === "texto") cuenta.textContent = (respuestas[p.id] || "").length + " / " + p.max;
  }

  function enganchar(p) {
    host.querySelector("[data-sig]").addEventListener("click", siguiente);
    var atras = host.querySelector("[data-atras]");
    if (atras) atras.addEventListener("click", function () { cambiar(-1); });
    if (p.tipo === "escala" || p.tipo === "unica") {
      host.querySelectorAll("input").forEach(function (inp) {
        inp.addEventListener("change", function () {
          respuestas[p.id] = p.tipo === "escala" ? Number(inp.value) : inp.value;
          actualizarSiguiente(p);
          // Con el mouse o el dedo pasa solo a la siguiente; con teclado se espera el botón para no sacar a nadie de lugar.
          if (ultimoPuntero && !avanzando) { avanzando = true; setTimeout(function () { avanzando = false; siguiente(); }, movimiento() ? 380 : 0); }
        });
      });
    } else if (p.tipo === "multi") {
      host.querySelectorAll("input").forEach(function (inp) {
        inp.addEventListener("change", function () {
          var vivos = Array.prototype.map.call(host.querySelectorAll("input:checked"), function (c) { return c.value; });
          if (p.exclusiva) {
            if (inp.checked && inp.value === p.exclusiva) vivos = [p.exclusiva];
            else if (inp.checked) vivos = vivos.filter(function (v) { return v !== p.exclusiva; });
            host.querySelectorAll("input").forEach(function (c) { c.checked = vivos.indexOf(c.value) >= 0; });
          }
          respuestas[p.id] = vivos;
          actualizarSiguiente(p);
        });
      });
    } else {
      var t = host.querySelector("textarea");
      t.addEventListener("input", function () { respuestas[p.id] = t.value; actualizarSiguiente(p); });
    }
  }

  function siguiente() {
    var p = PASOS[i];
    if (!p || vacio(p)) return;
    if (i === CONTADOR - 1) { enviar(); return; }
    cambiar(1);
  }

  function cambiar(delta) {
    var hoja = host.querySelector("[data-hoja]");
    var nuevo = i + delta;
    if (nuevo < 0 || nuevo >= CONTADOR) return;
    var ir = function () { i = nuevo; pintarPregunta(delta); };
    if (hoja && movimiento()) { hoja.classList.add(delta > 0 ? "is-out-next" : "is-out-prev"); setTimeout(ir, 230); } else ir();
  }

  /* ------------------------------------------------------------------ envío y resultado */

  function armarPedido() {
    var intereses = {};
    ORDEN_ACT.forEach(function (id) { intereses[id] = respuestas[id]; });
    var comentario = (respuestas.comentario || "").trim();
    var pedido = {
      anio: respuestas.anio, modalidad: respuestas.modalidad, intereses: intereses,
      materias: respuestas.materias || [], fortalezas: respuestas.fortalezas || [], valores: respuestas.valores || [],
      lugar: respuestas.lugar, trabajo: respuestas.trabajo, tipo_estudio: respuestas.tipoEstudio,
      certeza: respuestas.certeza, frenos: respuestas.frenos || []
    };
    if (comentario) pedido.comentario = comentario;
    return pedido;
  }

  function pintarCarga() {
    estado = "cargando";
    var frases = ["Sumando lo que te gusta…", "Mirando tus materias y fortalezas…", "Buscando propuestas en Río Grande…", "Escribiendo tu devolución…"];
    host.innerHTML =
      '<div class="tj__hoja tj__hoja--carga is-in-next" role="status" aria-live="polite">' +
        '<div class="tj__mascota">' + (window.OfiUI ? OfiUI.mascota("pensando", "ofi--lg") : "") + "</div>" +
        '<h2 class="tj__titulo" tabindex="-1">Ofi está armando tu hoja</h2>' +
        '<p class="tj__frase" data-frase>' + frases[0] + "</p>" +
      "</div>";
    host.querySelector(".tj__titulo").focus({ preventScroll: true });
    var k = 0;
    var timer = setInterval(function () {
      var f = host.querySelector("[data-frase]");
      if (!f || estado !== "cargando") { clearInterval(timer); return; }
      k = (k + 1) % frases.length; f.textContent = frases[k];
    }, 2200);
  }

  function enviar() {
    pintarCarga();
    var controlador = new AbortController();
    var corte = setTimeout(function () { controlador.abort(); }, 70000);
    fetch(API, { method: "POST", headers: { "Content-Type": "application/json" }, credentials: "include", body: JSON.stringify(armarPedido()), signal: controlador.signal })
      .then(function (r) {
        return r.json().catch(function () { return {}; }).then(function (data) {
          if (!r.ok) throw new Error(data.detail || data.mensaje || data.message || "No se pudo armar el resultado.");
          return data;
        });
      })
      .then(function (data) { pintarResultado(data); })
      .catch(function (e) {
        pintarError(mensajeAmable(e));
      })
      .then(function () { clearTimeout(corte); });
  }

  // Los mensajes del servidor que ya vienen en castellano se muestran tal cual; los técnicos ("campo: no debe ser nulo") se reemplazan.
  function mensajeAmable(e) {
    if (e && e.name === "AbortError") return "Ofi tardó demasiado en responder. Probá de nuevo.";
    var m = e && e.message ? String(e.message) : "";
    if (!m || /^[A-Za-z_]+\s*:/.test(m) || /Failed to fetch|NetworkError|Load failed/i.test(m)) return "No pudimos conectar con el servidor o hubo una respuesta que no se pudo leer. Revisá tus respuestas e intentá de nuevo.";
    return m;
  }

  function pintarError(mensaje) {
    estado = "error";
    host.innerHTML =
      '<div class="tj__hoja tj__hoja--carga is-in-next" role="alert">' +
        '<div class="tj__mascota">' + (window.OfiUI ? OfiUI.mascota("aviso", "ofi--lg") : "") + "</div>" +
        '<h2 class="tj__titulo" tabindex="-1">No pudimos armar tu resultado</h2>' +
        '<p class="tj__frase">' + esc(mensaje) + "</p>" +
        '<div class="tj__pie tj__pie--centro"><button type="button" class="tj__btn tj__btn--suave" data-volver>' + icono("chevron-left") + "Revisar respuestas</button>" +
        '<button type="button" class="tj__btn" data-reintentar>' + icono("rotate-cw") + "Reintentar</button></div>" +
      "</div>";
    host.querySelector(".tj__titulo").focus({ preventScroll: true });
    host.querySelector("[data-reintentar]").addEventListener("click", enviar);
    host.querySelector("[data-volver]").addEventListener("click", function () { estado = "pregunta"; pintarPregunta(-1); });
  }

  function urlSegura(u) { return typeof u === "string" && /^https?:\/\//i.test(u) ? u : ""; }

  // Los datos del catálogo vienen tal cual están en la base ("formacion_profesional", "PRESENCIAL", "9 a 17 AÑOS"): acá se pasan a texto de persona.
  var TIPOS_CATALOGO = { curso: "Curso", taller: "Taller", carrera: "Carrera", formacion_profesional: "Formación profesional", tecnicatura: "Tecnicatura", posgrado: "Posgrado" };
  function primeraMayuscula(t) { t = String(t || "").trim(); return t.charAt(0).toUpperCase() + t.slice(1); }
  function tipoLindo(t) {
    var clave = String(t || "").trim().toLowerCase();
    return TIPOS_CATALOGO[clave] || primeraMayuscula(clave.replace(/_/g, " ")) || "Propuesta";
  }
  function modalidadLinda(m) {
    var t = String(m || "").trim();
    if (!t) return "";
    // Si viene todo en mayúsculas se pasa a minúsculas; si ya está escrito normal, se respeta.
    if (t === t.toUpperCase() && t !== t.toLowerCase()) t = t.toLowerCase();
    return primeraMayuscula(t.replace(/\s*,\s*/g, " · "));
  }
  function edadLinda(e) {
    var t = String(e || "").trim();
    if (!t) return "";
    var desde = t.match(/^\+\s*(\d+)\s*a[ñn]os?$/i);
    if (desde) return "Desde los " + desde[1] + " años";
    var rango = t.match(/^(\d+)\s*a\s*(\d+)\s*a[ñn]os?$/i);
    if (rango) return "De " + rango[1] + " a " + rango[2] + " años";
    return primeraMayuscula(t.toLowerCase());
  }
  // Datos listos para mostrar de cada propuesta (los usan la pantalla y la hoja para imprimir).
  function propuestaVista(c) {
    return {
      tipo: tipoLindo(c.tipo), nombre: c.nombre || "", institucion: c.institucion || "", motivo: c.justificacion || "",
      datos: [c.duracion, modalidadLinda(c.modalidad), edadLinda(c.edad)].filter(Boolean),
      url: urlSegura(c.url_fuente)
    };
  }

  // La impresión no se hace desde esta pantalla (animaciones, hojas de cuaderno, tarjetas que se cortan): se arma una hoja
  // A4 aparte, en otra pestaña, y ahí se abre el cuadro de impresión. Los datos pasan por sessionStorage: quedan sólo en
  // esa pestaña de tu navegador y desaparecen al cerrarla.
  function abrirHojaParaImprimir(d) {
    var modelo = {
      fecha: new Date().toLocaleDateString("es-AR", { day: "numeric", month: "long", year: "numeric" }),
      codigo: d.codigo || "", estilos: d.estilos || [], resumen: d.resumen || "", fortalezas: d.fortalezas || [],
      nota_lugar: d.nota_lugar || "", propuestas: (d.propuestas || []).map(propuestaVista),
      codigo_info: explicacionCodigo(d), preguntas: d.preguntas_para_pensar || [], pasos: d.proximos_pasos || [], advertencia: d.advertencia || "", aviso: d.aviso || ""
    };
    try { sessionStorage.setItem("oficia-impreso", JSON.stringify(modelo)); } catch (e) { window.print(); return; }
    var hoja = window.open("resultado-impreso.html", "_blank");
    if (!hoja) window.location.href = "resultado-impreso.html";
  }

  // Explicación del código de letras (modelo de intereses RIASEC de John Holland), para la pantalla y para la hoja impresa.
  function explicacionCodigo(d) {
    var porLetra = {};
    (d.estilos || []).forEach(function (e) { porLetra[e.tipo] = e.nombre; });
    var orden = String(d.codigo || "").split("").map(function (l, k) {
      return (["primero", "después", "y por último"][k] || "luego") + " " + (porLetra[l] || l);
    });
    return {
      tuCodigo: "En tu caso, " + String(d.codigo || "").split("").join(" · ") + " significa: " + orden.join(", ") + ".",
      queEs: "Ofi suma tus respuestas en seis estilos de interés, cada uno con una letra. El código se arma con los tres que sacaron más puntos, del más fuerte al menos fuerte.",
      origen: "Viene de un modelo muy usado en orientación vocacional, el de John Holland (RIASEC). Las letras son las iniciales de los nombres originales en inglés (Realistic, Investigative, Artistic, Social, Enterprising, Conventional), por eso no siempre coinciden con las iniciales de los nombres en español.",
      paraQue: "Sirve para ordenar tus ideas y buscar cursos, carreras y oficios que se parezcan a lo que te gusta. No mide inteligencia ni capacidad, no es un diagnóstico y no dice qué tenés que estudiar.",
      profesional: "Si querés entenderlo mejor o estás por tomar una decisión grande, un/a orientador/a vocacional o un/a psicopedagogo/a puede ayudarte a interpretarlo con vos: llevale esta hoja.",
      letras: (d.estilos || []).map(function (e) { return { letra: e.tipo, nombre: e.nombre }; })
    };
  }

  function pintarResultado(d) {
    estado = "resultado";
    var estilos = d.estilos || [];
    var top = estilos.filter(function (e) { return e.porcentaje > 0; }).slice(0, 3);
    var propuestas = d.propuestas || [];
    var barras = estilos.map(function (e, k) {
      return '<li class="tj__fila" style="--k:' + k + ";--w:" + e.porcentaje + '%"><span class="tj__fila-n">' + icono(ESTILO_ICONO[e.tipo] || "sparkles") + esc(e.nombre) + '</span><span class="tj__fila-b" aria-hidden="true"><i></i></span><span class="tj__fila-p">' + e.porcentaje + "%</span></li>";
    }).join("");
    var tarjetasTop = top.map(function (e, k) {
      return '<article class="tj__estilo" style="--k:' + k + '"><span class="tj__estilo-i">' + icono(ESTILO_ICONO[e.tipo] || "sparkles") + '</span><h4>' + esc(e.nombre) + "</h4><p>" + esc(e.descripcion) + '</p><p class="tj__estilo-c"><b>Mundos para mirar:</b> ' + esc(e.campos) + "</p></article>";
    }).join("");
    var fort = (d.fortalezas || []).map(function (t, k) { return '<li class="tj__nota" style="--k:' + k + '">' + esc(t) + "</li>"; }).join("");
    var props = propuestas.map(function (c, k) {
      var v = propuestaVista(c);
      var datos = v.datos.map(function (m) { return "<span>" + esc(m) + "</span>"; }).join("");
      return '<article class="tj__prop" style="--k:' + k + '"><header><span class="tj__prop-tipo">' + esc(v.tipo) + "</span><h4>" + esc(v.nombre) + "</h4><p class=\"tj__prop-inst\">" + esc(v.institucion) + "</p></header>" +
        '<p class="tj__prop-m">' + esc(v.motivo) + "</p>" +
        (datos ? '<p class="tj__prop-meta">' + datos + "</p>" : "") +
        (v.url ? '<a class="tj__link" href="' + esc(v.url) + '" target="_blank" rel="noopener noreferrer">Ver la propuesta ' + icono("arrow-up-right") + "</a>" : "") + "</article>";
    }).join("");
    var preguntas = (d.preguntas_para_pensar || []).map(function (t) { return "<li>" + esc(t) + "</li>"; }).join("");
    var pasos = (d.proximos_pasos || []).map(function (t) { return "<li>" + icono("check-circle") + "<span>" + esc(t) + "</span></li>"; }).join("");
    var resumen = String(d.resumen || "").split(/\n{2,}/).map(function (par) { return "<p>" + esc(par.trim()) + "</p>"; }).join("");
    var ex = explicacionCodigo(d);
    host.innerHTML =
      '<div class="tj__res is-in-next">' +
        '<header class="tj__res-cab"><p class="tj__kicker">Tu hoja de resultados</p>' +
          '<h2 class="tj__res-titulo" tabindex="-1">Tu código: <span class="tj__codigo">' + esc((d.codigo || "").split("").join(" · ")) + "</span></h2>" +
          '<p class="tj__res-sub">Son tus estilos de interés más marcados hoy. Pueden cambiar, y mezclarse es lo más normal.</p></header>' +
        '<section class="tj__codigo-info" aria-labelledby="tj-rc"><h3 id="tj-rc">¿Qué significan esas letras?</h3>' +
          "<p>" + esc(ex.queEs) + " <b>" + esc(ex.tuCodigo) + "</b></p><p>" + esc(ex.origen) + "</p><p>" + esc(ex.paraQue) + "</p>" +
          '<ul class="tj__letras">' + ex.letras.map(function (l) { return '<li><b aria-hidden="true">' + esc(l.letra) + "</b><span>" + esc(l.nombre) + "</span></li>"; }).join("") + "</ul>" +
          '<p class="tj__codigo-pro">' + icono("info") + "<span>" + esc(ex.profesional) + "</span></p></section>" +
        '<section aria-labelledby="tj-r1"><h3 id="tj-r1">Así quedaron tus seis estilos</h3><ul class="tj__filas">' + barras + "</ul></section>" +
        '<section aria-labelledby="tj-r2"><h3 id="tj-r2">Tus tres estilos más fuertes</h3><div class="tj__estilos">' + tarjetasTop + "</div></section>" +
        '<section aria-labelledby="tj-r3"><h3 id="tj-r3">Cómo se ve tu perfil</h3><div class="tj__texto-res">' + resumen + "</div>" + (fort ? '<ul class="tj__notas">' + fort + "</ul>" : "") + "</section>" +
        '<section aria-labelledby="tj-r4"><h3 id="tj-r4">Propuestas de Río Grande para explorar</h3>' + (d.nota_lugar ? '<p class="tj__nota-lugar">' + esc(d.nota_lugar) + "</p>" : "") +
          (props ? '<div class="tj__props">' + props + "</div>" : "<p>No encontramos propuestas del catálogo que combinen con tu perfil y tu edad. Probá charlarlo con tu escuela o con la Expo Carreras.</p>") + "</section>" +
        (preguntas ? '<section aria-labelledby="tj-r5"><h3 id="tj-r5">Para pensar con calma</h3><ol class="tj__preguntas">' + preguntas + "</ol></section>" : "") +
        (pasos ? '<section aria-labelledby="tj-r6"><h3 id="tj-r6">Tus próximos pasos</h3><ul class="tj__pasos">' + pasos + "</ul></section>" : "") +
        (d.advertencia ? '<p class="tj__adv" role="note">' + icono("info") + "<span>" + esc(d.advertencia) + "</span></p>" : "") +
        '<p class="tj__aviso" role="note">' + icono("shield-check") + "<span>" + esc(d.aviso || "") + "</span></p>" +
        '<div class="tj__pie tj__pie--centro"><button type="button" class="tj__btn tj__btn--suave" data-imprimir>' + icono("printer") + 'Imprimir o guardar en PDF</button>' +
        '<button type="button" class="tj__btn" data-otra>' + icono("rotate-cw") + "Hacer el test de nuevo</button></div>" +
      "</div>";
    host.classList.add("is-resultado");
    var t = host.querySelector(".tj__res-titulo");
    if (t) t.focus({ preventScroll: true });
    host.scrollIntoView({ behavior: movimiento() ? "smooth" : "auto", block: "start" });
    host.querySelector("[data-imprimir]").addEventListener("click", function () { abrirHojaParaImprimir(d); });
    host.querySelector("[data-otra]").addEventListener("click", reiniciar);
  }

  function reiniciar() {
    respuestas = {}; i = 0; host.classList.remove("is-resultado"); pintarIntro();
    host.scrollIntoView({ behavior: movimiento() ? "smooth" : "auto", block: "start" });
  }

  // El enlace «Saltar a…» apunta a lo que se ve en cada modo.
  function ajustarSalto() {
    var salto = document.querySelector(".oh-skip");
    if (!salto) return;
    var juvenil = document.documentElement.getAttribute("data-estilo") === "juvenil";
    salto.setAttribute("href", juvenil ? "#test-juvenil" : "#conversacion");
    salto.textContent = juvenil ? "Saltar al test vocacional" : "Saltar a la conversación con Ofi";
  }
  document.addEventListener("estilochange", ajustarSalto);
  ajustarSalto();

  pintarIntro();
})();
