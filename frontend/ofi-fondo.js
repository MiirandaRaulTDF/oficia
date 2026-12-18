/*
 * OficIA · fondo animado, selector de fondos y botón para pausar el movimiento.
 * Fondos disponibles:
 *   - "viento": viento y, en modo oscuro, estrellas (canvas 2D, el original).
 *   - "nieve": copos de nieve que caen despacio, con un arbolito navideño en el encabezado (versión de fiestas).
 *   - "rayos": haces de luz que recorren curvas (SVG con animaciones SMIL, sin librerías).
 *     Adaptado del componente "Background Beams" de Aceternity UI (https://ui.aceternity.com),
 *     convertido de React/Tailwind a JavaScript puro y con los colores de OficIA.
 * - Al cambiar de fondo, el anterior se desvanece y el nuevo aparece (fundido cruzado).
 * - Los rayos arrancan ya en movimiento y, al cambiar entre modo claro y oscuro, siguen los mismos
 *   haces: solo se transforman los colores.
 * - La elección se recuerda en el navegador (clave "oficia-fondo").
 * - Respeta "reducir movimiento" del sistema; la persona puede pausar o reanudar con el botón del encabezado.
 * - Se detiene sola cuando la pestaña queda en segundo plano.
 * - Es el mismo fondo en todas las páginas: se dibuja en un elemento fijo detrás del contenido.
 * - Estilo de las tarjetas de resultado: "gradient" (predeterminado), "orb", "neon" o "clasico".
 *   localStorage.setItem("oficia-tarjetas", "orb"|"neon"|"clasico") y recargar; para el degradado: removeItem("oficia-tarjetas").
 */
