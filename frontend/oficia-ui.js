/*
 * OficIA · comportamiento visual de la portada y la guía.
 * No toca la lógica de evaluación (script.js): sólo agrega el asistente por pasos
 * del cuestionario, el botón de mostrar contraseña y pequeños detalles visuales.
 */
(function () {
  const reducirMovimiento = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  /* Fundido entre páginas: al tocar un enlace del sitio la página se desvanece y la siguiente aparece
     con el mismo efecto (el aparecer está en el CSS). No se aplica a otras webs, a pestañas nuevas,
     a descargas ni a quienes pidieron menos movimiento. */
  document.addEventListener("click", (evento) => {
    if (reducirMovimiento || evento.defaultPrevented || evento.button !== 0
        || evento.metaKey || evento.ctrlKey || evento.shiftKey || evento.altKey) return;
    const enlace = evento.target.closest && evento.target.closest("a[href]");
    if (!enlace || enlace.target === "_blank" || enlace.hasAttribute("download")) return;
    let destino;
    try { destino = new URL(enlace.href, location.href); } catch { return; }
    if (destino.protocol !== location.protocol || destino.host !== location.host) return;
    if (destino.pathname === location.pathname && destino.search === location.search) return;
    evento.preventDefault();
    document.body.classList.add("oh-saliendo");
    setTimeout(() => { location.href = destino.href; }, 240);
  });
  // Al volver con "Atrás" el navegador puede mostrar la página tal como quedó: se la vuelve a mostrar.
  window.addEventListener("pageshow", (evento) => {
    if (evento.persisted) document.body.classList.remove("oh-saliendo");
  });

  /* Encabezado: suma una sombra cuando se baja en la página. */
  const header = document.querySelector("[data-header]");
  if (header) {
    const marcar = () => header.classList.toggle("is-scrolled", window.scrollY > 8);
    marcar();
    window.addEventListener("scroll", marcar, { passive: true });
  }

  /* Aparición suave de bloques al entrar en pantalla. Los bloques que se dibujan después
     (resultados) llaman a OficIAReveal(raiz) para quedar registrados. */
  const observador = (!reducirMovimiento && "IntersectionObserver" in window)
    ? new IntersectionObserver((entradas) => {
        entradas.forEach((entrada) => {
          if (entrada.isIntersecting) {
            entrada.target.classList.add("is-visible");
            observador.unobserve(entrada.target);
          }
        });
      }, { threshold: 0.12, rootMargin: "0px 0px -40px 0px" })
    : null;
  function revelar(raiz) {
    (raiz || document).querySelectorAll("[data-reveal]:not(.is-visible)").forEach((el) => {
      if (observador) observador.observe(el); else el.classList.add("is-visible");
    });
  }
  window.OficIAReveal = revelar;
  revelar(document);

  /* Asistente del cuestionario: una pantalla por vez, con Atrás / Siguiente y puntos de avance. */
  const form = document.querySelector("#profile-form");
  const paneles = form ? Array.from(form.querySelectorAll("[data-paso]")) : [];
  if (paneles.length) {
    const puntos = form.querySelector("[data-wizard-dots]");
    const cuenta = form.querySelector("[data-wizard-count]");
    const titulo = form.querySelector("[data-wizard-title]");
    const atras = form.querySelector("[data-wizard-prev]");
    const siguiente = form.querySelector("[data-wizard-next]");
    const enviar = form.querySelector("[data-wizard-submit]");
    let actual = 0;
    puntos.innerHTML = paneles.map(() => "<i></i>").join("");

    // Devuelve las preguntas obligatorias sin responder en un panel (texto de la etiqueta).
    function faltantes(panel) {
      const lista = [];
      const vistos = new Set();
      panel.querySelectorAll("[required]").forEach((campo) => {
        const pregunta = campo.closest(".oh-question");
        const etiqueta = pregunta && pregunta.querySelector(".oh-question__label");
        const texto = etiqueta ? etiqueta.textContent.replace(/\s+/g, " ").trim() : campo.name;
        let ok;
        if (campo.type === "radio") {
          if (vistos.has(campo.name)) return;
          vistos.add(campo.name);
          ok = Boolean(form.querySelector(`input[type="radio"][name="${campo.name}"]:checked`));
        } else {
          ok = String(campo.value || "").trim() !== "" && campo.validity.valid;
        }
        if (pregunta) pregunta.classList.toggle("is-error", !ok);
        if (!ok) lista.push(texto);
      });
      return lista;
    }

    function mostrar(indice, enfocar) {
      actual = Math.max(0, Math.min(paneles.length - 1, indice));
      paneles.forEach((p, n) => { p.hidden = n !== actual; });
      Array.from(puntos.children).forEach((p, n) => {
        p.classList.toggle("is-done", n < actual);
        p.classList.toggle("is-on", n === actual);
      });
      cuenta.textContent = `Paso ${actual + 1} de ${paneles.length}`;
      titulo.textContent = paneles[actual].dataset.titulo || "";
      atras.hidden = actual === 0;
      const ultimo = actual === paneles.length - 1;
      siguiente.hidden = ultimo;
      enviar.hidden = !ultimo;
      if (enfocar) {
        const campo = paneles[actual].querySelector("input, select, textarea");
        if (campo) campo.focus({ preventScroll: true });
        form.scrollIntoView({ behavior: reducirMovimiento ? "auto" : "smooth", block: "start" });
      }
    }

    function avisar(lista) {
      if (typeof showValidationToast === "function") showValidationToast(lista);
    }

    siguiente.addEventListener("click", () => {
      const lista = faltantes(paneles[actual]);
      if (lista.length) { avisar(lista); return; }
      if (typeof hideValidationToast === "function") hideValidationToast();
      mostrar(actual + 1, true);
    });
    atras.addEventListener("click", () => mostrar(actual - 1, true));
    // Al elegir una opción se limpia la marca de error de esa pregunta.
    form.addEventListener("change", (e) => {
      const pregunta = e.target.closest && e.target.closest(".oh-question");
      if (pregunta) pregunta.classList.remove("is-error");
    });
    // Enter avanza de paso en lugar de enviar el formulario a medias.
    form.addEventListener("keydown", (e) => {
      if (e.key !== "Enter" || e.target.tagName === "TEXTAREA" || actual === paneles.length - 1) return;
      e.preventDefault();
      siguiente.click();
    });
    // form.reset() (nueva consulta) vuelve al primer paso.
    form.addEventListener("reset", () => setTimeout(() => mostrar(0, false), 0));
    // Lo usa script.js si el envío falla: lleva a la primera pantalla con algo pendiente.
    window.OficIAAsistente = {
      irAlPrimerFaltante() {
        const n = paneles.findIndex((p) => faltantes(p).length);
        if (n >= 0) mostrar(n, true);
      },
    };
    mostrar(0, false);
  }

  /* Campo de años: botones − / + y la palabra "año" o "años" según el valor. */
  document.querySelectorAll("[data-stepper]").forEach((caja) => {
    const campo = caja.querySelector("input");
    const unidad = caja.querySelector("[data-stepper-unit]");
    const minimo = Number(campo.min || 0);
    const maximo = Number(campo.max || 80);
    const pintar = () => {
      const n = Number(campo.value);
      if (unidad) unidad.textContent = n === 1 ? "año" : "años";
      caja.querySelector('[data-step="-1"]').disabled = !(n > minimo);
      caja.querySelector('[data-step="1"]').disabled = !(n < maximo);
    };
    caja.querySelectorAll("[data-step]").forEach((boton) => boton.addEventListener("click", () => {
      const siguiente = (Number(campo.value) || 0) + Number(boton.dataset.step);
      campo.value = String(Math.max(minimo, Math.min(maximo, siguiente)));
      campo.dispatchEvent(new Event("change", { bubbles: true }));
      pintar();
    }));
    campo.addEventListener("input", pintar);
    campo.closest("form")?.addEventListener("reset", () => setTimeout(pintar, 0));
    pintar();
  });

  /* Acceso en el encabezado: sin sesión se ofrece "Iniciar sesión" y "Crear cuenta";
     con sesión se muestra a la persona (inicial y nombre) y el enlace a su perfil.
     Es la convención de los sitios con cuenta: el texto cambia según el estado real,
     que se consulta al servidor (no a localStorage). */
  document.querySelectorAll("[data-nav-cuenta]").forEach(async (zona) => {
    const local = ["localhost", "127.0.0.1"].includes(location.hostname) && location.port !== "8080";
    const api = local || location.protocol === "file:" ? "http://localhost:8080/api" : `${location.origin}/api`;
    const escapar = (v) => String(v || "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
    let persona = null;
    try {
      const respuesta = await fetch(`${api}/auth/me`, { credentials: "include", cache: "no-store" });
      if (respuesta.ok) persona = (await respuesta.json()).usuario || null;
    } catch { /* sin servidor: se muestra el acceso */ }
    if (persona) {
      const nombre = (persona.nombre || String(persona.email || "").split("@")[0] || "Mi perfil").trim();
      // El backend responde en snake_case (avatar_url); se acepta también camelCase por si cambia.
      const urlFoto = persona.avatar_url || persona.avatarUrl || "";
      zona.innerHTML = `<a class="oh-user" href="cuenta.html" title="Ir a tu perfil (${escapar(persona.email)})">
        <span class="oh-user__avatar" aria-hidden="true">${urlFoto
          ? `<img src="${escapar(urlFoto)}" alt="" referrerpolicy="no-referrer" />`
          : escapar(nombre.charAt(0).toUpperCase())}</span>
        <span class="oh-user__name">${escapar(nombre)}</span></a>`;
      // Si la foto de Google no carga, vuelve la inicial.
      const foto = zona.querySelector(".oh-user__avatar img");
      if (foto) foto.addEventListener("error", () => { foto.parentElement.textContent = nombre.charAt(0).toUpperCase(); });
    } else {
      zona.innerHTML = `<a class="oh-nav__link" href="cuenta.html">Iniciar sesión</a>
        <a class="oh-nav__link oh-nav__link--strong" href="cuenta.html#registro">Crear cuenta</a>`;
    }
  });

  /* Contraseñas: botón para mostrar u ocultar, aviso de Bloq Mayús, fuerza y coincidencia.
     Se aplica a cualquier página que cargue este archivo (cuenta y administración). */
  const OJO = () => OficIAIcons.svg("eye");
  const OJO_TACHADO = () => OficIAIcons.svg("eye-off");
  let contadorClaves = 0;

  function fuerzaDeClave(valor) {
    if (!valor) return { nivel: 0, texto: "" };
    let puntos = 0;
    if (valor.length >= 10) puntos++;
    if (valor.length >= 14) puntos++;
    if (/[a-z]/.test(valor) && /[A-Z]/.test(valor)) puntos++;
    if (/\d/.test(valor)) puntos++;
    if (/[^A-Za-z0-9]/.test(valor)) puntos++;
    if (valor.length < 10) return { nivel: 1, texto: `Faltan ${10 - valor.length} caracteres` };
    if (puntos <= 2) return { nivel: 2, texto: "Aceptable: sumá números o símbolos" };
    if (puntos === 3) return { nivel: 3, texto: "Buena" };
    return { nivel: 4, texto: "Muy segura" };
  }

  function mejorarClave(input) {
    if (input.dataset.ohClave) return;
    input.dataset.ohClave = "1";
    if (!input.id) input.id = `oh-clave-${++contadorClaves}`;
    // Un <label> que envuelve el campo y el botón apunta explícitamente al campo.
    const etiqueta = input.closest("label");
    if (etiqueta && !etiqueta.htmlFor) etiqueta.htmlFor = input.id;

    let caja = input.parentElement;
    if (!caja.classList.contains("ac-input")) {
      caja = document.createElement("span");
      caja.className = "ac-input ac-input--plain";
      input.replaceWith(caja);
      caja.appendChild(input);
    }
    caja.classList.add("ac-input--clave");
    const boton = document.createElement("button");
    boton.type = "button";
    boton.className = "ac-ojo";
    boton.setAttribute("aria-controls", input.id);
    const pintar = (visible) => {
      input.type = visible ? "text" : "password";
      boton.innerHTML = visible ? OJO_TACHADO() : OJO();
      boton.setAttribute("aria-pressed", String(visible));
      boton.setAttribute("aria-label", visible ? "Ocultar contraseña" : "Mostrar contraseña");
      boton.title = visible ? "Ocultar contraseña" : "Mostrar contraseña";
    };
    pintar(false);
    boton.addEventListener("click", (evento) => {
      evento.preventDefault();
      const posicion = input.selectionStart;
      pintar(input.type === "password");
      input.focus();
      try { input.setSelectionRange(posicion, posicion); } catch { /* algunos tipos no lo admiten */ }
    });
    caja.appendChild(boton);

    const formulario = input.form;
    // Al limpiar o enviar el formulario la contraseña vuelve a ocultarse.
    if (formulario) {
      formulario.addEventListener("reset", () => pintar(false));
      formulario.addEventListener("submit", () => pintar(false));
    }

    const pistas = document.createElement("span");
    pistas.className = "ac-hints";
    pistas.setAttribute("aria-live", "polite");
    caja.insertAdjacentElement("afterend", pistas);
    const mayus = document.createElement("span");
    mayus.className = "ac-caps";
    mayus.textContent = "Bloq Mayús está activado";
    mayus.hidden = true;
    pistas.appendChild(mayus);
    const revisarMayus = (evento) => { if (evento.getModifierState) mayus.hidden = !evento.getModifierState("CapsLock"); };
    input.addEventListener("keydown", revisarMayus);
    input.addEventListener("keyup", revisarMayus);
    input.addEventListener("blur", () => { mayus.hidden = true; });

    if (input.hasAttribute("data-strength")) {
      const medidor = document.createElement("span");
      medidor.className = "ac-strength";
      medidor.dataset.nivel = "0";
      medidor.innerHTML = "<i></i><i></i><i></i><i></i><em></em>";
      pistas.prepend(medidor);
      const actualizar = () => {
        const { nivel, texto } = fuerzaDeClave(input.value);
        medidor.dataset.nivel = String(nivel);
        medidor.querySelector("em").textContent = texto;
      };
      input.addEventListener("input", actualizar);
      if (formulario) formulario.addEventListener("reset", () => setTimeout(actualizar, 0));
    }

    if (input.dataset.match && formulario) {
      const original = formulario.elements.namedItem(input.dataset.match);
      const aviso = document.createElement("span");
      aviso.className = "ac-match";
      pistas.prepend(aviso);
      const comparar = () => {
        const iguales = input.value === (original ? original.value : "");
        input.setCustomValidity(input.value && !iguales ? "Las contraseñas no coinciden." : "");
        aviso.textContent = !input.value ? "" : iguales ? "Coinciden" : "Todavía no coinciden";
        aviso.dataset.ok = String(Boolean(input.value) && iguales);
      };
      input.addEventListener("input", comparar);
      if (original) original.addEventListener("input", comparar);
      formulario.addEventListener("reset", () => setTimeout(comparar, 0));
    }
  }
  document.querySelectorAll('input[type="password"]').forEach(mejorarClave);
  window.OficIAClaves = { mejorar: mejorarClave, fuerza: fuerzaDeClave };
})();
