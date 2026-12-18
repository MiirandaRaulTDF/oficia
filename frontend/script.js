// Si el sitio se abre por separado en local, su API está en Spring Boot:8080.
// Si Spring Boot sirve también la web (o el mismo host), usamos el origen actual.
const _LOCAL_FRONTEND = ["localhost", "127.0.0.1"].includes(window.location.hostname)
  && window.location.port !== "8080";
const _API_BASE = _LOCAL_FRONTEND || window.location.protocol === "file:"
  ? "http://localhost:8080/api"
  : `${window.location.origin}/api`;
const API_URL = _API_BASE + "/evaluaciones";
const EMAIL_URL = _API_BASE + "/enviar-resultado";
const COURSES_URL = _API_BASE + "/cursos";
const AUTH_URL = _API_BASE + "/auth";

// Estado global del último resultado para descarga/envío por email
let lastResultData = null;
let lastResultPerfil = null;
let currentAccount = null;

/** Consulta la sesión del servidor. No confiamos en flags guardados en localStorage. */
async function refreshCurrentAccount() {
  try {
    const response = await fetch(`${AUTH_URL}/me`, { credentials: "include", cache: "no-store" });
    if (!response.ok) {
      currentAccount = null;
      return null;
    }
    const data = await response.json();
    currentAccount = data.usuario || null;
    return currentAccount;
  } catch {
    currentAccount = null;
    return null;
  }
}

refreshCurrentAccount();

// Fetch con timeout: aborta automáticamente si el servidor no responde
function fetchWithTimeout(url, options, timeoutMs) {
  const controller = new AbortController();
  const timerId = setTimeout(() => controller.abort(), timeoutMs);
  return fetch(url, { credentials: "include", ...options, signal: controller.signal })
    .finally(() => clearTimeout(timerId));
}

const form = document.querySelector("#profile-form");
const resultsSection = document.querySelector("#resultados");
const resultsPanel = document.querySelector("#results");
const formMessage = document.querySelector("#form-message");
const submitButton = form.querySelector(".submit-button");
const commentField = form.querySelector('[name="comentario_libre"]');
const validationToast = document.querySelector("#validation-toast");
const validationToastTitle = document.querySelector("#validation-toast-title");
const validationToastBody = document.querySelector("#validation-toast-body");
const validationToastClose = document.querySelector("[data-validation-close]");
const movimientoActivo = () => document.documentElement.getAttribute("data-motion") !== "off";
const pausa = (ms) => new Promise((r) => setTimeout(r, movimientoActivo() ? ms : 0));

const FIELD_LABELS = {
  sector_previo: "rubro",
  anios_experiencia: "años de experiencia",
  disponibilidad_horaria: "tiempo disponible",
  interes: "interés",
  rango_edad: "rango de edad",
  nivel_educativo: "nivel educativo",
  situacion_actual: "situación actual",
  personas_a_cargo: "personas a cargo",
};

/** El proveedor del análisis no se nombra en pantalla: quien responde es Ofi. */
function hablaOfi(texto) {
  return String(texto || "")
    .replace(/Google\s+Gemini/gi, "Ofi")
    .replace(/Gemini/gi, "Ofi");
}

// Muestra u oculta el panel de resultados. Las preguntas las maneja ofi-chat.js.
function updateProgress(stepNumber) {
  if (stepNumber === 1) {
    resultsSection.hidden = true;
    resultsPanel.innerHTML = "";
    form.reset();
    formMessage.textContent = "";
    submitButton.disabled = false;
    hideValidationToast();
  } else {
    resultsSection.hidden = false;
  }
  document.body.classList.toggle("oh-mostrando-resultados", stepNumber !== 1);
}

if (validationToastClose) {
  validationToastClose.addEventListener("click", hideValidationToast);
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();

  const missingFields = getMissingFieldLabels();
  if (missingFields.length) {
    showValidationToast(missingFields);
    if (window.OficIAAsistente) window.OficIAAsistente.irAlPrimerFaltante();
    return;
  }

  hideValidationToast();
  if (submitButton.disabled) return; // evita el doble envío
  submitButton.disabled = true;

  const formData = new FormData(form);
  // «Volver a intentar»: el servidor reemplaza la ruta de respaldo anterior en vez de guardar otra.
  const reintentoDe = reintentoPendiente;
  reintentoPendiente = null;
  document.dispatchEvent(new CustomEvent("ofi:pensando", { detail: { reintento: reintentoDe != null } }));
  updateProgress(2);
  renderPensando();
  centrarPensando();

  // La animación de "pensando" dura al menos unos segundos, aunque el servidor responda enseguida.
  const inicio = Date.now();
  const cerrarCuandoCorresponda = async () => {
    const falta = 6800 - (Date.now() - inicio);
    if (falta > 0) await pausa(falta);
    await cerrarPensando();
  };

  try {
    // No se pide la ubicación del navegador: OficIA no la usa para recomendar.
    const payload = buildPayload(formData);
    if (reintentoDe != null) payload.reintento_de = reintentoDe;
    const response = await fetchWithTimeout(API_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    }, 60000);

    if (!response.ok) {
      const errorBody = await readError(response);
      throw new Error(errorBody || "No se pudo evaluar el perfil.");
    }

    const data = sanitizeGeneratedData(await response.json());
    await cerrarCuandoCorresponda();
    await refreshCurrentAccount();
    renderResults(data);
  } catch (error) {
    // Respaldo 1: recomendación con el catálogo de cursos
    try {
      const fallbackData = await buildLocalRecommendation(new FormData(form), error);
      await cerrarCuandoCorresponda();
      await refreshCurrentAccount();
      renderResults(sanitizeGeneratedData(fallbackData), true);
    } catch (fallbackError) {
      // Respaldo 2: orientación general. La persona siempre recibe algo útil.
      try {
        const sector = formData.get("sector_previo") || "";
        const staticData = buildStaticFallback(sector);
        await cerrarCuandoCorresponda();
        await refreshCurrentAccount();
        renderResults(sanitizeGeneratedData(staticData), true);
      } catch {
        await cerrarPensando();
        updateProgress(1);
        document.dispatchEvent(new CustomEvent("ofi:error"));
        formMessage.textContent = "Ocurrió un error inesperado. Revisá tu conexión e intentá de nuevo.";
      }
    }
  } finally {
    submitButton.disabled = false;
  }
});

function hideValidationToast() {
  if (!validationToast) return;
  validationToast.hidden = true;
}

function showValidationToast(missingLabels) {
  if (!validationToast || !validationToastTitle || !validationToastBody) return;
  const uniqueLabels = Array.from(new Set((missingLabels || []).filter(Boolean)));
  const count = uniqueLabels.length;
  validationToastTitle.textContent = `Falta completar ${count} ${count === 1 ? "campo" : "campos"}`;
  validationToastBody.innerHTML = `
    <p>Revisá estos datos antes de generar tu ruta:</p>
    <ul class="validation-toast__list">
      ${uniqueLabels.map((label) => `<li>${escapeHtml(label)}</li>`).join("")}
    </ul>
  `;
  validationToast.hidden = false;
}

function getMissingFieldLabels() {
  const missing = [];
  const checkedRadioGroups = new Set();
  const controls = Array.from(form.querySelectorAll("input, select, textarea"));

  for (const control of controls) {
    if (!control || control.disabled || !control.required) continue;

    if (control.type === "radio") {
      if (checkedRadioGroups.has(control.name)) continue;
      checkedRadioGroups.add(control.name);
      const checked = form.querySelector(`input[type="radio"][name="${control.name}"]:checked`);
      if (!checked) {
        missing.push(FIELD_LABELS[control.name] || prettify(control.name || "campo"));
      }
      continue;
    }

    if (control.type === "checkbox") {
      continue;
    }

    if (!control.value || !String(control.value).trim()) {
      missing.push(FIELD_LABELS[control.name] || prettify(control.name || "campo"));
    } else if (control.validity && !control.validity.valid) {
      missing.push(`${FIELD_LABELS[control.name] || prettify(control.name || "campo")} (valor fuera de rango)`);
    }
  }

  return missing;
}

/** Id de la ruta de respaldo que se vuelve a intentar (lo usa el próximo envío del formulario). */
let reintentoPendiente = null;

function buildPayload(formData) {
  return {
    sector_previo: formData.get("sector_previo"),
    anios_experiencia: Number(formData.get("anios_experiencia")),
    habilidades: formData.getAll("habilidades"),
    disponibilidad_horaria: formData.get("disponibilidad_horaria"),
    interes: formData.get("interes"),
    rango_edad: formData.get("rango_edad"),
    nivel_educativo: formData.get("nivel_educativo"),
    situacion_actual: formData.get("situacion_actual"),
    personas_a_cargo: formData.get("personas_a_cargo"),
    comentario_libre: (formData.get("comentario_libre") || "").toString().trim(),
  };
}

/** Pantalla de espera: Ofi "piensa" mientras se arma la ruta. */
function renderPensando() {
  const frases = [
    "Leyendo tu perfil",
    "Repasando los cursos de Río Grande",
    "Cruzando tus habilidades con cada propuesta",
    "Ordenando tus mejores opciones",
  ];
  resultsPanel.innerHTML = `
    <div class="pn" id="pensando" role="status" aria-live="polite">
      <div class="pn-ofi">${OfiUI.mascota("pensando", "ofi--xl")}</div>
      <h2 class="pn-t"><span id="pn-frase">${frases[0]}</span><span class="pn-dots" aria-hidden="true"><i></i><i></i><i></i></span></h2>
      <p class="pn-s">Estoy comparando lo que me contaste con los cursos, talleres y carreras de la ciudad.</p>
      <ol class="pn-etapas">
        <li class="pn-etapa"><span class="pn-check" aria-hidden="true"></span>Leo tu experiencia y lo que sabés hacer</li>
        <li class="pn-etapa"><span class="pn-check" aria-hidden="true"></span>Consulto los datos laborales de la ciudad</li>
        <li class="pn-etapa"><span class="pn-check" aria-hidden="true"></span>Busco en el catálogo de cursos</li>
        <li class="pn-etapa"><span class="pn-check" aria-hidden="true"></span>Armo tu ruta personalizada</li>
      </ol>
      <div class="pn-barra" aria-hidden="true"><i></i></div>
    </div>`;
  const etapas = resultsPanel.querySelectorAll(".pn-etapa");
  const frase = resultsPanel.querySelector("#pn-frase");
  etapas.forEach((etapa, i) => {
    setTimeout(() => { etapa.classList.add("is-activa"); if (frase) frase.textContent = frases[i]; }, 500 + i * 1600);
    setTimeout(() => { etapa.classList.remove("is-activa"); etapa.classList.add("is-lista"); }, 500 + i * 1600 + 1500);
  });
}

/** Deja la pantalla de espera centrada y completa a la vista (sin saltos ni cortes contra el encabezado). */
function centrarPensando() {
  requestAnimationFrame(() => requestAnimationFrame(() => {
    const el = document.querySelector("#pensando");
    if (!el) return;
    const cab = document.querySelector("[data-header]");
    const alto = (cab ? cab.offsetHeight : 90) + 14;
    const r = el.getBoundingClientRect();
    const sobra = Math.max(0, (window.innerHeight - alto - r.height) / 2);
    window.scrollTo({ top: Math.max(0, window.scrollY + r.top - alto - sobra), behavior: movimientoActivo() ? "smooth" : "auto" });
  }));
}