(function () {
  "use strict";
  var root = document.documentElement;
  var KEY = "oficia-motion";
  var KEY_FONDO = "oficia-fondo-v2"; // v2: el diseño de arranque pasó a ser el navideño
  var FUNDIDO = 800; // milisegundos que dura el cambio de un fondo a otro
  var mq = window.matchMedia("(prefers-reduced-motion: reduce)");
  var saved = null;
  try { saved = localStorage.getItem(KEY); } catch (e) { /* sin almacenamiento */ }
  root.setAttribute("data-motion", saved === "on" || saved === "off" ? saved : (mq.matches ? "off" : "on"));
  var motionOn = function () { return root.getAttribute("data-motion") === "on"; };
  var estiloTarjetas = "gradient";
  try { var tj = localStorage.getItem("oficia-tarjetas"); if (tj === "clasico" || tj === "neon" || tj === "orb" || tj === "gradient") estiloTarjetas = tj; } catch (e) { /* ignorar */ }
  root.setAttribute("data-tarjetas", estiloTarjetas);
  /* Orb: el orbe de la tarjeta sigue al mouse (variables --mx/--my relativas a la tarjeta) */
  var tarjetaOrb = null;
  function orbApagar() { if (tarjetaOrb) { tarjetaOrb.classList.remove("rc--orb"); tarjetaOrb = null; } }
  document.addEventListener("pointermove", function (e) {
    var t = e.target && e.target.closest ? e.target.closest(".rc") : null;
    if (t !== tarjetaOrb) { orbApagar(); if (t) { t.classList.add("rc--orb"); tarjetaOrb = t; } }
    if (t) { var r = t.getBoundingClientRect(); t.style.setProperty("--mx", (e.clientX - r.left) + "px"); t.style.setProperty("--my", (e.clientY - r.top) + "px"); }
  }, { passive: true });
  document.addEventListener("pointerout", function (e) { if (!e.relatedTarget) orbApagar(); });
  window.addEventListener("blur", orbApagar);

  var FONDOS = [
    { id: "viento", etiqueta: "Estrellas", detalle: "Cielo con brisa suave" },
    { id: "rayos", etiqueta: "Rayos", detalle: "Haces de luz en movimiento" },
    { id: "nieve", etiqueta: "Navidad", detalle: "Nieve y arbolito" }
  ];
  var modo = "nieve";
  try {
    var guardado = localStorage.getItem(KEY_FONDO);
    if (FONDOS.some(function (f) { return f.id === guardado; })) modo = guardado;
  } catch (e) { /* sin almacenamiento */ }

  function syncButtons() {
    var on = motionOn();
    document.querySelectorAll("[data-motion-toggle]").forEach(function (b) {
      b.setAttribute("aria-pressed", String(!on));
      var txt = on ? "Pausar animaciones" : "Activar animaciones";
      b.setAttribute("aria-label", txt); b.setAttribute("title", txt);
    });
  }
  document.addEventListener("click", function (e) {
    var b = e.target.closest && e.target.closest("[data-motion-toggle]");
    if (!b) return;
    var next = motionOn() ? "off" : "on";
    root.setAttribute("data-motion", next);
    try { localStorage.setItem(KEY, next); } catch (er) { /* ignorar */ }
    syncButtons(); sync();
    document.dispatchEvent(new CustomEvent("ofi:movimiento", { detail: next }));
  });

  /* ---------- Fondo 2D: viento y estrellas ---------- */
  var cv = document.createElement("canvas");
  cv.id = "ofi-fondo"; cv.setAttribute("aria-hidden", "true");
  cv.style.transition = "opacity " + FUNDIDO + "ms ease";
  var cx = cv.getContext("2d");
  var W = 0, H = 0, dpr = 1, streaks = [], stars = [], raf = 0, cvTimer = 0;

  function seed() {
    streaks = []; stars = [];
    var n = Math.round(Math.min(46, Math.max(16, W / 34)));
    for (var i = 0; i < n; i++) streaks.push({ x: Math.random() * W, y: Math.random() * H, l: 60 + Math.random() * 220, v: 0.25 + Math.random() * 0.9, a: 0.06 + Math.random() * 0.14, w: 0.6 + Math.random() * 1.2, ph: Math.random() * 6.28 });
    for (var j = 0; j < 90; j++) stars.push({ x: Math.random() * W, y: Math.random() * H * 0.75, r: Math.random() * 1.3 + 0.2, ph: Math.random() * 6.28, s: 0.4 + Math.random() * 1.4 });
  }
  function size() {
    dpr = Math.min(2, window.devicePixelRatio || 1); W = window.innerWidth; H = window.innerHeight;
    cv.width = W * dpr; cv.height = H * dpr; cx.setTransform(dpr, 0, 0, dpr, 0, 0); seed();
  }
  function draw(t) {
    cx.clearRect(0, 0, W, H);
    var dark = root.getAttribute("data-theme") !== "light";
    var wind = dark ? "190,215,235" : "40,80,120";
    if (dark) stars.forEach(function (s) {
      var a = 0.25 + 0.55 * (0.5 + 0.5 * Math.sin(t / 900 * s.s + s.ph));
      cx.fillStyle = "rgba(235,242,255," + a.toFixed(3) + ")"; cx.beginPath(); cx.arc(s.x, s.y, s.r, 0, 6.283); cx.fill();
    });
    streaks.forEach(function (s) {
      var y = s.y + Math.sin(t / 1800 + s.ph) * 6;
      var g = cx.createLinearGradient(s.x, 0, s.x + s.l, 0);
      g.addColorStop(0, "rgba(" + wind + ",0)"); g.addColorStop(0.5, "rgba(" + wind + "," + s.a + ")"); g.addColorStop(1, "rgba(" + wind + ",0)");
      cx.strokeStyle = g; cx.lineWidth = s.w; cx.beginPath(); cx.moveTo(s.x, y); cx.quadraticCurveTo(s.x + s.l / 2, y - 5, s.x + s.l, y); cx.stroke();
      if (motionOn()) { s.x += s.v; if (s.x > W) { s.x = -s.l; s.y = Math.random() * H; } }
    });
  }
  function loop(t) { draw(t); raf = requestAnimationFrame(loop); }
  function syncViento() {
    cancelAnimationFrame(raf);
    if (document.hidden || !cv.parentNode) return;
    if (motionOn()) raf = requestAnimationFrame(loop); else draw(0);
  }
  function mostrarViento(animar) {
    clearTimeout(cvTimer);
    if (!cv.parentNode) {
      cv.style.opacity = animar ? "0" : "1";
      document.body.insertBefore(cv, document.body.firstChild);
    }
    size(); syncViento();
    if (animar) { void cv.offsetWidth; cv.style.opacity = "1"; } // se lee el tamaño para que el navegador parta de 0 y anime el fundido
    else cv.style.opacity = "1";
  }
  function ocultarViento(animar) {
    cancelAnimationFrame(raf);
    if (!cv.parentNode) return;
    if (!animar) { cv.parentNode.removeChild(cv); return; }
    cv.style.opacity = "0"; // queda congelado el último cuadro mientras se desvanece
    clearTimeout(cvTimer);
    cvTimer = setTimeout(function () { if (cv.parentNode) cv.parentNode.removeChild(cv); }, FUNDIDO + 80);
  }

  /* ---------- Fondo "Rayos de luz" (SVG, sin librerías) ---------- */
  var NS = "http://www.w3.org/2000/svg";
  var rayos = null, rayosSvg = null, refs = null;
  function el(tag, attrs, padre) {
    var n = document.createElementNS(NS, tag);
    for (var k in attrs) n.setAttribute(k, attrs[k]);
    if (padre) padre.appendChild(n);
    return n;
  }
  // Cada curva está desplazada 7 a la derecha y 8 hacia arriba respecto de la anterior.
  function curva(i) {
    var x = 7 * i, y = -8 * i;
    return "M" + (-380 + x) + " " + (-189 + y) + "C" + (-380 + x) + " " + (-189 + y) + " " + (-312 + x) + " " + (216 + y) + " " + (152 + x) + " " + (343 + y) +
      "C" + (616 + x) + " " + (470 + y) + " " + (684 + x) + " " + (875 + y) + " " + (684 + x) + " " + (875 + y);
  }
  // Los colores salen de los de OficIA: celeste (--v-sea) y naranja (--v-acc), en modo oscuro y claro.
  function coloresRayos() {
    return root.getAttribute("data-theme") !== "light"
      ? { a: "#79bde6", b: "#ff9166", base: "#bed7eb", op: "0.5" }
      : { a: "#1f6f9a", b: "#bf3f12", base: "#2d4151", op: "0.55" };
  }
  function montarRayos(animar) {
    var c = coloresRayos();
    refs = { a: [], b: [], base: [], rayos: [] };
    var host = document.createElement("div");
    host.id = "ofi-fondo-rayos"; host.setAttribute("aria-hidden", "true");
    host.style.cssText = "position:fixed;inset:0;width:100%;height:100%;z-index:0;pointer-events:none;overflow:hidden;opacity:" + (animar ? "0" : "1") + ";transition:opacity " + FUNDIDO + "ms ease";
    var svg = el("svg", { width: "100%", height: "100%", viewBox: "0 0 696 316", fill: "none" }, host);
    svg.style.cssText = "position:absolute;inset:0;width:100%;height:100%";
    var defs = el("defs", {}, svg);

    var base = "";
    for (var i = 0; i < 58; i++) base += curva(i);
    el("path", { d: base, stroke: "url(#ofi-rayos-base)", "stroke-opacity": "0.05", "stroke-width": "0.5" }, svg);

    var rg = el("radialGradient", { id: "ofi-rayos-base", cx: "0", cy: "0", r: "1", gradientUnits: "userSpaceOnUse", gradientTransform: "translate(352 34) rotate(90) scale(555 1560.62)" }, defs);
    [["0.0666667", 1], ["0.243243", 1], ["0.43594", 0]].forEach(function (p) {
      var s = el("stop", { offset: p[0] }, rg);
      if (!p[1]) s.setAttribute("stop-opacity", "0");
      s.style.stopColor = c.base; refs.base.push(s);
    });

    for (var n = 0; n < 50; n++) {
      var g = el("linearGradient", { id: "ofi-rayo-" + n, x1: "0%", x2: "0%", y1: "0%", y2: "0%" }, defs);
      var dur = 10 + Math.random() * 10;
      // Empiezan "ya en marcha": un inicio negativo reparte los haces en puntos distintos de su recorrido,
      // así se ven desde el primer instante en lugar de esperar unos segundos.
      var inicio = (-Math.random() * dur).toFixed(2) + "s";
      var anim = function (attr, hasta) {
        el("animate", { attributeName: attr, values: "0%;" + hasta, keyTimes: "0;1", calcMode: "spline", keySplines: "0.42 0 0.58 1", dur: dur.toFixed(2) + "s", begin: inicio, repeatCount: "indefinite" }, g);
      };
      anim("x1", "100%"); anim("x2", "95%"); anim("y1", "100%"); anim("y2", (93 + Math.random() * 8).toFixed(1) + "%");
      var s0 = el("stop", { "stop-opacity": "0" }, g), s1 = el("stop", {}, g), s2 = el("stop", { offset: "0.325" }, g), s3 = el("stop", { offset: "1", "stop-opacity": "0" }, g);
      s0.style.stopColor = s1.style.stopColor = c.a; s2.style.stopColor = s3.style.stopColor = c.b;
      refs.a.push(s0, s1); refs.b.push(s2, s3);
      refs.rayos.push(el("path", { d: curva(n), stroke: "url(#ofi-rayo-" + n + ")", "stroke-opacity": c.op, "stroke-width": "0.5" }, svg));
    }
    rayos = host; rayosSvg = svg;
    document.body.insertBefore(host, document.body.firstChild);
    syncRayos();
    if (animar) { void host.offsetWidth; host.style.opacity = "1"; }
  }
  // Cambio de tema: los mismos haces siguen su recorrido; solo se transforman los colores (ver ofi-tema.css).
  function recolorRayos() {
    if (!refs) return;
    var c = coloresRayos();
    refs.a.forEach(function (s) { s.style.stopColor = c.a; });
    refs.b.forEach(function (s) { s.style.stopColor = c.b; });
    refs.base.forEach(function (s) { s.style.stopColor = c.base; });
    refs.rayos.forEach(function (p) { p.setAttribute("stroke-opacity", c.op); });
  }
  function ocultarRayos(animar) {
    if (!rayos) return;
    var host = rayos; rayos = null; rayosSvg = null; refs = null;
    if (!animar) { host.remove(); return; }
    host.style.opacity = "0";
    setTimeout(function () { host.remove(); }, FUNDIDO + 80);
  }
  function syncRayos() {
    if (!rayosSvg) return;
    if (motionOn() && !document.hidden) rayosSvg.unpauseAnimations(); else rayosSvg.pauseAnimations();
  }
  function sync() { if (modo === "viento") syncViento(); else if (modo === "nieve") syncNieve(); else syncRayos(); }

  function aplicar(animar) {
    root.setAttribute("data-fondo", modo);
    if (modo === "viento") { ocultarRayos(animar); ocultarNieve(animar); mostrarViento(animar); }
    else if (modo === "nieve") { ocultarRayos(animar); ocultarViento(animar); mostrarNieve(animar); }
    else { ocultarViento(animar); ocultarNieve(animar); if (!rayos) montarRayos(animar); }
    marcarSelector();
  }


  /* ---------- Fondo "Nieve navideña": copos que caen despacio (canvas 2D) ---------- */
  var nv = document.createElement("canvas");
  nv.id = "ofi-fondo-nieve"; nv.setAttribute("aria-hidden", "true");
  nv.style.transition = "opacity " + FUNDIDO + "ms ease";
  var nx = nv.getContext("2d");
  var nW = 0, nH = 0, nDpr = 1, copos = [], lucero = [], nRaf = 0, nTimer = 0, nUlt = 0;

  function sembrarNieve() {
    copos = []; lucero = [];
    var n = Math.round(Math.min(95, Math.max(36, nW / 15)));
    for (var i = 0; i < n; i++) {
      var q = Math.random(); // la mayoría son chicos y lejanos; pocos grandes y cercanos
      var r = 0.9 + q * q * 3.6;
      copos.push({ x: Math.random() * nW, y: Math.random() * nH, r: r, v: 0.22 + r * 0.17, ph: Math.random() * 6.28, s: 0.35 + Math.random() * 0.8, a: 0.5 + Math.random() * 0.42, rot: Math.random() * 6.28, w: (Math.random() - 0.5) * 0.012 });
    }
    for (var k = 0; k < 70; k++) lucero.push({ x: Math.random() * nW, y: Math.random() * nH * 0.7, r: Math.random() * 1.2 + 0.2, ph: Math.random() * 6.28, s: 0.4 + Math.random() * 1.4 });
  }
  function medirNieve() {
    nDpr = Math.min(2, window.devicePixelRatio || 1); nW = window.innerWidth; nH = window.innerHeight;
    nv.width = nW * nDpr; nv.height = nH * nDpr; nx.setTransform(nDpr, 0, 0, nDpr, 0, 0); sembrarNieve();
  }
  function cristal(c, x, y, r, rot) {
    // Copo de seis puntas: tres rayos cruzados con una ramita en cada punta.
    var l = r * 2.3;
    c.beginPath();
    for (var i = 0; i < 6; i++) {
      var a = rot + i * Math.PI / 3, ca = Math.cos(a), sa = Math.sin(a);
      c.moveTo(x, y); c.lineTo(x + ca * l, y + sa * l);
      var bx = x + ca * l * 0.62, by = y + sa * l * 0.62, b = l * 0.28;
      c.moveTo(bx, by); c.lineTo(bx + Math.cos(a + 0.8) * b, by + Math.sin(a + 0.8) * b);
      c.moveTo(bx, by); c.lineTo(bx + Math.cos(a - 0.8) * b, by + Math.sin(a - 0.8) * b);
    }
    c.stroke();
  }
  function dibujarNieve(t, dt) {
    nx.clearRect(0, 0, nW, nH);
    var oscuro = root.getAttribute("data-theme") !== "light";
    var col = oscuro ? "232,243,255" : "70,125,170";
    if (oscuro) lucero.forEach(function (s) {
      var a = 0.2 + 0.5 * (0.5 + 0.5 * Math.sin(t / 900 * s.s + s.ph));
      nx.fillStyle = "rgba(235,242,255," + a.toFixed(3) + ")"; nx.beginPath(); nx.arc(s.x, s.y, s.r, 0, 6.283); nx.fill();
    });
    var anda = motionOn() && dt > 0;
    copos.forEach(function (f) {
      var a = f.a * (oscuro ? 1 : 0.85);
      if (f.r < 2.1) {
        nx.fillStyle = "rgba(" + col + "," + a.toFixed(3) + ")"; nx.beginPath(); nx.arc(f.x, f.y, f.r, 0, 6.283); nx.fill();
      } else {
        nx.strokeStyle = "rgba(" + col + "," + a.toFixed(3) + ")"; nx.lineWidth = f.r > 3 ? 1.1 : 0.85; nx.lineCap = "round";
        cristal(nx, f.x, f.y, f.r, f.rot);
      }
      if (anda) {
        f.y += f.v * dt; f.x += Math.sin(t / 1000 * f.s + f.ph) * 0.35 * dt; f.rot += f.w * dt;
        if (f.y - 10 > nH) { f.y = -10; f.x = Math.random() * nW; }
        if (f.x < -12) f.x = nW + 10; else if (f.x > nW + 12) f.x = -10;
      }
    });
  }
  function bucleNieve(t) {
    var dt = nUlt ? Math.min(3, (t - nUlt) / 16.7) : 1; nUlt = t;
    dibujarNieve(t, dt); nRaf = requestAnimationFrame(bucleNieve);
  }
  function syncNieve() {
    cancelAnimationFrame(nRaf); nUlt = 0;
    if (document.hidden || !nv.parentNode) return;
    if (motionOn()) nRaf = requestAnimationFrame(bucleNieve); else dibujarNieve(0, 0);
  }
  function mostrarNieve(animar) {
    clearTimeout(nTimer);
    if (!nv.parentNode) {
      nv.style.opacity = animar ? "0" : "1";
      document.body.insertBefore(nv, document.body.firstChild);
    }
    medirNieve(); syncNieve();
    if (animar) { void nv.offsetWidth; nv.style.opacity = "1"; } else nv.style.opacity = "1";
  }
  function ocultarNieve(animar) {
    cancelAnimationFrame(nRaf);
    if (!nv.parentNode) return;
    if (!animar) { nv.parentNode.removeChild(nv); return; }
    nv.style.opacity = "0";
    clearTimeout(nTimer);
    nTimer = setTimeout(function () { if (nv.parentNode) nv.parentNode.removeChild(nv); }, FUNDIDO + 80);
  }

  /* ---------- Arbolito navideño del encabezado (se ve solo con el fondo de nieve) ---------- */
  var ARBOL = '<svg viewBox="0 0 60 78" width="46" height="60" focusable="false"><defs><linearGradient id="ofi-arbol-v" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#46c978"/><stop offset="1" stop-color="#1a7544"/></linearGradient></defs>' +
    '<rect x="26" y="64" width="8" height="10" rx="1.5" fill="#8a5632"/>' +
    '<path d="M30 12L43 34H37L49 50H42L56 66H4L18 50H11L23 34H17Z" fill="url(#ofi-arbol-v)" stroke="#145c35" stroke-width=".8" stroke-linejoin="round"/>' +
    '<path d="M30 12L35.5 21Q33 19.4 30 22Q27 19.4 24.5 21Z" fill="#fff"/>' +
    '<ellipse cx="42" cy="34.6" rx="4.4" ry="1.7" fill="#fff"/><ellipse cx="18" cy="34.6" rx="4.4" ry="1.7" fill="#fff"/>' +
    '<ellipse cx="48" cy="50.6" rx="4.6" ry="1.8" fill="#fff"/><ellipse cx="12" cy="50.6" rx="4.6" ry="1.8" fill="#fff"/>' +
    '<ellipse cx="53" cy="66.6" rx="4.4" ry="1.7" fill="#fff"/><ellipse cx="7" cy="66.6" rx="4.4" ry="1.7" fill="#fff"/>' +
    '<path d="M21 36Q30 41 39 35M15 53Q30 60 45 52" fill="none" stroke="#ffd54a" stroke-width="1" stroke-dasharray="2 2.4" stroke-linecap="round"/>' +
    '<circle class="ofi-luz" cx="24" cy="39" r="1.9" fill="#ff5d5d"/><circle class="ofi-luz" cx="35" cy="38" r="1.9" fill="#ffd54a"/>' +
    '<circle class="ofi-luz" cx="30" cy="27" r="1.8" fill="#5dc8ff"/><circle class="ofi-luz" cx="19" cy="56" r="2" fill="#ff8fd1"/>' +
    '<circle class="ofi-luz" cx="31" cy="57" r="2" fill="#ff5d5d"/><circle class="ofi-luz" cx="42" cy="55" r="2" fill="#ffd54a"/>' +
    '<circle class="ofi-luz" cx="12" cy="63" r="1.8" fill="#5dc8ff"/><circle class="ofi-luz" cx="48" cy="63" r="1.8" fill="#ff8fd1"/>' +
    '<path class="ofi-estrella" d="M30 1.5l2.3 4.8 5.2.7-3.8 3.6 1 5.2L30 13.3l-4.7 2.5 1-5.2-3.8-3.6 5.2-.7z" fill="#ffd54a" stroke="#e0a800" stroke-width=".5" stroke-linejoin="round"/></svg>';
  function armarArbol() {
    var fila = document.querySelector(".oh-header .oh-header__row");
    if (!fila || fila.querySelector(".ofi-arbol")) return;
    var a = document.createElement("span");
    a.className = "ofi-arbol"; a.setAttribute("aria-hidden", "true"); a.innerHTML = ARBOL;
    var nav = fila.querySelector(".oh-nav");
    if (nav) fila.insertBefore(a, nav); else fila.appendChild(a);
  }

  /* ---------- Selector de fondos (botón del encabezado + menú) ---------- */
  var menus = [];
  function marcarSelector() {
    menus.forEach(function (m) {
      m.items.forEach(function (it) {
        var activo = it.dataset.fondo === modo;
        it.setAttribute("aria-checked", String(activo));
        it.classList.toggle("is-on", activo);
      });
    });
  }
  function cerrarMenus(devolverFoco) {
    menus.forEach(function (m) {
      if (m.menu.hidden) return;
      m.menu.hidden = true; m.btn.setAttribute("aria-expanded", "false");
      if (devolverFoco) m.btn.focus();
    });
  }
  function elegir(id) {
    cerrarMenus(true);
    if (id === modo) return;
    modo = id;
    try { localStorage.setItem(KEY_FONDO, id); } catch (e) { /* ignorar */ }
    aplicar(true);
  }
  function crearSelector(antesDe) {
    var caja = document.createElement("span");
    caja.className = "oh-fondo";
    var btn = document.createElement("button");
    btn.type = "button"; btn.className = "oh-fondo__btn";
    btn.setAttribute("aria-haspopup", "menu"); btn.setAttribute("aria-expanded", "false");
    btn.setAttribute("aria-label", "Elegir fondo"); btn.setAttribute("title", "Elegir fondo");
    btn.innerHTML = '<i data-icon="palette"></i>';
    var menu = document.createElement("div");
    menu.className = "oh-fondo__menu"; menu.setAttribute("role", "menu"); menu.setAttribute("aria-label", "Fondo de la página"); menu.hidden = true;
    var items = FONDOS.map(function (f) {
      var it = document.createElement("button");
      it.type = "button"; it.className = "oh-fondo__op"; it.setAttribute("role", "menuitemradio");
      it.dataset.fondo = f.id;
      it.innerHTML = '<span class="oh-fondo__nom"></span><span class="oh-fondo__det"></span>';
      it.children[0].textContent = f.etiqueta; it.children[1].textContent = f.detalle;
      it.addEventListener("click", function () { elegir(f.id); });
      menu.appendChild(it);
      return it;
    });
    caja.appendChild(btn); caja.appendChild(menu);
    antesDe.parentNode.insertBefore(caja, antesDe);
    menus.push({ btn: btn, menu: menu, items: items });
    btn.addEventListener("click", function (e) {
      e.stopPropagation();
      var abrir = menu.hidden;
      cerrarMenus(false);
      if (abrir) {
        menu.hidden = false; btn.setAttribute("aria-expanded", "true");
        var activo = items.filter(function (i) { return i.dataset.fondo === modo; })[0] || items[0];
        activo.focus();
      }
    });
    menu.addEventListener("keydown", function (e) {
      var i = items.indexOf(document.activeElement);
      if (e.key === "ArrowDown") { e.preventDefault(); items[(i + 1) % items.length].focus(); }
      else if (e.key === "ArrowUp") { e.preventDefault(); items[(i - 1 + items.length) % items.length].focus(); }
    });
  }
  document.addEventListener("click", function (e) {
    if (!e.target.closest || !e.target.closest(".oh-fondo")) cerrarMenus(false);
  });
  document.addEventListener("keydown", function (e) { if (e.key === "Escape") cerrarMenus(true); });

  function init() {
    document.querySelectorAll("[data-motion-toggle]").forEach(crearSelector);
    armarArbol();
    marcarSelector();
    aplicar(false);
    syncButtons();
  }
  window.addEventListener("resize", function () {
    if (modo === "viento") { size(); syncViento(); }
    else if (modo === "nieve") { medirNieve(); syncNieve(); }
  });
  document.addEventListener("visibilitychange", sync);
  new MutationObserver(function () {
    if (modo === "viento") { if (!motionOn()) draw(0); }
    else if (modo === "nieve") { if (!motionOn()) dibujarNieve(0, 0); }
    else recolorRayos();
  }).observe(root, { attributes: true, attributeFilter: ["data-theme"] });
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", init, { once: true }); else init();
  window.OfiMovimiento = { activo: motionOn };
})();
