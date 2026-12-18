/*
 * Ofi, la asistente de OficIA: un faro con cara. Es un dibujo SVG animado con CSS (sin librerías ni archivos externos).
 * Estados: "espera" (respira y parpadea), "pensando" (el haz gira y los puntos orbitan), "contenta" (ojos felices, rebota)
 * y "aviso" (el haz titila; se usa cuando su sistema no puede procesar todo).
 * Uso:  OfiUI.mascota("pensando", "ofi--xl")  →  texto <svg>     |   OfiUI.estado(contenedor, "contenta")
 */
(function () {
  "use strict";
  function mascota(estado, clase) {
    return '<svg class="ofi ' + (clase || "") + '" data-estado="' + (estado || "espera") + '" viewBox="0 0 80 80" role="img" aria-label="Ofi">' +
      '<g class="ofi-haz"><path class="ofi-haz-i" d="M40 23 L-8 8 L-8 38Z"/><path class="ofi-haz-d" d="M40 23 L88 8 L88 38Z"/></g>' +
      '<g class="ofi-orbita"><circle class="ofi-punto p1" cx="40" cy="6" r="2.6"/><circle class="ofi-punto p2" cx="40" cy="6" r="2.1"/><circle class="ofi-punto p3" cx="40" cy="6" r="1.7"/></g>' +
      '<g class="ofi-cuerpo">' +
        '<path class="ofi-torre" d="M28 73 L33.5 30 H46.5 L52 73Z"/>' +
        '<path class="ofi-franja" d="M30.6 57 L32 46 H48 L49.4 57Z"/>' +
        '<rect class="ofi-linterna" x="30" y="15" width="20" height="16" rx="6"/>' +
        '<g class="ofi-ojos"><ellipse class="ojo" cx="35.8" cy="22.6" rx="2.1" ry="2.8"/><ellipse class="ojo" cx="44.2" cy="22.6" rx="2.1" ry="2.8"/>' +
          '<path class="ojo-f" d="M33.4 23.8 q2.4-3.6 4.8 0"/><path class="ojo-f" d="M41.8 23.8 q2.4-3.6 4.8 0"/></g>' +
        '<path class="ofi-boca" d="M37.2 27.4 q2.8 2.2 5.6 0"/>' +
        '<path class="ofi-techo" d="M29 15 L40 5 L51 15Z"/>' +
        '<rect class="ofi-base" x="22" y="72" width="36" height="5" rx="2.5"/>' +
      '</g></svg>';
  }
  function estado(contenedor, nuevo) {
    var el = typeof contenedor === "string" ? document.querySelector(contenedor) : contenedor;
    if (!el) return;
    var svg = el.matches && el.matches("svg.ofi") ? el : el.querySelector("svg.ofi");
    if (svg) svg.setAttribute("data-estado", nuevo);
  }
  window.OfiUI = { mascota: mascota, estado: estado };
})();