/** Lleva la vista al comienzo del resultado, debajo del encabezado fijo. */
function irAlResultado() {
  requestAnimationFrame(() => {
    const el = resultsPanel.querySelector(".rs-aviso, .rs-head");
    if (!el) return;
    const cab = document.querySelector("[data-header]");
    const alto = (cab ? cab.offsetHeight : 90) + 18;
    window.scrollTo({ top: Math.max(0, window.scrollY + el.getBoundingClientRect().top - alto), behavior: movimientoActivo() ? "smooth" : "auto" });
  });
}

/** Cierra la pantalla de espera con un fundido antes de mostrar las tarjetas. */
async function cerrarPensando() {
  const p = document.querySelector("#pensando");
  if (!p) return;
  const o = p.querySelector("svg.ofi");
  if (o) o.setAttribute("data-estado", "contenta");
  const frase = p.querySelector("#pn-frase");
  if (frase) frase.textContent = "¡Listo!";
  p.querySelectorAll(".pn-etapa").forEach((e) => { e.classList.remove("is-activa"); e.classList.add("is-lista"); });
  const barra = p.querySelector(".pn-barra i");
  if (barra) { barra.style.animation = "none"; barra.style.transition = "transform .45s ease"; barra.style.transform = "scaleX(1)"; }
  await pausa(650);
  p.classList.add("is-saliendo");
  await pausa(450);
  p.remove();
}

function columnasParaTarjetas(cantidad) {
  if (cantidad <= 3) return Math.max(1, cantidad);
  return cantidad === 4 ? 2 : 3;
}

function nivelAfinidad(puntaje) {
  if (puntaje >= 70) return { clase: "alta", texto: "Afinidad alta" };
  if (puntaje >= 40) return { clase: "media", texto: "Afinidad media" };
  return { clase: "base", texto: "Afinidad básica" };
}

/** Medidor de afinidad de la tarjeta: número, barra y nivel en palabras. */
function listaDeMotivos(texto) {
  return String(texto || "")
    .split(/;|\n/)
    .map((m) => m.trim().replace(/[.\s]+$/, ""))
    .filter(Boolean)
    .map((m) => m.charAt(0).toUpperCase() + m.slice(1));
}

/** Anillo de afinidad de la tarjeta: número dentro y nivel en palabras. */
function renderAfinidad(valor) {
  const numero = Number(valor);
  if (!Number.isFinite(numero)) return "";
  const puntaje = Math.max(0, Math.min(100, Math.round(numero)));
  const nivel = nivelAfinidad(puntaje);
  const C = 2 * Math.PI * 26;
  return `
    <div class="rc-gauge rc-gauge--${nivel.clase}" role="img" aria-label="Afinidad ${puntaje} de 100" title="Afinidad: coincidencia entre tu perfil y este curso, de 0 a 100">
      <svg viewBox="0 0 64 64" aria-hidden="true"><circle cx="32" cy="32" r="26" class="g-bg"/><circle cx="32" cy="32" r="26" class="g-fg" style="--c:${C.toFixed(1)};--o:${(C * (1 - puntaje / 100)).toFixed(1)}"/></svg>
      <b data-count="${puntaje}">${puntaje}</b>
    </div>`;
}

function renderMotivos(justificacion) {
  const motivos = listaDeMotivos(justificacion);
  if (!motivos.length) return `<div class="rc-why rc-why--vacio"></div>`;
  return `
    <div class="rc-why">
      <p class="rc-why__t">Por qué te lo recomendamos</p>
      <ul>${motivos.map((m) => `<li>${escapeHtml(m)}</li>`).join("")}</ul>
    </div>`;
}

const CRITERIOS_AFINIDAD = [
  ["briefcase", "Rubro previo", 25, "El curso se relaciona con el rubro donde ya trabajaste."],
  ["wrench", "Habilidades", 25, "Usa habilidades que marcaste como propias."],
  ["heart", "Interés", 20, "Trata temas del área que elegiste."],
  ["clock", "Flexibilidad", 10, "Se puede cursar en horarios o modalidad flexibles."],
  ["message-square", "Tu comentario", 7, "Se relaciona con lo que escribiste."],
  ["calendar", "Horario", 5, "Coincide con el tiempo que tenés disponible."],
  ["graduation-cap", "Estudios", 5, "Es adecuado para tu nivel de estudios."],
  ["user", "Edad", 5, "La edad que pide el curso es compatible con la tuya."],
];

/** Explica la afinidad de forma sobria: una barra tocable y, aparte, cómo leer el puntaje. Pesos de EvaluacionService.puntuarCurso. */
function renderExplicacionAfinidad() {
  const niveles = [
    ["alta", "70 a 100", "Afinidad alta", "Coincide con varios aspectos de tu perfil. Es una buena primera opción para consultar."],
    ["media", "40 a 69", "Afinidad media", "Coincide con algunos aspectos. Conviene leer el detalle y comparar con otras opciones."],
    ["base", "0 a 39", "Afinidad básica", "Es una alternativa general, aunque coincide poco con tu perfil."],
  ];
  return `
    <section class="rs-afin" data-afin>
      <div class="rs-afin__txt">
        <h3>Cómo se calcula la afinidad</h3>
        <p>Es un puntaje de <strong>0 a 100</strong> que muestra cuánto coincide cada curso con lo que me contaste. Cada coincidencia suma puntos y, cuantos más sume, más arriba aparece. Tocá cada tramo para ver qué mide.</p>
      </div>
      <div class="rs-afin__barra" role="list">
        ${CRITERIOS_AFINIDAD.map(([, nombre, pts], i) => `<button type="button" role="listitem" class="rs-seg" style="flex:${pts}" data-i="${i}" aria-label="${nombre}, hasta ${pts} puntos"><span>${pts}</span></button>`).join("")}
      </div>
      <div class="rs-afin__detalle" data-afin-detalle aria-live="polite"></div>
      <details class="rs-afin__niveles">
        <summary>Cómo leer tu puntaje</summary>
        <div class="rs-afin__grid">
          ${niveles.map(([clase, rango, titulo, desc]) => `
            <div class="rs-nivel rs-nivel--${clase}"><span>${rango}</span><strong>${titulo}</strong><small>${desc}</small></div>`).join("")}
        </div>
        <p class="rs-afin__nota"><i data-icon="info"></i><span>Es una orientación, no una predicción: no asegura que te acepten ni que consigas trabajo. La suma de los criterios puede superar 100, por eso el resultado se limita a 100. Confirmá siempre los datos con cada institución.</span></p>
      </details>
    </section>`;
}

function activarExplicacionAfinidad(raiz) {
  const bloque = raiz.querySelector("[data-afin]");
  if (!bloque) return;
  const detalle = bloque.querySelector("[data-afin-detalle]");
  const mostrar = (i) => {
    const [icono, nombre, pts, desc] = CRITERIOS_AFINIDAD[i];
    bloque.querySelectorAll(".rs-seg").forEach((s) => s.classList.toggle("is-on", Number(s.dataset.i) === i));
    detalle.innerHTML = `<span class="rs-afin__ic"><i data-icon="${icono}"></i></span><div><b>${nombre} <em>hasta ${pts} puntos</em></b><p>${desc}</p></div>`;
  };
  bloque.querySelectorAll(".rs-seg").forEach((s) => {
    s.addEventListener("click", () => mostrar(Number(s.dataset.i)));
    s.addEventListener("mouseenter", () => mostrar(Number(s.dataset.i)));
    s.addEventListener("focus", () => mostrar(Number(s.dataset.i)));
  });
  mostrar(0);
}

/** Los números de las tarjetas suben hasta su valor; los anillos se llenan solos por CSS. */
function animarNumeros(raiz) {
  raiz.querySelectorAll("[data-count]").forEach((el, k) => {
    const destino = Number(el.dataset.count);
    if (!movimientoActivo()) { el.textContent = destino; return; }
    const demora = 350 + (Number(el.closest(".rc")?.style.getPropertyValue("--i")) || k) * 140;
    const dur = 900;
    el.textContent = "0";
    setTimeout(() => {
      const t0 = performance.now();
      const paso = (t) => {
        const p = Math.min(1, (t - t0) / dur);
        el.textContent = Math.round(destino * (1 - Math.pow(1 - p, 3)));
        if (p < 1) requestAnimationFrame(paso);
      };
      requestAnimationFrame(paso);
    }, demora);
  });
}

/** Brillo que sigue al mouse sobre cada tarjeta. */
function activarBrilloTarjetas(raiz) {
  raiz.querySelectorAll(".rc").forEach((card) => {
    card.addEventListener("pointermove", (e) => {
      const r = card.getBoundingClientRect();
      card.style.setProperty("--mx", `${e.clientX - r.left}px`);
      card.style.setProperty("--my", `${e.clientY - r.top}px`);
    });
  });
}

