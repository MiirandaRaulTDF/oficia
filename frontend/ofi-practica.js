/* Simulador de entrevista y analizador de CV. Todo el texto que llega del servidor se inserta con textContent. */
(function () {
  "use strict";
  var LOCAL = ["localhost", "127.0.0.1"].indexOf(window.location.hostname) >= 0 && window.location.port !== "8080";
  var BASE = (LOCAL || window.location.protocol === "file:" ? "http://localhost:8080/api" : window.location.origin + "/api");
  var TIEMPO_MAXIMO = 45000;

  var raiz = document.querySelector(".pr");
  if (!raiz) return;
  // Último resultado de cada herramienta: sirve para copiar el resumen y para armar el PDF.
  var ultimo = { entrevista: null, cv: null };
  var estado = { puesto: "", rubro: "", preguntas: [] };

  function $(selector, ambito) { return (ambito || raiz).querySelector(selector); }
  function crear(etiqueta, clase, texto) {
    var nodo = document.createElement(etiqueta);
    if (clase) nodo.className = clase;
    if (texto !== undefined && texto !== null) nodo.textContent = texto;
    return nodo;
  }
  function icono(nombre) { var i = document.createElement("i"); i.setAttribute("data-icon", nombre); return i; }
  function vaciar(nodo) { while (nodo.firstChild) nodo.removeChild(nodo.firstChild); }
  function completarIconos(nodo) { if (window.OficIAIcons && OficIAIcons.completar) OficIAIcons.completar(nodo); }
  function anunciar(texto) { var e = $("[data-estado]"); if (e) e.textContent = texto || ""; }
  function mostrarError(panel, mensaje) {
    var e = $("[data-error]", panel);
    e.textContent = mensaje || "";
    e.hidden = !mensaje;
  }
  function ocupado(boton, activo, textoActivo) {
    if (!boton) return;
    var rotulo = boton.querySelector("span");
    if (activo) { boton.dataset.original = rotulo.textContent; rotulo.textContent = textoActivo; boton.disabled = true; }
    else { rotulo.textContent = boton.dataset.original || rotulo.textContent; boton.disabled = false; }
  }

  function llamar(ruta, cuerpo) {
    var control = typeof AbortController === "function" ? new AbortController() : null;
    var corte = setTimeout(function () { if (control) control.abort(); }, TIEMPO_MAXIMO);
    return fetch(BASE + ruta, {
      method: "POST", headers: { "Content-Type": "application/json" }, credentials: "include",
      body: JSON.stringify(cuerpo), signal: control ? control.signal : undefined
    }).then(function (r) {
      return r.json().catch(function () { return {}; }).then(function (datos) {
        if (!r.ok) throw new Error(datos.detail || datos.mensaje || datos.message || "No se pudo completar la consulta.");
        return datos;
      });
    }).catch(function (e) {
      throw new Error(e && e.name === "AbortError" ? "La consulta tardó demasiado. Probá de nuevo." : (e && e.message ? e.message : "No pudimos conectar con el servidor."));
    }).then(function (datos) { clearTimeout(corte); return datos; }, function (e) { clearTimeout(corte); throw e; });
  }

  /* ---------- Pestañas ---------- */
  var pestanas = [].slice.call(raiz.querySelectorAll("[data-tab]"));
  function elegir(nombre, enfocar) {
    pestanas.forEach(function (p) {
      var activa = p.getAttribute("data-tab") === nombre;
      p.setAttribute("aria-selected", activa ? "true" : "false");
      p.tabIndex = activa ? 0 : -1;
      document.getElementById(p.getAttribute("aria-controls")).hidden = !activa;
      if (activa && enfocar) p.focus();
    });
    try { history.replaceState(null, "", "#" + nombre); } catch (e) { /* sin historial en file:// */ }
    if (typeof ajustarAncho === "function" && raiz.querySelector('[data-paso="cv-resultado"]')) ajustarAncho();
  }
  pestanas.forEach(function (p, i) {
    p.addEventListener("click", function () { elegir(p.getAttribute("data-tab")); });
    p.addEventListener("keydown", function (ev) {
      if (ev.key !== "ArrowRight" && ev.key !== "ArrowLeft") return;
      var siguiente = pestanas[(i + (ev.key === "ArrowRight" ? 1 : pestanas.length - 1)) % pestanas.length];
      elegir(siguiente.getAttribute("data-tab"), true);
    });
  });
  elegir(window.location.hash === "#cv" ? "cv" : "entrevista");

  function paso(panel, nombre) {
    [].slice.call(panel.querySelectorAll("[data-paso]")).forEach(function (p) { p.hidden = p.getAttribute("data-paso") !== nombre; });
    ajustarAncho();
  }
  /** El resultado del CV usa dos columnas (CV marcado y comentarios), así que la página se ensancha sólo ahí. */
  function ajustarAncho() {
    var enResultado = document.getElementById("panel-cv") && !document.getElementById("panel-cv").hidden
      && !raiz.querySelector('[data-paso="cv-resultado"]').hidden;
    raiz.classList.toggle("pr--ancho", !!enResultado);
  }

  /* ---------- Ofi: avatar, espera y ayudas visuales ---------- */
  function reducido() {
    return window.matchMedia("(prefers-reduced-motion: reduce)").matches || document.documentElement.getAttribute("data-motion") === "off";
  }
  /** Dibujo de Ofi (SVG propio de la página, sin texto del usuario). */
  function ponerOfi(nodo, estadoOfi, tam) {
    nodo.innerHTML = window.OfiUI ? window.OfiUI.mascota(estadoOfi || "espera", "ofi--" + (tam || "lg")) : "";
  }
  function avatarOfi(estadoOfi, tam) {
    var a = crear("span", "pr__avatar");
    a.setAttribute("aria-hidden", "true");
    ponerOfi(a, estadoOfi, tam || "lg");
    return a;
  }
  function estadoDeOfi(nodo, nuevo) { if (window.OfiUI && nodo) window.OfiUI.estado(nodo, nuevo); }
  [].slice.call(raiz.querySelectorAll("[data-ofi]")).forEach(function (n) {
    ponerOfi(n, n.getAttribute("data-ofi"), n.getAttribute("data-tam"));
  });

  /** Capa con Ofi pensando mientras se espera al servidor; los mensajes rotan para que se vea que sigue trabajando. */
  function esperar(panel, mensajes) {
    var capa = $("[data-espera]", panel), texto = $("[data-espera-texto]", capa);
    var i = 0, reloj = 0;
    texto.textContent = mensajes[0];
    capa.hidden = false;
    panel.classList.add("is-esperando");
    if (mensajes.length > 1) reloj = setInterval(function () { i = (i + 1) % mensajes.length; texto.textContent = mensajes[i]; }, 1900);
    return function terminar() { clearInterval(reloj); capa.hidden = true; panel.classList.remove("is-esperando"); };
  }

  var NS_SVG = "http://www.w3.org/2000/svg";
  /** Anillo con el puntaje: el arco se dibuja y el número sube hasta el valor final. Sin movimiento, aparece ya terminado. */
  function anillo(puntaje, grande) {
    var p = Math.max(0, Math.min(100, Math.round(Number(puntaje) || 0)));
    var R = 52, C = 2 * Math.PI * R;
    var nivel = p >= 70 ? "alto" : p >= 40 ? "medio" : "bajo";
    var cont = crear("div", "pr__anillo pr__anillo--" + nivel + (grande ? " pr__anillo--grande" : ""));
    cont.setAttribute("role", "img");
    cont.setAttribute("aria-label", "Puntaje: " + p + " de 100");
    var svg = document.createElementNS(NS_SVG, "svg");
    svg.setAttribute("viewBox", "0 0 120 120");
    svg.setAttribute("aria-hidden", "true");
    function circulo(clase) {
      var c = document.createElementNS(NS_SVG, "circle");
      c.setAttribute("class", clase); c.setAttribute("cx", "60"); c.setAttribute("cy", "60"); c.setAttribute("r", String(R));
      return c;
    }
    var pista = circulo("pr__anillo-pista"), arco = circulo("pr__anillo-arco");
    arco.setAttribute("transform", "rotate(-90 60 60)");
    arco.style.strokeDasharray = String(C);
    var objetivo = C * (1 - p / 100);
    arco.style.strokeDashoffset = reducido() ? String(objetivo) : String(C);
    svg.appendChild(pista); svg.appendChild(arco);
    cont.appendChild(svg);
    var num = crear("div", "pr__anillo-num");
    var valor = crear("span", "pr__anillo-valor", reducido() ? String(p) : "0");
    num.appendChild(valor);
    num.appendChild(crear("small", null, "de 100"));
    cont.appendChild(num);
    if (!reducido()) {
      setTimeout(function () {
        arco.style.strokeDashoffset = String(objetivo);
        var inicio = null, duracion = 1300;
        (function paso(t) {
          if (inicio === null) inicio = t;
          var f = Math.min(1, (t - inicio) / duracion);
          valor.textContent = String(Math.round(p * (1 - Math.pow(1 - f, 3))));
          if (f < 1) requestAnimationFrame(paso);
        })(performance.now());
      }, 140);
    }
    return cont;
  }

  /** Cabecera del resultado: anillo con el puntaje, lo que dice Ofi y su dibujo contento. */
  function heroResultado(puntaje, titulo, datos, que, detalle, compacto) {
    var alto = (Number(puntaje) || 0) >= 70;
    var h = crear("div", "pr__hero-dev" + (compacto ? " pr__hero-dev--compacto" : "") + (alto ? " pr__hero-dev--alto" : ""));
    h.appendChild(anillo(puntaje, !compacto));
    var texto = crear("div", "pr__hero-txt");
    var kicker = crear("p", "pr__kicker-ofi");
    kicker.appendChild(icono("sparkles"));
    kicker.appendChild(crear("span", null, que === "cv" ? "Ofi revisó tu CV" : "Ofi evaluó tu desempeño"));
    texto.appendChild(kicker);
    texto.appendChild(crear("p", "pr__nivel", titulo || ""));
    if (detalle) texto.appendChild(crear("p", "pr__hero-detalle", detalle));
    texto.appendChild(crear("p", "pr__motor", datos && datos.motor !== "IA" && datos.aviso ? datos.aviso : "Es una orientación, no un veredicto."));
    h.appendChild(texto);
    if (!compacto) {
      var dibujo = crear("div", "pr__hero-ofi");
      dibujo.setAttribute("aria-hidden", "true");
      ponerOfi(dibujo, alto ? "contenta" : "espera", "xl");
      h.appendChild(dibujo);
      if (alto) for (var k = 0; k < 8; k++) { var chispa = crear("i", "pr__chispa"); chispa.style.setProperty("--k", String(k)); h.appendChild(chispa); }
    }
    return h;
  }
  function marcador(puntaje, titulo, datos, que, compacto) {
    return heroResultado(puntaje, titulo, datos, que || "cv", "", compacto);
  }
  function parrafo(rotulo, texto) {
    var p = crear("p");
    p.appendChild(crear("b", null, rotulo));
    p.appendChild(document.createTextNode(texto));
    return p;
  }

  /* ---------- Simulador de entrevista ---------- */
  var panelE = document.getElementById("panel-entrevista");
  var TOTAL_PREGUNTAS = 5;

  /** Deja el nombre del puesto prolijo: sin espacios de más y con la primera letra en mayúscula. */
  function puestoLindo(texto) {
    var t = String(texto || "").replace(/\s+/g, " ").trim();
    return t ? t.charAt(0).toUpperCase() + t.slice(1) : t;
  }

  $('[data-form="puesto"]', panelE).addEventListener("submit", function (ev) {
    ev.preventDefault();
    var puesto = puestoLindo($("#puesto-entrevista").value);
    var rubro = $("#rubro-entrevista").value;
    mostrarError(panelE, "");
    if (!puesto) { mostrarError(panelE, "Escribí el puesto para el que querés practicar."); $("#puesto-entrevista").focus(); return; }
    if (puesto.length < 3) { mostrarError(panelE, "El puesto es muy corto. Escribí su nombre completo, por ejemplo: cajero, mozo o auxiliar administrativo."); $("#puesto-entrevista").focus(); return; }
    var boton = ev.target.querySelector("button[type=submit]");
    ocupado(boton, true, "Armando preguntas...");
    anunciar("Ofi está armando las preguntas de la entrevista");
    var terminar = esperar(panelE, ["Ofi está pensando las preguntas...", "Ofi está repasando cómo es la selección en ese rubro...", "Ya casi: Ofi está ordenando la entrevista..."]);
    llamar("/entrevista/preguntas", { puesto: puesto, rubro: rubro || null }).then(function (datos) {
      estado.puesto = puestoLindo(datos.puesto || puesto);
      estado.rubro = rubro;
      estado.preguntas = datos.preguntas || [];
      pintarPreguntas(datos);
      paso(panelE, "preguntas");
      irA(0, true);
      anunciar("Preguntas listas");
    }).catch(function (e) { mostrarError(panelE, e.message); anunciar(""); })
      .then(function () { terminar(); ocupado(boton, false); });
  });

  var actual = 0;
  var pasosLista = [];
  var botonAnterior = $("[data-ant]", panelE), botonSiguiente = $("[data-sig]", panelE), botonEnviar = $("[data-enviar]", panelE);

  function pintarPreguntas(datos) {
    $("[data-puesto]", panelE).textContent = estado.puesto;
    var aviso = $("[data-aviso]", panelE);
    aviso.textContent = datos.aviso || "";
    aviso.hidden = !datos.aviso;

    var caja = $("[data-proceso]", panelE);
    var lista = $("[data-proceso-lista]", panelE);
    vaciar(lista);
    var hay = datos.proceso && datos.proceso.length;
    caja.hidden = !hay;
    caja.open = false;
    if (hay) {
      $("[data-proceso-titulo]", panelE).textContent = "Cómo suele ser la selección" + (datos.rubro ? " en " + datos.rubro.toLowerCase() : "");
      datos.proceso.forEach(function (t) { lista.appendChild(crear("li", null, t)); });
    }

    var total = estado.preguntas.length;
    var preguntas = $("[data-lista]", panelE);
    vaciar(preguntas);
    var puntos = $("[data-progreso]", panelE);
    vaciar(puntos);
    pasosLista = [];
    estado.preguntas.forEach(function (p, i) {
      var li = crear("li", "pr__q");
      li.hidden = true;
      var id = "respuesta-" + i;
      var dice = crear("div", "pr__ofi-dice");
      dice.appendChild(avatarOfi("espera", "lg"));
      var burbuja = crear("div", "pr__burbuja");
      burbuja.appendChild(crear("p", "pr__q-num", "Pregunta " + (i + 1) + " de " + total));
      var etiqueta = crear("label", "pr__q-texto", p.texto);
      etiqueta.setAttribute("for", id);
      burbuja.appendChild(etiqueta);
      if (p.pista) {
        var det = crear("details", "pr__pista");
        det.appendChild(crear("summary", null, "Qué busca quien entrevista"));
        det.appendChild(crear("p", null, p.pista));
        burbuja.appendChild(det);
      }
      dice.appendChild(burbuja);
      li.appendChild(dice);
      var turno = crear("div", "pr__tuturno");
      turno.appendChild(crear("span", "pr__tuturno-rotulo", "Tu respuesta"));
      var area = crear("textarea");
      area.id = id; area.rows = 5; area.maxLength = 900;
      area.setAttribute("placeholder", "Escribí tu respuesta como si la dijeras en voz alta");
      var contador = crear("p", "pr__contador", "0 / 900");
      area.addEventListener("input", function () {
        contador.textContent = area.value.length + " / 900";
        estadoDeOfi(li, area.value.trim().length >= 60 ? "contenta" : "espera");
        marcarProgreso();
      });
      area.addEventListener("keydown", function (ev) {
        if ((ev.ctrlKey || ev.metaKey) && ev.key === "Enter") { ev.preventDefault(); if (actual < total - 1) irA(actual + 1, true); else botonEnviar.click(); }
      });
      turno.appendChild(area);
      turno.appendChild(contador);
      li.appendChild(turno);
      preguntas.appendChild(li);

      var punto = crear("li");
      var b = crear("button", "pr__punto", String(i + 1));
      b.type = "button";
      b.setAttribute("aria-label", "Ir a la pregunta " + (i + 1));
      b.addEventListener("click", function () { irA(i, true); });
      punto.appendChild(b);
      puntos.appendChild(punto);
      pasosLista.push({ li: li, area: area, boton: b });
    });
    completarIconos(panelE);
  }

  function marcarProgreso() {
    pasosLista.forEach(function (p, i) {
      var hecha = p.area.value.trim().length > 0;
      p.boton.classList.toggle("is-hecha", hecha && i !== actual);
      p.boton.classList.toggle("is-actual", i === actual);
      if (i === actual) p.boton.setAttribute("aria-current", "step"); else p.boton.removeAttribute("aria-current");
    });
    var llenas = pasosLista.filter(function (p) { return p.area.value.trim(); }).length;
    var barra = $("[data-progreso-barra]", panelE);
    if (barra) barra.style.width = (pasosLista.length ? Math.round(llenas / pasosLista.length * 100) : 0) + "%";
    var txt = $("[data-progreso-texto]", panelE);
    if (txt) txt.textContent = llenas + " de " + pasosLista.length + " respondidas";
    var ultima = actual === pasosLista.length - 1;
    botonSiguiente.hidden = ultima;
    botonEnviar.hidden = !ultima;
    botonAnterior.hidden = actual === 0;
    var vacia = pasosLista[actual] && !pasosLista[actual].area.value.trim();
    var rotulo = botonSiguiente.querySelector("span");
    if (rotulo) rotulo.textContent = vacia ? "Saltear" : "Siguiente";
  }

  /** Muestra una pregunta por vez: Ofi pregunta (con unos puntitos de "escribiendo") y la persona responde. */
  function irA(indice, enfocar) {
    if (!pasosLista.length) return;
    actual = Math.max(0, Math.min(pasosLista.length - 1, indice));
    pasosLista.forEach(function (p, i) {
      p.li.hidden = i !== actual;
      p.li.classList.remove("is-escribiendo");
    });
    var q = pasosLista[actual].li;
    if (!reducido()) {
      q.classList.add("is-escribiendo");
      setTimeout(function () { q.classList.remove("is-escribiendo"); }, 650);
    }
    marcarProgreso();
    anunciar("Pregunta " + (actual + 1) + " de " + pasosLista.length);
    if (enfocar) pasosLista[actual].area.focus({ preventScroll: true });
  }
  botonAnterior.addEventListener("click", function () { irA(actual - 1, true); });
  botonSiguiente.addEventListener("click", function () { irA(actual + 1, true); });

  $('[data-form="respuestas"]', panelE).addEventListener("submit", function (ev) {
    ev.preventDefault();
    mostrarError(panelE, "");
    var areas = pasosLista.map(function (p) { return p.area; });
    var respuestas = areas.map(function (a, i) { return { pregunta: estado.preguntas[i].texto, respuesta: a.value.trim() }; });
    if (!respuestas.some(function (r) { return r.respuesta; })) {
      mostrarError(panelE, "Respondé al menos una pregunta para que Ofi pueda evaluarte.");
      irA(0, true);
      return;
    }
    ocupado(botonEnviar, true, "Preparando devolución...");
    anunciar("Ofi está evaluando tu desempeño");
    var terminar = esperar(panelE, ["Ofi está leyendo tus respuestas...", "Ofi está evaluando tu desempeño...", "Ofi está preparando tus consejos..."]);
    llamar("/entrevista/devolucion", { puesto: estado.puesto, rubro: estado.rubro || null, respuestas: respuestas }).then(function (datos) {
      ultimo.entrevista = datos;
      pintarDevolucion(datos);
      paso(panelE, "devolucion");
      $('[data-paso="devolucion"]', panelE).focus({ preventScroll: true });
      $('[data-paso="devolucion"]', panelE).scrollIntoView({ block: "start", behavior: reducido() ? "auto" : "smooth" });
      anunciar("Devolución lista");
    }).catch(function (e) {
      // Si el error es de una respuesta puntual ("La respuesta 3 no parece..."), se lleva a esa pregunta.
      var m = /La respuesta (\d+)/.exec(e.message || "");
      if (m && pasosLista[Number(m[1]) - 1]) irA(Number(m[1]) - 1, true);
      mostrarError(panelE, e.message); anunciar("");
    }).then(function () { terminar(); ocupado(botonEnviar, false); });
  });

  /* ---------- Devolución: tarjetas que se abren, con Ofi ---------- */
  function medidor(puntaje) {
    var m = crear("span", "pr__medidor");
    m.setAttribute("role", "img");
    m.setAttribute("aria-label", puntaje > 0 ? puntaje + " de 5" : "Sin responder");
    for (var i = 1; i <= 5; i++) m.appendChild(crear("i", i <= puntaje ? "on" : ""));
    return m;
  }
  function bloqueDev(tipo, iconoNombre, rotulo, texto) {
    var b = crear("div", "pr__bloque pr__bloque--" + tipo);
    var h = crear("p", "pr__bloque-rot");
    h.appendChild(icono(iconoNombre));
    h.appendChild(crear("span", null, rotulo));
    b.appendChild(h);
    b.appendChild(crear("p", "pr__bloque-txt", texto));
    return b;
  }
  function tarjeta(it, n, abierta) {
    var t = crear("details", "pr__tarjeta" + (it.puntaje <= 0 ? " pr__tarjeta--vacia" : ""));
    t.style.setProperty("--i", String(n - 1));
    t.id = "tarjeta-" + n;
    t.className += " pr__tarjeta--p" + Math.max(0, Math.min(5, it.puntaje));
    if (abierta) t.open = true;
    var cab = crear("summary", "pr__tarjeta-cab");
    cab.appendChild(crear("span", "pr__tarjeta-n", String(n)));
    cab.appendChild(crear("span", "pr__tarjeta-q", it.pregunta));
    var der = crear("span", "pr__tarjeta-der");
    der.appendChild(medidor(it.puntaje));
    der.appendChild(crear("span", "pr__tarjeta-pts", it.puntaje > 0 ? it.puntaje + "/5" : "Sin responder"));
    cab.appendChild(der);
    cab.appendChild(icono("chevron-down"));
    t.appendChild(cab);
    var cuerpo = crear("div", "pr__tarjeta-cuerpo");
    if (it.bien) cuerpo.appendChild(bloqueDev("bien", "check-circle", "Lo que está bien", it.bien));
    if (it.mejorar) cuerpo.appendChild(bloqueDev("mejorar", "pencil", "Para mejorar", it.mejorar));
    if (it.ejemplo) {
      var cita = crear("figure", "pr__cita");
      var rot = crear("p", "pr__bloque-rot");
      rot.appendChild(icono("message-square"));
      rot.appendChild(crear("span", null, "Ofi te sugiere decirlo así"));
      cita.appendChild(rot);
      cita.appendChild(crear("blockquote", null, it.ejemplo));
      var copiar = crear("button", "pr__mini");
      copiar.type = "button";
      copiar.setAttribute("data-no-imprimir", "");
      copiar.appendChild(icono("send"));
      copiar.appendChild(crear("span", null, "Copiar frase"));
      copiar.addEventListener("click", function () { copiarTexto(it.ejemplo, copiar, "Copiar frase"); });
      cita.appendChild(copiar);
      cuerpo.appendChild(cita);
    }
    if (!cuerpo.firstChild) cuerpo.appendChild(crear("p", "pr__bloque-txt", "No respondiste esta pregunta. Si querés, volvé a practicar y probá contestarla."));
    t.appendChild(cuerpo);
    return t;
  }

  function pintarDevolucion(d) {
    var cont = $("[data-devolucion]", panelE);
    vaciar(cont);
    var items = d.items || [];
    var respondidas = items.filter(function (it) { return it.puntaje > 0; });
    var mejor = null, peor = null;
    items.forEach(function (it, i) {
      if (it.puntaje <= 0) return;
      if (!mejor || it.puntaje > items[mejor].puntaje) mejor = i;
      if (peor === null || it.puntaje < items[peor].puntaje) peor = i;
    });
    var detalle = "Respondiste " + respondidas.length + " de " + items.length + " preguntas para el puesto de " + estado.puesto + ".";
    cont.appendChild(heroResultado(d.puntaje_general, d.nivel, d, "entrevista", detalle, false));

    var fila = crear("div", "pr__dev-fila");
    fila.setAttribute("data-no-imprimir", "");
    function atajo(rotulo, indice, clase) {
      var b = crear("button", "pr__atajo " + clase);
      b.type = "button";
      b.appendChild(crear("b", null, rotulo));
      b.appendChild(crear("span", null, "Pregunta " + (indice + 1) + " (" + items[indice].puntaje + "/5)"));
      b.addEventListener("click", function () {
        var t = document.getElementById("tarjeta-" + (indice + 1));
        if (!t) return;
        t.open = true;
        t.scrollIntoView({ block: "center", behavior: reducido() ? "auto" : "smooth" });
        t.classList.remove("pr__tarjeta--pulso"); void t.offsetWidth; t.classList.add("pr__tarjeta--pulso");
      });
      fila.appendChild(b);
    }
    if (mejor !== null) atajo("Tu respuesta más sólida", mejor, "pr__atajo--bien");
    if (peor !== null && peor !== mejor) atajo("Para reforzar", peor, "pr__atajo--mejorar");
    var todas = crear("button", "pr__mini pr__todas");
    todas.type = "button";
    todas.appendChild(icono("list"));
    todas.appendChild(crear("span", null, "Abrir todas"));
    fila.appendChild(todas);
    cont.appendChild(fila);

    var lista = crear("div", "pr__tarjetas");
    items.forEach(function (it, i) { lista.appendChild(tarjeta(it, i + 1, i === (peor !== null ? peor : 0))); });
    cont.appendChild(lista);
    todas.addEventListener("click", function () {
      var abrir = !lista.querySelector("details:not([open])") ? false : true;
      [].slice.call(lista.querySelectorAll("details")).forEach(function (x) { x.open = abrir; });
      todas.querySelector("span").textContent = abrir ? "Cerrar todas" : "Abrir todas";
    });

    if (d.consejos && d.consejos.length) {
      var sec = crear("div", "pr__sec");
      var h = crear("h3"); h.appendChild(icono("flag")); h.appendChild(crear("span", null, "Los consejos de Ofi para la entrevista real"));
      sec.appendChild(h);
      var grilla = crear("ul", "pr__consejos");
      d.consejos.forEach(function (c, i) {
        var li = crear("li"); li.style.setProperty("--i", String(i));
        li.appendChild(crear("span", "pr__consejo-n", String(i + 1)));
        li.appendChild(crear("span", null, c));
        grilla.appendChild(li);
      });
      sec.appendChild(grilla);
      cont.appendChild(sec);
    }
    completarIconos(cont);
  }

  [].slice.call(panelE.querySelectorAll("[data-reiniciar]")).forEach(function (b) {
    b.addEventListener("click", function () {
      estado.preguntas = [];
      pasosLista = [];
      mostrarError(panelE, "");
      paso(panelE, "inicio");
      $("#puesto-entrevista").focus();
    });
  });

  /* ---------- Analizador de CV ---------- */
  var panelC = document.getElementById("panel-cv");
  // El texto sale del archivo que la persona sube: no hay que copiar nada a mano.
  var textoLeido = "";
  var botonAnalizar = $("[data-analizar]", panelC);
  var tarjetaArchivo = $("[data-archivo-card]", panelC);
  var dicePanelC = $("[data-ofi-dice]", panelC);
  var avatarC = $("[data-ofi-cv]", panelC);
  var TEXTO_INICIAL_OFI = dicePanelC.textContent;

  /** Ofi habla en la burbuja del analizador y cambia de ánimo según lo que pasó. */
  function ofiDiceCv(texto, estadoOfi) {
    dicePanelC.textContent = texto;
    estadoDeOfi(avatarC, estadoOfi || "espera");
  }
  function borrarCv() {
    $("#aviso-cv").value = "";
    var estadoArchivo = $("[data-archivo-estado]", panelC); estadoArchivo.hidden = true; estadoArchivo.textContent = "";
    $("#archivo-cv").value = "";
    textoLeido = "";
    ultimo.cv = null;
    archivoActual = null;
    tarjetaArchivo.hidden = true;
    zona.hidden = false;
    botonAnalizar.disabled = true;
    $("[data-falta-archivo]", panelC).hidden = false;
    ofiDiceCv(TEXTO_INICIAL_OFI, "espera");
    if (window.OficIAVisor) OficIAVisor.cerrar();
    vaciar($("[data-cv-resultado]", panelC));
    mostrarError(panelC, "");
  }
  $("[data-quitar-cv]", panelC).addEventListener("click", function () { borrarCv(); anunciar("Se quitó tu CV de la pantalla"); inputArchivo.focus(); });
  $("[data-borrar-cv]", panelC).addEventListener("click", function () {
    borrarCv(); paso(panelC, "cv-form"); anunciar("Se borró tu CV de la pantalla");
  });
  $("[data-volver-cv]", panelC).addEventListener("click", function () { paso(panelC, "cv-form"); });

  $('[data-form="cv"]', panelC).addEventListener("submit", function (ev) {
    ev.preventDefault();
    mostrarError(panelC, "");
    if (!textoLeido || !archivoActual) { mostrarError(panelC, "Primero subí tu CV en PDF o Word para que Ofi lo pueda revisar."); inputArchivo.focus(); return; }
    var cuerpo = { texto: textoLeido, puesto: $("#puesto-cv").value.trim(), rubro: $("#rubro-cv").value || null, aviso: $("#aviso-cv").value.trim() };
    ocupado(botonAnalizar, true, "Analizando...");
    anunciar("Ofi está revisando tu CV");
    estadoDeOfi(avatarC, "pensando");
    var terminar = esperar(panelC, ["Ofi está leyendo tu CV...", "Ofi está buscando lo que suma y lo que conviene mejorar...", "Ofi está marcando tu CV...", "Ya casi: Ofi está armando las recomendaciones..."]);
    llamar("/analisis-cv", cuerpo).then(function (datos) {
      ultimo.cv = { datos: datos, puesto: cuerpo.puesto, textoEnviado: cuerpo.texto };
      pintarCv(datos, cuerpo.puesto);
      paso(panelC, "cv-resultado");
      $('[data-paso="cv-resultado"]', panelC).focus({ preventScroll: true });
      anunciar("Análisis listo");
      // Se muestra enseguida el CV original con las marcas encima.
      if (usaArchivo() && datos.texto) abrirVisor(datos);
    }).catch(function (e) { mostrarError(panelC, e.message); ofiDiceCv("Mmm, algo no salió bien. Mirá el aviso y probá de nuevo.", "aviso"); anunciar(""); })
      .then(function () { terminar(); ocupado(botonAnalizar, false); botonAnalizar.disabled = !textoLeido; });
  });

  function listaUl(items, clase) {
    var ul = crear("ul", clase || "pr__lista");
    items.forEach(function (t) { ul.appendChild(crear("li", null, t)); });
    return ul;
  }
  function seccion(titulo, nombreIcono, contenido) {
    var sec = crear("div", "pr__sec");
    var h = crear("h3");
    h.appendChild(icono(nombreIcono));
    h.appendChild(crear("span", null, titulo));
    sec.appendChild(h);
    sec.appendChild(contenido);
    return sec;
  }
  function seccionLista(titulo, nombreIcono, items, clase) {
    if (!items || !items.length) return null;
    return seccion(titulo, nombreIcono, listaUl(items, clase));
  }
  function agregar(cont, nodo) { if (nodo) cont.appendChild(nodo); }

  /** Bloque de recomendaciones que acompaña al CV en el visor. */
  function panelRecomendaciones(d) {
    var panel = crear("div");
    panel.appendChild(marcador(d.puntaje, d.resumen, d, "cv", true));
    agregar(panel, seccionLista("Lo que está bien", "check-circle", d.fortalezas));
    agregar(panel, seccionLista("Qué mejorar", "pencil", d.mejoras));
    if (d.coincidencia !== null && d.coincidencia !== undefined) {
      var bloque = crear("div");
      bloque.appendChild(crear("p", "pr__coincide", "Coincidencia con el aviso: " + d.coincidencia + "%"));
      if (d.faltan_aviso && d.faltan_aviso.length) bloque.appendChild(listaUl(d.faltan_aviso, "pr__chips"));
      panel.appendChild(seccion("Tu CV frente al aviso", "search", bloque));
    }
    agregar(panel, seccionLista("Palabras que conviene sumar (si son ciertas)", "plus", d.palabras_sugeridas, "pr__chips"));
    completarIconos(panel);
    return panel;
  }

  /** El análisis siempre sale del archivo subido; el visor lo muestra con su diseño original. */
  function usaArchivo() {
    return !!archivoActual;
  }

  function abrirVisor(d) {
    if (!window.OficIAVisor) return;
    OficIAVisor.abrir({
      tipo: usaArchivo() ? archivoActual.tipo : "texto",
      buffer: usaArchivo() ? archivoActual.buffer : null,
      nombre: usaArchivo() ? archivoActual.nombre : "",
      texto: d.texto, marcas: d.marcas || [], panel: panelRecomendaciones(d)
    });
  }

  var ROTULO_MARCA = { fuerte: "Suma", mejorar: "Mejorar", sacar: "Sacar" };
  var AYUDA_MARCA = {
    fuerte: "verbos de acción, logros con números y palabras del rubro",
    mejorar: "frases genéricas o poco concretas",
    sacar: "datos personales que podés quitar"
  };

  /** El CV tal como lo analizó el servidor, con cada fragmento marcado, una leyenda y el detalle de cada marca. */
  function cvMarcado(d) {
    var texto = d.texto || "";
    var marcas = (d.marcas || []).filter(function (m) {
      return ROTULO_MARCA[m.tipo] && m.desde >= 0 && m.hasta <= texto.length && m.hasta > m.desde;
    }).sort(function (a, b) { return a.desde - b.desde; });

    var caja = crear("div");
    var cuentas = { fuerte: 0, mejorar: 0, sacar: 0 };
    marcas.forEach(function (m) { cuentas[m.tipo]++; });

    var leyenda = crear("ul", "pr__leyenda");
    ["fuerte", "mejorar", "sacar"].forEach(function (tipo) {
      if (!cuentas[tipo]) return;
      var li = crear("li");
      li.appendChild(crear("mark", "pr__m pr__m--" + tipo, ROTULO_MARCA[tipo] + " (" + cuentas[tipo] + ")"));
      li.appendChild(document.createTextNode(" " + AYUDA_MARCA[tipo]));
      leyenda.appendChild(li);
    });
    if (leyenda.firstChild) caja.appendChild(leyenda);
    else caja.appendChild(crear("p", "pr__nota-chica", "No encontramos fragmentos para marcar. Revisá los comentarios de al lado."));

    var cv = crear("div", "pr__cv");
    cv.setAttribute("role", "region");
    cv.setAttribute("aria-label", "Texto de tu CV con las marcas");
    cv.tabIndex = 0;
    var pos = 0, n = 0, detalle = crear("ol", "pr__detalle");
    marcas.forEach(function (m) {
      if (m.desde < pos) return;
      n++;
      cv.appendChild(document.createTextNode(texto.slice(pos, m.desde)));
      var fragmento = texto.slice(m.desde, m.hasta);
      var marca = crear("mark", "pr__m pr__m--" + m.tipo);
      marca.title = m.motivo || "";
      marca.appendChild(document.createTextNode(fragmento));
      var num = crear("sup", null, String(n));
      num.setAttribute("aria-hidden", "true");
      marca.appendChild(num);
      marca.appendChild(crear("span", "oh-sr", " (" + ROTULO_MARCA[m.tipo].toLowerCase() + ", marca " + n + ")"));
      cv.appendChild(marca);
      pos = m.hasta;
      var li = crear("li");
      li.appendChild(crear("b", null, ROTULO_MARCA[m.tipo] + ": "));
      li.appendChild(document.createTextNode("\u201C" + fragmento + "\u201D. " + (m.motivo || "")));
      detalle.appendChild(li);
    });
    cv.appendChild(document.createTextNode(texto.slice(pos)));
    caja.appendChild(cv);

    if (n) {
      var det = crear("details", "pr__pista");
      det.appendChild(crear("summary", null, "Ver el detalle de cada marca (" + n + ")"));
      det.appendChild(detalle);
      caja.appendChild(det);
    }
    return caja;
  }

  var ICONO_MARCA = { fuerte: "check-circle", mejorar: "pencil", sacar: "eye-off" };
  var TITULO_MARCA = { fuerte: "Lo que suma", mejorar: "Para mejorar", sacar: "Para sacar" };

  /** Cada marca como una tarjeta: ícono, el fragmento citado y el motivo, agrupadas por tipo (sin repetir el CV entero). */
  function tarjetasMarcas(d) {
    var texto = d.texto || "";
    var marcas = (d.marcas || []).filter(function (m) {
      return ROTULO_MARCA[m.tipo] && m.desde >= 0 && m.hasta <= texto.length && m.hasta > m.desde;
    }).sort(function (a, b) { return a.desde - b.desde; });
    var caja = crear("div", "pr__marcas");
    if (!marcas.length) {
      caja.appendChild(crear("p", "pr__nota-chica", "No encontramos fragmentos para marcar. Revisá los comentarios de al lado."));
      return caja;
    }
    var pos = 0, n = 0, grupos = { fuerte: [], mejorar: [], sacar: [] };
    marcas.forEach(function (m) {
      if (m.desde < pos) return;
      pos = m.hasta; n++;
      grupos[m.tipo].push({ n: n, fragmento: texto.slice(m.desde, m.hasta), motivo: m.motivo || "" });
    });
    ["fuerte", "mejorar", "sacar"].forEach(function (tipo) {
      if (!grupos[tipo].length) return;
      var g = crear("section", "pr__marcas-grupo pr__marcas-grupo--" + tipo);
      var h = crear("h4");
      h.appendChild(icono(ICONO_MARCA[tipo]));
      h.appendChild(crear("span", null, TITULO_MARCA[tipo] + " (" + grupos[tipo].length + ")"));
      g.appendChild(h);
      g.appendChild(crear("p", "pr__nota-chica", AYUDA_MARCA[tipo].charAt(0).toUpperCase() + AYUDA_MARCA[tipo].slice(1) + "."));
      var ul = crear("ul");
      grupos[tipo].forEach(function (x, i) {
        var li = crear("li", "pr__marca");
        li.style.setProperty("--i", String(i));
        li.appendChild(crear("span", "pr__marca-n", String(x.n)));
        var cuerpo = crear("div", "pr__marca-cuerpo");
        cuerpo.appendChild(crear("q", "pr__marca-frag", x.fragmento));
        if (x.motivo) cuerpo.appendChild(crear("p", "pr__marca-motivo", x.motivo));
        li.appendChild(cuerpo);
        ul.appendChild(li);
      });
      g.appendChild(ul);
      caja.appendChild(g);
    });
    return caja;
  }

  /** Mensaje base para el correo de postulación: los datos personales quedan entre corchetes para que los completes. */
  function mensajePostulacion(puesto) {
    var cargo = puesto || "[puesto]";
    return "Asunto: Postulación para " + cargo + " - [Tu nombre y apellido]\n\n"
      + "Hola, buenos días.\n\n"
      + "Me llamo [Tu nombre y apellido] y me postulo para el puesto de " + cargo + ". Adjunto mi CV en PDF.\n\n"
      + "Cuento con [una frase sobre tu experiencia o tus estudios más relacionados con el puesto] y tengo disponibilidad [días y horarios].\n\n"
      + "Quedo a disposición para una entrevista cuando lo consideren conveniente. Muchas gracias por su tiempo.\n\n"
      + "Saludos,\n[Tu nombre y apellido]\n[Teléfono]";
  }

  /** Tres fichas con la cantidad de marcas de cada tipo; al tocarlas se abre el visor del CV. */
  function fichasCv(d) {
    var cuentas = { fuerte: 0, mejorar: 0, sacar: 0 };
    (d.marcas || []).forEach(function (m) { if (cuentas[m.tipo] !== undefined) cuentas[m.tipo]++; });
    var fila = crear("ul", "pr__fichas");
    [["fuerte", "Suman", "verbos de acción, logros y palabras del rubro"], ["mejorar", "Para mejorar", "frases genéricas o poco concretas"], ["sacar", "Para sacar", "datos personales"]].forEach(function (f, i) {
      var li = crear("li", "pr__ficha pr__ficha--" + f[0]);
      li.style.setProperty("--i", String(i));
      li.appendChild(crear("b", "pr__ficha-n", String(cuentas[f[0]])));
      li.appendChild(crear("span", "pr__ficha-t", f[1]));
      li.appendChild(crear("small", null, f[2]));
      fila.appendChild(li);
    });
    return fila;
  }

  function pintarCv(d, puesto) {
    var cont = $("[data-cv-resultado]", panelC);
    vaciar(cont);
    var presentes = (d.secciones || []).filter(function (s) { return s.presente; }).length;
    cont.appendChild(heroResultado(d.puntaje, d.resumen, d, "cv",
      (d.secciones && d.secciones.length) ? "Tu CV tiene " + presentes + " de " + d.secciones.length + " secciones clave." : "", false));
    cont.appendChild(fichasCv(d));
    if (d.contexto_puesto) {
      var inv = crear("div", "pr__investigo");
      inv.appendChild(avatarOfi("pensando", "sm"));
      var invTxt = crear("div", "pr__burbuja");
      invTxt.appendChild(crear("p", "pr__investigo-rot", "Ofi buscó información sobre " + (ultimo.cv && ultimo.cv.puesto ? "\u201C" + ultimo.cv.puesto + "\u201D" : "el puesto") + " para revisar tu CV con ese contexto"));
      invTxt.appendChild(crear("p", null, d.contexto_puesto));
      invTxt.appendChild(crear("p", "pr__nota-chica", "Viene de una búsqueda en la web: puede estar incompleto. Verificalo antes de usarlo."));
      inv.appendChild(invTxt);
      cont.appendChild(inv);
    }

    if (window.OficIAVisor && d.texto) {
      var aviso = crear("div", "pr__visor-aviso");
      aviso.setAttribute("data-no-imprimir", "");
      aviso.appendChild(avatarOfi("contenta", "sm"));
      aviso.appendChild(crear("p", null, usaArchivo()
        ? "Tu CV original, con su diseño, marcado en pantalla completa y con las recomendaciones al lado."
        : "Tu CV marcado en pantalla completa, con las recomendaciones al lado."));
      var abrirBoton = crear("button", "oh-btn oh-btn--primary");
      abrirBoton.type = "button";
      abrirBoton.appendChild(icono("search"));
      abrirBoton.appendChild(crear("span", null, usaArchivo() ? "Ver mi CV original marcado" : "Ver mi CV marcado"));
      abrirBoton.addEventListener("click", function () { abrirVisor(d); });
      aviso.appendChild(abrirBoton);
      cont.appendChild(aviso);
    }

    // Columna izquierda: el CV marcado. Columna derecha: lo que está bien y lo que hay que mejorar.
    var cuerpo = crear("div", "pr__cv-layout");
    var izquierda = crear("div", "pr__cv-col");
    var derecha = crear("div", "pr__cv-col");
    if (d.texto) izquierda.appendChild(seccion("Lo que Ofi marcó en tu CV", "search", tarjetasMarcas(d)));
    agregar(derecha, seccionLista("Lo que está bien", "check-circle", d.fortalezas));
    agregar(derecha, seccionLista("Qué mejorar", "pencil", d.mejoras));
    cuerpo.appendChild(izquierda);
    cuerpo.appendChild(derecha);
    cont.appendChild(cuerpo);

    var chips = crear("ul", "pr__chips");
    (d.secciones || []).forEach(function (s) {
      chips.appendChild(crear("li", s.presente ? "si" : "no", s.presente ? s.nombre : s.nombre + " (falta)"));
    });
    cont.appendChild(seccion("Secciones de tu CV", "list", chips));

    if (d.coincidencia !== null && d.coincidencia !== undefined) {
      var bloque = crear("div");
      var linea = crear("div", "pr__coincide");
      linea.appendChild(crear("span", null, "Coincidencia con el aviso: " + d.coincidencia + "%"));
      var barra = crear("div", "pr__barra");
      var pista = crear("span"); var relleno = crear("i");
      relleno.style.width = Math.max(0, Math.min(100, d.coincidencia)) + "%";
      pista.appendChild(relleno); barra.appendChild(pista);
      linea.appendChild(barra);
      bloque.appendChild(linea);
      if (d.faltan_aviso && d.faltan_aviso.length) {
        bloque.appendChild(crear("p", "pr__nota-chica", "Términos que el aviso repite y no aparecen en tu CV. Sumalos sólo si son ciertos:"));
        bloque.appendChild(listaUl(d.faltan_aviso, "pr__chips"));
      }
      cont.appendChild(seccion("Tu CV frente al aviso", "search", bloque));
    }

    agregar(cont, seccionLista("Qué suele mirarse en " + (d.rubro ? d.rubro.toLowerCase() : "tu rubro"), "compass", d.consejos_rubro));
    agregar(cont, seccionLista("Palabras del rubro que ya tenés", "check", d.palabras_detectadas, "pr__chips"));
    agregar(cont, seccionLista("Palabras que conviene sumar (si son ciertas)", "plus", d.palabras_sugeridas, "pr__chips"));
    agregar(cont, seccionLista("Formato para pasar los filtros automáticos", "shield-check", d.formato));

    var bloqueMensaje = crear("div");
    var pre = crear("pre", "pr__mensaje", mensajePostulacion(puesto));
    bloqueMensaje.appendChild(pre);
    var copiar = crear("button", "pr__mini");
    copiar.type = "button";
    copiar.setAttribute("data-no-imprimir", "");
    copiar.appendChild(icono("send"));
    copiar.appendChild(crear("span", null, "Copiar mensaje"));
    copiar.addEventListener("click", function () { copiarTexto(pre.textContent, copiar, "Copiar mensaje"); });
    bloqueMensaje.appendChild(copiar);
    cont.appendChild(seccion("Mensaje para enviar con tu CV", "mail", bloqueMensaje));
    completarIconos(cont);
  }

  /* ---------- Subir el CV (PDF o Word) ----------
     El archivo se lee en el navegador con pdf.js o mammoth: no se sube al servidor ni se guarda. Sólo el texto
     extraído se manda a analizar, igual que si la persona lo pegara. Las librerías se cargan recién al elegir un archivo. */
  var MAXIMO_BYTES = 5 * 1024 * 1024;
  var MAXIMO_PAGINAS = 5;
  var MAXIMO_CARACTERES = 7000;
  var cargados = {};
  function cargarScript(nombre, ruta) {
    if (cargados[nombre]) return cargados[nombre];
    cargados[nombre] = new Promise(function (ok, mal) {
      var s = document.createElement("script");
      s.src = ruta; s.async = true;
      s.onload = ok;
      s.onerror = function () { cargados[nombre] = null; mal(new Error("No pudimos cargar el lector de archivos. Recargá la página e intentá de nuevo.")); };
      document.head.appendChild(s);
    });
    return cargados[nombre];
  }

  window.OficIALibs = { cargar: cargarScript };

  function textoPlano(t) {
    return String(t || "").replace(/\r\n?/g, "\n").replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, " ")
      .replace(/[ \t\u00A0]+/g, " ").replace(/ ?\n ?/g, "\n").replace(/\n{3,}/g, "\n\n").trim();
  }
  function empieza(bytes, firma) {
    for (var i = 0; i < firma.length; i++) if (bytes[i] !== firma.charCodeAt(i)) return false;
    return true;
  }
  /** Revisa el contenido real del archivo, no sólo la extensión. Devuelve "pdf", "docx" o null. */
  function tipoReal(buffer) {
    var b = new Uint8Array(buffer, 0, Math.min(buffer.byteLength, 1024));
    for (var i = 0; i + 5 <= b.length; i++) {
      if (b[i] === 0x25 && empieza(b.subarray(i), "%PDF-")) return i < 1024 ? "pdf" : null;
    }
    if (b[0] === 0x50 && b[1] === 0x4B && b[2] === 0x03 && b[3] === 0x04) return "docx";
    return null;
  }

  function leerPdf(buffer) {
    return cargarScript("pdf", "vendor/pdf.min.js?v=1").then(function () {
      var pdfjs = window.pdfjsLib;
      if (!pdfjs) throw new Error("No pudimos iniciar el lector de PDF. Recargá la página e intentá de nuevo.");
      pdfjs.GlobalWorkerOptions.workerSrc = "vendor/pdf.worker.min.js?v=1";
      // isEvalSupported:false evita que pdf.js ejecute código generado a partir del archivo.
      return pdfjs.getDocument({ data: new Uint8Array(buffer.slice(0)), isEvalSupported: false, enableXfa: false }).promise;
    }).then(function (pdf) {
      var paginas = Math.min(pdf.numPages, MAXIMO_PAGINAS);
      var textos = [];
      var cadena = Promise.resolve();
      for (var n = 1; n <= paginas; n++) {
        (function (numero) {
          cadena = cadena.then(function () { return pdf.getPage(numero); }).then(function (p) { return p.getTextContent(); }).then(function (c) {
            var lineas = [], linea = [], y = null;
            c.items.forEach(function (it) {
              var yy = it.transform ? it.transform[5] : 0;
              if (y !== null && Math.abs(yy - y) > 3) { lineas.push(linea.join("")); linea = []; }
              linea.push(it.str); y = yy;
              if (it.hasEOL) { lineas.push(linea.join("")); linea = []; y = null; }
            });
            if (linea.length) lineas.push(linea.join(""));
            textos.push(lineas.join("\n"));
          });
        })(n);
      }
      return cadena.then(function () {
        var total = pdf.numPages;
        try { pdf.destroy(); } catch (e) { /* ya liberado */ }
        return { texto: textos.join("\n\n"), paginas: total, leidas: paginas, tipo: "pdf" };
      });
    }).catch(function (e) {
      if (e && e.name === "PasswordException") throw new Error("El PDF tiene contraseña. Guardá una copia sin contraseña y subila de nuevo.");
      if (e && e.message && e.message.indexOf("No pudimos") === 0) throw e;
      throw new Error("No pudimos leer ese PDF: puede estar dañado. Probá exportarlo de nuevo.");
    });
  }

  function leerDocx(buffer) {
    return cargarScript("mammoth", "vendor/mammoth.browser.min.js?v=1").then(function () {
      if (!window.mammoth) throw new Error("No pudimos iniciar el lector de Word. Recargá la página e intentá de nuevo.");
      return window.mammoth.extractRawText({ arrayBuffer: buffer.slice(0) });
    }).then(function (r) {
      return { texto: r.value, paginas: null, leidas: null, tipo: "docx" };
    }).catch(function (e) {
      if (e && e.message && e.message.indexOf("No pudimos") === 0) throw e;
      throw new Error("No pudimos leer ese archivo de Word. Guardalo de nuevo como .docx.");
    });
  }

  // El archivo original queda sólo en memoria de esta pestaña, para mostrarlo en el visor. Nunca se envía al servidor.
  var archivoActual = null;
  var inputArchivo = $("#archivo-cv", panelC);
  var estadoArchivo = $("[data-archivo-estado]", panelC);
  function avisoArchivo(texto, clase) {
    estadoArchivo.textContent = texto || "";
    estadoArchivo.className = "pr__archivo-estado" + (clase ? " pr__archivo-estado--" + clase : "");
    estadoArchivo.hidden = !texto;
  }

  function tamanoLindo(bytes) { return bytes < 1048576 ? Math.max(1, Math.round(bytes / 1024)) + " KB" : (bytes / 1048576).toFixed(1).replace(".", ",") + " MB"; }
  function rechazar(mensaje) {
    mostrarError(panelC, mensaje);
    ofiDiceCv("Ese archivo no me sirve. Mirá el aviso y probá con otro.", "aviso");
  }

  function procesarArchivo(archivo) {
    mostrarError(panelC, "");
    avisoArchivo("");
    if (!archivo) return;
    var nombre = archivo.name || "archivo";
    var extension = (nombre.split(".").pop() || "").toLowerCase();
    if (extension === "doc") { rechazar( "Los archivos .doc antiguos no se pueden leer. Abrilo en Word y guardalo como .docx o PDF."); return; }
    if (extension !== "pdf" && extension !== "docx") { rechazar( "Ese formato no está permitido. Subí un archivo PDF o Word (.docx)."); return; }
    if (!archivo.size) { rechazar( "El archivo está vacío."); return; }
    if (archivo.size > MAXIMO_BYTES) { rechazar( "El archivo pesa más de 5 MB. Un CV común pesa mucho menos: revisá que no tenga imágenes pesadas."); return; }
    avisoArchivo("Leyendo " + nombre + "...", "info");
    anunciar("Leyendo el archivo");
    var original = null;
    archivo.arrayBuffer().then(function (buffer) {
      original = buffer;
      var real = tipoReal(buffer);
      if (real !== extension) throw new Error("El archivo no es un " + (extension === "pdf" ? "PDF" : "Word (.docx)") + " válido: puede estar dañado o tener otra extensión.");
      return extension === "pdf" ? leerPdf(buffer) : leerDocx(buffer);
    }).then(function (r) {
      var texto = textoPlano(r.texto);
      if (texto.length < 80) {
        throw new Error(r.tipo === "pdf"
          ? "No encontramos texto en ese PDF. Si es una foto o un escaneo no podemos leerlo: exportá el CV como PDF desde Word o Google Docs."
          : "El documento está vacío o casi vacío. Revisá que sea la versión correcta de tu CV.");
      }
      var recortado = false;
      if (texto.length > MAXIMO_CARACTERES) {
        texto = texto.slice(0, MAXIMO_CARACTERES);
        var corte = texto.lastIndexOf("\n");
        if (corte > MAXIMO_CARACTERES * 0.8) texto = texto.slice(0, corte);
        recortado = true;
      }
      textoLeido = texto;
      var palabras = texto.split(/\s+/).length;
      archivoActual = { tipo: r.tipo, buffer: original, nombre: nombre, texto: texto };
      $("[data-archivo-nombre]", panelC).textContent = nombre;
      $("[data-archivo-ext]", panelC).textContent = r.tipo === "pdf" ? "PDF" : "DOCX";
      $("[data-archivo-meta]", panelC).textContent = (r.tipo === "pdf" ? "PDF" : "Word")
        + (r.paginas ? " · " + r.paginas + (r.paginas === 1 ? " página" : " páginas") : "") + " · " + palabras + " palabras · " + tamanoLindo(archivo.size);
      tarjetaArchivo.hidden = false;
      zona.hidden = true;
      botonAnalizar.disabled = false;
      $("[data-falta-archivo]", panelC).hidden = true;
      var nota = "";
      if (r.paginas && r.paginas > r.leidas) nota += "Sólo leímos las primeras " + r.leidas + " páginas: un CV no debería pasar de dos. ";
      if (recortado) nota += "Es largo: analizamos los primeros " + MAXIMO_CARACTERES + " caracteres. Lo ideal es una sola hoja.";
      avisoArchivo(nota.trim(), "info");
      ofiDiceCv("¡Listo! Leí tu CV (" + palabras + " palabras). Tocá \u201CAnalizar mi CV\u201D y te lo muestro marcado, con mis recomendaciones al lado.", "contenta");
      anunciar("Archivo leído");
      botonAnalizar.focus();
    }).catch(function (e) {
      avisoArchivo("");
      rechazar(e.message || "No pudimos leer el archivo.");
      anunciar("");
    }).then(function () { inputArchivo.value = ""; original = null; });
  }

  inputArchivo.addEventListener("change", function () { procesarArchivo(inputArchivo.files && inputArchivo.files[0]); });
  var zona = $("[data-zona]", panelC);
  ["dragenter", "dragover"].forEach(function (nombre) {
    zona.addEventListener(nombre, function (ev) { ev.preventDefault(); zona.classList.add("arrastra"); });
  });
  ["dragleave", "drop"].forEach(function (nombre) {
    zona.addEventListener(nombre, function (ev) { ev.preventDefault(); zona.classList.remove("arrastra"); });
  });
  zona.addEventListener("drop", function (ev) {
    var archivos = ev.dataTransfer && ev.dataTransfer.files;
    if (archivos && archivos.length) procesarArchivo(archivos[0]);
  });

  /* ---------- Copiar resumen ---------- */
  function copiarTexto(texto, boton, rotuloOriginal) {
    function listo(ok) {
      var span = boton.querySelector("span");
      span.textContent = ok ? "Copiado" : "No se pudo copiar";
      anunciar(ok ? "Texto copiado al portapapeles" : "No se pudo copiar el texto");
      setTimeout(function () { span.textContent = rotuloOriginal; }, 2200);
    }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(texto).then(function () { listo(true); }, function () { listo(copiarViejo(texto)); });
    } else { listo(copiarViejo(texto)); }
  }
  function copiarViejo(texto) {
    var area = document.createElement("textarea");
    area.value = texto; area.setAttribute("readonly", ""); area.style.position = "fixed"; area.style.opacity = "0";
    document.body.appendChild(area); area.select();
    var ok = false;
    try { ok = document.execCommand("copy"); } catch (e) { ok = false; }
    document.body.removeChild(area);
    return ok;
  }

  function resumenEntrevista(d) {
    var t = ["Práctica de entrevista - " + estado.puesto, "Puntaje: " + d.puntaje_general + " de 100 (" + d.nivel + ")", ""];
    (d.items || []).forEach(function (it, i) {
      t.push((i + 1) + ". " + it.pregunta + (it.puntaje > 0 ? " [" + it.puntaje + "/5]" : " [sin responder]"));
      if (it.bien) t.push("   Bien: " + it.bien);
      if (it.mejorar) t.push("   Mejorar: " + it.mejorar);
      if (it.ejemplo) t.push("   Ejemplo: " + it.ejemplo);
    });
    if (d.consejos && d.consejos.length) { t.push("", "Consejos:"); d.consejos.forEach(function (c) { t.push("- " + c); }); }
    return t.join("\n");
  }
  function resumenCv(registro) {
    var d = registro.datos;
    var t = ["Análisis de CV" + (registro.puesto ? " - " + registro.puesto : ""), "Puntaje: " + d.puntaje + " de 100", d.resumen || ""];
    function bloque(titulo, items) { if (items && items.length) { t.push("", titulo + ":"); items.forEach(function (x) { t.push("- " + x); }); } }
    if (d.coincidencia !== null && d.coincidencia !== undefined) t.push("Coincidencia con el aviso: " + d.coincidencia + "%");
    bloque("Qué mejorar", d.mejoras);
    bloque("Lo que está bien", d.fortalezas);
    bloque("Términos del aviso que faltan", d.faltan_aviso);
    bloque("Palabras que conviene sumar", d.palabras_sugeridas);
    return t.join("\n");
  }
  [].slice.call(raiz.querySelectorAll("[data-copiar]")).forEach(function (b) {
    b.addEventListener("click", function () {
      var cual = b.getAttribute("data-copiar");
      var texto = cual === "cv" ? (ultimo.cv ? resumenCv(ultimo.cv) : "") : (ultimo.entrevista ? resumenEntrevista(ultimo.entrevista) : "");
      if (texto) copiarTexto(texto, b, "Copiar resumen");
    });
  });

  /* ---------- Descargar PDF (impresión del informe) ---------- */
  function imprimir(cual) {
    var origen = cual === "cv" ? $("[data-cv-resultado]", panelC) : $("[data-devolucion]", panelE);
    if (!origen || !origen.firstChild) return;
    var anterior = document.getElementById("pr-print");
    if (anterior) anterior.remove();
    var hoja = crear("div"); hoja.id = "pr-print";
    var cabeza = crear("div", "pr__print-head");
    var marca = crear("b", null, "OficIA");
    var datos = crear("span", null, (cual === "cv" ? "Análisis de CV" : "Práctica de entrevista" + (estado.puesto ? " - " + estado.puesto : ""))
      + " - " + new Date().toLocaleDateString("es-AR", { day: "numeric", month: "long", year: "numeric" }));
    cabeza.appendChild(marca); cabeza.appendChild(datos);
    hoja.appendChild(cabeza);
    var copia = origen.cloneNode(true);
    [].slice.call(copia.querySelectorAll("[data-no-imprimir]")).forEach(function (n) { n.remove(); });
    [].slice.call(copia.querySelectorAll("details")).forEach(function (d) { d.setAttribute("open", ""); });
    hoja.appendChild(copia);
    hoja.appendChild(crear("p", "pr__pie", "Informe generado por OficIA, proyecto educativo del CENT 35 de Río Grande. Es una orientación: no reemplaza la opinión de un profesional de recursos humanos."));
    document.body.appendChild(hoja);
    function limpiar() { window.removeEventListener("afterprint", limpiar); if (hoja.parentNode) hoja.parentNode.removeChild(hoja); }
    window.addEventListener("afterprint", limpiar);
    window.print();
  }
  [].slice.call(raiz.querySelectorAll("[data-pdf]")).forEach(function (b) {
    b.addEventListener("click", function () { imprimir(b.getAttribute("data-pdf")); });
  });

  completarIconos(raiz);
})();
