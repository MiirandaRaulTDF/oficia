(function () {
  const STORAGE_KEY = "oficia-theme";
  const THEME_LIGHT = "light";
  const THEME_DARK = "dark";

  function getStoredTheme() {
    try {
      const value = localStorage.getItem(STORAGE_KEY);
      if (value === THEME_LIGHT || value === THEME_DARK) {
        return value;
      }
    } catch {
      // ignore storage failures
    }
    return THEME_DARK;
  }

  function setTheme(theme) {
    const resolved = theme === THEME_LIGHT ? THEME_LIGHT : THEME_DARK;
    document.documentElement.setAttribute("data-theme", resolved);
    try {
      localStorage.setItem(STORAGE_KEY, resolved);
    } catch {
      // ignore storage failures
    }
    syncToggleButtons(resolved);
  }

  function syncToggleButtons(theme) {
    const isDark = theme !== THEME_LIGHT;
    document.querySelectorAll("[data-theme-toggle]").forEach((button) => {
      button.setAttribute("aria-pressed", String(!isDark));
      button.dataset.theme = theme;
      const label = button.querySelector("[data-theme-label]");
      const accion = isDark ? "Cambiar a modo claro" : "Cambiar a modo oscuro";
      if (label) {
        label.textContent = isDark ? "Modo claro" : "Modo oscuro";
      }
      // El botón de la portada es sólo un ícono: el texto queda para lectores de pantalla y como ayuda.
      button.setAttribute("aria-label", accion);
      button.setAttribute("title", accion);
    });
  }

  // Estilo de la página: "normal" (Viento) o "juvenil" (Cuaderno). Se recuerda en este navegador.
  const ESTILO_KEY = "oficia-estilo";

  function getStoredEstilo() {
    try {
      return sessionStorage.getItem(ESTILO_KEY) === "juvenil" ? "juvenil" : "normal";
    } catch {
      return "normal";
    }
  }

  // Los dos públicos del sitio. Para renombrarlos, cambiar estos textos y los de data-estilo-opt en los HTML.
  const PUBLICOS = {
    normal: "Orientación laboral: para quienes ya terminaron el secundario",
    juvenil: "Orientación vocacional: test para estudiantes del secundario",
  };

  function syncEstiloButtons(estilo) {
    document.querySelectorAll("[data-estilo-opt]").forEach((opcion) => {
      const esta = opcion.getAttribute("data-estilo-opt") === estilo;
      opcion.setAttribute("aria-pressed", String(esta));
      const texto = PUBLICOS[opcion.getAttribute("data-estilo-opt")] || "";
      opcion.setAttribute("aria-label", texto);
      opcion.setAttribute("title", texto);
    });
  }

  // Al entrar a Secundaria la página pasa sola al fondo claro (hoja de cuaderno); al volver, recupera el tema que tenía.
  const TEMA_PREVIO_KEY = "oficia-theme-previo";

  function setEstilo(estilo, opciones) {
    const resuelto = estilo === "juvenil" ? "juvenil" : "normal";
    const anterior = document.documentElement.getAttribute("data-estilo");
    document.documentElement.setAttribute("data-estilo", resuelto);
    try {
      sessionStorage.setItem(ESTILO_KEY, resuelto);
    } catch {
      // ignore storage failures
    }
    if (opciones && opciones.ajustarTema && anterior !== resuelto) {
      const actual = document.documentElement.getAttribute("data-theme") === THEME_LIGHT ? THEME_LIGHT : THEME_DARK;
      if (resuelto === "juvenil") {
        try { localStorage.setItem(TEMA_PREVIO_KEY, actual); } catch { /* ignore */ }
        setTheme(THEME_LIGHT);
      } else {
        let previo = THEME_DARK;
        try { previo = localStorage.getItem(TEMA_PREVIO_KEY) === THEME_LIGHT ? THEME_LIGHT : THEME_DARK; } catch { /* ignore */ }
        setTheme(previo);
        try { localStorage.removeItem(TEMA_PREVIO_KEY); } catch { /* ignore */ }
      }
    }
    syncEstiloButtons(resuelto);
    document.dispatchEvent(new CustomEvent("estilochange", { detail: resuelto }));
  }

  // Cambio de público, con calma y en tres tiempos:
  //  1) los componentes de la página se van flotando (primero los más cercanos al botón) y se desvanecen;
  //  2) un velo con el fondo del diseño nuevo los tapa suavemente y, ya cubierto, se cambia el diseño;
  //  3) el velo se disuelve y los componentes nuevos aparecen subiendo despacio, de arriba hacia abajo.
  const SALTAN = ".oh-brand, .oh-nav > *, .oh-hero__kicker, .oh-hero h1, .oh-hero__lead, .oh-hero__list li, .oh-hero__more, .oh-hero__aviso, " +
    ".chat, .tj, .oh-footer .oh-container > *, main h1, main .account-card, main .ac-card, main .panel, main .gd-card, main .gu__sec, main .gu__hero, main .lg__indice";
  const T = { sale: 640, velo: 520, veloEn: 190, entra: 640, disuelve: 600 };
  let animando = false;

  function visibles() {
    const H = window.innerHeight;
    return Array.from(document.querySelectorAll(SALTAN)).filter((el) => {
      const r = el.getBoundingClientRect();
      return r.width > 4 && r.height > 4 && r.bottom > 0 && r.top < H;
    });
  }

  function claseDelVelo(siguiente) {
    if (siguiente === "juvenil") return "oh-vela--juvenil";
    let previo = THEME_DARK;
    try { previo = localStorage.getItem(TEMA_PREVIO_KEY) === THEME_LIGHT ? THEME_LIGHT : THEME_DARK; } catch { /* ignore */ }
    return previo === THEME_LIGHT ? "oh-vela--claro" : "oh-vela--oscuro";
  }

  function animarCambio(siguiente, alTerminarMedio, origenEl) {
    const W = window.innerWidth, H = window.innerHeight;
    let ox = W - 90, oy = 40;
    if (origenEl) {
      const r = origenEl.getBoundingClientRect();
      ox = r.left + r.width / 2; oy = r.top + r.height / 2;
    }
    const velo = document.createElement("div");
    velo.className = "oh-vela " + claseDelVelo(siguiente);
    velo.setAttribute("aria-hidden", "true");
    document.body.appendChild(velo);

    // 1) Se van: se alejan un poquito del botón, hacia arriba y con un giro mínimo.
    const salen = visibles();
    const maxD = Math.max(1, Math.hypot(Math.max(ox, W - ox), Math.max(oy, H - oy)));
    const idas = salen.map((el, k) => {
      const r = el.getBoundingClientRect();
      const cx = r.left + r.width / 2, cy = r.top + r.height / 2;
      const d = Math.hypot(cx - ox, cy - oy);
      const nx = d ? (cx - ox) / d : 0;
      const dx = nx * (14 + 20 * (d / maxD)) + (k % 2 ? 6 : -6);
      return el.animate(
        [{ opacity: 1, transform: "translate(0,0) rotate(0deg)" },
         { opacity: 0, transform: "translate(" + dx.toFixed(1) + "px,-" + (26 + (k % 4) * 8) + "px) rotate(" + ((k % 2 ? 1 : -1) * 1.6) + "deg)" }],
        { duration: T.sale, delay: Math.round((d / maxD) * 240), easing: "cubic-bezier(.4,0,.6,1)", fill: "forwards" });
    });
    velo.animate([{ opacity: 0 }, { opacity: 1 }],
      { duration: T.velo, delay: T.veloEn, easing: "ease-in-out", fill: "forwards" });

    // 2) Con todo tapado se cambia el diseño y empieza la entrada.
    setTimeout(() => {
      alTerminarMedio();
      idas.forEach((a) => a.cancel());
      velo.getAnimations().forEach((a) => a.cancel());
      velo.style.opacity = "1";
      velo.animate([{ opacity: 1 }, { opacity: 0 }], { duration: T.disuelve, easing: "ease-in-out", fill: "forwards" });
      visibles().forEach((el) => {
        const r = el.getBoundingClientRect();
        const arriba = Math.min(1, Math.max(0, (r.top + r.height / 2) / H));
        el.animate(
          [{ opacity: 0, transform: "translateY(26px) scale(.985)" }, { opacity: 1, transform: "translateY(0) scale(1)" }],
          { duration: T.entra, delay: 90 + Math.round(arriba * 220), easing: "cubic-bezier(.2,.8,.25,1)", fill: "backwards" });
      });
      setTimeout(() => { velo.remove(); animando = false; }, T.disuelve + 40);
    }, T.veloEn + T.velo + 40);
  }

  function cambiarA(siguiente, origenEl) {
    const actual = document.documentElement.getAttribute("data-estilo") === "juvenil" ? "juvenil" : "normal";
    if (siguiente === actual || animando) return;
    // Cuenta, práctica y administración son del modo laboral: no existen con el diseño vocacional.
    // Desde ahí, "Vocacional" lleva al inicio vocacional (con el tema claro que usa ese modo) en vez de repintar la página.
    if (siguiente === "juvenil" && document.body && document.body.hasAttribute("data-solo-laboral")) {
      try {
        localStorage.setItem(TEMA_PREVIO_KEY, document.documentElement.getAttribute("data-theme") === THEME_LIGHT ? THEME_LIGHT : THEME_DARK);
        localStorage.setItem(STORAGE_KEY, THEME_LIGHT);
        sessionStorage.setItem(ESTILO_KEY, "juvenil");
      } catch { /* ignore storage failures */ }
      window.location.href = "index.html";
      return;
    }
    const sinMovimiento = document.documentElement.getAttribute("data-motion") === "off" ||
      window.matchMedia("(prefers-reduced-motion: reduce)").matches ||
      typeof Element.prototype.animate !== "function";
    if (sinMovimiento) {
      setEstilo(siguiente, { ajustarTema: true });
      return;
    }
    animando = true;
    try {
      animarCambio(siguiente, () => setEstilo(siguiente, { ajustarTema: true }), origenEl);
    } catch (e) {
      document.querySelectorAll(".oh-vela").forEach((n) => n.remove());
      setEstilo(siguiente, { ajustarTema: true });
      animando = false;
    }
  }

  function initEstilo() {
    setEstilo(document.documentElement.getAttribute("data-estilo") || getStoredEstilo());
    // Atajos dentro de la página (por ejemplo «Probá el test vocacional para Secundaria») usan el mismo cambio animado.
    document.querySelectorAll("[data-estilo-ir]").forEach((atajo) => {
      atajo.addEventListener("click", () => cambiarA(atajo.getAttribute("data-estilo-ir") || "juvenil", atajo));
    });
    document.querySelectorAll("[data-estilo-opt]").forEach((opcion) => {
      opcion.addEventListener("click", () => cambiarA(opcion.getAttribute("data-estilo-opt"), opcion));
    });
  }

  // Claro <-> oscuro con un fundido corto. Sólo se animan los colores (CSS), así que las animaciones de la página
  // (fondo, nieve, rayos, mascota) siguen andando sin frenarse. Sin movimiento (pausado o reducido) cambia directo.
  const FADE_MS = 320;
  let fadeTimer = 0;
  function cambiarTema(siguiente) {
    const raiz = document.documentElement;
    const sinMovimiento = raiz.getAttribute("data-motion") === "off" ||
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (!sinMovimiento) {
      raiz.classList.add("oh-fade-colores");
      clearTimeout(fadeTimer);
      fadeTimer = setTimeout(() => raiz.classList.remove("oh-fade-colores"), FADE_MS + 60);
    }
    setTheme(siguiente);
  }

  function init() {
    // Visita nueva que quedó en Secundaria la vez anterior: se recupera el tema que tenía antes.
    try {
      const previo = localStorage.getItem(TEMA_PREVIO_KEY);
      if (previo && sessionStorage.getItem(ESTILO_KEY) !== "juvenil") {
        localStorage.setItem(STORAGE_KEY, previo === THEME_LIGHT ? THEME_LIGHT : THEME_DARK);
        localStorage.removeItem(TEMA_PREVIO_KEY);
      }
    } catch { /* ignore */ }
    initEstilo();
    setTheme(document.documentElement.getAttribute("data-theme") || getStoredTheme());

    document.querySelectorAll("[data-theme-toggle]").forEach((button) => {
      button.addEventListener("click", () => {
        const current = document.documentElement.getAttribute("data-theme") || THEME_DARK;
        cambiarTema(current === THEME_LIGHT ? THEME_DARK : THEME_LIGHT);
      });
    });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init, { once: true });
  } else {
    init();
  }

  window.OficIATheme = {
    getStoredTheme,
    setTheme,
    getStoredEstilo,
    setEstilo,
  };
})();
