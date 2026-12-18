/* Visor del CV: muestra el archivo que subió la persona (PDF o Word) con su diseño original, y dibuja encima los
   resaltados (lo que suma, lo que conviene mejorar y lo que se puede sacar). Todo ocurre en el navegador: el archivo
   no se envía ni se guarda y se descarta al cerrar el visor. Los textos se insertan siempre con textContent. */
(function () {
  "use strict";
  var ROTULO = { fuerte: "Suma", mejorar: "Mejorar", sacar: "Sacar" };
  var AYUDA = {
    fuerte: "Verbos de acción, logros con números y palabras del rubro",
    mejorar: "Frases genéricas o poco concretas",
    sacar: "Datos personales que podés quitar"
  };
  var MAXIMO_PAGINAS = 5;

  var dialogo = null, doc = null, lado = null, barraLeyenda = null;
  var estado = null; // { opciones, pdf, ubicadas, redibujo }

  function crear(etiqueta, clase, texto) {
    var n = document.createElement(etiqueta);
    if (clase) n.className = clase;
    if (texto !== undefined && texto !== null) n.textContent = texto;
    return n;
  }
  function vaciar(n) { while (n.firstChild) n.removeChild(n.firstChild); }
  function icono(nombre) { var i = document.createElement("i"); i.setAttribute("data-icon", nombre); return i; }
  function plegar(c) { return c.normalize("NFD").charAt(0).toLowerCase(); }

  function construir() {
    dialogo = crear("dialog", "pr__visor");
    dialogo.setAttribute("aria-labelledby", "visor-titulo");
    var barra = crear("div", "pr__visor-barra");
    barra.appendChild(crear("h2", null, "Tu CV, marcado"));
    barra.firstChild.id = "visor-titulo";
    barraLeyenda = crear("ul", "pr__leyenda");
    barra.appendChild(barraLeyenda);
    var cerrar = crear("button", "oh-btn oh-btn--ghost pr__visor-cerrar");
    cerrar.type = "button";
    cerrar.appendChild(icono("x"));
    cerrar.appendChild(crear("span", null, "Cerrar"));
    cerrar.addEventListener("click", function () { dialogo.close(); });
    barra.appendChild(cerrar);
    var cuerpo = crear("div", "pr__visor-cuerpo");
    doc = crear("div", "pr__visor-doc");
    doc.tabIndex = 0;
    doc.setAttribute("role", "region");
    doc.setAttribute("aria-label", "Tu CV con las marcas");
    lado = crear("aside", "pr__visor-lado");
    lado.setAttribute("aria-label", "Recomendaciones");
    cuerpo.appendChild(doc);
    cuerpo.appendChild(lado);
    dialogo.appendChild(barra);
    dialogo.appendChild(cuerpo);
    dialogo.addEventListener("close", limpiarTodo);
    dialogo.addEventListener("click", function (ev) { if (ev.target === dialogo) dialogo.close(); });
    document.body.appendChild(dialogo);
    if (window.OficIAIcons && OficIAIcons.completar) OficIAIcons.completar(dialogo);
    if (typeof ResizeObserver === "function") {
      var temporizador = null, anchoPrevio = 0;
      new ResizeObserver(function () {
        if (!estado || !dialogo.open) return;
        var ancho = doc.clientWidth;
        if (Math.abs(ancho - anchoPrevio) < 30) return;
        anchoPrevio = ancho;
        clearTimeout(temporizador);
        temporizador = setTimeout(function () { if (estado) dibujar(); }, 280);
      }).observe(doc);
    }
  }

  function limpiarTodo() {
    if (estado && estado.pdf) { try { estado.pdf.destroy(); } catch (e) { /* ya liberado */ } }
    var alCerrar = estado && estado.opciones.alCerrar;
    estado = null;
    vaciar(doc); vaciar(lado); vaciar(barraLeyenda);
    if (alCerrar) alCerrar();
  }

  /* ---------- Dibujar el documento ---------- */
  function capaDe(contenedor) {
    var capa = crear("div", "pr__capa");
    capa.setAttribute("aria-hidden", "true");
    contenedor.appendChild(capa);
    return capa;
  }

  function dibujarTexto() {
    var papel = crear("div", "pr__papel");
    papel.setAttribute("data-capa", "");
    papel.appendChild(document.createTextNode(estado.opciones.texto || ""));
    doc.appendChild(papel);
    capaDe(papel);
    return Promise.resolve();
  }

  function dibujarPdf() {
    var libs = window.OficIALibs;
    return libs.cargar("pdf", "vendor/pdf.min.js?v=1").then(function () {
      var pdfjs = window.pdfjsLib;
      pdfjs.GlobalWorkerOptions.workerSrc = "vendor/pdf.worker.min.js?v=1";
      if (estado.pdf) return estado.pdf;
      return pdfjs.getDocument({ data: new Uint8Array(estado.opciones.buffer.slice(0)), isEvalSupported: false, enableXfa: false }).promise
        .then(function (pdf) { estado.pdf = pdf; return pdf; });
    }).then(function (pdf) {
      var pdfjs = window.pdfjsLib;
      var anchoCss = Math.max(280, Math.min(900, doc.clientWidth - 36));
      var dpr = window.devicePixelRatio || 1;
      var paginas = Math.min(pdf.numPages, MAXIMO_PAGINAS);
      var cadena = Promise.resolve();
      for (var n = 1; n <= paginas; n++) {
        (function (numero) {
          cadena = cadena.then(function () { return pdf.getPage(numero); }).then(function (pagina) {
            var base = pagina.getViewport({ scale: 1 });
            var escala = anchoCss / base.width;
            var vista = pagina.getViewport({ scale: escala });
            var hoja = crear("div", "pr__pagina");
            hoja.setAttribute("data-capa", "");
            hoja.style.width = vista.width + "px";
            hoja.style.height = vista.height + "px";
            var lienzo = document.createElement("canvas");
            lienzo.width = Math.floor(vista.width * dpr);
            lienzo.height = Math.floor(vista.height * dpr);
            lienzo.style.width = vista.width + "px";
            lienzo.style.height = vista.height + "px";
            hoja.appendChild(lienzo);
            var capaTexto = crear("div", "pr__texto-capa");
            capaTexto.style.setProperty("--scale-factor", String(escala));
            hoja.appendChild(capaTexto);
            capaDe(hoja);
            doc.appendChild(hoja);
            var contexto = lienzo.getContext("2d");
            var dibujo = pagina.render({ canvasContext: contexto, viewport: vista, transform: dpr !== 1 ? [dpr, 0, 0, dpr, 0, 0] : null }).promise;
            var texto = pagina.getTextContent().then(function (contenido) {
              return pdfjs.renderTextLayer({ textContentSource: contenido, container: capaTexto, viewport: vista, textDivs: [] }).promise;
            });
            return Promise.all([dibujo, texto]);
          });
        })(n);
      }
      return cadena;
    });
  }

  function dibujarDocx() {
    var libs = window.OficIALibs;
    return libs.cargar("jszip", "vendor/jszip.min.js?v=1").then(function () {
      return libs.cargar("docx", "vendor/docx-preview.min.js?v=1");
    }).then(function () {
      var contenedor = crear("div", "pr__docx");
      contenedor.setAttribute("data-capa", "");
      doc.appendChild(contenedor);
      return window.docx.renderAsync(estado.opciones.buffer.slice(0), contenedor, null, {
        className: "docx", inWrapper: true, breakPages: true, renderHeaders: true, renderFooters: true, useBase64URL: true
      }).then(function () { capaDe(contenedor); });
    });
  }

  function dibujar() {
    var mio = estado;
    vaciar(doc);
    mio.ubicadas = {};
    var tarea = mio.opciones.tipo === "pdf" ? dibujarPdf() : mio.opciones.tipo === "docx" ? dibujarDocx() : dibujarTexto();
    return tarea.then(function () {
      if (estado !== mio) return;
      // Las fuentes del documento pueden tardar un instante en acomodarse; se espera un cuadro antes de medir.
      return new Promise(function (ok) { requestAnimationFrame(function () { requestAnimationFrame(ok); }); });
    }).then(function () {
      if (estado !== mio) return;
      resaltar(mio);
      actualizarLista(mio);
    }).catch(function (e) {
      if (estado !== mio) return;
      vaciar(doc);
      var msg = crear("p", "pr__error", "No pudimos mostrar el archivo original. Podés seguir con las recomendaciones de al lado.");
      msg.setAttribute("role", "alert");
      doc.appendChild(msg);
      if (window.console && console.warn) console.warn("Visor de CV:", e && e.message);
    });
  }

  /* ---------- Ubicar y resaltar los fragmentos ---------- */
  /** Junta todo el texto visible del documento sin espacios ni tildes, recordando de qué nodo y posición viene cada letra. */
  function indexar() {
    var letras = [], nodos = [], posiciones = [];
    var recorrido = document.createTreeWalker(doc, NodeFilter.SHOW_TEXT, {
      acceptNode: function (n) {
        var padre = n.parentElement;
        if (!padre || padre.closest(".pr__capa") || padre.closest("style")) return NodeFilter.FILTER_REJECT;
        return NodeFilter.FILTER_ACCEPT;
      }
    });
    var nodo;
    while ((nodo = recorrido.nextNode())) {
      var t = nodo.nodeValue;
      for (var i = 0; i < t.length; i++) {
        var c = t.charAt(i);
        if (/\s/.test(c)) continue;
        letras.push(plegar(c)); nodos.push(nodo); posiciones.push(i);
      }
    }
    return { cadena: letras.join(""), nodos: nodos, posiciones: posiciones };
  }
  function compactar(texto) {
    var s = "";
    for (var i = 0; i < texto.length; i++) { var c = texto.charAt(i); if (!/\s/.test(c)) s += plegar(c); }
    return s;
  }

  function resaltar(mio) {
    var idx = indexar();
    var marcas = (mio.opciones.marcas || []).slice().sort(function (a, b) { return a.desde - b.desde; });
    var texto = mio.opciones.texto || "";
    var cursor = 0;
    marcas.forEach(function (m, n) {
      var clave = compactar(texto.slice(m.desde, m.hasta));
      if (!clave) return;
      var i = idx.cadena.indexOf(clave, cursor);
      if (i < 0) i = idx.cadena.indexOf(clave);
      if (i < 0) return;
      cursor = i + clave.length;
      // Un rango por cada nodo de texto que toca el fragmento.
      var rangos = [], actual = null;
      for (var k = i; k < i + clave.length; k++) {
        if (!actual || actual.nodo !== idx.nodos[k]) { actual = { nodo: idx.nodos[k], desde: idx.posiciones[k], hasta: idx.posiciones[k] + 1 }; rangos.push(actual); }
        else actual.hasta = idx.posiciones[k] + 1;
      }
      var primero = null;
      rangos.forEach(function (r) {
        var rango = document.createRange();
        rango.setStart(r.nodo, r.desde); rango.setEnd(r.nodo, r.hasta);
        var hoja = r.nodo.parentElement.closest("[data-capa]");
        var capa = hoja && hoja.querySelector(":scope > .pr__capa");
        if (!capa) return;
        var caja = hoja.getBoundingClientRect();
        [].slice.call(rango.getClientRects()).forEach(function (c) {
          if (c.width < 1 || c.height < 1) return;
          var h = crear("div", "pr__h pr__h--" + m.tipo);
          h.style.left = (c.left - caja.left) + "px"; h.style.top = (c.top - caja.top) + "px";
          h.style.width = c.width + "px"; h.style.height = c.height + "px";
          h.title = (ROTULO[m.tipo] || "") + ": " + (m.motivo || "");
          h.setAttribute("data-n", String(n + 1));
          if (!primero) { primero = h; h.appendChild(crear("span", "pr__h-n", String(n + 1))); }
          capa.appendChild(h);
        });
      });
      if (primero) mio.ubicadas[n + 1] = primero;
    });
  }

  /* ---------- Barra, lista de marcas y recomendaciones ---------- */
  function actualizarLista(mio) {
    var marcas = (mio.opciones.marcas || []).slice().sort(function (a, b) { return a.desde - b.desde; });
    var texto = mio.opciones.texto || "";
    var viejo = lado.querySelector(".pr__lista-marcas");
    if (viejo) viejo.remove();
    if (!marcas.length) return;
    var caja = crear("details", "pr__lista-marcas pr__pista");
    caja.open = true;
    caja.appendChild(crear("summary", null, "Marcas en tu CV (" + marcas.length + ")"));
    var ol = crear("ol", "pr__detalle");
    marcas.forEach(function (m, n) {
      var li = crear("li");
      var destino = mio.ubicadas[n + 1];
      var frag = texto.slice(m.desde, m.hasta);
      var contenido = [crear("b", null, (ROTULO[m.tipo] || "") + ": "), document.createTextNode("“" + frag + "”. " + (m.motivo || ""))];
      if (destino) {
        var b = crear("button", "pr__ir");
        b.type = "button";
        contenido.forEach(function (c) { b.appendChild(c); });
        b.addEventListener("click", function () {
          destino.scrollIntoView({ block: "center", behavior: "smooth" });
          [].slice.call(doc.querySelectorAll('.pr__h[data-n="' + (n + 1) + '"]')).forEach(function (h) {
            h.classList.remove("pr__h--pulso"); void h.offsetWidth; h.classList.add("pr__h--pulso");
          });
        });
        li.appendChild(b);
      } else {
        contenido.forEach(function (c) { li.appendChild(c); });
        li.appendChild(crear("small", "pr__sin-ubicar", " (no pudimos ubicarlo en el documento)"));
      }
      ol.appendChild(li);
    });
    caja.appendChild(ol);
    lado.appendChild(caja);
  }

  function leyenda(marcas) {
    vaciar(barraLeyenda);
    var cuentas = { fuerte: 0, mejorar: 0, sacar: 0 };
    marcas.forEach(function (m) { if (cuentas[m.tipo] !== undefined) cuentas[m.tipo]++; });
    ["fuerte", "mejorar", "sacar"].forEach(function (t) {
      if (!cuentas[t]) return;
      var li = crear("li");
      var sw = crear("mark", "pr__m pr__m--" + t, ROTULO[t] + " (" + cuentas[t] + ")");
      sw.title = AYUDA[t];
      li.appendChild(sw);
      barraLeyenda.appendChild(li);
    });
  }

  /**
   * Abre el visor. opciones: { tipo: "pdf" | "docx" | "texto", buffer, nombre, texto, marcas, panel, alCerrar }.
   * "texto" y "marcas" son los que devolvió el análisis; "panel" es el bloque de recomendaciones ya armado.
   */
  function abrir(opciones) {
    if (!dialogo) construir();
    if (dialogo.open) dialogo.close();
    estado = { opciones: opciones, pdf: null, ubicadas: {} };
    vaciar(lado); vaciar(doc);
    if (opciones.panel) lado.appendChild(opciones.panel);
    leyenda(opciones.marcas || []);
    if (typeof dialogo.showModal === "function") dialogo.showModal(); else dialogo.setAttribute("open", "");
    doc.scrollTop = 0; lado.scrollTop = 0;
    return dibujar();
  }
  function cerrar() { if (dialogo && dialogo.open) dialogo.close(); }

  window.OficIAVisor = { abrir: abrir, cerrar: cerrar };
})();