function renderResults(data, isOffline = false) {
  const cleanData = sanitizeGeneratedData(data || {});
  const sectores = Array.isArray(cleanData.sectores) ? cleanData.sectores : [];
  const cursos = Array.isArray(cleanData.cursos_relevantes) ? cleanData.cursos_relevantes : [];
  const planRaw = typeof cleanData.plan_personalizado === "string" ? cleanData.plan_personalizado : "Plan no disponible.";
  const plan = normalizePlanMarkdown(quitarIdsInternos(planRaw));
  cursos.forEach((c) => { if (typeof c.justificacion === "string") c.justificacion = quitarIdsInternos(c.justificacion); });
  const modoAnalisis = String(cleanData.modo_analisis || (isOffline ? "LOCAL" : "NO_INFORMADO")).toUpperCase();
  const usoIA = modoAnalisis === "GEMINI";
  const advertencia = typeof cleanData.advertencia === "string" ? cleanData.advertencia : "";

  // Guardar para descarga/envío por email. El servidor arma el correo con este ID.
  const evaluacionId = Number.isInteger(cleanData.evaluacion_id) ? cleanData.evaluacion_id : null;
  lastResultData = { sectores, cursos, plan, evaluacionId, modoAnalisis, advertencia };
  lastResultPerfil = collectPerfilFromForm();

  // Cuando el sistema de análisis no pudo procesar todo, Ofi lo dice con sus palabras y entrega igual una respuesta.
  const avisoRespaldo = usoIA ? "" : `
    <div class="rs-aviso" role="status">
      <div class="rs-aviso__ic" aria-hidden="true"><i data-icon="wifi-off"></i></div>
      <div class="rs-aviso__txt">
        <strong>Mi sistema no está pudiendo procesar toda la información en este momento.</strong>
        <p>Pero no te voy a dejar sin una respuesta: armé esta orientación con el catálogo de cursos de Río Grande y mis reglas de respaldo. Es más simple que mi análisis completo. Si querés, volvé a intentarlo en unos minutos.</p>
        <button type="button" class="oh-btn oh-btn--ghost oh-btn--sm" data-reintentar><i data-icon="refresh"></i>Volver a intentar con mi análisis completo</button>
      </div>
    </div>`;

  const cantidad = cursos.length;
  const titulo = usoIA ? "Tu ruta de formación está lista" : "Tu orientación de formación";
  const subtitulo = cantidad
    ? `${usoIA ? "Estudié tu perfil y encontré" : "Encontré"} ${cantidad} ${cantidad === 1 ? "opción" : "opciones"} en Río Grande, de mayor a menor afinidad con vos.`
    : "No encontré cursos con relación suficiente en el catálogo, pero te dejo una orientación general.";

  resultsPanel.innerHTML = `
    <div class="rs">
      ${avisoRespaldo}
      <header class="rs-head">
        <div class="rs-head__ofi">${OfiUI.mascota(usoIA ? "contenta" : "espera", "ofi--lg")}</div>
        <div>
          <p class="rs-kicker"><i data-icon="check"></i>Resultado</p>
          <h2>${titulo}</h2>
          <p class="rs-sub">${subtitulo}</p>
        </div>
      </header>

      ${sectores.length ? `
      <section class="rs-areas" aria-label="Áreas sugeridas">
        <p class="rs-areas__t"><i data-icon="compass"></i>Áreas sugeridas para vos</p>
        <ul>${sectores.map((s, i) => `<li style="--i:${i}">${escapeHtml(formatSectorLabel(s))}</li>`).join("")}</ul>
      </section>` : ""}

      <div class="rs-cards" data-cols="${columnasParaTarjetas(cantidad)}">
        ${cursos.map((c, i) => {
          const nivel = nivelAfinidad(Number(c.puntaje_compatibilidad) || 0);
          const url = isUsableCourseUrl(c.url_fuente) ? escapeHtml(c.url_fuente) : "";
          return `
          <article class="rc rc--${nivel.clase}" style="--i:${i}">
            <div class="rc-top">
              ${renderAfinidad(c.puntaje_compatibilidad)}
              <div class="rc-tags">
                ${c.rubro ? `<span class="rc-pill">${escapeHtml(c.rubro)}</span>` : ""}
                <span class="rc-tipo">${escapeHtml(prettify(c.tipo || "curso"))}</span>
                <span class="rc-nivel">${nivel.texto}</span>
              </div>
            </div>
            <h4 class="rc-title">${url
              ? `<a href="${url}" target="_blank" rel="noopener" title="Abrir la página del curso">${escapeHtml(c.nombre || "Curso")}<i data-icon="arrow-up-right"></i></a>`
              : escapeHtml(c.nombre || "Curso")}</h4>
            <p class="rc-inst"><i data-icon="building"></i>${escapeHtml(c.institucion || "Institución a confirmar")}</p>
            ${renderMotivos(c.justificacion)}
            <ul class="rc-det">
              ${renderDetailItem("clock", "Horario", c.horario)}
              ${renderDetailItem("monitor", "Modalidad", textoModalidad(c.modalidad))}
              ${renderDetailItem("check-circle", "Estado", formatCourseStatus(c.estado, c.cupo))}
              ${renderDetailItem("user", "Edad", c.edad || "No informada; confirmar con la institución")}
              ${renderDetailItemSiExiste("map-pin", "Lugar", c.lugar)}
              ${renderDetailItemSiExiste("book-open", "Materias", c.cantidad_materias)}
              ${renderDetailItemSiExiste("list", "Requisitos", c.requisitos)}
              ${renderDetailItemSiExiste("smartphone", "Contacto", c.institucion_telefono)}
            </ul>
            ${url ? `<a class="rc-link" href="${url}" target="_blank" rel="noopener">Ver inscripción<i data-icon="arrow-up-right"></i></a>` : `<span class="rc-link rc-link--off">Consultá la inscripción en la institución</span>`}
          </article>`;
        }).join("")}
      </div>

      ${cantidad ? renderExplicacionAfinidad() : ""}

      <section class="rs-bloque">
        <h3 class="rs-bloque__t">Tu plan, paso a paso</h3>
        <div class="rs-plan"><div id="plan-content"></div></div>
      </section>

      <section class="rs-bloque rs-save">
        <h3 class="rs-bloque__t">Guardá tu ruta</h3>
        <p class="save-intro">Si querés volver a consultarla más tarde, podés <strong>guardarla como PDF</strong> o <strong>enviártela por email</strong>.</p>
        <div class="save-grid">
          <button type="button" class="save-action save-action-download" id="download-result-btn">
            <i data-icon="download"></i>
            <span><strong>Descargar como PDF</strong><small>Se abre la vista previa para guardar</small></span>
          </button>
          <form class="save-action save-action-email" id="email-form" novalidate>
            <label class="save-email-label" for="result-email">
              <i data-icon="mail"></i>
              <span><strong>Recibirla por email</strong>
              <small>${currentAccount ? `Se enviará a ${escapeHtml(currentAccount.email)}, el correo de tu cuenta` : "Te llega con todos los cursos y el plan"}</small></span>
            </label>
            <div class="save-email-row">
              ${currentAccount ? "" : '<input type="email" id="result-email" placeholder="tu@email.com" required autocomplete="email" />'}
              <button type="submit" class="save-email-btn" id="send-email-btn">Enviar</button>
            </div>
            <p class="save-email-status" id="email-status" role="status" aria-live="polite"></p>
          </form>
        </div>
      </section>

      <div class="rs-final">
        <button type="button" class="oh-btn oh-btn--ghost" onclick="handleReset()"><i data-icon="refresh"></i>Hacer una nueva consulta con Ofi</button>
      </div>
    </div>
  `;

  const planContent = document.querySelector("#plan-content");
  if (planContent) {
    try {
      planContent.innerHTML = renderSafeMarkdown(plan);
      // Si el armado visual de las secciones fallara, el plan igual queda legible y con formato.
      try { darFormaAlPlan(planContent); acomodarPlan(planContent); } catch (errorVisual) { console.warn("Plan sin tarjetas:", errorVisual); }
    } catch {
      planContent.innerHTML = `<p>${escapeHtml(plan)}</p>`;
    }
  }

  const downloadBtn = document.querySelector("#download-result-btn");
  if (downloadBtn) downloadBtn.addEventListener("click", handleDownloadResult);
  const emailForm = document.querySelector("#email-form");
  if (emailForm) emailForm.addEventListener("submit", handleSendEmail);
  const reintentar = resultsPanel.querySelector("[data-reintentar]");
  if (reintentar) reintentar.addEventListener("click", () => {
    reintentoPendiente = lastResultData && lastResultData.evaluacionId ? lastResultData.evaluacionId : null;
    form.requestSubmit();
  });

  activarExplicacionAfinidad(resultsPanel);
  activarBrilloTarjetas(resultsPanel);
  animarNumeros(resultsPanel);
  // Los bloques de abajo aparecen al llegar a ellos.
  resultsPanel.querySelectorAll(".rs-afin, .rs-bloque, .rs-final, .rs-areas").forEach((el) => el.setAttribute("data-reveal", ""));
  if (window.OficIAReveal) window.OficIAReveal(resultsPanel);
  document.dispatchEvent(new CustomEvent("ofi:resultado", { detail: { ia: usoIA, cantidad, evaluacionId } }));
  irAlResultado();
}

function collectPerfilFromForm() {
  const fd = new FormData(form);
  return {
    sector_previo: fd.get("sector_previo") || "",
    anios_experiencia: fd.get("anios_experiencia") || "",
    habilidades: fd.getAll("habilidades"),
    disponibilidad_horaria: fd.get("disponibilidad_horaria") || "",
    interes: fd.get("interes") || "",
    rango_edad: fd.get("rango_edad") || "",
    nivel_educativo: fd.get("nivel_educativo") || "",
    situacion_actual: fd.get("situacion_actual") || "",
    personas_a_cargo: fd.get("personas_a_cargo") || "",
    comentario_libre: (fd.get("comentario_libre") || "").toString().trim(),
  };
}

/** Texto visible de una respuesta: el mismo que la persona eligió en el formulario. */
function textoDeRespuesta(nombre, valor) {
  if (!valor) return "—";
  const campo = form.querySelector(`[name="${nombre}"]`);
  if (campo && campo.tagName === "SELECT") {
    const opcion = Array.from(campo.options).find((o) => o.value === valor);
    if (opcion) return opcion.textContent.trim();
  }
  const radio = form.querySelector(`input[name="${nombre}"][value="${CSS.escape(String(valor))}"]`);
  const etiqueta = radio && radio.closest("label") ? radio.closest("label").querySelector("b") : null;
  return etiqueta ? etiqueta.textContent.trim() : prettify(valor);
}

/** Nombre sugerido del PDF: el navegador lo toma del título del documento. */
function nombreArchivoRuta() {
  const hoy = new Date();
  const fecha = `${hoy.getFullYear()}-${String(hoy.getMonth() + 1).padStart(2, "0")}-${String(hoy.getDate()).padStart(2, "0")}`;
  return `OficIA-Ruta-de-formacion-${fecha}`;
}

