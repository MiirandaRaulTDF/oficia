(() => {
  const LOCAL_FRONTEND = ["localhost", "127.0.0.1"].includes(location.hostname) && location.port !== "8080";
  const API = (LOCAL_FRONTEND || location.protocol === "file:" ? "http://localhost:8080" : location.origin) + "/api";
  const authView = document.querySelector("#auth-view");
  const profileView = document.querySelector("#profile-view");
  let profile = null;
  // Cada vista (ingresar, registrarse, recuperar, código) vive en la misma tarjeta; sólo cambia la activa.
  const shell = document.querySelector(".ac-shell");
  const TEXTOS = {
    login: ["Bienvenido de vuelta", "Ingresá tus datos para iniciar sesión."],
    register: ["Creá tu cuenta", "Completá tus datos: tarda menos de un minuto."],
    recovery: ["Recuperá tu cuenta", "Te ayudamos a volver a entrar en pocos pasos."],
    verify: ["Revisá tu correo", "Un último paso: confirmá que el correo es tuyo."],
  };
  const sinMovimiento = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches || document.documentElement.dataset.motion === "off";
  function selectAccess(view, focus = false, silencioso = false) {
    if (!TEXTOS[view]) view = "login";
    const contenedor = shell.querySelector(".ac-views");
    const anterior = contenedor.offsetHeight;
    contenedor.style.height = "";
    if (view === "login" || view === "register") shell.dataset.modo = view;
    shell.dataset.vista = view;
    shell.querySelectorAll(".ac-view").forEach((vista) => {
      const activa = vista.dataset.vista === view;
      vista.classList.toggle("is-active", activa);
      vista.inert = !activa;
      vista.setAttribute("aria-hidden", String(!activa));
    });
    document.getElementById("account-title").textContent = TEXTOS[view][0];
    document.getElementById("account-sub").textContent = TEXTOS[view][1];
    document.getElementById("google-label").textContent = view === "register" ? "Registrarme con Google" : "Continuar con Google";
    // La altura de la tarjeta se ajusta con suavidad entre vistas de distinto largo.
    const nueva = contenedor.offsetHeight;
    if (!silencioso && anterior && nueva !== anterior && !sinMovimiento()) {
      contenedor.classList.add("is-animando");
      contenedor.style.height = anterior + "px";
      void contenedor.offsetHeight;
      contenedor.style.height = nueva + "px";
      clearTimeout(contenedor._espera);
      contenedor._espera = setTimeout(() => { contenedor.style.height = ""; contenedor.classList.remove("is-animando"); }, 650);
    }
    if (focus) shell.querySelector(".ac-view.is-active form:not(.is-hidden) input")?.focus({ preventScroll: true });
  }
  /* Ingresar y registrarse ocupan exactamente el mismo alto: se mide la tarjeta en las dos vistas (sin animar)
     y se fija el mayor como alto mínimo, así al tocar "Registrarse" el panel no cambia de tamaño. */
  let medicionPendiente = 0;
  function igualarAltoTarjeta() {
    if (!authView || authView.offsetParent === null) return;
    const dentro = shell.dataset.vista;
    if (dentro !== "login" && dentro !== "register") return;
    shell.style.minHeight = "";
    if (window.matchMedia("(max-width: 860px)").matches) return;
    shell.classList.add("ac-instantaneo");
    let mayor = 0;
    ["login", "register"].forEach((vista) => {
      selectAccess(vista, false, true);
      mayor = Math.max(mayor, shell.offsetHeight);
    });
    selectAccess(dentro, false, true);
    shell.style.minHeight = mayor + "px";
    requestAnimationFrame(() => requestAnimationFrame(() => shell.classList.remove("ac-instantaneo")));
  }
  function programarIgualado() { clearTimeout(medicionPendiente); medicionPendiente = setTimeout(igualarAltoTarjeta, 120); }
  window.addEventListener("resize", programarIgualado);
  window.addEventListener("load", programarIgualado);
  if (document.fonts && document.fonts.ready) document.fonts.ready.then(programarIgualado);
  document.addEventListener("estilochange", programarIgualado);

  // Salida suave de la pantalla de acceso antes de mostrar el perfil.
  async function salirConFade() {
    authView.classList.add("is-saliendo");
    if (!sinMovimiento()) await new Promise((listo) => setTimeout(listo, 420));
  }
  document.querySelector("#back-login").addEventListener("click", () => selectAccess("login", true));
  document.querySelectorAll("[data-go]").forEach(link => link.addEventListener("click", () => selectAccess(link.dataset.go, true)));

  /* Validación propia: mensajes claros en castellano, aviso debajo de cada campo y el foco en el primero con problemas. */
  const NOMBRES_CAMPO = { email: "tu correo", password: "la contraseña", confirmacion: "la confirmación de la contraseña", nombre: "tu nombre",
    apellido: "tu apellido", nueva: "la nueva contraseña", claveActual: "tu contraseña actual", claveNueva: "la nueva contraseña", codigo: "el código" };
  const EMAIL_RE = /^[A-Za-z0-9](?:[A-Za-z0-9._%+-]*[A-Za-z0-9])?@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)*\.[A-Za-z]{2,}$/;
  const DOMINIOS_COMUNES = { "gmial.com": "gmail.com", "gmai.com": "gmail.com", "gmail.con": "gmail.com", "gmail.co": "gmail.com", "gmil.com": "gmail.com", "gamil.com": "gmail.com",
    "hotmial.com": "hotmail.com", "hotmal.com": "hotmail.com", "hotmail.con": "hotmail.com", "outlok.com": "outlook.com", "outlook.con": "outlook.com", "yahooo.com": "yahoo.com", "yaho.com": "yahoo.com" };
  const NO_PERMITIDO_EN_NOMBRE = /[^\p{L}\p{M}'’. -]/u;
  const reglaNombre = (etiqueta) => (valor) => {
    const texto = valor.trim().replace(/\s+/g, " ");
    if (/\d/.test(texto)) return `${etiqueta} no puede tener números.`;
    if (NO_PERMITIDO_EN_NOMBRE.test(texto)) return `${etiqueta} solo puede tener letras, espacios, guiones o apóstrofes.`;
    const letras = (texto.match(/\p{L}/gu) || []).length;
    if (letras < 2) return `${etiqueta} debe tener al menos 2 letras.`;
    if (texto.length > 50) return `${etiqueta} es demasiado largo (hasta 50 caracteres).`;
    if (/(\p{L})\1{3,}/u.test(texto)) return `${etiqueta} no parece válido.`;
    if (!/^\p{L}/u.test(texto)) return `${etiqueta} tiene que empezar con una letra.`;
    return "";
  };
  const REGLAS = {
    nombre: reglaNombre("Tu nombre"),
    apellido: reglaNombre("Tu apellido"),
    email: (valor) => {
      const texto = valor.trim();
      if (texto.length > 254 || !EMAIL_RE.test(texto) || texto.includes("..") || texto.split("@")[0].length > 64) return "Escribí un correo válido, por ejemplo nombre@correo.com.";
      const sugerido = DOMINIOS_COMUNES[texto.split("@")[1].toLowerCase()];
      return sugerido ? `¿Quisiste decir ${texto.split("@")[0]}@${sugerido}?` : "";
    },
    clave: (valor) => {
      if (valor.length < 10) return `La contraseña necesita al menos 10 caracteres (te faltan ${10 - valor.length}).`;
      if (new TextEncoder().encode(valor).length > 72) return "La contraseña es demasiado larga; usá hasta 72 bytes.";
      if (!/\p{L}/u.test(valor) || !/\d/.test(valor)) return "Combiná al menos una letra y un número.";
      if (/^\s|\s$/.test(valor)) return "La contraseña no puede empezar ni terminar con espacios.";
      return "";
    },
  };
  // Devuelve el texto del problema del campo, o "" si está bien.
  function problemaDe(campo) {
    const nombre = NOMBRES_CAMPO[campo.name] || "este campo";
    const v = campo.validity;
    if (v.valueMissing || (campo.required && !campo.value.trim())) return `Falta completar ${nombre}.`;
    const regla = REGLAS[campo.dataset.regla];
    if (regla && campo.value) { const texto = regla(campo.value); if (texto) return texto; }
    if (v.typeMismatch) return "Escribí un correo válido, por ejemplo nombre@correo.com.";
    if (v.tooShort) return `${nombre.charAt(0).toUpperCase() + nombre.slice(1)} debe tener al menos ${campo.minLength} caracteres.`;
    if (v.customError) return campo.validationMessage;
    return "";
  }
  // El aviso debajo del campo sólo se usa en la pantalla de acceso; el perfil queda como estaba.
  function marcarCampo(campo, texto) {
    const caja = campo.closest(".ac-field");
    if (!caja) return;
    caja.classList.toggle("is-invalid", Boolean(texto));
    if (!campo.closest("#auth-view")) return;
    let aviso = caja.querySelector(".ac-field__error");
    if (!aviso) { aviso = document.createElement("span"); aviso.className = "ac-field__error"; aviso.setAttribute("role", "alert"); caja.appendChild(aviso); }
    aviso.textContent = texto;
    caja.classList.toggle("is-valid", !texto && Boolean(campo.value));
    campo.setAttribute("aria-invalid", String(Boolean(texto)));
  }
  function validate(form, messageId) {
    let primero = null, textoPrimero = "";
    for (const campo of form.querySelectorAll("input, textarea")) {
      if (campo.type === "hidden") continue;
      const texto = problemaDe(campo);
      marcarCampo(campo, texto);
      if (texto && !primero) { primero = campo; textoPrimero = texto; }
    }
    if (!primero) return true;
    if (form.closest("#auth-view")) message(messageId, "");
    else message(messageId, textoPrimero, "error");
    primero.focus();
    return false;
  }
  // Validación mientras se escribe: al salir del campo, y en el momento si ya tenía un error o se tipean caracteres no permitidos.
  document.addEventListener("focusout", (evento) => {
    const campo = evento.target;
    if (!campo.matches?.("#auth-view input") || campo.name === "codigo") return;
    campo.dataset.tocado = "1";
    if (campo.value) marcarCampo(campo, problemaDe(campo));
  });
  document.addEventListener("input", (evento) => {
    const campo = evento.target;
    if (!campo.matches?.("input, textarea")) return;
    const caja = campo.closest(".ac-field");
    if (!caja) return;
    if (!campo.closest("#auth-view")) { if (caja.classList.contains("is-invalid") && campo.checkValidity()) caja.classList.remove("is-invalid"); return; }
    if (campo.name === "codigo") return;
    const esNombre = campo.dataset.regla === "nombre" || campo.dataset.regla === "apellido";
    if (campo.dataset.tocado === "1" || caja.classList.contains("is-invalid") || (esNombre && NO_PERMITIDO_EN_NOMBRE.test(campo.value))) {
      marcarCampo(campo, problemaDe(campo));
    }
  });
  // Una sesión reemplazada pierde acceso en el servidor inmediatamente.
  // Esta consulta actualiza también una pantalla que quedó abierta sin interacción.
  let checkingSession = false;
  async function checkSession() {
    if (!profile || checkingSession || document.hidden) return;
    checkingSession = true;
    try {
      const response = await fetch(API + "/auth/me", { credentials: "include", cache: "no-store" });
      if (response.status === 401) {
        profile = null;
        profileView.classList.add("is-hidden");
        authView.classList.remove("is-hidden");
        selectAccess("login");
        document.querySelector("#history-list").replaceChildren();
        document.querySelector("#profile-form").reset();
        message("login-message", "Tu sesión terminó. Puede haber vencido o haberse iniciado otra sesión con tu cuenta.", "error");
      }
    } catch { /* Una caída de red no equivale a cerrar sesión. */ }
    finally { checkingSession = false; }
  }
  setInterval(checkSession, 15000);
  window.addEventListener("focus", checkSession);
  let resetToken = null;
  function readRecoveryLink() {
    const token = new URLSearchParams(location.hash.slice(1)).get("recuperar");
    if (!token) return;
    resetToken = token;
    history.replaceState(null, "", location.pathname + location.search);
    profile = null;
    profileView.classList.add("is-hidden");
    authView.classList.remove("is-hidden");
    document.querySelector("#recovery-form").classList.add("is-hidden");
    document.querySelector("#reset-form").classList.remove("is-hidden");
    selectAccess("recovery");
  }
  readRecoveryLink();
  window.addEventListener("hashchange", readRecoveryLink);
  // "Crear cuenta" del encabezado llega con #registro: abre directamente esa pestaña.
  if (location.hash === "#registro") {
    shell.classList.add("ac-instantaneo");
    selectAccess("register");
    requestAnimationFrame(() => requestAnimationFrame(() => shell.classList.remove("ac-instantaneo")));
  }
  document.querySelector("#show-recovery").addEventListener("click", () => {
    resetToken = null;
    document.querySelector("#recovery-form").classList.remove("is-hidden");
    document.querySelector("#reset-form").classList.add("is-hidden");
    selectAccess("recovery", true);
  });
  for (const id of ["recovery-form", "reset-form"]) {
    document.getElementById(id).addEventListener("submit", async (event) => {
      event.preventDefault();
      const form = event.currentTarget;
      if (!validate(form, "recovery-message")) return;
      const data = values(form);
      if (id === "reset-form" && data.nueva !== data.confirmacion) {
        message("recovery-message", "Las contraseñas no coinciden.", "error"); return;
      }
      if (data.nueva && new TextEncoder().encode(data.nueva).length > 72) {
        message("recovery-message", "La contraseña es demasiado larga; usá hasta 72 bytes.", "error"); return;
      }
      const button = form.querySelector("button[type=submit]");
      button.disabled = true;
      message("recovery-message", "Procesando tu solicitud…");
      try {
        const result = await api("/auth/recuperacion" + (id === "reset-form" ? "/confirmar" : ""), {
          method: "POST", body: JSON.stringify(id === "reset-form" ? { token: resetToken, nueva: data.nueva } : data)
        });
        message("recovery-message", result.mensaje, "success");
        form.reset();
        if (id === "reset-form") {
          resetToken = null;
          form.classList.add("is-hidden");
          selectAccess("login", true);
          message("login-message", result.mensaje + " Ya podés iniciar sesión.", "success");
        }
      } catch (error) { message("recovery-message", error.message, "error"); }
      finally { button.disabled = false; }
    });
  }

  async function api(path, options = {}) {
    const response = await fetch(API + path, {
      credentials: "include", headers: { "Content-Type": "application/json", ...(options.headers || {}) }, ...options,
    });
    if (response.status === 204) return null;
    const text = await response.text();
    let body = null;
    try { body = text ? JSON.parse(text) : null; } catch { body = null; }
    if (!response.ok) throw new Error(body?.mensaje || body?.message || body?.error || `Error ${response.status}`);
    return body;
  }

  function message(id, text, kind = "") {
    const target = document.getElementById(id);
    if (!target) return;
    target.textContent = text;
    target.className = `account-message ${kind ? `is-${kind}` : ""}`.trim();
  }

  function values(form) {
    return Object.fromEntries(new FormData(form).entries());
  }

  const $ = (selector) => document.querySelector(selector);
  const CAT = (window.OficiaSelect && window.OficiaSelect.catalogos) || {};
  const SECCIONES = ["rutas", "datos", "laboral", "seguridad"];
  let seccion = "rutas";
  let snapshot = "";

  async function showProfile(data, { history = true } = {}) {
    profile = normalizeKeys(data);
    data = profile;
    authView.classList.add("is-hidden");
    authView.classList.remove("is-saliendo");
    profileView.classList.remove("is-hidden");
    profileView.classList.add("is-entrando");
    setTimeout(() => profileView.classList.remove("is-entrando"), 700);
    $("#profile-title").textContent = `Hola, ${data.nombre || ""}`.trim();
    $("#profile-email").textContent = data.email || "";
    $("#profile-access").innerHTML = data.cuentaGoogle
      ? '<img src="logos/google-g.png" alt="" />Cuenta de Google' : "Cuenta con correo y contraseña";
    $("#password-form").classList.toggle("is-hidden", Boolean(data.cuentaGoogle));
    $("#google-password-note").classList.toggle("is-hidden", !data.cuentaGoogle);
    const avatar = $("#profile-avatar");
    if (data.avatarUrl) {
      avatar.innerHTML = `<img referrerpolicy="no-referrer" src="${escapeHtml(data.avatarUrl)}" alt="Avatar de ${escapeHtml(data.nombre || "tu perfil")}" />`;
      // Si la foto de Google no carga, vuelven las iniciales.
      avatar.querySelector("img").addEventListener("error", () => { avatar.textContent = iniciales(data); });
    } else avatar.textContent = iniciales(data);
    fillProfileForm(data);
    updateCompletion(data);
    setSection(seccionInicial(), { hash: false });
    if (history) await loadHistory();
  }
  const iniciales = (d) => `${(d.nombre || "O").slice(0, 1)}${(d.apellido || "").slice(0, 1)}`.toUpperCase();

  /* ---------- Secciones (barra lateral) ---------- */
  function seccionInicial() {
    const wanted = location.hash.slice(1);
    if (wanted === "historial") return "rutas";
    return SECCIONES.includes(wanted) ? wanted : seccion;
  }
  function setSection(name, { hash = true, focus = false } = {}) {
    if (!SECCIONES.includes(name)) name = "rutas";
    seccion = name;
    document.querySelectorAll("[data-panel]").forEach((panel) => panel.classList.toggle("is-hidden", panel.dataset.panel !== name));
    document.querySelectorAll("[data-section]").forEach((tab) => {
      const on = tab.dataset.section === name;
      tab.setAttribute("aria-selected", String(on));
      tab.tabIndex = on ? 0 : -1;
    });
    if (hash) history.replaceState(null, "", location.pathname + location.search + "#" + name);
    if (focus) $("#panel-" + name)?.scrollIntoView({ behavior: "smooth", block: "start" });
  }
  document.querySelectorAll("[data-section]").forEach((tab) => {
    tab.addEventListener("click", () => setSection(tab.dataset.section, { focus: window.matchMedia("(max-width: 980px)").matches }));
    tab.addEventListener("keydown", (event) => {
      if (!["ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key)) return;
      event.preventDefault();
      const i = SECCIONES.indexOf(tab.dataset.section);
      const next = event.key === "Home" ? 0 : event.key === "End" ? SECCIONES.length - 1
        : (i + (["ArrowDown", "ArrowRight"].includes(event.key) ? 1 : -1) + SECCIONES.length) % SECCIONES.length;
      setSection(SECCIONES[next], { hash: true }); document.getElementById("tab-" + SECCIONES[next]).focus();
    });
  });
  document.addEventListener("click", (event) => {
    const jump = event.target.closest?.("[data-go-section]");
    if (jump) setSection(jump.dataset.goSection, { focus: true });
  });

  /* ---------- Formulario del perfil ---------- */
  const claveTexto = (t) => String(t || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().trim();
  /** El interés es una sola opción de la lista; un texto libre viejo se lleva a la opción que más se le parece. */
  function interesDeCatalogo(texto) {
    const t = claveTexto(texto);
    if (!t) return "";
    if (t.includes("tecnolog")) return "Tecnología";
    if (t.includes("oficio")) return "Oficios";
    if (t.includes("servicio")) return "Servicios";
    if (t.includes("sin definir") || t.includes("no se") || t.includes("indiferente")) return "Sin definir";
    return String(texto).trim();
  }
  function buildSkillChips() {
    const grid = $("#skills-grid");
    grid.innerHTML = (CAT.habilidades || []).map(([valor, texto, icono]) =>
      `<label class="ac-chip"><input type="checkbox" name="habilidades" value="${escapeHtml(valor)}" /><span><i data-icon="${escapeHtml(icono)}"></i>${escapeHtml(texto)}</span></label>`).join("");
  }
  function updateSkillsCount() {
    const n = document.querySelectorAll('#skills-grid input:checked').length;
    $("#skills-count").textContent = n === 0 ? "Ninguna elegida" : n === 1 ? "1 elegida" : `${n} elegidas`;
  }
  function updateCommentCount() {
    const area = $("#profile-form").elements.namedItem("comentarioLibre");
    $("#comment-count").textContent = `${area.value.length} / ${area.maxLength}`;
  }
  function formState(form) {
    const fd = new FormData(form);
    const state = {};
    for (const [key, value] of fd.entries()) if (key !== "habilidades") state[key] = value;
    state.habilidades = fd.getAll("habilidades").sort();
    state.recibirNotificaciones = form.elements.namedItem("recibirNotificaciones").checked;
    return JSON.stringify(state);
  }
  function fillProfileForm(data) {
    const form = $("#profile-form");
    for (const field of ["nombre", "apellido", "localidad", "sectorPrevio", "nivelEducativo", "situacionActual", "disponibilidadHoraria", "aniosExperiencia", "comentarioLibre"]) {
      const input = form.elements.namedItem(field);
      if (input) OficiaSelect.asignar(input, data[field]);
    }
    OficiaSelect.asignar(form.elements.namedItem("intereses"), interesDeCatalogo(data.intereses));
    $("#profile-email-field").value = data.email || "";
    // Habilidades: se marcan las que coinciden con la lista; las escritas a mano antes se avisan y se reemplazan al guardar.
    const porClave = new Map((CAT.habilidades || []).map(([valor]) => [claveTexto(valor), valor]));
    const elegidas = new Set(), sobrantes = [];
    for (const habilidad of data.habilidades || []) {
      const valor = porClave.get(claveTexto(habilidad));
      if (valor) elegidas.add(valor); else sobrantes.push(habilidad);
    }
    document.querySelectorAll("#skills-grid input").forEach((box) => { box.checked = elegidas.has(box.value); });
    const aviso = $("#skills-legacy");
    aviso.classList.toggle("is-hidden", !sobrantes.length);
    aviso.innerHTML = sobrantes.length
      ? `<i data-icon="info"></i><span>Antes tenías escritas a mano: <b>${escapeHtml(sobrantes.join(", "))}</b>. Ya no se usan; elegí las que correspondan de la lista y guardá.</span>` : "";
    form.elements.namedItem("recibirNotificaciones").checked = Boolean(data.recibirNotificaciones);
    updateSkillsCount(); updateCommentCount();
    snapshot = formState(form);
    setDirty(false);
  }
  function setDirty(on) {
    $("#savebar").hidden = !on;
    window.onbeforeunload = on ? (event) => { event.preventDefault(); event.returnValue = ""; } : null;
    if (on) message("profile-message", "Tenés cambios sin guardar.");
  }
  $("#profile-form").addEventListener("input", (event) => {
    if (event.target.name === "comentarioLibre") updateCommentCount();
    setDirty(formState(event.currentTarget) !== snapshot);
  });
  $("#profile-form").addEventListener("change", (event) => {
    if (event.target.name === "habilidades") updateSkillsCount();
    setDirty(formState(event.currentTarget) !== snapshot);
  });
  $("#discard-changes").addEventListener("click", () => { if (profile) fillProfileForm(profile); });
  buildSkillChips();

  /* ---------- Qué tan completo está el perfil ---------- */
  function updateCompletion(data) {
    const items = [
      ["tu localidad", Boolean(String(data.localidad || "").trim()), "datos"],
      ["rubro", Boolean(data.sectorPrevio), "laboral"],
      ["años de experiencia", data.aniosExperiencia !== null && data.aniosExperiencia !== undefined && data.aniosExperiencia !== "", "laboral"],
      ["nivel educativo", Boolean(data.nivelEducativo), "laboral"],
      ["situación actual", Boolean(data.situacionActual), "laboral"],
      ["tiempo disponible", Boolean(data.disponibilidadHoraria), "laboral"],
      ["interés principal", Boolean(String(data.intereses || "").trim()), "laboral"],
      ["habilidades", (data.habilidades || []).length > 0, "laboral"],
    ];
    const hechos = items.filter((item) => item[1]).length + 2; // nombre y apellido son obligatorios
    const pct = Math.round((hechos / (items.length + 2)) * 100);
    const faltan = items.filter((item) => !item[1]);
    $("#complete-pct").textContent = String(pct);
    $("#complete-ring").style.strokeDashoffset = String(100 - pct);
    $("#complete-hint").innerHTML = faltan.length
      ? `Te falta: ${faltan.slice(0, 3).map((item) => item[0]).join(", ")}${faltan.length > 3 ? ` y ${faltan.length - 3} más` : ""}. <button type="button" class="ac-link" data-go-section="${faltan[0][2]}">Completar</button>`
      : "Tu perfil está completo: Ofi te adelanta todas las respuestas.";
    const pendientes = faltan.filter((item) => item[2] === "laboral").length;
    $("#nav-pending").hidden = pendientes === 0;
    $("#nav-pending").textContent = String(pendientes);
    $("#nav-pending").title = `${pendientes} dato${pendientes === 1 ? "" : "s"} por completar`;
  }

  function sectorLabel(value) {
    const text = String(value || "").trim();
    if (!text) return "";
    const pretty = text.includes("_") ? text.replace(/_/g, " ") : text;
    return pretty.charAt(0).toUpperCase() + pretty.slice(1);
  }

  /** Cifras y gráfico simple del historial: cuántas rutas, cuántas con Ofi y qué áreas se repiten. */
  function renderSummary(rows) {
    const badge = $("#nav-count");
    badge.hidden = !rows.length; badge.textContent = String(rows.length);
    $("#hist-summary").classList.toggle("is-hidden", !rows.length);
    if (!rows.length) return;
    const conIA = rows.filter((row) => row.motorGeneracion === "GEMINI").length;
    const ultima = new Date(rows[0].fecha);
    const corta = Number.isNaN(ultima.getTime()) ? "—" : ultima.toLocaleDateString("es-AR", { day: "numeric", month: "short" });
    $("#hist-stats").innerHTML = `<div class="ac-stat"><b>${rows.length}</b><span>${rows.length === 1 ? "ruta guardada" : "rutas guardadas"}</span></div>
      <div class="ac-stat"><b>${conIA}</b><span>armadas con Ofi</span></div>
      <div class="ac-stat"><b class="is-text">${escapeHtml(corta)}</b><span>última ruta</span></div>`;
    const cuenta = new Map();
    for (const row of rows) for (const area of (row.sectoresRecomendados || "").split(",").map(sectorLabel).filter(Boolean)) cuenta.set(area, (cuenta.get(area) || 0) + 1);
    const top = [...cuenta.entries()].sort((a, b) => b[1] - a[1]).slice(0, 4);
    const max = top.length ? top[0][1] : 1;
    $("#hist-areas").innerHTML = top.length
      ? top.map(([area, n]) => `<div class="ac-area"><span title="${escapeHtml(area)}">${escapeHtml(area)}</span><span class="ac-area__bar"><i style="width:${Math.round((n / max) * 100)}%"></i></span><b>${n}</b></div>`).join("")
      : '<p class="ac-lead">Todavía no hay áreas para mostrar.</p>';
  }

  async function loadHistory() {
    const list = document.querySelector("#history-list");
    list.innerHTML = "";
    message("history-message", "Cargando tus rutas…");
    try {
      const rows = (await api("/evaluaciones", { headers: {}, method: "GET" })).map(normalizeKeys);
      renderSummary(rows);
      if (!rows.length) {
        message("history-message", "");
        list.innerHTML = `<div class="history-empty"><span aria-hidden="true"><i data-icon="compass"></i></span><b>Todavía no guardaste ninguna ruta</b><p>Con la sesión iniciada, tocá <b>Armar mi ruta</b> arriba a la derecha: cada ruta que armes queda guardada acá.</p></div>`;
        return;
      }
      message("history-message", `${rows.length} ${rows.length === 1 ? "ruta guardada" : "rutas guardadas"}, de la más reciente a la más antigua.`);
      // El número que se muestra es el orden en la lista, no el identificador interno de la base.
      list.innerHTML = rows.map((row, index) => {
        const areas = (row.sectoresRecomendados || "").split(",").map(sectorLabel).filter(Boolean);
        const conIA = row.motorGeneracion === "GEMINI";
        const cursos = row.ruta || [];
        return `
        <details class="history-item"${index === 0 ? " open" : ""}>
          <summary>
            <span class="history-num" aria-hidden="true">${rows.length - index}</span>
            <span class="history-main"><b>${escapeHtml(areas.join(" · ") || "Orientación general")}</b><span class="history-date">${formatDate(row.fecha)} · ${cursos.length} ${cursos.length === 1 ? "curso" : "cursos"}</span></span>
            <span class="history-mode ${conIA ? "" : "is-local"}">${conIA ? "Con Ofi" : "Orientación de respaldo"}</span>
          </summary>
          <div class="history-content">
            ${cursos.length ? `<div class="history-courses">${cursos.map((course) => `<div class="history-course"><strong>${escapeHtml(course.nombre || "Curso")}</strong><small>${escapeHtml(course.institucion || "")}${course.duracion ? ` · ${escapeHtml(course.duracion)}` : ""}</small>${course.justificacion ? `<p>${escapeHtml(course.justificacion)}</p>` : ""}</div>`).join("")}</div>` : ""}
            <h3>Plan y próximos pasos</h3><div class="history-plan">${renderPlan(row.plan)}</div>
            <div class="history-tools"><button class="ac-btn-danger history-delete" type="button" data-id="${row.id}">Quitar del historial</button></div>
          </div>
        </details>`;
      }).join("");
      list.querySelectorAll(".history-delete").forEach((button) => button.addEventListener("click", async () => {
        if (!confirm("¿Querés quitar esta ruta de tu historial? La baja es lógica y conserva el registro para auditoría.")) return;
        try { await api(`/evaluaciones/${button.dataset.id}`, { method: "DELETE" }); await loadHistory(); }
        catch (error) { message("history-message", error.message, "error"); }
      }));
    } catch (error) { message("history-message", error.message, "error"); }
  }

  document.querySelector("#login-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    if (!validate(form, "login-message")) return;
    const button = form.querySelector("button[type=submit]");
    button.disabled = true;
    message("login-message", "Verificando tus datos…");
    try {
      await api("/auth/login", { method: "POST", body: JSON.stringify(values(form)) });
      const result = await api("/auth/me", { method: "GET", headers: {} });
      await salirConFade();
      await showProfile(result.usuario);
      toast(`¡Hola${nombreDe(result.usuario)}! Iniciaste sesión.`, "success", 5000);
    } catch (error) { authView.classList.remove("is-saliendo"); message("login-message", error.message, "error"); }
    finally { button.disabled = false; }
  });

  document.querySelector("#register-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    if (!validate(form, "register-message")) return;
    const data = values(form);
    // La confirmación sólo se usa en el navegador; el servidor recibe la contraseña una vez.
    delete data.confirmacion;
    data.nombre = data.nombre.trim().replace(/\s+/g, " ");
    data.apellido = data.apellido.trim().replace(/\s+/g, " ");
    data.email = data.email.trim();
    if (new TextEncoder().encode(data.password).length > 72) { message("register-message", "La contraseña es demasiado larga; usá hasta 72 bytes.", "error"); return; }
    const button = form.querySelector("button[type=submit]");
    button.disabled = true;
    message("register-message", "Enviándote el código…");
    try {
      const respuesta = await api("/registro/solicitar", { method: "POST", body: JSON.stringify(toSnake(data)) });
      registroPendiente = { email: data.email.trim().toLowerCase(), password: data.password };
      message("register-message", "");
      mostrarVerificacion(registroPendiente.email, respuesta?.espera_reenvio || 60);
    } catch (error) {
      const yaExiste = /ya existe una cuenta/i.test(error.message);
      message("register-message", yaExiste
        ? "Ya hay una cuenta con ese correo. Probá iniciar sesión o recuperar tu contraseña con “¿Olvidaste tu contraseña?”."
        : error.message, "error");
    }
    finally { button.disabled = false; }
  });

  /* Paso 2 del registro: la cuenta se crea recién cuando se escribe el código que llegó por correo. */
  let registroPendiente = null;
  let cuentaAtras = null;
  function mostrarVerificacion(email, espera) {
    selectAccess("verify");
    document.getElementById("verify-email").textContent = email;
    message("verify-message", "");
    iniciarEspera(espera);
    document.querySelector("#verify-form input[name=codigo]").focus();
  }
  function iniciarEspera(segundos) {
    const boton = $("#verify-resend");
    clearInterval(cuentaAtras);
    let falta = segundos;
    const pintar = () => { boton.disabled = falta > 0; boton.textContent = falta > 0 ? `Reenviar código (${falta} s)` : "Reenviar código"; };
    pintar();
    cuentaAtras = setInterval(() => { falta -= 1; pintar(); if (falta <= 0) clearInterval(cuentaAtras); }, 1000);
  }
  $("#verify-form input[name=codigo]").addEventListener("input", (event) => {
    event.target.value = event.target.value.replace(/\D/g, "").slice(0, 6);
  });
  $("#verify-back").addEventListener("click", () => { clearInterval(cuentaAtras); selectAccess("register", true); });
  $("#verify-resend").addEventListener("click", async (event) => {
    if (!registroPendiente) return;
    const boton = event.currentTarget;
    boton.disabled = true;
    message("verify-message", "Enviándote un código nuevo…");
    try {
      const respuesta = await api("/registro/reenviar", { method: "POST", body: JSON.stringify({ email: registroPendiente.email }) });
      message("verify-message", "Listo, te mandamos un código nuevo. El anterior ya no sirve.", "success");
      iniciarEspera(respuesta?.espera_reenvio || 60);
    } catch (error) { message("verify-message", error.message, "error"); boton.disabled = false; }
  });
  $("#verify-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    if (!registroPendiente) { selectAccess("register", true); return; }
    const codigo = form.codigo.value.replace(/\D/g, "");
    if (codigo.length !== 6) { message("verify-message", "Escribí los 6 dígitos del código.", "error"); form.codigo.focus(); return; }
    const button = form.querySelector("button[type=submit]");
    button.disabled = true;
    message("verify-message", "Verificando tu código…");
    try {
      await api("/registro/confirmar", { method: "POST", body: JSON.stringify({ email: registroPendiente.email, codigo }) });
      await api("/auth/login", { method: "POST", body: JSON.stringify({ email: registroPendiente.email, password: registroPendiente.password }) });
      const result = await api("/auth/me", { method: "GET", headers: {} });
      clearInterval(cuentaAtras);
      registroPendiente = null;
      form.reset();
      document.getElementById("register-form").reset();
      await salirConFade();
      await showProfile(result.usuario);
      toast(`¡Cuenta creada${nombreDe(result.usuario)}! Verificamos tu correo e iniciaste sesión.`, "success", 6000);
    } catch (error) { authView.classList.remove("is-saliendo"); message("verify-message", error.message, "error"); }
    finally { button.disabled = false; }
  });

  document.querySelector("#profile-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    if (!validate(form, "profile-message")) { setSection("datos"); return; }
    const fd = new FormData(form);
    const data = Object.fromEntries(fd.entries());
    data.aniosExperiencia = data.aniosExperiencia === "" ? null : Number(data.aniosExperiencia);
    // Las habilidades vienen de la lista cerrada (las etiquetas marcadas), nunca de texto libre.
    data.habilidades = fd.getAll("habilidades");
    data.recibirNotificaciones = form.elements.namedItem("recibirNotificaciones").checked;
    const button = form.querySelector("button[type=submit]");
    button.disabled = true;
    try {
      const updated = await api("/personas/me", { method: "PUT", body: JSON.stringify(toSnake(data)) });
      await showProfile(updated, { history: false });
      toast("Guardamos tus cambios.", "success");
    }
    catch (error) { message("profile-message", error.message, "error"); }
    finally { button.disabled = false; }
  });

  document.querySelector("#password-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    if (!validate(form, "password-message")) return;
    try {
      const data = values(form);
      await api("/personas/me/clave", { method: "POST", body: JSON.stringify({ actual: data.claveActual, nueva: data.claveNueva }) });
      form.reset();
      profile = null;
      profileView.classList.add("is-hidden");
      authView.classList.remove("is-hidden");
      selectAccess("login");
      message("login-message", "Contraseña actualizada. Iniciá sesión nuevamente.", "success");
    }
    catch (error) { message("password-message", error.message, "error"); }
  });

  document.querySelector("#logout-button").addEventListener("click", async () => {
    try { await api("/auth/logout", { method: "POST" }); } finally { location.reload(); }
  });
  document.querySelector("#delete-account").addEventListener("click", async () => {
    if (!confirm("¿Confirmás dar de baja tu cuenta? Se desactivará el acceso y no podrás iniciar sesión.")) return;
    try { await api("/personas/me", { method: "DELETE" }); await api("/auth/logout", { method: "POST" }); location.href = "index.html"; }
    catch (error) { toast(error.message, "error"); }
  });
  document.querySelector("#reload-history").addEventListener("click", loadHistory);

  document.querySelector("#google-login").addEventListener("click", () => { location.href = `${API.replace(/\/api$/, "")}/oauth2/authorization/google`; });

  async function init() {
    if (new URLSearchParams(location.search).get("google") === "error")
      message("login-message", "No se pudo iniciar sesión con Google. Intentá nuevamente o usá tu contraseña.", "error");
    try {
      const state = await api("/auth/google/estado", { method: "GET", headers: {} });
      document.querySelector("#google-login").disabled = !state.habilitado;
      message("google-status", state.habilitado ? "" : "El ingreso con Google todavía no está habilitado. Usá tu correo y contraseña.");
    } catch { message("google-status", "No pudimos conectar con el servidor. Reintentá cuando esté disponible.", "error"); }
    if (resetToken) return;
    try { const result = await api("/auth/me", { method: "GET", headers: {} }); if (result?.usuario) await showProfile(result.usuario); }
    catch { /* Sin sesión mostramos registro e inicio de sesión. */ }
  }

  let toastTimer = null;
  function nombreDe(usuario) {
    const nombre = String(usuario?.nombre || "").trim();
    return nombre ? `, ${nombre}` : "";
  }
  function toast(text, kind = "", duracion = 3800) {
    const box = document.querySelector("#ac-toast");
    box.textContent = text;
    box.className = `ac-toast ${kind ? `is-${kind}` : ""}`.trim();
    box.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { box.hidden = true; }, duracion);
  }

  function formatDate(value) {
    if (!value) return "Fecha sin informar";
    const parsed = new Date(value);
    return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleString("es-AR", { day: "numeric", month: "long", year: "numeric", hour: "2-digit", minute: "2-digit" });
  }
  /** Convierte el formato habitual del plan en bloques seguros; nunca inserta HTML recibido. */
  function renderPlan(value) {
    const inline = (text) => escapeHtml(text).replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
      .replace(/\*([^*]+)\*/g, "<em>$1</em>").replace(/\*\*/g, "");
    return String(value || "No hay un plan guardado.").replace(/([^\n])\s+(#{2,4}\s+)/g, "$1\n\n$2")
      .split(/\r?\n/).filter(line => line.trim()).map(line => {
        const heading = line.match(/^#{1,6}\s+(.*)/);
        if (heading) return "<h3>" + inline(heading[1]) + "</h3>";
        const item = line.match(/^\s*(?:[-*+] |\d+[.)] )(.*)/);
        if (item) return "<ul><li>" + inline(item[1]) + "</li></ul>";
        return "<p>" + inline(line) + "</p>";
      }).join("");
  }
  function normalizeKeys(value) {
    if (Array.isArray(value)) return value.map(normalizeKeys);
    if (!value || typeof value !== "object") return value;
    return Object.fromEntries(Object.entries(value).map(([key, entry]) => [key.replace(/_([a-z])/g, (_, letter) => letter.toUpperCase()), normalizeKeys(entry)]));
  }
  function toSnake(value) {
    return Object.fromEntries(Object.entries(value).map(([key, entry]) => [key.replace(/[A-Z]/g, (letter) => `_${letter.toLowerCase()}`), entry]));
  }
  function escapeHtml(value) { return String(value ?? "").replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;").replaceAll('"', "&quot;").replaceAll("'", "&#39;"); }
  init();
})();
