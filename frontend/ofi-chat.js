/*
 * OficIA · conversación con Ofi.
 * Ofi hace las mismas preguntas del cuestionario anterior, una por vez. Cada respuesta se guarda en el
 * formulario oculto #profile-form, así la validación, el envío y el armado de la ruta (script.js) siguen igual.
 * Las respuestas se pueden cambiar con el botón "Cambiar" mientras la ruta todavía no se armó.
 * Con sesión iniciada, Ofi adelanta las respuestas que la persona ya cargó en "Mi cuenta" (perfil laboral) y, al
 * terminar la ruta, le ofrece guardar lo contestado en su perfil (sólo si la persona lo pide).
 */
(function () {
  "use strict";
  var form = document.querySelector("#profile-form");
  var log = document.querySelector("[data-chat-log]");
  var panel = document.querySelector("[data-chat]");
  if (!form || !log || !panel) return;

  var C = (window.OficiaSelect && window.OficiaSelect.catalogos) || {};
  var icono = function (n) { return window.OficIAIcons ? window.OficIAIcons.svg(n) : ""; };
  var esc = function (v) { return String(v == null ? "" : v).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; }); };
  var movimiento = function () { return document.documentElement.getAttribute("data-motion") !== "off"; };
  var esperar = function (ms) { return new Promise(function (r) { setTimeout(r, movimiento() ? ms : 0); }); };
  var pares = function (lista) { return (lista || []).map(function (p) { return { v: p[0], l: p[1] }; }); };

  var HABILIDADES = C.habilidades || [];   // lista compartida con «Mi cuenta» (catalogos.js)

  var PREGUNTAS = [
    { id: "sector_previo", tipo: "unica", req: true, texto: "Para empezar: ¿en qué rubro trabajaste o te desarrollaste?", ayuda: "Si recién empezás, elegí «Todavía no tengo un rubro definido».", opciones: pares(C.rubros) },
    { id: "anios_experiencia", tipo: "numero", req: true, texto: "¿Cuántos años de experiencia o práctica tenés?", ayuda: "Si recién empezás, dejá 0. Contá también la práctica sin empleo formal.", min: 0, max: 80 },
    { id: "habilidades", tipo: "multi", texto: "¿Qué cosas ya sabés hacer? Marcá todas las que quieras. Si ninguna te representa, seguí sin marcar.", opciones: HABILIDADES.map(function (h) { return { v: h[0], l: h[1], i: h[2] }; }) },
    { id: "disponibilidad_horaria", tipo: "unica", req: true, texto: "¿Cuánto tiempo podés dedicar a estudiar?", ayuda: "Así priorizo cursos que puedas sostener.", opciones: [
      { v: "completa", l: "Completa", d: "Gran parte del día" }, { v: "media", l: "Media", d: "Algunas horas por día" },
      { v: "flexible", l: "Flexible", d: "Varía según la semana" }, { v: "pocas_horas", l: "Pocas horas", d: "Unas horas por semana" }] },
    { id: "interes", tipo: "unica", req: true, texto: "¿Qué te interesa más ahora?", opciones: [
      { v: "tecnologia", l: "Tecnología", d: "Computación, digital, programación" }, { v: "oficios", l: "Oficios", d: "Trabajos manuales y técnicos" },
      { v: "servicios", l: "Servicios", d: "Atención, comercio, cuidado" }, { v: "indiferente", l: "No sé todavía", d: "Quiero ver opciones" }] },
    { id: "rango_edad", tipo: "unica", req: true, texto: "¿En qué rango de edad estás?", ayuda: "Lo uso para no sugerirte cursos pensados para otra franja de edad. Si estás en el secundario, elegí «Secundaria» arriba: tiene un test vocacional hecho para tu edad.", opciones: [
      { v: "18_25_anos", l: "18 a 25" }, { v: "26_35_anos", l: "26 a 35" }, { v: "36_45_anos", l: "36 a 45" }, { v: "46_o_mas", l: "46 o más" }] },
    { id: "nivel_educativo", tipo: "unica", req: true, texto: "¿Qué nivel educativo alcanzaste?", opciones: pares(C.niveles) },
    { id: "situacion_actual", tipo: "unica", req: true, texto: "¿Cuál es tu situación actual?", opciones: pares(C.situaciones) },
    { id: "personas_a_cargo", tipo: "unica", req: true, texto: "¿Tenés personas a cargo?", opciones: [{ v: "si", l: "Sí" }, { v: "no", l: "No" }] },
    { id: "comentario_libre", tipo: "texto", texto: "Último dato: ¿querés contarme algo más? Es opcional.", ayuda: "Sirve para afinar la recomendación: horarios posibles, duración que buscás, turno preferido o algo que quieras evitar. No escribas datos personales.", max: 500 }
  ];

  var Q = {};
  PREGUNTAS.forEach(function (p) { Q[p.id] = p; });

  var etiquetas = {};   // texto mostrado de cada respuesta (para rearmar la charla)
  var precargado = false;     // true si algunas respuestas vinieron del perfil guardado en la cuenta
  var perfilPendiente = null; // respuestas del perfil esperando que la persona elija usarlas o no
  var perfilGuardado = null;  // perfil de la cuenta (null si no hay sesión)
  var propuestaPerfil = null; // perfil actualizado que se guardaría si la persona acepta
  var rechazoGuardar = false; // la persona dijo «No, gracias»: no se vuelve a ofrecer en esta charla
  var actual = 0;       // pregunta en curso
  var cerrado = false;  // true cuando la ruta ya se pidió: las respuestas no se cambian
  var ocupado = false;
  var rehaciendo = false; // al cambiar una respuesta, las siguientes ya contestadas se muestran de nuevo sin volver a preguntarlas
  var estadoSVG = function (e) { OfiUI.estado(panel, e); };

  /* Bandeja fija debajo de la charla: ahí aparecen las opciones de la pregunta en curso.
     La pregunta de Ofi queda siempre visible arriba y las opciones se acomodan en una grilla pareja. */
  var tray = document.createElement("div");
  tray.className = "tray"; tray.hidden = true; tray.setAttribute("data-tray", "");
  panel.appendChild(tray);
  var redistribuir = null;
  function mostrarBandeja(p, i) {
    tray.innerHTML = '<div class="tray__in" data-controles>' + controles(p, i) + "</div>";
    tray.hidden = false;
    tray.classList.remove("is-in"); void tray.offsetWidth; tray.classList.add("is-in");
    var chips = tray.querySelector(".chips");
    redistribuir = chips ? function () { distribuir(chips, p.opciones.length); } : null;
    if (redistribuir) redistribuir();
    if (chips) { chips.addEventListener("scroll", function () { marcarDesborde(chips); }); setTimeout(function () { marcarDesborde(chips); }, 60); }
    tray.querySelectorAll(".chip").forEach(function (c, k) { c.style.setProperty("--k", String(k)); });
    engancharControles(tray, p, i);
    requestAnimationFrame(function () { log.scrollTop = log.scrollHeight; });
    var primero = tray.querySelector("[data-input]");
    if (primero) primero.focus({ preventScroll: true });
  }
  function ocultarBandeja() { tray.hidden = true; tray.innerHTML = ""; redistribuir = null; }
  /* Grilla de columnas iguales; la última fila queda centrada para que no haya huecos a un costado. */
  function distribuir(cont, n) {
    var ancho = tray.clientWidth - 40, denso = n > 8;
    // Listas largas: columnas más angostas (hasta 4 si hay lugar) para que se vean más opciones a la vez.
    var min = denso ? 150 : 235, tope = denso ? (ancho > 620 && n > 12 ? 4 : 3) : (n <= 6 ? 2 : 3);
    var cols = Math.max(1, Math.min(tope, Math.floor((ancho + 8) / (min + 8))));
    cont.dataset.cols = String(cols);
    cont.classList.toggle("chips--denso", denso);
    cont.style.gridTemplateColumns = "repeat(" + (cols * 2) + ", minmax(0, 1fr))";
    var hijos = cont.children, resto = cols > 1 ? n % cols : 0;
    for (var k = 0; k < hijos.length; k++) {
      var d = n - resto, c = hijos[k];
      c.style.gridColumn = (resto && k >= d) ? (1 + (cols - resto) + 2 * (k - d)) + " / span 2" : "span 2";
    }
    marcarDesborde(cont);
  }
  /* Fundido arriba/abajo y aviso "Deslizá" cuando la lista no entra entera. */
  function marcarDesborde(cont) {
    var hay = cont.scrollHeight > cont.clientHeight + 4;
    cont.classList.toggle("fade-b", hay && cont.scrollTop + cont.clientHeight < cont.scrollHeight - 6);
    cont.classList.toggle("fade-t", hay && cont.scrollTop > 6);
    var mas = tray.querySelector(".tray__mas");
    if (hay && !mas) { mas = document.createElement("p"); mas.className = "tray__mas"; mas.innerHTML = "Deslizá para ver más opciones " + icono("chevron-down"); cont.after(mas); }
    if (mas) mas.hidden = !(hay && cont.scrollTop + cont.clientHeight < cont.scrollHeight - 6);
  }
  window.addEventListener("resize", function () { if (redistribuir) redistribuir(); });

  /* ---- escritura en el formulario oculto ---- */
  function guardar(p, valor) {
    if (p.tipo === "multi") {
      form.querySelectorAll('input[name="' + p.id + '"]').forEach(function (c) { c.checked = valor.indexOf(c.value) >= 0; });
    } else if (p.tipo === "unica") {
      var campo = form.querySelector('[name="' + p.id + '"]');
      if (campo && campo.tagName === "SELECT") { window.OficiaSelect.asignar(campo, valor); }
      else { var r = form.querySelector('input[name="' + p.id + '"][value="' + (window.CSS && CSS.escape ? CSS.escape(valor) : valor) + '"]'); if (r) r.checked = true; }
    } else {
      var f = form.querySelector('[name="' + p.id + '"]'); if (f) f.value = valor;
    }
  }
  function leer(p) {
    if (p.tipo === "multi") return Array.prototype.map.call(form.querySelectorAll('input[name="' + p.id + '"]:checked'), function (c) { return c.value; });
    var f = form.querySelector('[name="' + p.id + '"]');
    if (!f) return "";
    if (f.type === "radio") { var c = form.querySelector('input[name="' + p.id + '"]:checked'); return c ? c.value : ""; }
    return f.value;
  }

  /* ---- mensajes ---- */
  function aBajo() { log.scrollTo({ top: log.scrollHeight, behavior: movimiento() ? "smooth" : "auto" }); }
  function mensaje(clase, html, q) {
    var d = document.createElement("div");
    d.className = "msg " + clase;
    if (q != null) d.dataset.q = String(q);
    d.innerHTML = html;
    log.appendChild(d);
    aBajo();
    return d;
  }
  function escribiendo() {
    var d = mensaje("msg-bot msg-escribe", '<span class="typing" aria-label="Ofi está escribiendo"><i></i><i></i><i></i></span>');
    panel.classList.add("is-pensando");
    return d;
  }
  function botDice(html, q, ms) {
    var t = escribiendo();
    var largo = html.replace(/<[^>]+>/g, "").length;
    return esperar(ms == null ? Math.min(1500, 1000 + largo * 3) : ms).then(function () {
      t.remove(); panel.classList.remove("is-pensando");
      return mensaje("msg-bot", html, q);
    });
  }
  function usuarioDice(texto, q) {
    var cambiar = cerrado ? "" : '<button type="button" class="msg-cambiar" data-cambiar="' + q + '" aria-label="Cambiar esta respuesta">' + icono("pencil") + "Cambiar</button>";
    return mensaje("msg-user", "<span>" + esc(texto) + "</span>" + cambiar, q);
  }

  /* ---- controles de cada tipo de pregunta ---- */
  function chip(p, o, marcado) {
    return '<button type="button" class="chip' + (o.d ? " chip--op" : "") + '" data-v="' + esc(o.v) + '" aria-pressed="' + (marcado ? "true" : "false") + '">' +
      (o.i ? icono(o.i) : "") + "<span><b>" + esc(o.l) + "</b>" + (o.d ? "<small>" + esc(o.d) + "</small>" : "") + "</span>" + icono("check").replace('class="oh-i', 'class="oh-i chip-ck') + "</button>";
  }
  function controles(p, i) {
    var previo = leer(p);
    if (p.tipo === "unica") return '<div class="chips' + (p.opciones.length > 8 ? " chips--denso" : "") + (p.opciones[0].d ? " chips--grilla" : "") + '" role="group" aria-label="' + esc(p.texto) + '">' + p.opciones.map(function (o) { return chip(p, o, previo === o.v); }).join("") + "</div>";
    if (p.tipo === "multi") return '<div class="chips chips--denso" role="group" aria-label="Habilidades">' + p.opciones.map(function (o) { return chip(p, o, previo.indexOf(o.v) >= 0); }).join("") + '</div><div class="msg-acciones"><span class="tray__n" data-n>' + (previo.length ? previo.length + " elegidas" : "Ninguna elegida todavía") + '</span><button type="button" class="oh-btn oh-btn--primary oh-btn--sm" data-seguir>Seguir</button></div>';
    if (p.tipo === "numero") {
      var n = previo === "" ? 0 : Number(previo);
      return '<div class="paso-num" data-num><button type="button" class="paso-num__b" data-delta="-1" aria-label="Restar un año">' + icono("minus") + '</button>' +
        '<input class="txt txt--num" type="number" inputmode="numeric" min="' + p.min + '" max="' + p.max + '" step="1" value="' + n + '" aria-label="Años de experiencia" data-input>' +
        '<button type="button" class="paso-num__b" data-delta="1" aria-label="Sumar un año">' + icono("plus") + '</button><span class="paso-num__u" data-unidad>' + (n === 1 ? "año" : "años") + '</span></div>' +
        '<p class="msg-error" data-error role="alert" hidden></p><div class="msg-acciones"><button type="button" class="oh-btn oh-btn--primary oh-btn--sm" data-seguir>Seguir</button></div>';
    }
    var t = String(previo || "");
    return '<textarea class="txt txt--area" maxlength="' + p.max + '" rows="3" placeholder="Ej.: busco algo corto o cursar de noche" aria-label="Comentario" data-input>' + esc(t) + '</textarea>' +
      '<small class="msg-contador" data-contador>' + t.length + "/" + p.max + ' caracteres</small><div class="msg-acciones"><button type="button" class="oh-btn oh-btn--primary oh-btn--sm" data-seguir>' + (t.trim() ? "Seguir" : "Seguir sin comentarios") + "</button></div>";
  }

  function textoRespuesta(p, valor) {
    if (p.tipo === "multi") return valor.length ? valor.map(function (v) { var o = p.opciones.filter(function (x) { return x.v === v; })[0]; return o ? o.l : v; }).join(", ") : "Ninguna en particular";
    if (p.tipo === "numero") return valor + (Number(valor) === 1 ? " año" : " años");
    if (p.tipo === "texto") return String(valor).trim() || "Sin comentarios";
    var o = p.opciones.filter(function (x) { return x.v === valor; })[0];
    return o ? o.l : String(valor);
  }

  function responder(i, valor) {
    var p = PREGUNTAS[i];
    guardar(p, valor);
    etiquetas[p.id] = textoRespuesta(p, valor);
    var nodo = log.querySelector('.msg-bot[data-q="' + i + '"]');
    if (nodo) nodo.classList.add("is-respondida");
    ocultarBandeja();
    usuarioDice(etiquetas[p.id], i);
    esperar(350).then(function () { siguiente(i + 1); });
  }

  function preguntar(i) {
    actual = i;
    var p = PREGUNTAS[i];
    estadoSVG("espera");
    actualizarProgreso();
    ocultarBandeja();
    var html = "<p>" + esc(p.texto) + "</p>" + (p.ayuda ? '<p class="msg-ayuda">' + esc(p.ayuda) + "</p>" : "");
    return botDice(html, i).then(function (nodo) {
      mostrarBandeja(p, i);
      return nodo;
    });
  }

  function engancharControles(nodo, p, i) {
    var cont = nodo.querySelector("[data-controles]");
    if (!cont) return;
    if (p.tipo === "unica") {
      cont.addEventListener("click", function (e) {
        var b = e.target.closest(".chip"); if (!b || ocupado) return;
        cont.querySelectorAll(".chip").forEach(function (x) { x.setAttribute("aria-pressed", String(x === b)); });
        ocupado = true;
        esperar(220).then(function () { ocupado = false; responder(i, b.dataset.v); });
      });
    } else if (p.tipo === "multi") {
      cont.addEventListener("click", function (e) {
        var b = e.target.closest(".chip");
        if (b) {
          b.setAttribute("aria-pressed", String(b.getAttribute("aria-pressed") !== "true"));
          var n = cont.querySelectorAll('.chip[aria-pressed="true"]').length, cn = cont.querySelector("[data-n]");
          if (cn) cn.textContent = n ? (n === 1 ? "1 elegida" : n + " elegidas") : "Ninguna elegida todavía";
          return;
        }
        if (e.target.closest("[data-seguir]")) responder(i, Array.prototype.map.call(cont.querySelectorAll('.chip[aria-pressed="true"]'), function (x) { return x.dataset.v; }));
      });
    } else if (p.tipo === "numero") {
      var inp = cont.querySelector("[data-input]"), uni = cont.querySelector("[data-unidad]"), err = cont.querySelector("[data-error]");
      var pintar = function () { var n = Number(inp.value); uni.textContent = n === 1 ? "año" : "años"; err.hidden = true; inp.classList.remove("is-error"); };
      cont.addEventListener("click", function (e) {
        var d = e.target.closest("[data-delta]");
        if (d) { var n = Math.max(p.min, Math.min(p.max, (Number(inp.value) || 0) + Number(d.dataset.delta))); inp.value = String(n); pintar(); return; }
        if (e.target.closest("[data-seguir]")) confirmar();
      });
      inp.addEventListener("input", pintar);
      inp.addEventListener("keydown", function (e) { if (e.key === "Enter") { e.preventDefault(); confirmar(); } });
      var confirmar = function () {
        var txt = String(inp.value).trim(), n = Number(txt);
        if (txt === "" || !Number.isInteger(n) || n < p.min || n > p.max) {
          err.textContent = "Ingresá un número entero de " + p.min + " a " + p.max + "."; err.hidden = false; inp.classList.add("is-error"); inp.focus(); return;
        }
        responder(i, String(n));
      };
    } else {
      var ta = cont.querySelector("[data-input]"), cn = cont.querySelector("[data-contador]"), bt = cont.querySelector("[data-seguir]");
      ta.addEventListener("input", function () { cn.textContent = ta.value.length + "/" + p.max + " caracteres"; bt.textContent = ta.value.trim() ? "Seguir" : "Seguir sin comentarios"; });
      bt.addEventListener("click", function () { responder(i, ta.value.trim()); });
    }
  }

  function actualizarProgreso() {
    var barra = panel.querySelector("[data-progreso]"), txt = panel.querySelector("[data-progreso-texto]");
    var hechas = Math.min(actual, PREGUNTAS.length);
    if (barra) barra.style.setProperty("--p", Math.round(hechas / PREGUNTAS.length * 100) + "%");
    if (txt) txt.textContent = hechas >= PREGUNTAS.length ? "Listo para armar tu ruta" : "Pregunta " + (hechas + 1) + " de " + PREGUNTAS.length;
  }

  function siguiente(i) {
    if ((rehaciendo || precargado) && i < PREGUNTAS.length) {
      var q = PREGUNTAS[i];
      if (etiquetas[q.id] !== undefined && (!q.req || String(leer(q)).trim() !== "")) {
        mensaje("msg-bot is-respondida", "<p>" + esc(q.texto) + "</p>", i);
        usuarioDice(etiquetas[q.id], i);
        return siguiente(i + 1);
      }
    }
    rehaciendo = false;
    if (i < PREGUNTAS.length) return preguntar(i);
    actual = PREGUNTAS.length; actualizarProgreso();
    return botDice("<p>Perfecto, con esto ya tengo todo lo que necesito. Voy a comparar tu perfil con los cursos, talleres y carreras de Río Grande.</p>" +
      '<div class="msg-acciones"><button type="button" class="oh-btn oh-btn--primary" data-armar>Armar mi ruta' + icono("arrow-up-right") + "</button></div>", 99).then(function (n) {
      var b = n.querySelector("[data-armar]"); if (b) b.focus({ preventScroll: true });
    });
  }

  /* ---- editar una respuesta: se rearma la charla hasta esa pregunta ---- */
  function editar(i) {
    if (cerrado) return;
    Array.prototype.slice.call(log.querySelectorAll(".msg[data-q]")).forEach(function (n) { if (Number(n.dataset.q) >= i) n.remove(); });
    log.querySelectorAll(".msg-escribe").forEach(function (n) { n.remove(); });
    ocupado = false; rehaciendo = true;
    ocultarBandeja();
    preguntar(i);
    // al responder esa pregunta se sigue por las siguientes (con lo ya contestado preseleccionado)
  }

  function primerFaltante() {
    for (var i = 0; i < PREGUNTAS.length; i++) { var p = PREGUNTAS[i]; if (p.req && String(leer(p)).trim() === "") return i; }
    return -1;
  }
  window.OficIAAsistente = { irAlPrimerFaltante: function () { var n = primerFaltante(); if (n >= 0 && !cerrado) editar(n); } };

  /* ---- envío y reacción a lo que pasa con la ruta ---- */
  function armar() {
    if (cerrado) return;
    var n = primerFaltante();
    if (n >= 0) { editar(n); return; }
    cerrado = true;
    panel.classList.add("chat--cerrado");
    log.querySelectorAll(".msg-cambiar").forEach(function (b) { b.remove(); });
    var btn = log.querySelector("[data-armar]"); if (btn) btn.disabled = true;
    form.requestSubmit();
  }

  /** Mensajes de resultado (preguntas 100-105): al reintentar se reemplazan, no se acumulan. */
  function quitarMensajesDeResultado() {
    [100, 101, 102, 103, 104, 105].forEach(function (q) {
      log.querySelectorAll('.msg[data-q="' + q + '"]').forEach(function (m) { m.remove(); });
    });
  }
  document.addEventListener("ofi:pensando", function (e) {
    if (e.detail && e.detail.reintento) quitarMensajesDeResultado();
    estadoSVG("pensando");
    botDice("<p>Dejame pensar un momento… Mirá abajo cómo estoy trabajando en tu ruta.</p>", 100, 200);
  });
  document.addEventListener("ofi:resultado", function (e) {
    var ia = e.detail && e.detail.ia, cant = e.detail ? e.detail.cantidad : 0;
    estadoSVG(ia ? "contenta" : "aviso");
    var msg = ia
      ? "<p>¡Listo! Armé tu ruta con " + cant + " " + (cant === 1 ? "opción" : "opciones") + ". Bajá para verla; ahí mismo podés descargarla.</p>"
      : "<p>Te armé una orientación de respaldo con el catálogo de Río Grande. Bajá para verla.</p>";
    botDice(msg + '<div class="msg-acciones"><button type="button" class="oh-btn oh-btn--ghost oh-btn--sm" data-ver>Ver mi ruta</button></div>', 101, 300)
      .then(function () { if ((ia || cant) && !rechazoGuardar) ofrecerGuardarPerfil(); });
    setTimeout(function () { if (cerrado) estadoSVG("espera"); }, 6000);
  });
  document.addEventListener("ofi:error", function () {
    cerrado = false; panel.classList.remove("chat--cerrado"); estadoSVG("aviso");
    botDice("<p>Algo falló y no pude armar tu ruta. Revisá tu conexión e intentá de nuevo.</p>" +
      '<div class="msg-acciones"><button type="button" class="oh-btn oh-btn--primary oh-btn--sm" data-armar>Intentar de nuevo</button></div>', 102, 200);
  });

  log.addEventListener("click", function (e) {
    var c = e.target.closest("[data-cambiar]"); if (c) { editar(Number(c.dataset.cambiar)); return; }
    if (e.target.closest("[data-armar]")) { armar(); return; }
    var gp = e.target.closest("[data-guardar-perfil]"); if (gp) { guardarPerfil(gp); return; }
    var ng = e.target.closest("[data-no-guardar]"); if (ng) { propuestaPerfil = null; rechazoGuardar = true; var ac = ng.closest(".msg-acciones"); if (ac) ac.remove(); return; }
    var up = e.target.closest("[data-usar-perfil]"); if (up) { elegirPerfil(true, up); return; }
    var sp = e.target.closest("[data-sin-perfil]"); if (sp) { elegirPerfil(false, sp); return; }
    if (e.target.closest("[data-ver]")) { var s = document.querySelector("#resultados"); if (s) s.scrollIntoView({ behavior: movimiento() ? "smooth" : "auto", block: "start" }); }
  });

  /* ---- inicio y reinicio ---- */
  function iniciar(directo) {
    log.innerHTML = ""; etiquetas = {}; actual = 0; cerrado = false; ocupado = false; rehaciendo = false;
    precargado = false; perfilGuardado = null; propuestaPerfil = null; perfilPendiente = null; rechazoGuardar = false;
    panel.classList.remove("chat--cerrado", "is-pensando");
    ocultarBandeja();
    form.reset();
    estadoSVG("espera");
    actualizarProgreso();
    var tp = panel.querySelector("[data-progreso-texto]"); if (tp && directo !== true) tp.textContent = "Lista para charlar";
    panel.classList.add("chat--inicio");
    if (directo === true) { conversar(); return; }
    // Portada: la charla no arranca sola, la persona decide cuándo empezar.
    log.innerHTML = '<div class="inicio"><h2 class="inicio__t">¡Hola! Soy Ofi</h2>' +
      '<p class="inicio__p">Te hago 10 preguntas cortas, una por vez y sin apuro, para conocer tu perfil y buscar los cursos, talleres y carreras de Río Grande que mejor te quedan.</p>' +
      '<button type="button" class="oh-btn oh-btn--primary oh-btn--lg inicio__b" data-empezar>Empezar a conversar' + icono("arrow-up-right") + '</button>' +
      '<small class="inicio__n">Son unos 2 minutos. Podés cambiar cualquier respuesta cuando quieras.</small></div>';
    var eb = log.querySelector("[data-empezar]");
    if (eb) eb.addEventListener("click", function () { log.innerHTML = ""; conversar(); });
  }
  function conversar() {
    panel.classList.remove("chat--inicio");
    actualizarProgreso();
    var perfil = cargarPerfil();
    // Un solo saludo, que queda a la vista junto con la primera pregunta.
    botDice("<p>¡Hola! Soy <strong>Ofi</strong>. Respondé a tu ritmo.</p>", null, 1100)
      .then(function () { return perfil; })
      .then(function (pf) {
        perfilGuardado = pf;
        var respuestas = respuestasDesdePerfil(pf), cantidad = Object.keys(respuestas).length;
        if (!cantidad) return preguntar(0);
        perfilPendiente = respuestas;
        return botDice("<p>Veo que ya tenés datos cargados en tu perfil. ¿Los uso para adelantar " + (cantidad === 1 ? "una respuesta" : cantidad + " respuestas") +
          " o preferís empezar de cero? Si es una consulta distinta de lo habitual, empezá de cero.</p>" +
          '<div class="msg-acciones"><button type="button" class="oh-btn oh-btn--primary oh-btn--sm" data-usar-perfil>Usar mi perfil</button>' +
          '<button type="button" class="oh-btn oh-btn--ghost oh-btn--sm" data-sin-perfil>Empezar de cero</button></div>', null, 700);
      });
  }
  /** Respuesta a la pregunta inicial: con perfil (adelanta lo guardado) o de cero (pregunta todo). */
  function elegirPerfil(usar, boton) {
    var ac = boton.closest(".msg-acciones"); if (ac) ac.remove();
    var respuestas = perfilPendiente; perfilPendiente = null;
    if (!usar || !respuestas) { return preguntar(0); }
    Object.keys(respuestas).forEach(function (id) { guardar(Q[id], respuestas[id]); etiquetas[id] = textoRespuesta(Q[id], respuestas[id]); });
    precargado = true;
    return botDice("<p>Listo, adelanté lo de tu perfil y te pregunto sólo lo que falta. Podés cambiar cualquier respuesta con «Cambiar».</p>", null, 600)
      .then(function () { return siguiente(0); });
  }

  /* ---- perfil de la cuenta: adelantar respuestas y, si la persona quiere, actualizarlo al terminar ---- */
  var apiBase = function () { return typeof _API_BASE !== "undefined" ? _API_BASE : "/api"; };
  var sinTilde = function (t) { return String(t == null ? "" : t).normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().trim(); };

  /** Perfil de la persona con sesión iniciada; null si no hay sesión o no se pudo leer (en ese caso se pregunta todo). */
  function cargarPerfil() {
    var sesion = typeof refreshCurrentAccount === "function" ? refreshCurrentAccount() : Promise.resolve(null);
    return sesion.then(function (cuenta) {
      if (!cuenta) return null;
      return fetch(apiBase() + "/personas/me", { credentials: "include", cache: "no-store" }).then(function (r) { return r.ok ? r.json() : null; });
    }).catch(function () { return null; });
  }
  /** Valor exacto del catálogo de la pregunta que coincide con el texto (sin importar mayúsculas ni tildes). */
  function opcionExacta(p, texto) {
    var t = sinTilde(texto);
    for (var k = 0; t && k < p.opciones.length; k++) if (sinTilde(p.opciones[k].v) === t) return p.opciones[k].v;
    return null;
  }
  /** Para habilidades escritas a mano en el perfil ("cocina"): acepta también una coincidencia parcial clara. */
  function habilidadDeTexto(texto) {
    var exacta = opcionExacta(Q.habilidades, texto), t = sinTilde(texto);
    if (exacta || t.length < 4) return exacta;
    for (var k = 0; k < Q.habilidades.opciones.length; k++) if (sinTilde(Q.habilidades.opciones[k].v).indexOf(t) >= 0) return Q.habilidades.opciones[k].v;
    return null;
  }
  function interesDesdeTexto(texto) {
    var t = sinTilde(texto);
    if (t.indexOf("tecnolog") >= 0) return "tecnologia";
    if (t.indexOf("oficio") >= 0) return "oficios";
    if (t.indexOf("servicio") >= 0) return "servicios";
    return null;
  }
  /** Traduce el perfil guardado a respuestas del chat; sólo incluye lo que se puede responder con seguridad. */
  function respuestasDesdePerfil(pf) {
    var r = {}, v;
    if (!pf) return r;
    if ((v = opcionExacta(Q.sector_previo, pf.sector_previo))) r.sector_previo = v;
    if (Number.isInteger(pf.anios_experiencia) && pf.anios_experiencia >= 0 && pf.anios_experiencia <= 80) r.anios_experiencia = String(pf.anios_experiencia);
    var hab = [];
    (pf.habilidades || []).forEach(function (h) { var o = habilidadDeTexto(h); if (o && hab.indexOf(o) < 0) hab.push(o); });
    if (hab.length) r.habilidades = hab;
    if ((v = opcionExacta(Q.disponibilidad_horaria, pf.disponibilidad_horaria))) r.disponibilidad_horaria = v;
    if ((v = interesDesdeTexto(pf.intereses))) r.interes = v;
    if ((v = opcionExacta(Q.nivel_educativo, pf.nivel_educativo))) r.nivel_educativo = v;
    if ((v = opcionExacta(Q.situacion_actual, pf.situacion_actual))) r.situacion_actual = v;
    var c = String(pf.comentario_libre || "").trim();
    if (c) r.comentario_libre = c.slice(0, Q.comentario_libre.max || 1200);
    return r;
  }
  /** Perfil de la cuenta con lo contestado en la charla; cambios = cuántos datos del perfil serían distintos. */
  function perfilConLoContestado() {
    var pf = perfilGuardado;
    if (!pf) return null;
    var cambios = 0;
    var s = {
      nombre: pf.nombre, apellido: pf.apellido, localidad: pf.localidad, recibir_notificaciones: !!pf.recibir_notificaciones,
      sector_previo: pf.sector_previo, nivel_educativo: pf.nivel_educativo, disponibilidad_horaria: pf.disponibilidad_horaria,
      situacion_actual: pf.situacion_actual, intereses: pf.intereses, comentario_libre: pf.comentario_libre,
      anios_experiencia: pf.anios_experiencia, habilidades: (pf.habilidades || []).slice()
    };
    function fijar(campo, valor) {
      if (valor === "" || valor == null) return;
      if (String(s[campo] == null ? "" : s[campo]) !== String(valor)) { s[campo] = valor; cambios++; }
    }
    fijar("sector_previo", leer(Q.sector_previo));
    var anios = leer(Q.anios_experiencia); if (anios !== "") fijar("anios_experiencia", Number(anios));
    fijar("disponibilidad_horaria", leer(Q.disponibilidad_horaria));
    fijar("nivel_educativo", leer(Q.nivel_educativo));
    fijar("situacion_actual", leer(Q.situacion_actual));
    fijar("comentario_libre", String(leer(Q.comentario_libre)).trim());
    var interes = leer(Q.interes);
    // En «Mi cuenta» el interés es una sola opción (Tecnología, Oficios o Servicios): se reemplaza, no se acumula.
    if (interes && interes !== "indiferente" && interesDesdeTexto(s.intereses) !== interes) fijar("intereses", textoRespuesta(Q.interes, interes));
    var elegidas = leer(Q.habilidades);
    if (elegidas.length) {
      // Se conservan las habilidades que la persona escribió a mano y que no están en la lista de Ofi.
      var propias = s.habilidades.filter(function (h) { return !habilidadDeTexto(h); });
      var nuevas = propias.concat(elegidas);
      if (nuevas.slice().sort().join("|") !== s.habilidades.slice().sort().join("|")) { s.habilidades = nuevas; cambios++; }
    }
    return { perfil: s, cambios: cambios };
  }
  function ofrecerGuardarPerfil() {
    var p = perfilConLoContestado();
    if (!p || !p.cambios) return;
    propuestaPerfil = p.perfil;
    botDice("<p>¿Querés que guarde estas respuestas en tu perfil? Así la próxima vez Ofi te las adelanta y no tenés que repetirlas.</p>" +
      '<div class="msg-acciones"><button type="button" class="oh-btn oh-btn--primary oh-btn--sm" data-guardar-perfil>Guardar en mi perfil</button>' +
      '<button type="button" class="oh-btn oh-btn--ghost oh-btn--sm" data-no-guardar>No, gracias</button></div>', 103, 500);
  }
  function guardarPerfil(boton) {
    if (!propuestaPerfil) return;
    var acciones = boton.closest(".msg-acciones");
    if (acciones) acciones.querySelectorAll("button").forEach(function (b) { b.disabled = true; });
    fetch(apiBase() + "/personas/me", { method: "PUT", credentials: "include", headers: { "Content-Type": "application/json" }, body: JSON.stringify(propuestaPerfil) })
      .then(function (r) { if (!r.ok) throw new Error("perfil"); return r.json(); })
      .then(function (guardado) {
        perfilGuardado = guardado; propuestaPerfil = null;
        if (acciones) acciones.remove();
        botDice("<p>Listo, guardé estos datos en tu perfil. Podés revisarlos cuando quieras en «Mi cuenta».</p>", 104, 300);
      })
      .catch(function () {
        if (acciones) acciones.querySelectorAll("button").forEach(function (b) { b.disabled = false; });
        botDice("<p>No pude guardar tu perfil ahora. Podés cargarlo más tarde desde «Mi cuenta».</p>", 105, 300);
      });
  }
  var reiniciar = panel.querySelector("[data-reiniciar]");
  if (reiniciar) reiniciar.addEventListener("click", function () {
    if (!document.querySelector("#resultados").hidden && typeof handleReset === "function") handleReset(); else iniciar(true);
  });
  document.addEventListener("ofi:reiniciar", function () { iniciar(true); });
  iniciar();
})();