function buildResultHTML() {
  if (!lastResultData) return "";
  const { sectores, cursos, plan, modoAnalisis } = lastResultData;
  const perfil = lastResultPerfil || {};
  const contenedor = document.createElement("div");
  contenedor.innerHTML = renderSafeMarkdown(plan);
  try { darFormaAlPlan(contenedor); } catch { /* el plan queda sin tarjetas pero legible */ }
  const fecha = new Date().toLocaleString("es-AR", { dateStyle: "long", timeStyle: "short" });
  const conIA = modoAnalisis === "GEMINI";
  const fila = (titulo, valor) => `<div><dt>${escapeHtml(titulo)}</dt><dd>${escapeHtml(valor || "—")}</dd></div>`;
  const marca = `<svg viewBox="0 0 96 96" width="46" height="46" aria-hidden="true"><rect x="6" y="6" width="84" height="84" rx="24" fill="#ffffff" opacity=".16"/><path d="M28 64 L48 30 L68 54" fill="none" stroke="#ffffff" stroke-width="6" stroke-linecap="round" stroke-linejoin="round" opacity=".85"/><circle cx="28" cy="64" r="10" fill="#ff9166"/><circle cx="48" cy="30" r="10" fill="#ffb08f"/><circle cx="68" cy="54" r="10" fill="#79bde6"/><circle cx="48" cy="30" r="4" fill="#0f2a40"/></svg>`;

  return `<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${nombreArchivoRuta()}</title>
<style>
  @page { size: A4; margin: 14mm 14mm 16mm; }
  * { box-sizing: border-box; }
  html { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
  body { font-family: "Segoe UI", "Albert Sans", Roboto, Arial, sans-serif; max-width: 800px; margin: 28px auto; padding: 0 24px; color: #13222d; line-height: 1.5; font-size: 14px; background: #fff; }
  svg { max-width: 100%; }
  .oh-i { width: 16px; height: 16px; flex: none; vertical-align: -3px; }
  .hint { background: #eef6fb; border: 1px solid #b6d6e8; border-radius: 10px; padding: 10px 16px; margin-bottom: 18px; font-size: 13px; color: #174d6b; }
  header.portada { display: flex; align-items: center; gap: 16px; background: #0f2a40; color: #fff; padding: 22px 26px; border-radius: 16px; border-bottom: 5px solid #ff9166; }
  header.portada h1 { margin: 0 0 4px; font-size: 24px; letter-spacing: -.01em; }
  header.portada p { margin: 0; opacity: .9; font-size: 13px; }
  .nota { margin: 14px 0 0; padding: 11px 15px; border-radius: 10px; font-size: 13px; background: #fbe9e0; border: 1px solid #f2b79d; color: #7a2a0b; }
  .nota.ok { background: #e8f4fa; border-color: #b6d6e8; color: #174d6b; }
  h2.titulo { margin: 26px 0 10px; font-size: 17px; color: #0f2a40; padding-bottom: 6px; border-bottom: 2px solid #ff9166; break-after: avoid; page-break-after: avoid; }
  dl.perfil { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 22px; margin: 0; padding: 16px 18px; background: #f1f6f9; border-radius: 12px; break-inside: avoid; }
  dl.perfil dt { font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: .05em; color: #4a6070; }
  dl.perfil dd { margin: 2px 0 0; font-weight: 600; }
  .areas { display: flex; flex-wrap: wrap; gap: 8px; }
  .areas span { padding: 5px 13px; border-radius: 999px; background: #e3f0f8; color: #174d6b; font-weight: 700; font-size: 13px; }
  .curso { position: relative; padding: 14px 16px 12px; margin: 0 0 10px; border: 1px solid #d3dde5; border-left: 5px solid #bf3f12; border-radius: 12px; break-inside: avoid; page-break-inside: avoid; }
  .curso .cab { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }
  .curso h3 { margin: 0 0 2px; font-size: 16px; line-height: 1.25; }
  .curso .inst { color: #4a6070; font-size: 13px; }
  .curso .afinidad { flex: none; text-align: center; min-width: 78px; padding: 5px 10px; border-radius: 10px; background: #fbe9e0; color: #7a2a0b; font-weight: 800; font-size: 18px; line-height: 1.1; }
  .curso .afinidad small { display: block; font-size: 10px; font-weight: 700; letter-spacing: .05em; text-transform: uppercase; }
  .curso .motivo { margin: 8px 0 4px; font-size: 13px; }
  .curso .motivo strong { display: block; margin-bottom: 2px; }
  .curso .motivo ul { margin: 0; padding-left: 18px; }
  .curso .meta { margin-top: 6px; font-size: 12.5px; color: #2d4151; }
  a { color: #1f6f9a; }
  .plan { display: block; }
  .oh-plan-section { padding: 13px 16px; margin: 0 0 11px; border: 1px solid #d3dde5; border-radius: 12px; break-inside: avoid; page-break-inside: avoid; background: #fff; }
  .oh-plan-section > h2, .oh-plan-section > h3, .oh-plan-section > h4 { display: flex; align-items: center; gap: 9px; margin: 0 0 8px; font-size: 15px; color: #0f2a40; break-after: avoid; }
  .oh-plan-section__icon { display: inline-grid; place-items: center; width: 28px; height: 28px; border-radius: 8px; background: #fbe9e0; color: #bf3f12; flex: none; }
  .oh-plan-section p, .oh-plan-section li { font-size: 13.5px; margin: 0 0 6px; }
  .oh-plan-section ul, .oh-plan-section ol { margin: 0; padding-left: 20px; }
  .oh-plan-section--pasos { border: 2px solid #bf3f12; background: #fdf4ef; }
  .oh-plan-section--aviso { background: #fff8e1; border-color: #f2cf63; }
  .oh-plan-section--datos { background: #f1f6f9; }
  .oh-plan-section--cursos > ul > li { list-style: none; margin: 0 0 10px; padding: 0 0 8px; border-bottom: 1px dashed #d3dde5; }
  .oh-plan-section--cursos > ul { padding-left: 0; }
  .oh-plan-inst { display: flex; align-items: center; gap: 6px; color: #4a6070; font-size: 12.5px; margin: 2px 0 4px; }
  .oh-plan-motivo { margin: 0; padding-left: 18px; }
  .oh-datos-intro, .oh-datos-nota { font-size: 13px; color: #2d4151; }
  .oh-pasos { display: grid; gap: 8px; }
  .paso-c { display: flex; gap: 10px; border: 1px solid #d3dde5; border-radius: 10px; padding: 9px 12px; background: #fff; break-inside: avoid; }
  .paso-c__n { flex: none; width: 24px; height: 24px; border-radius: 50%; background: #bf3f12; color: #fff; font-weight: 800; font-size: 12px; display: grid; place-items: center; }
  .paso-c__t { margin: 1px 0 4px; font-size: 14px; }
  .paso-c__filas { list-style: none; margin: 0; padding: 0 !important; }
  .paso-c__filas li { margin: 0 0 3px; font-size: 12.5px; }
  .pc-l { font-weight: 700; margin-right: 6px; }
  .oh-plan-desc { font-size: 12.5px; }
  .oh-datos-tiles { list-style: none; padding: 0 !important; display: flex; gap: 10px; flex-wrap: wrap; margin: 6px 0 4px; }
  .oh-datos-tiles li { flex: 1 1 200px; border: 1px solid #d3dde5; border-radius: 10px; padding: 10px 12px; background: #fff; }
  .dato-big { display: block; font-size: 22px; color: #bf3f12; line-height: 1.1; }
  .dato-txt { display: block; font-size: 12.5px; color: #2d4151; margin-top: 3px; }
  .oh-dato-fuente { display: block; font-size: 11.5px; color: #4a6070; margin-top: 1px; }
  ol.oh-timeline { list-style: none; padding: 0; margin: 0; counter-reset: paso; }
  ol.oh-timeline li { position: relative; counter-increment: paso; padding: 6px 0 6px 40px; margin: 0; }
  ol.oh-timeline li::before { content: counter(paso); position: absolute; left: 0; top: 4px; width: 27px; height: 27px; border-radius: 50%; background: #bf3f12; color: #fff; font-weight: 800; display: grid; place-items: center; font-size: 13px; }
  footer.pie { margin-top: 26px; padding-top: 12px; border-top: 1px solid #d3dde5; color: #4a6070; font-size: 11.5px; text-align: center; break-inside: avoid; }
  footer.pie p { margin: 2px 0; }
  @media print { .hint { display: none; } body { margin: 0 auto; padding: 0; max-width: none; } }
</style>
</head>
<body>
<div class="hint">Para guardar como PDF: <strong>Ctrl+P</strong> → en "Destino" elegí <strong>Guardar como PDF</strong>. En el celular: menú → Imprimir.</div>
<header class="portada">
  ${marca}
  <div>
    <h1>OficIA · Tu ruta de formación</h1>
    <p>Armada por Ofi el ${escapeHtml(fecha)} · Río Grande, Tierra del Fuego</p>
  </div>
</header>
<p class="nota ${conIA ? "ok" : ""}">
  ${conIA ? "<strong>Ruta armada por Ofi,</strong> la inteligencia artificial de OficIA, a partir de tus respuestas y del catálogo de cursos de Río Grande."
          : "<strong>Orientación de respaldo.</strong> En ese momento el sistema de análisis de Ofi no pudo procesar toda la información, así que esta ruta se armó con el catálogo de cursos y reglas simples."}
</p>

<h2 class="titulo">Tu perfil</h2>
<dl class="perfil">
  ${fila("Rubro", textoDeRespuesta("sector_previo", perfil.sector_previo))}
  ${fila("Años de experiencia", String(perfil.anios_experiencia ?? ""))}
  ${fila("Nivel educativo", textoDeRespuesta("nivel_educativo", perfil.nivel_educativo))}
  ${fila("Situación actual", textoDeRespuesta("situacion_actual", perfil.situacion_actual))}
  ${fila("Tiempo disponible", textoDeRespuesta("disponibilidad_horaria", perfil.disponibilidad_horaria))}
  ${fila("Interés", textoDeRespuesta("interes", perfil.interes))}
  ${fila("Habilidades", (perfil.habilidades || []).join(", "))}
  ${fila("Edad", textoDeRespuesta("rango_edad", perfil.rango_edad))}
</dl>

${sectores.length ? `<h2 class="titulo">Áreas sugeridas</h2>
<div class="areas">${sectores.map((s) => `<span>${escapeHtml(formatSectorLabel(s))}</span>`).join("")}</div>` : ""}

<h2 class="titulo">Cursos sugeridos para vos</h2>
${cursos.length ? cursos.map((c) => {
  const pts = Number(c.puntaje_compatibilidad);
  const motivos = listaDeMotivos(c.justificacion);
  return `
<div class="curso">
  <div class="cab">
    <div>
      <h3>${escapeHtml(c.nombre || "")}</h3>
      <div class="inst">${escapeHtml(c.institucion || "")}</div>
    </div>
    ${Number.isFinite(pts) ? `<div class="afinidad"><small>Afinidad</small>${Math.round(pts)}/100</div>` : ""}
  </div>
  ${motivos.length ? `<div class="motivo"><strong>Por qué te lo recomendamos</strong><ul>${motivos.map((m) => `<li>${escapeHtml(m)}</li>`).join("")}</ul></div>` : ""}
  <div class="meta">
    ${[c.modalidad ? `Modalidad: ${escapeHtml(textoModalidad(c.modalidad))}` : "",
       c.horario ? `Horario: ${escapeHtml(c.horario)}` : "",
       c.edad ? `Edad: ${escapeHtml(c.edad)}` : ""].filter(Boolean).join(" · ")}
  </div>
  ${isUsableCourseUrl(c.url_fuente) ? `<div class="meta"><a href="${escapeHtml(c.url_fuente)}">Ver la fuente del curso</a></div>` : ""}
</div>`;
}).join("") : "<p>No hubo cursos con relación suficiente en el catálogo.</p>"}

<h2 class="titulo">Tu plan y próximos pasos</h2>
<div class="plan">${contenedor.innerHTML}</div>

<footer class="pie">
  <p><strong>OficIA</strong> · Proyecto educativo · CENT 35, Río Grande, Tierra del Fuego</p>
  <p>OficIA orienta; no inscribe ni garantiza vacantes. Confirmá fechas, cupos y requisitos con cada institución.</p>
</footer>
</body>
</html>`;
}

function handleDownloadResult() {
  const html = buildResultHTML();
  if (!html) return;
  const w = window.open("", "_blank");
  if (!w) {
    // Si el navegador bloquea pestañas emergentes, imprimimos desde un marco
    // temporal para que la persona pueda elegir "Guardar como PDF" igualmente.
    const frame = document.createElement("iframe");
    frame.title = "Vista para guardar la ruta OficIA como PDF";
    frame.style.position = "fixed";
    frame.style.width = "1px";
    frame.style.height = "1px";
    frame.style.opacity = "0";
    document.body.appendChild(frame);
    frame.contentDocument.open();
    frame.contentDocument.write(html);
    frame.contentDocument.close();
    // Al imprimir un marco, el navegador sugiere el nombre del documento principal.
    const tituloOriginal = document.title;
    document.title = nombreArchivoRuta();
    setTimeout(() => {
      frame.contentWindow.focus();
      frame.contentWindow.print();
      frame.contentWindow.addEventListener("afterprint", () => {
        frame.remove();
        document.title = tituloOriginal;
      }, { once: true });
    }, 450);
    return;
  }
  w.document.write(html);
  w.document.close();
  // Esperamos a que cargue el DOM antes de imprimir
  setTimeout(() => { w.print(); }, 600);
}

async function handleSendEmail(event) {
  event.preventDefault();
  const emailInput = document.querySelector("#result-email");
  const statusEl = document.querySelector("#email-status");
  const sendBtn = document.querySelector("#send-email-btn");
  if (!statusEl || !sendBtn) return;

  const email = currentAccount ? currentAccount.email : String(emailInput?.value || "").trim();
  if (!lastResultData || !lastResultData.evaluacionId) {
    // La orientación de respaldo del navegador no quedó guardada en el servidor.
    statusEl.innerHTML = 'Esta orientación se armó sin conexión con el servidor y no puede enviarse por correo. <button type="button" class="save-email-fallback" id="fallback-download">Guardala como PDF</button>.';
    statusEl.className = "save-email-status is-error";
    const fallback = document.querySelector("#fallback-download");
    if (fallback) fallback.addEventListener("click", handleDownloadResult);
    return;
  }
  if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    statusEl.textContent = "Ingresá un email válido para poder enviarte la ruta.";
    statusEl.className = "save-email-status is-error";
    emailInput?.focus();
    return;
  }

  sendBtn.disabled = true;
  const originalText = sendBtn.textContent;
  sendBtn.innerHTML = '<span class="save-email-spinner"></span>Enviando...';
  statusEl.textContent = "Enviando tu ruta a " + email + "...";
  statusEl.className = "save-email-status is-pending";

  try {
    // Sólo viaja el ID: el servidor arma el correo con la ruta guardada y su sesión.
    const response = await fetchWithTimeout(EMAIL_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: currentAccount ? null : email, evaluacion_id: lastResultData.evaluacionId }),
    }, 25000);

    if (response.ok) {
      statusEl.textContent = "¡Listo! Revisá tu casilla (incluyendo SPAM). Te llegó tu ruta a " + email + ".";
      statusEl.className = "save-email-status is-success";
      sendBtn.textContent = "Enviado";
      return;
    }

    const errBody = await readError(response);
    throw new Error(errBody || "El servidor no pudo enviar el email.");
  } catch (err) {
    statusEl.innerHTML = `No pudimos enviar el email (${escapeHtml(err.message)}). <button type="button" class="save-email-fallback" id="fallback-download">Guardar o imprimir la ruta</button> y elegí "Guardar como PDF".`;
    statusEl.className = "save-email-status is-error";
    const fallback = document.querySelector("#fallback-download");
    if (fallback) fallback.addEventListener("click", handleDownloadResult);
    sendBtn.disabled = false;
    sendBtn.textContent = originalText;
  }
}

async function readError(response) {
  try {
    const data = await response.json();
    const raw = data.detail || data.mensaje || data.message || response.statusText;
    if (Array.isArray(raw)) {
      return raw.map((d) => (typeof d === "object" ? (d.msg || JSON.stringify(d)) : String(d))).join("; ");
    }
    return String(raw);
  } catch {
    return response.statusText;
  }
}

async function buildLocalRecommendation(formData, originalError) {
  const cursos = await loadLocalCourses();
  const perfil = buildPayload(formData);
  const sector = String(perfil.sector_previo || "").trim();
  const sectores = recommendSectors(sector, perfil.interes);
  const cursosRelevantes = pickCoursesForSector(cursos, sector, sectores, perfil);

  return {
    sectores,
    cursos_relevantes: cursosRelevantes,
    plan_personalizado: buildLocalPlan(perfil, sectores, cursosRelevantes, originalError),
    modo_analisis: "LOCAL",
    advertencia: "Mi sistema de análisis no respondió: armé esta orientación con el catálogo local y reglas simples.",
  };
}

async function loadLocalCourses() {
  let response;
  try {
    response = await fetchWithTimeout(COURSES_URL, { cache: "no-store" }, 10000);
  } catch {
    response = await fetchWithTimeout("data/cursos.json", { cache: "no-store" }, 10000);
  }
  if (!response.ok) {
    response = await fetchWithTimeout("data/cursos.json", { cache: "no-store" }, 10000);
  }
  if (!response.ok) throw new Error("No se pudo cargar el catálogo local de cursos.");
  const cursos = await response.json();
  if (!Array.isArray(cursos)) throw new Error("El catálogo local de cursos no es válido.");
  return cursos;
}

function buildStaticFallback(sector) {
  return {
    sectores: recommendSectors(sector),
    cursos_relevantes: [],
    modo_analisis: "LOCAL",
    advertencia: "No pude conectarme con mi sistema de análisis: te dejo recursos generales, sin análisis de tu perfil.",
    plan_personalizado: `## Orientación mientras mi sistema se recupera

No pude conectarme con mi sistema de análisis en este momento, pero no quiero dejarte sin respuesta. Esta guía es general y **no analizó tu perfil**.

### Lugares de Río Grande donde pedir orientación

- **Oficina de Empleo Municipal**: orientación laboral gratuita y acceso a programas de formación.
- **CENT 35**: tecnicaturas y formación técnica.
- **Espacio Tecnológico**: talleres de computación y herramientas digitales.
- **CEFL Manuel Belgrano**: formación profesional en oficios.
- **Polo Creativo**: tecnología, diseño y propuestas creativas (revisá la edad de cada curso).
- **UTN Río Grande**: cursos de extensión y carreras técnicas.

### Próximo paso

Consultá en la Oficina de Empleo qué cursos están abiertos y confirmá con cada institución fechas, requisitos y edad admitida.

*Volvé a intentarlo en unos minutos y voy a armar una ruta pensada para tu perfil.*`,
  };
}

/** Misma tabla de áreas vecinas que EvaluacionService.sectoresParaTexto en el backend. */
function recommendSectors(sector, interes = "") {
  const t = normalizeComparableText(sector);
  const tabla = [
    [["cocin", "gastr"], ["Gastronomía y alimentos", "Turismo y atención al público"]],
    [["turis", "hotel"], ["Turismo y hotelería", "Gastronomía y alimentos"]],
    [["electron"], ["Mantenimiento y servicios técnicos", "Servicios digitales y tecnología"]],
    [["tecnolog", "program", "informat"], ["Servicios digitales y tecnología", "Economía del conocimiento"]],
    [["industri", "manufact", "plastic"], ["Mantenimiento y servicios técnicos", "Logística y depósito"]],
    [["textil", "confecc"], ["Textil, diseño e indumentaria", "Comercio y emprendimientos"]],
    [["admin", "abog", "contab"], ["Administración y gestión", "Comercio y atención al público"]],
    [["comercio", "venta"], ["Comercio y atención al público", "Administración y gestión"]],
    [["logist", "transporte"], ["Logística y transporte", "Comercio y atención al público"]],
    [["constru"], ["Construcción y oficios técnicos", "Mantenimiento y servicios técnicos"]],
    [["barber", "estetic", "belleza"], ["Estética y cuidado personal", "Comercio y emprendimientos"]],
    [["salud"], ["Salud y cuidado de personas", "Servicios a la comunidad"]],
    [["educa", "docen"], ["Educación y formación", "Servicios a la comunidad"]],
    [[" arte ", "cultur", "diseno"], ["Arte, cultura y diseño", "Comercio y emprendimientos"]],
    [["servicio", "cuidado", "limpieza"], ["Servicios y cuidado de personas", "Comercio y atención al público"]],
    [["pesca"], ["Logística y transporte", "Mantenimiento y servicios técnicos"]],
    [["petrol", " gas "], ["Energía y mantenimiento", "Mantenimiento y servicios técnicos"]],
  ];
  const sinRubro = !t || t === "otro" || t.includes("orientacion general");
  // Los espacios alrededor permiten buscar palabras completas (" arte " no está en "departamento").
  const conBordes = ` ${t.replace(/[^a-z0-9]+/g, " ")} `;
  if (!sinRubro) {
    for (const [claves, sectores] of tabla) {
      if (claves.some((clave) => conBordes.includes(clave))) return sectores;
    }
  }
  const i = normalizeComparableText(interes);
  if (i.includes("tecnolog")) return ["Servicios digitales y tecnología", "Formación transversal y competencias digitales"];
  if (i.includes("oficio")) return ["Construcción y oficios técnicos", "Mantenimiento y servicios técnicos"];
  if (i.includes("servicio")) return ["Comercio y atención al público", "Servicios y cuidado de personas"];
  return ["Formación transversal y competencias digitales", "Comercio y atención al público"];
}

function pickCoursesForSector(cursos, sector, sectores, perfil) {
  const keywords = [
    ...sectorKeywords(sector),
    ...sectores.flatMap((s) => sectorKeywords(s)),
    ...skillKeywords(perfil.habilidades || []),
  ];

  const elegibles = cursos.filter((curso) => isCourseCompatibleWithAge(curso, perfil.rango_edad));
  const scored = elegibles
    .map((curso) => ({
      curso,
      score: scoreCourse(curso, keywords),
    }))
    .sort((a, b) => b.score - a.score)
    .filter(({ score }) => score > 0)
    .slice(0, 4)
    .map(({ curso }) => curso);

  if (scored.length >= 2) {
    return scored;
  }

  return scored;
}

function scoreCourse(curso, keywords) {
  const haystack = [
    curso.nombre,
    curso.institucion,
    curso.rubro,
    curso.tipo,
    curso.modalidad,
    curso.horario,
  ]
    .filter(Boolean)
    .join(" ")
    .toLowerCase();

  return keywords.reduce((total, keyword) => {
    const term = String(keyword || "").toLowerCase().trim();
    if (!term) return total;
    return total + (haystack.includes(term) ? 1 : 0);
  }, 0);
}

function sectorKeywords(value) {
  const text = String(value || "").toLowerCase();
  if (text.includes("orientación general")) return ["digital", "oficios", "curso"];
  if (text.includes("estudiante") || text.includes("recien egres")) return ["oficios", "digital", "carrera", "curso"];
  if (text.includes("desocup") || text.includes("busqueda")) return ["empleo", "curso", "oficio", "digital"];
  if (text.includes("reconvert") || text.includes("aprender algo nuevo")) return ["reconversión", "digital", "oficio", "curso"];
  if (text.includes("tecnolog")) return ["digital", "programación", "soporte", "office"];
  if (text.includes("oficios")) return ["oficio", "mantenimiento", "herramientas", "técnico"];
  if (text.includes("cocin") || text.includes("gastr")) return ["cocina", "pastelería", "gastronomía", "servicio"];
  if (text.includes("textil")) return ["textil", "costura", "moldería", "diseño"];
  if (text.includes("barber") || text.includes("estét") || text.includes("belleza")) return ["belleza", "estética", "cuidado", "servicio"];
  if (text.includes("administ") || text.includes("caja")) return ["administración", "office", "gestión", "contable"];
  if (text.includes("servici") || text.includes("cuidado") || text.includes("limpieza")) return ["servicios", "atención", "cuidado", "organización"];
  if (text.includes("logíst") || text.includes("logist") || text.includes("reparto")) return ["logística", "depósito", "transporte", "operación"];
  if (text.includes("constru") || text.includes("mantenimiento")) return ["mantenimiento", "herramientas", "seguridad", "técnico"];
  if (text.includes("industrial") || text.includes("manufact")) return ["industrial", "producción", "mantenimiento", "calidad"];
  if (text.includes("comercio") || text.includes("ventas")) return ["ventas", "atención", "servicio", "administración"];
  if (text.includes("electr")) return ["electrónica", "reparación", "mantenimiento", "tecnología"];
  if (text.includes("plást") || text.includes("plast")) return ["industrial", "procesos", "calidad"];
  if (text.includes("pesca")) return ["logística", "mantenimiento", "procesos"];
  if (text.includes("petr")) return ["petróleo", "industrial", "seguridad"];
  if (text.includes("turism")) return ["turismo", "hotel", "atención", "servicio"];
  if (text.includes("salud")) return ["salud", "cuidado", "primeros auxilios", "enfermería"];
  if (text.includes("educa")) return ["educación", "docente", "pedagogía", "enseñanza"];
  if (text.includes("arte") || text.includes("cultura") || text.includes("diseño")) return ["arte", "cultura", "diseño", "música"];
  return ["curso", "técnica", "digital"];
}

function skillKeywords(habilidades) {
  return habilidades.flatMap((skill) => sectorKeywords(skill));
}

function buildLocalPlan(perfil, sectores, cursos, originalError) {
  const sector = formatSectorLabel(perfil.sector_previo);
  const list = cursos.length ? cursos
    .map((curso) => `- ${curso.nombre} (${curso.institucion})`)
    .join("\n") : "No encontramos propuestas suficientemente relacionadas y compatibles con la edad en el catálogo local.";

  return `## Ruta local sugerida

Mi sistema de análisis no pudo procesar toda la información, así que armé esta orientación con coincidencias simples del catálogo local. **Es una ruta de respaldo: no incluye mi análisis completo de tu perfil.**

### Tu punto de partida
- Rubro: **${escapeMarkdown(sector || "todavía sin definir")}**
- Experiencia: **${escapeMarkdown(String(perfil.anios_experiencia))}** años

### Sectores recomendados
${sectores.map((item) => `- ${escapeMarkdown(item)}`).join("\n")}

### Cursos sugeridos
${list}

### Próximo paso
Confirmá directamente con cada institución los requisitos, la edad admitida, las fechas, los cupos y las salidas laborales. No se afirma aquí que un sector tenga demanda actual sin datos recientes que lo respalden.`;
}

/** El número interno del curso sirve al sistema, no a la persona: se quita del texto. */
function quitarIdsInternos(texto) {
  return String(texto || "")
    .replace(/\s*[([]\s*(?:curso\s+)?ID\s*[:#Nº°n.]*\s*\d+\s*[)\]]/gi, "")
    .replace(/,?\s*\bID\s*[:#Nº°n.]*\s*\d+\b/gi, "")
    .replace(/[ \t]{2,}/g, " ");
}

/**
 * Agrupa el plan en tarjetas: cada título con su contenido. La sección de pasos
 * se muestra como línea de tiempo numerada y la de límites como aviso.
 */
function darFormaAlPlan(contenedor) {
  const titulos = Array.from(contenedor.querySelectorAll(":scope > h2, :scope > h3, :scope > h4"));
  if (!titulos.length) { planDeIA(contenedor); return; }
  const reglas = [
    [/paso|pr[oó]xim|acci[oó]n|c[oó]mo empezar|hoja de ruta/i, "flag", "pasos"],
    [/l[ií]mite|validaci|importante|ten[eé]r? en cuenta|record[aá]/i, "alert-triangle", "aviso"],
    [/curso|formaci|trayecto|opci/i, "book-open", "cursos"],
    [/perfil|lectura|punto de partida|sobre vos/i, "user", ""],
    [/[aá]rea|sector|rubro/i, "compass", "areas"],
    [/trabajo|empleo|salida|autoempleo/i, "briefcase", ""],
    [/contexto|dato|estad[ií]stic|ipiec/i, "trending-up", "datos"],
  ];
  titulos.forEach((titulo) => {
    const seccion = document.createElement("section");
    seccion.className = "oh-plan-section";
    const texto = titulo.textContent || "";
    const regla = reglas.find(([patron]) => patron.test(texto));
    const icono = document.createElement("span");
    icono.className = "oh-plan-section__icon";
    icono.setAttribute("aria-hidden", "true");
    icono.innerHTML = window.OficIAIcons ? OficIAIcons.svg(regla ? regla[1] : "sparkles") : "";
    if (regla && regla[2]) seccion.classList.add(`oh-plan-section--${regla[2]}`);
    titulo.parentNode.insertBefore(seccion, titulo);
    seccion.appendChild(titulo);
    titulo.prepend(icono);
    while (seccion.nextSibling && !/^H[2-4]$/.test(seccion.nextSibling.nodeName)) {
      seccion.appendChild(seccion.nextSibling);
    }
    if (seccion.classList.contains("oh-plan-section--cursos")) {
      // "**Curso** (Institución): motivo" → nombre arriba, institución en una línea y el motivo debajo.
      seccion.querySelectorAll("li").forEach((item) => {
        const nombre = item.querySelector(":scope > strong");
        const textoCompleto = item.textContent.replace(/\s+/g, " ").trim();
        // Texto antes y después de la negrita: la IA a veces escribe "Como primer paso, el curso **X (Institución)**. Detalle…".
        let antes = "", despues = "";
        if (nombre) {
          let pasoLaNegrita = false;
          item.childNodes.forEach((nodo) => {
            if (nodo === nombre) { pasoLaNegrita = true; return; }
            if (pasoLaNegrita) despues += nodo.textContent; else antes += nodo.textContent;
          });
        }
        const resto = despues.trim();
        let partes = resto.match(/^\((.+?)\)\s*:?\s*(.*)$/s);
        if (!partes && nombre) {
          // "**Curso (Institución):** descripción" → el nombre y la institución vienen juntos dentro de la negrita.
          const junto = nombre.textContent.match(/^(.*?)\s*\((.+?)\)\s*:?\s*$/s);
          if (junto) { nombre.textContent = junto[1]; partes = [null, junto[2], resto.replace(/^[:\s]+/, "")]; }
        }
        if (!partes) return;
        // Con texto antes de la negrita, la descripción es la oración completa: así no se pierde el principio.
        const descripcion = antes.trim() ? textoCompleto : partes[2];
        const institucion = document.createElement("span");
        institucion.className = "oh-plan-inst";
        institucion.innerHTML = window.OficIAIcons ? OficIAIcons.svg("building") : "";
        institucion.append(partes[1]);
        if (descripcion.length > 170 || antes.trim()) {
          const desc = document.createElement("p");
          desc.className = "oh-plan-desc";
          desc.textContent = descripcion;
          item.replaceChildren(nombre, institucion, desc);
          return;
        }
        const motivos = listaDeMotivos(partes[2]);
        const motivo = document.createElement("ul");
        motivo.className = "oh-plan-motivo";
        motivos.forEach((m) => { const li = document.createElement("li"); li.textContent = m; motivo.appendChild(li); });
        item.replaceChildren(nombre, institucion, motivo);
      });
    }
    if (seccion.classList.contains("oh-plan-section--datos")) datosEnCriollo(seccion, titulo);
    if (seccion.classList.contains("oh-plan-section--pasos")) pasosEnTarjetas(seccion);
    separarPanorama(seccion);
  });
  // El panorama laboral que escribe la IA (o el plan local) se pasa a lenguaje de todos los días.
  contenedor.querySelectorAll(".oh-plan-section--datos").forEach((sec) => {
    sec.querySelectorAll("p:not(.oh-datos-nota):not(.oh-datos-intro):not(.oh-dato-pie), li .dato-txt").forEach(suavizarTextoEstadistico);
  });
}

const MESES_TRIM = { 1: "enero y marzo", 2: "abril y junio", 3: "julio y septiembre", 4: "octubre y diciembre" };

/** Cambia la jerga estadística (tasas, trimestres, aglomerado) por frases que se entienden sin saber de economía. */
function suavizarTextoEstadistico(nodo) {
  const cifra = (v) => Math.round(parseFloat(String(v).replace(/\./g, "").replace(",", ".")));
  const texto = (nodo.textContent || "")
    .replace(/(?:en\s+)?(?:el\s+)?(?:segundo|2\.?[ºo°]?)\s+trimestre\s+de\s+(\d{4})/gi, (_, a) => `entre abril y junio de ${a}`)
    .replace(/(?:en\s+)?(?:el\s+)?(?:primer|1\.?[ºo°]?)\s+trimestre\s+de\s+(\d{4})/gi, (_, a) => `entre enero y marzo de ${a}`)
    .replace(/(?:en\s+)?(?:el\s+)?(?:tercer|3\.?[ºo°]?)\s+trimestre\s+de\s+(\d{4})/gi, (_, a) => `entre julio y septiembre de ${a}`)
    .replace(/(?:en\s+)?(?:el\s+)?(?:cuarto|4\.?[ºo°]?)\s+trimestre\s+de\s+(\d{4})/gi, (_, a) => `entre octubre y diciembre de ${a}`)
    .replace(/(?:del\s+)?per[ií]odo\s+(\d{4})\s*T\s?([1-4])/gi, (_, a, t) => `de entre ${MESES_TRIM[t]} de ${a}`)
    .replace(/(\d{4})\s*T\s?([1-4])\b/g, (_, a, t) => `entre ${MESES_TRIM[t]} de ${a}`)
    .replace(/una tasa de empleo del\s+(\d[\d.,]*)\s*%/gi, (_, n) => `que unas ${cifra(n)} de cada 100 personas en edad de trabajar tienen trabajo`)
    .replace(/(?:una\s+)?(?:tasa de\s+)?desocupaci[oó]n del\s+(\d[\d.,]*)\s*%/gi, (_, n) => `que unas ${cifra(n)} de cada 100 buscan trabajo y no lo consiguen`)
    .replace(/tasa de actividad/gi, "personas que trabajan o buscan trabajo")
    .replace(/tasa de empleo/gi, "personas con trabajo")
    .replace(/tasa de desocupaci[oó]n/gi, "personas sin trabajo que lo buscan")
    .replace(/empleo privado registrado/gi, "trabajo en blanco en empresas privadas")
    .replace(/empleo registrado/gi, "trabajo en blanco")
    .replace(/nuestro\s+aglomerado\s+Ushuaia\s*[-–]\s*R[ií]o Grande/gi, "nuestra zona (Ushuaia y Río Grande)")
    .replace(/aglomerado\s+Ushuaia\s*[-–]\s*R[ií]o Grande/gi, "Ushuaia y Río Grande")
    .replace(/(?:las\s+)?estad[ií]sticas provinciales de empleo/gi, "los datos de la provincia sobre trabajo")
    .replace(/(?:las\s+)?estad[ií]sticas provinciales de industria/gi, "los datos de la provincia sobre industria")
    .replace(/establecimientos industriales/gi, "fábricas y talleres")
    .replace(/el IPIEC registr[oó]/gi, "el IPIEC (el instituto de estadística de la provincia) midió")
    .replace(/\bque que\b/gi, "que")
    .replace(/\s{2,}/g, " ").trim();
  if (texto !== (nodo.textContent || "").trim()) nodo.textContent = texto;
}

/**
 * Próximos pasos: si cada paso trae su propio detalle (un curso con "Qué se aprende", "Por qué encaja con vos"…),
 * se arma una tarjeta por paso con número corrido. Si son pasos simples, queda la línea de tiempo numerada.
 */
function pasosEnTarjetas(seccion) {
  const listas = Array.from(seccion.children).filter((n) => /^(OL|UL)$/.test(n.tagName));
  const conDetalle = listas.some((n, i) => n.tagName === "OL" && listas[i + 1] && listas[i + 1].tagName === "UL");
  if (!conDetalle) { listas.forEach((l) => l.classList.add("oh-timeline")); return; }
  const grupo = document.createElement("div");
  grupo.className = "oh-pasos";
  let numero = 0, filas = null;
  const agregarFilas = (ul) => {
    Array.from(ul.children).forEach((li) => {
      const fila = document.createElement("li");
      const etiqueta = li.querySelector(":scope > strong");
      if (etiqueta && /:\s*$/.test(etiqueta.textContent.trim())) {
        const t = document.createElement("span"); t.className = "pc-l"; t.textContent = etiqueta.textContent.replace(/:\s*$/, "").trim();
        const d = document.createElement("span"); d.className = "pc-t"; d.textContent = li.textContent.slice(etiqueta.textContent.length).trim();
        fila.append(t, d);
      } else {
        const d = document.createElement("span"); d.className = "pc-t pc-t--sola"; d.textContent = li.textContent.trim();
        fila.appendChild(d);
      }
      filas.appendChild(fila);
    });
  };
  Array.from(seccion.children).forEach((nodo) => {
    if (nodo.tagName === "OL") {
      Array.from(nodo.children).forEach((li) => {
        numero += 1;
        const tarjeta = document.createElement("article");
        tarjeta.className = "paso-c";
        tarjeta.setAttribute("data-reveal", "");
        tarjeta.style.setProperty("--i", String(numero - 1));
        const copia = li.cloneNode(true);
        copia.querySelectorAll("ul").forEach((u) => u.remove());
        tarjeta.innerHTML = `<span class="paso-c__n" aria-hidden="true">${numero}</span><div class="paso-c__cuerpo"><h4 class="paso-c__t"></h4><ul class="paso-c__filas"></ul></div>`;
        tarjeta.querySelector(".paso-c__t").textContent = copia.textContent.trim();
        filas = tarjeta.querySelector(".paso-c__filas");
        li.querySelectorAll("ul").forEach(agregarFilas);
        grupo.appendChild(tarjeta);
      });
      nodo.remove();
    } else if (nodo.tagName === "UL" && filas) {
      agregarFilas(nodo);
      nodo.remove();
    }
  });
  seccion.appendChild(grupo);
}

/** Un párrafo con estadísticas que quedó dentro de otra sección pasa a su propia tarjeta "El panorama laboral". */
function separarPanorama(seccion) {
  if (/oh-plan-section--(datos|aviso|pasos)/.test(seccion.className)) return;
  const parrafos = Array.from(seccion.querySelectorAll(":scope > p")).filter((p) => p.textContent.length > 80 && /IPIEC|Encuesta Permanente|tasa de (actividad|empleo|desocupaci)|estad[ií]sticas/i.test(p.textContent));
  const resto = seccion.children.length - 1 - parrafos.length;
  if (!parrafos.length || resto < 1) return;
  const nueva = document.createElement("section");
  nueva.className = "oh-plan-section oh-plan-section--datos";
  const h = document.createElement("h3");
  const ic = document.createElement("span");
  ic.className = "oh-plan-section__icon";
  ic.setAttribute("aria-hidden", "true");
  ic.innerHTML = window.OficIAIcons ? OficIAIcons.svg("trending-up") : "";
  h.append(ic, "El panorama laboral");
  nueva.appendChild(h);
  parrafos.forEach((p) => nueva.appendChild(p));
  const nota = document.createElement("p");
  nota.className = "oh-datos-nota";
  nota.innerHTML = `<strong>¿De dónde salen?</strong> ${NOTA_IPIEC}`;
  nueva.appendChild(nota);
  seccion.after(nueva);
}

const NOTA_IPIEC = "Estos números salen del IPIEC, el instituto de estadística de Tierra del Fuego, que los calcula con una encuesta a hogares. Cuentan cómo está el trabajo en la ciudad en general: sirven para tener un panorama, pero no son vacantes ni ofertas de empleo concretas.";

function lugarEnCriollo(texto) {
  return /ushuaia/i.test(texto) ? "Ushuaia y Río Grande" : "Río Grande";
}

function aproximado(n) {
  if (n >= 47 && n <= 53) return "alrededor de la mitad";
  if (n >= 40 && n < 47) return "un poco menos de la mitad";
  return `unas ${Math.round(n)} de cada 100`;
}

function fuenteEnCriollo(texto) {
  const anio = (texto.match(/(\d{4})/) || [])[1];
  const trim = (texto.match(/T\s?([1-4])/) || [])[1];
  const org = (texto.match(/IPIEC|SIPA|INDEC|ANSES/) || [])[0] || texto.split(",")[1] || "";
  const cuando = anio ? `${anio}${trim ? `, ${trim}.º trimestre` : ""}` : "";
  return ["Dato de " + cuando, org.trim()].filter((x) => x && x !== "Dato de ").join(" · ");
}

function criollo(texto) {
  return String(texto || "")
    .replace(/aglomerado\s+Ushuaia\s*[-–]\s*R[ií]o Grande/gi, "Ushuaia y Río Grande")
    .replace(/tasa de desocupaci[oó]n/gi, "personas sin trabajo que lo buscan")
    .replace(/tasa de empleo/gi, "personas con trabajo")
    .replace(/poblaci[oó]n ocupada/gi, "personas con trabajo")
    .replace(/\s{2,}/g, " ").trim();
}

/** Arma los datos del IPIEC con palabras de todos los días: una cifra grande y qué significa. */
function datosEnCriollo(seccion, titulo) {
  const intro = document.createElement("p");
  intro.className = "oh-datos-intro";
  intro.innerHTML = `<strong>¿De dónde salen?</strong> ${NOTA_IPIEC}`;
  titulo.after(intro);
  const lista = seccion.querySelector("ul, ol");
  if (!lista) return;
  const fuentes = new Set();
  const tiles = [];
  Array.from(lista.querySelectorAll(":scope > li")).forEach((item) => {
    let plano = item.textContent.replace(/\s+/g, " ").trim();
    const m = plano.match(/\s*\((\d{4}[^()]*)\)/);
    let fuente = "";
    if (m) { plano = plano.replace(m[0], "").trim(); fuente = fuenteEnCriollo(m[1]); fuentes.add(fuente); }
    const lugar = lugarEnCriollo(plano);
    const desoc = plano.match(/desocupaci[oó]n[^%\d]*?(\d[\d.,]*)\s*%/i);
    const emp = plano.match(/tasa de empleo[^%\d]*?(\d[\d.,]*)\s*%/i);
    const num = (v) => parseFloat(String(v).replace(/\./g, "").replace(",", "."));
    if (desoc) tiles.push({ big: desoc[1] + " %", txt: `de las personas que buscan trabajo en ${lugar} no lo consigue, ${aproximado(num(desoc[1]))}.`, fuente });
    if (emp) tiles.push({ big: emp[1] + " %", txt: `de la gente de ${lugar} tiene un trabajo: ${aproximado(num(emp[1]))}.`, fuente });
    if (desoc || emp) return;
    const fuerte = item.querySelector("strong");
    const big = fuerte ? fuerte.textContent.trim() : ((plano.match(/\d[\d.,]*(?:\s?%)?/) || [""])[0]);
    const resto = criollo(fuerte ? plano.replace(fuerte.textContent, "") : plano.replace(big, "")).replace(/[:\s.]+$/, "").replace(/^[:\s]+/, "");
    tiles.push({ big, txt: resto.charAt(0).toLowerCase() === resto.charAt(0) ? resto : resto.charAt(0).toUpperCase() + resto.slice(1), fuente });
  });
  const unica = fuentes.size === 1 ? Array.from(fuentes)[0] : "";
  lista.className = "oh-datos-tiles";
  lista.innerHTML = tiles.map((t) => `<li><strong class="dato-big">${escapeHtml(t.big)}</strong><span class="dato-txt">${escapeHtml(t.txt)}</span>${!unica && t.fuente ? `<span class="oh-dato-fuente">${escapeHtml(t.fuente)}</span>` : ""}</li>`).join("");
  if (unica) {
    const pie = document.createElement("p");
    pie.className = "oh-dato-fuente oh-dato-pie";
    pie.textContent = unica;
    lista.after(pie);
  }
}

/**
 * Cuando el plan llega como texto corrido (sin títulos), se separa por ideas en tarjetas:
 * perfil, panorama laboral, primeros pasos, próximos pasos y aviso. Así se lee igual de ordenado que el resto.
 */
function planDeIA(contenedor) {
  const nodos = Array.from(contenedor.children).filter((n) => (n.textContent || "").trim());
  if (!nodos.length) return;
  const bloques = [];
  const crearSeccion = (titulo, icono, clase, hijos) => {
    const sec = document.createElement("section");
    sec.className = "oh-plan-section" + (clase ? ` oh-plan-section--${clase}` : "");
    const h = document.createElement("h3");
    const ic = document.createElement("span");
    ic.className = "oh-plan-section__icon";
    ic.setAttribute("aria-hidden", "true");
    ic.innerHTML = window.OficIAIcons ? OficIAIcons.svg(icono) : "";
    h.append(ic, titulo);
    sec.appendChild(h);
    hijos.forEach((x) => sec.appendChild(x));
    return sec;
  };
  const esLista = (n) => /^(OL|UL)$/.test(n.tagName);
  for (let k = 0; k < nodos.length; k++) {
    const n = nodos[k];
    const txt = (n.textContent || "").replace(/\s+/g, " ").trim();
    if (n.tagName === "P" && /^pr[oó]ximos pasos\s*:?$/i.test(txt) && nodos[k + 1] && esLista(nodos[k + 1])) {
      nodos[k + 1].classList.add("oh-timeline");
      bloques.push(crearSeccion("Tus próximos pasos", "flag", "pasos", [nodos[k + 1]]));
      k++;
      continue;
    }
    if (n.tagName === "P" && /^l[ií]mites?[^:]{0,60}:/i.test(txt)) {
      const p = document.createElement("p");
      p.innerHTML = n.innerHTML.replace(/^\s*(?:<strong>)?[^:<]{0,60}:(?:<\/strong>)?\s*/i, "") || n.innerHTML;
      bloques.push(crearSeccion("Tené en cuenta", "alert-triangle", "aviso", [p]));
      continue;
    }
    if (esLista(n)) {
      const previo = bloques[bloques.length - 1];
      if (previo && !previo.classList.contains("oh-plan-section--pasos")) previo.appendChild(n);
      else bloques.push(crearSeccion("Para seguir", "flag", "pasos", [n]));
      if (/^OL$/.test(n.tagName)) n.classList.add("oh-timeline");
      continue;
    }
    let titulo = "Ofi te cuenta", icono = "sparkles", clase = "";
    if (!bloques.length) { titulo = "Lo que veo en tu perfil"; icono = "user"; clase = "perfil"; }
    else if (/IPIEC|\bEPH\b|desocupaci|tasa de empleo|panorama laboral|estad[ií]stic/i.test(txt)) { titulo = "El panorama laboral"; icono = "trending-up"; clase = "datos"; }
    else if (/primer paso|corto plazo|para empezar|arranc/i.test(txt)) { titulo = "Para empezar"; icono = "flag"; }
    else if (/mediano plazo|siguiente paso|m[aá]s adelante|largo plazo|despu[eé]s de/i.test(txt)) { titulo = "Para seguir creciendo"; icono = "graduation-cap"; }
    else if (/vamos a|[aá]reas clave|estrategia|trayecto|combinando/i.test(txt)) { titulo = "Tu estrategia"; icono = "compass"; }
    const sec = crearSeccion(titulo, icono, clase, [n]);
    if (clase === "datos") {
      const nota = document.createElement("p");
      nota.className = "oh-datos-nota";
      nota.innerHTML = `<strong>¿De dónde salen?</strong> ${NOTA_IPIEC}`;
      sec.appendChild(nota);
    }
    bloques.push(sec);
  }
  // Orden de lectura: perfil, estrategia, panorama, primeros pasos, siguiente etapa, pasos y aviso (cada grupo conserva su orden).
  const peso = (sec) => {
    const t = sec.querySelector("h3").textContent;
    if (/perfil/i.test(t)) return 0;
    if (/estrategia/i.test(t)) return 1;
    if (/panorama/i.test(t)) return 2;
    if (/empezar/i.test(t)) return 3;
    if (/creciendo/i.test(t)) return 4;
    if (/pasos|seguir/i.test(t)) return 6;
    if (/tené en cuenta/i.test(t)) return 7;
    return 3.5;
  };
  const ordenadas = bloques.map((b, i) => [b, i]).sort((a, b) => peso(a[0]) - peso(b[0]) || a[1] - b[1]).map((x) => x[0]);
  contenedor.replaceChildren(...ordenadas);
}

/** Ícono animado del panorama laboral (Lottie). Si la animación no carga queda el ícono de siempre. */
function animarIconoPanorama(contenedor) {
  if (!window.lottie) return;
  contenedor.querySelectorAll(".oh-plan-section > :is(h2, h3, h4) > .oh-plan-section__icon").forEach((icono) => {
    const seccion = icono.closest(".oh-plan-section");
    if (!seccion.classList.contains("oh-plan-section--datos") && !/panorama/i.test(icono.parentElement.textContent)) return;
    if (icono.dataset.anim) return;
    icono.dataset.anim = "1";
    const original = icono.innerHTML;
    const caja = document.createElement("span");
    caja.className = "oh-anim";
    try {
      const anim = lottie.loadAnimation({ container: caja, renderer: "svg", loop: false, autoplay: false, path: "analytics.json" });
      anim.addEventListener("DOMLoaded", () => {
        icono.classList.add("oh-plan-section__icon--anim");
        icono.replaceChildren(caja);
        const reproducir = () => anim.goToAndPlay(0, true);
        const vigia = new IntersectionObserver((entradas) => {
          if (entradas.some((e) => e.isIntersecting)) { reproducir(); vigia.disconnect(); }
        }, { threshold: 0.6 });
        vigia.observe(icono);
        icono.closest("section")?.addEventListener("mouseenter", reproducir);
      });
      anim.addEventListener("data_failed", () => { icono.innerHTML = original; });
    } catch { icono.innerHTML = original; }
  });
}

/** Reparte las tarjetas del plan en una grilla pareja: las cortas de a dos, las largas a todo el ancho. */
function acomodarPlan(contenedor) {
  const secciones = Array.from(contenedor.querySelectorAll(":scope > .oh-plan-section"));
  const anchas = /oh-plan-section--(cursos|datos|pasos|aviso)/;
  let corrida = [];
  const cerrar = () => { if (corrida.length % 2 === 1) corrida[corrida.length - 1].classList.add("is-ancha"); corrida = []; };
  secciones.forEach((sec, i) => {
    sec.style.setProperty("--i", String(i % 2));
    sec.setAttribute("data-reveal", "");
    if (anchas.test(sec.className)) { cerrar(); sec.classList.add("is-ancha"); } else corrida.push(sec);
  });
  cerrar();
  animarIconoPanorama(contenedor);
}

function escapeMarkdown(value) {
  return String(value || "").replaceAll("*", "\\*").replaceAll("_", "\\_");
}

function normalizePlanMarkdown(value) {
  let text = String(value || "").trim();
  if (!text) return "Plan no disponible.";

  text = text.replace(/\r\n?/g, "\n");
  text = text.replace(/\n[ \t]*\*[ \t]+(?!\*)/g, "\n- ");
  text = text.replace(/([^\n])\s+(#{2,4}[ \t]+)/g, "$1\n\n$2");
  text = text.replace(/\n[ \t]*(#{1,4})[ \t]*/g, "\n$1 ");
  text = text.replace(/[ \t]+\n/g, "\n");
  text = text.replace(/\n{3,}/g, "\n\n");
  return text.trim();
}

/** Renderiza el Markdown usado por las respuestas sin depender de un CDN ni aceptar HTML generado. */
function renderSafeMarkdown(value) {
  const lines = String(value || "").split(/\r?\n/);
  const output = [];
  let paragraph = [];
  let listType = "";
  const closeList = () => {
    if (listType) output.push(`</${listType}>`);
    listType = "";
  };
  const flushParagraph = () => {
    if (paragraph.length) output.push(`<p>${renderInlineMarkdown(paragraph.join(" "))}</p>`);
    paragraph = [];
  };
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line) {
      flushParagraph();
      closeList();
      continue;
    }
    const heading = line.match(/^(#{1,4})\s+(.+)$/);
    if (heading) {
      flushParagraph();
      closeList();
      const level = Math.min(4, heading[1].length + 1);
      output.push(`<h${level}>${renderInlineMarkdown(heading[2])}</h${level}>`);
      continue;
    }
    const item = line.match(/^([-*+]\s+|\d+[.)]\s+)(.+)$/);
    if (item) {
      flushParagraph();
      const nextType = /^\d/.test(item[1]) ? "ol" : "ul";
      if (listType !== nextType) {
        closeList();
        output.push(`<${nextType}>`);
        listType = nextType;
      }
      output.push(`<li>${renderInlineMarkdown(item[2])}</li>`);
      continue;
    }
    if (/^([-*_])\1\1+$/.test(line)) {
      flushParagraph();
      closeList();
      output.push("<hr>");
      continue;
    }
    const quote = line.match(/^>\s?(.*)$/);
    if (quote) {
      flushParagraph();
      closeList();
      output.push(`<blockquote><p>${renderInlineMarkdown(quote[1])}</p></blockquote>`);
      continue;
    }
    closeList();
    paragraph.push(line);
  }
  flushParagraph();
  closeList();
  return output.join("\n") || "<p>Plan no disponible.</p>";
}

/** Escapa primero el texto no confiable y luego aplica sólo etiquetas Markdown permitidas. */
function renderInlineMarkdown(value) {
  // Negritas vacías (**** o ** **) y asteriscos sueltos no deben llegar a la pantalla.
  const limpio = String(value || "").replace(/\*{2}\s*\*{2}/g, "").replace(/(^|\s)\*{2}(?=\s|$)/g, "$1");
  return escapeHtml(limpio)
    .replace(/`([^`]+)`/g, "<code>$1</code>")
    .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
    .replace(/__([^_]+)__/g, "<strong>$1</strong>")
    .replace(/(^|[^*])\*([^*\n]+)\*(?!\*)/g, "$1<em>$2</em>")
    .replace(/(^|[^_])_([^_\n]+)_(?!_)/g, "$1<em>$2</em>")
    .replace(/\[([^\]]+)\]\((https:\/\/[^)\s]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>');
}

/** El respaldo de navegador también excluye cursos explícitamente incompatibles por edad. */
function isCourseCompatibleWithAge(course, profileAge) {
  const courseText = normalizeComparableText(`${course.edad || ""} ${course.nombre || ""} ${course.descripcion || ""}`);
  const profileRange = extractAgeRange(profileAge);
  if (!profileRange) return true;
  if (/\b(ninos|ninas|infantil|preescolar|primaria|kids)\b/.test(courseText) && profileRange[0] >= 18) return false;
  const courseRange = extractAgeRange(course.edad || "") || extractAgeRangeFromTitle(course.nombre || "");
  if (!courseRange) return true;
  return courseRange[1] >= profileRange[0] && courseRange[0] <= profileRange[1];
}

/** Busca "4 a 7 años", "+40 años" o "mayores de 16 años" dentro del nombre del curso. */
function extractAgeRangeFromTitle(title) {
  const t = normalizeComparableText(title);
  const rango = t.match(/(\d{1,3})\s*(?:a|-|hasta)\s*(\d{1,3})\s*anos/);
  if (rango) {
    const min = Number(rango[1]);
    const max = Number(rango[2]);
    return min <= max ? [min, max] : null;
  }
  const minimo = t.match(/(?:\+\s*|mayores de\s*)(\d{1,3})\s*anos/);
  return minimo ? [Number(minimo[1]), 130] : null;
}

/** Lee rangos como 18_25_anos, 46_o_mas, 4 a 7 años y +18 años. */
function extractAgeRange(value) {
  const raw = String(value || "").trim();
  if (!raw) return null;
  const normalized = normalizeComparableText(raw);
  const numbers = normalized.match(/\d{1,3}/g)?.map(Number) || [];
  if (!numbers.length) return null;
  if (numbers.length >= 2) return numbers[1] >= numbers[0] ? [numbers[0], numbers[1]] : null;
  if (/mas|mayor/.test(normalized) || raw.startsWith("+")) return [numbers[0], 130];
  return null;
}

function normalizeComparableText(value) {
  return String(value || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
}

/**
 * Recorre la respuesta y recorta espacios. Antes además borraba "IPIEC" de todo el
 * texto, y con eso desaparecía la fuente de los datos que se citan.
 */
function sanitizeGeneratedData(value) {
  if (typeof value === "string") {
    return hablaOfi(value.trim());
  }

  if (Array.isArray(value)) {
    return value.map((item) => sanitizeGeneratedData(item));
  }

  if (value && typeof value === "object") {
    return Object.fromEntries(
      // modo_analisis es un código interno (no se muestra): se deja tal cual.
      Object.entries(value).map(([key, item]) => [key, key === "modo_analisis" ? item : sanitizeGeneratedData(item)])
    );
  }

  return value;
}

function prettify(value) {
  // Usa (^|\s)\S en lugar de \b\w para evitar capitalización incorrecta
  // en palabras con caracteres acentuados (ej: "TecnologíA" → "Tecnología")
  return String(value || "")
    .replaceAll("_", " ")
    .replace(/(^|\s)\S/g, (l) => l.toUpperCase());
}

function formatSectorLabel(value) {
  if (typeof value === "string") {
    // "comercio_y_servicios" se embellece; un nombre ya escrito sólo lleva mayúscula inicial.
    if (value.includes("_")) return prettify(value);
    const limpio = value.trim();
    return limpio.charAt(0).toUpperCase() + limpio.slice(1);
  }

  if (value && typeof value === "object") {
    const candidates = [
      value.nombre,
      value.name,
      value.sector,
      value.titulo,
      value.label,
      value.descripcion,
    ];

    for (const candidate of candidates) {
      if (typeof candidate === "string" && candidate.trim()) {
        return prettify(candidate);
      }
    }

    return prettify(JSON.stringify(value));
  }

  return prettify(value);
}

/** "PRESENCIAL" / "A_DEFINIR" → "Presencial" / "A definir". */
function textoModalidad(valor) {
  const t = String(valor || "").replace(/_/g, " ").trim().toLowerCase();
  return t ? t.charAt(0).toUpperCase() + t.slice(1) : "";
}

function renderDetail(label, value) {
  if (!value) return "";
  return `<span><b>${escapeHtml(label)}:</b> ${escapeHtml(value)}</span>`;
}

/** Fila opcional: se dibuja sólo cuando el dato existe (lugar, requisitos, materias y contacto no los traen todos los cursos). */
function renderDetailItemSiExiste(icon, label, value) {
  if (value === null || value === undefined || String(value).trim() === "") return "";
  return renderDetailItem(icon, label, String(value));
}

function renderDetailItem(icon, label, value) {
  // Siempre se dibujan las cinco filas, así todas las tarjetas quedan con la misma forma.
  const vacio = !value;
  if (vacio) value = "No informado";
  return `<li class="curso-detail-item${vacio ? " is-empty" : ""}">
    <span class="curso-detail-icon" aria-hidden="true"><i data-icon="${icon}"></i></span>
    <span class="curso-detail-label">${escapeHtml(label)}</span>
    <span class="curso-detail-value">${escapeHtml(value)}</span>
  </li>`;
}

/** Evita mostrar un estado de inscripción recortado como si siguiera vigente. */
function formatCourseStatus(status, cupo) {
  const value = String(status || cupo || "").trim();
  if (!value) return "";
  if (/^abierta\s*\|\s*inicio:\s*$/i.test(value)) return "Publicada como abierta; confirmar vigencia y fecha";
  return value.replace(/\s*\|\s*inicio:\s*$/i, " (fecha de inicio no informada)");
}

/** Descarta URLs de protección de Cloudflare que son correos ocultos, no páginas de inscripción. */
function isUsableCourseUrl(value) {
  try {
    const url = new URL(String(value || ""));
    return (url.protocol === "https:" || url.protocol === "http:")
      && !url.pathname.includes("/cdn-cgi/l/email-protection");
  } catch {
    return false;
  }
}

function handleReset() {
  resultsSection.classList.add("rs-sale");
  setTimeout(() => {
    updateProgress(1);
    resultsSection.classList.remove("rs-sale");
    document.dispatchEvent(new CustomEvent("ofi:reiniciar"));
    window.scrollTo({ top: 0, behavior: movimientoActivo() ? "smooth" : "auto" });
  }, movimientoActivo() ? 420 : 0);
}

function escapeHtml(value) {
  return String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

