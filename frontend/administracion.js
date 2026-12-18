(() => {
  const LOCAL_FRONTEND = ["localhost", "127.0.0.1"].includes(location.hostname) && location.port !== "8080";
  const API = (LOCAL_FRONTEND || location.protocol === "file:" ? "http://localhost:8080" : location.origin) + "/api";
  const loginView = document.querySelector("#admin-login");
  const panel = document.querySelector("#admin-panel");
  const logoutButton = document.querySelector("#admin-logout");
  let currentEmail = "";
  const data = { users: [], courses: [] };
  const filters = { users: "", courses: "" };
  const states = { courses: "todos" };
  const PAGE_SIZE = 10;
  const pages = { courses: 1 };
  let courseView = "grupos";
  const openGroups = new Set();

  async function api(path, options = {}) {
    const response = await fetch(API + path, {
      credentials: "include", headers: { "Content-Type": "application/json", ...(options.headers || {}) }, ...options,
    });
    if (response.status === 204) return null;
    const text = await response.text();
    let body = null;
    try { body = text ? JSON.parse(text) : null; } catch { body = null; }
    if (!response.ok) {
      const error = new Error(body?.mensaje || body?.message || body?.error || `Error ${response.status}`);
      error.status = response.status;
      throw error;
    }
    return body;
  }
  const get = (path) => api(path, { method: "GET", headers: {} });
  const norm = (value) => {
    if (Array.isArray(value)) return value.map(norm);
    if (!value || typeof value !== "object") return value;
    return Object.fromEntries(Object.entries(value).map(([key, child]) => [key.replace(/_([a-z])/g, (_, letter) => letter.toUpperCase()), norm(child)]));
  };
  const snake = (value) => Object.fromEntries(Object.entries(value).map(([key, child]) => [key.replace(/[A-Z]/g, (letter) => `_${letter.toLowerCase()}`), child]));
  const esc = (value) => String(value ?? "").replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;").replaceAll('"', "&quot;").replaceAll("'", "&#39;");
  const date = (value, withTime = true) => {
    if (!value) return "Sin datos";
    const d = new Date(value);
    if (Number.isNaN(d.getTime())) return value;
    return withTime ? d.toLocaleString("es-AR", { day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" }) : d.toLocaleDateString("es-AR", { day: "numeric", month: "short", year: "numeric" });
  };
  const fold = (text) => String(text ?? "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();
  const msg = (id, text, kind = "") => { const el = document.getElementById(id); if (el) { el.textContent = text; el.className = `account-message ${kind ? `is-${kind}` : ""}`.trim(); } };
  const showGlobal = (text, kind = "") => { const el = document.querySelector("#admin-message"); el.textContent = text; el.className = `admin-global-message ${kind ? `is-${kind}` : ""}`.trim(); };
  let toastTimer = null;
  function toast(text, kind = "") {
    const box = document.querySelector("#ac-toast");
    box.textContent = text; box.className = `ac-toast ${kind ? `is-${kind}` : ""}`.trim(); box.hidden = false;
    clearTimeout(toastTimer); toastTimer = setTimeout(() => { box.hidden = true; }, 3800);
  }
  const pill = (active, on, off) => `<span class="status-pill ${active ? "" : "inactive"}">${active ? on : off}</span>`;
  const empty = (cols, text) => `<tr class="ad-empty-row"><td colspan="${cols}">${esc(text)}</td></tr>`;

  /* ---------- Sesión ---------- */
  function showLogin(text, kind) {
    panel.classList.add("is-hidden");
    logoutButton.classList.add("is-hidden");
    loginView.classList.remove("is-hidden");
    if (text) msg("admin-login-message", text, kind);
  }
  async function establishSession() {
    try {
      const result = norm(await get("/auth/me"));
      if (result?.usuario?.tipo === "ADMINISTRADOR") { await enter(result.usuario); return true; }
    } catch { /* No hay sesión administrativa vigente. */ }
    return false;
  }
  async function enter(user) {
    loginView.classList.add("is-hidden");
    panel.classList.remove("is-hidden");
    logoutButton.classList.remove("is-hidden");
    currentEmail = String(user.email || "").toLowerCase();
    document.querySelector("#admin-name").textContent = user.nombre || "equipo";
    document.querySelector("#admin-greeting").textContent = `Sesión de administración iniciada como ${user.email}.`;
    await reloadAll();
  }

  async function reloadAll() {
    showGlobal("Cargando datos…");
    try {
      const [users, courses] = await Promise.all([get("/admin/usuarios"), get("/admin/cursos")]);
      data.users = norm(users || []); data.courses = norm(courses || []);
      renderAll();
      showGlobal("");
      document.querySelector("#admin-updated").textContent = "Actualizado " + new Date().toLocaleTimeString("es-AR", { hour: "2-digit", minute: "2-digit" });
    } catch (error) {
      // Una sesión vencida o reemplazada vuelve a la pantalla de ingreso en lugar de dejar el panel vacío.
      if (error.status === 401 || error.status === 403) { showLogin("Tu sesión terminó o no tiene permisos. Ingresá de nuevo.", "error"); return; }
      showGlobal(error.message, "error");
    }
  }
  function renderAll() { renderUsers(); renderCourses(); fillSuggestions(); }

  document.querySelector("#admin-login-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    if (!form.checkValidity()) {
      const first = [...form.elements].find((el) => el.willValidate && !el.checkValidity());
      msg("admin-login-message", first?.validity.typeMismatch ? "Escribí un correo válido." : "Completá el correo y la contraseña.", "error");
      first?.focus(); return;
    }
    const button = form.querySelector("button[type=submit]");
    button.disabled = true; msg("admin-login-message", "Verificando credenciales y rol…");
    try {
      await api("/auth/login", { method: "POST", body: JSON.stringify(Object.fromEntries(new FormData(form).entries())) });
      const session = norm(await get("/auth/me"));
      if (session?.usuario?.tipo !== "ADMINISTRADOR") {
        await api("/auth/logout", { method: "POST" });
        throw new Error("Esta cuenta no tiene permisos de administración.");
      }
      form.reset(); msg("admin-login-message", "");
      await enter(session.usuario);
    } catch (error) { msg("admin-login-message", error.message, "error"); }
    finally { button.disabled = false; }
  });
  logoutButton.addEventListener("click", async () => {
    try { await api("/auth/logout", { method: "POST" }); } finally { location.reload(); }
  });

  /* ---------- Navegación ---------- */
  function openTab(name) {
    document.querySelectorAll("[data-tab]").forEach((tab) => {
      const on = tab.dataset.tab === name;
      tab.classList.toggle("is-active", on); tab.setAttribute("aria-selected", String(on));
    });
    document.querySelectorAll("[data-panel]").forEach((section) => section.classList.toggle("is-hidden", section.dataset.panel !== name));
  }
  document.querySelectorAll("[data-tab]").forEach((button) => button.addEventListener("click", () => openTab(button.dataset.tab)));
  document.querySelectorAll("[data-reload]").forEach((button) => button.addEventListener("click", reloadAll));
  document.querySelectorAll("[data-filter]").forEach((input) => input.addEventListener("input", () => {
    filters[input.dataset.filter] = fold(input.value.trim());
    pages[input.dataset.filter] = 1;
    ({ users: renderUsers, courses: renderCourses })[input.dataset.filter]();
  }));
  document.querySelectorAll("[data-state]").forEach((button) => button.addEventListener("click", () => {
    const group = button.dataset.state;
    states[group] = button.dataset.value;
    pages[group] = 1;
    document.querySelectorAll(`[data-state="${group}"]`).forEach((b) => b.classList.toggle("is-on", b === button));
    renderCourses();
  }));
  /** Devuelve el tramo de la página actual y dibuja los botones de paginación. */
  function paginate(items, key, navSelector, rerender) {
    const nav = document.querySelector(navSelector);
    const totalPages = Math.max(1, Math.ceil(items.length / PAGE_SIZE));
    pages[key] = Math.min(Math.max(1, pages[key]), totalPages);
    const current = pages[key];
    if (items.length <= PAGE_SIZE) { nav.innerHTML = ""; return items; }
    const numbers = [];
    for (let n = 1; n <= totalPages; n++) {
      if (n === 1 || n === totalPages || Math.abs(n - current) <= 1) numbers.push(n);
      else if (numbers[numbers.length - 1] !== "…") numbers.push("…");
    }
    const first = (current - 1) * PAGE_SIZE + 1;
    nav.innerHTML = `<span class="ad-pager__info">${first}–${Math.min(current * PAGE_SIZE, items.length)} de ${items.length}</span>
      <div class="ad-pager__btns">
        <button type="button" data-page="${current - 1}" ${current === 1 ? "disabled" : ""} aria-label="Página anterior"><i data-icon="chevron-left"></i></button>
        ${numbers.map((n) => n === "…" ? '<span class="ad-pager__gap">…</span>' : `<button type="button" data-page="${n}" class="${n === current ? "is-on" : ""}" ${n === current ? 'aria-current="page"' : ""}>${n}</button>`).join("")}
        <button type="button" data-page="${current + 1}" ${current === totalPages ? "disabled" : ""} aria-label="Página siguiente"><i data-icon="chevron-right"></i></button>
      </div>`;
    nav.querySelectorAll("[data-page]").forEach((b) => b.addEventListener("click", () => { pages[key] = Number(b.dataset.page); rerender(); }));
    return items.slice((current - 1) * PAGE_SIZE, current * PAGE_SIZE);
  }

  const matches = (text, group) => !filters[group] || fold(text).includes(filters[group]);
  const byState = (item, group) => states[group] === "todos" || (states[group] === "activos") === Boolean(item.activo);

  function fillSuggestions() {
    const uniq = (list) => [...new Set(list.filter(Boolean).map((v) => String(v).trim()))].sort((a, b) => a.localeCompare(b, "es"));
    document.querySelector("#lista-instituciones").innerHTML = uniq(data.courses.map((c) => c.institucion)).map((v) => `<option value="${esc(v)}">`).join("");
    // Los rubros y tipos que ya existen en la base se suman al select único para poder reasignarlos.
    const rubrosExistentes = uniq(data.courses.map((c) => c.rubro));
    document.querySelectorAll('select[name="rubro"]').forEach((s) => OficiaSelect.extender(s, rubrosExistentes));
    document.querySelectorAll('select[name="tipo"]').forEach((s) => OficiaSelect.extender(s, uniq(data.courses.map((c) => c.tipo))));
  }

  /* ---------- Personas ---------- */
  function renderUsers() {
    const body = document.querySelector("#users-table");
    const rows = data.users.filter((p) => matches(`${p.nombre} ${p.apellido} ${p.email} ${p.sectorPrevio}`, "users"));
    const initials = (p) => `${(p.nombre || "?").charAt(0)}${(p.apellido || "").charAt(0)}`.toUpperCase();
    body.innerHTML = rows.length ? rows.map((person) => `<tr>
      <td><span class="ad-person"><span class="ad-avatar" aria-hidden="true">${esc(initials(person))}</span><span><b>${esc(person.nombre)} ${esc(person.apellido)}</b>${person.cuentaGoogle ? '<small>Cuenta de Google</small>' : ""}</span></span></td>
      <td>${esc(person.email)}</td><td>${esc(person.sectorPrevio || "—")}</td><td>${date(person.fechaAlta, false)}</td>
      <td>${pill(person.activo, "Activa", "Suspendida")}</td>
      <td class="ad-actions-cell">${String(person.email).toLowerCase() === currentEmail ? '<span class="ad-tag">Tu cuenta</span>' : `<button class="${person.activo ? "ac-btn-danger" : "oh-btn oh-btn--ghost"} ad-btn" data-user-state="${person.id}" data-active="${!person.activo}">${person.activo ? "Suspender" : "Reactivar"}</button>`}</td></tr>`).join("")
      : (data.users.length ? empty(6, "Ninguna persona coincide con la búsqueda.") : "");
    document.querySelector("#users-empty").classList.toggle("is-hidden", data.users.length > 0);
    body.querySelectorAll("[data-user-state]").forEach((button) => button.addEventListener("click", async () => {
      const activar = button.dataset.active === "true";
      const person = data.users.find((p) => p.id === Number(button.dataset.userState));
      if (!activar && !confirm(`¿Suspender la cuenta de ${person?.nombre || "esta persona"}? No podrá iniciar sesión hasta que la reactives.`)) return;
      button.disabled = true;
      try { await api(`/admin/usuarios/${button.dataset.userState}/estado`, { method: "PATCH", body: JSON.stringify({ activo: activar }) }); toast(activar ? "Cuenta reactivada." : "Cuenta suspendida.", "success"); await reloadAll(); }
      catch (error) { showGlobal(error.message, "error"); button.disabled = false; }
    }));
  }

  /* ---------- Cursos ---------- */
  const courseRow = (course) => `<tr class="${course.activo ? "" : "is-off"}">
      <td><b>${esc(course.nombre)}</b>${course.duracion ? `<small>${esc(course.duracion)}</small>` : ""}</td>
      <td>${esc(course.institucion || "—")}</td><td>${course.rubro ? `<span class="ad-tag">${esc(course.rubro)}</span>` : "—"}</td>
      <td>${pill(course.activo, "Activo", "De baja")}</td>
      <td class="ad-actions-cell"><div class="row-actions"><button class="oh-btn oh-btn--ghost ad-btn" data-edit-course="${course.id}">Editar</button>${course.activo ? `<button class="ac-btn-danger ad-btn" data-delete-course="${course.id}">Dar de baja</button>` : ""}</div></td></tr>`;

  function wireCourseActions(root) {
    root.querySelectorAll("[data-edit-course]").forEach((button) => button.addEventListener("click", () => openEditor("course-form", data.courses.find((item) => item.id === Number(button.dataset.editCourse)))));
    root.querySelectorAll("[data-delete-course]").forEach((button) => button.addEventListener("click", async () => {
      if (!confirm("¿Dar de baja este curso? Deja de recomendarse, pero no se borra de la base de datos.")) return;
      try { await api(`/admin/cursos/${button.dataset.deleteCourse}`, { method: "DELETE" }); toast("Curso dado de baja.", "success"); await reloadAll(); }
      catch (error) { showGlobal(error.message, "error"); }
    }));
  }

  function renderCourses() {
    const rows = data.courses.filter((c) => byState(c, "courses") && matches(`${c.nombre} ${c.institucion} ${c.rubro}`, "courses"));
    const groupsBox = document.querySelector("#courses-groups");
    const listBox = document.querySelector("#courses-list-view");
    const count = document.querySelector("#courses-count");
    const isGroups = courseView === "grupos";
    groupsBox.classList.toggle("is-hidden", !isGroups);
    listBox.classList.toggle("is-hidden", isGroups);
    document.querySelectorAll("[data-view]").forEach((b) => b.classList.toggle("is-on", b.dataset.view === courseView));
    const nothing = data.courses.length ? "Ningún curso coincide con el filtro." : "Todavía no hay cursos cargados.";
    if (isGroups) {
      const map = new Map();
      rows.forEach((c) => { const key = (c.institucion || "").trim() || "Sin institución"; (map.get(key) || map.set(key, []).get(key)).push(c); });
      const names = [...map.keys()].sort((a, b) => (a === "Sin institución") - (b === "Sin institución") || a.localeCompare(b, "es"));
      count.textContent = `${rows.length} curso${rows.length === 1 ? "" : "s"} en ${names.length} institucion${names.length === 1 ? "" : "es"}`;
      const forceOpen = Boolean(filters.courses) || states.courses !== "todos" || names.length <= 3;
      groupsBox.innerHTML = names.length ? names.map((name) => {
        const list = map.get(name).sort((a, b) => String(a.nombre).localeCompare(String(b.nombre), "es"));
        const active = list.filter((c) => c.activo).length;
        return `<details class="ad-group" data-group="${esc(name)}" ${forceOpen || openGroups.has(name) ? "open" : ""}>
          <summary><span class="ad-group__icon"><i data-icon="building"></i></span><span class="ad-group__name">${esc(name)}</span>
            <span class="ad-group__count">${list.length} curso${list.length === 1 ? "" : "s"}${active !== list.length ? ` · ${active} activo${active === 1 ? "" : "s"}` : ""}</span>
            <i data-icon="chevron-down" class="ad-group__chev"></i></summary>
          <div class="table-wrap ad-group__body"><table><tbody>${list.map(courseRow).join("")}</tbody></table></div></details>`;
      }).join("") : `<p class="ad-empty-box">${esc(nothing)}</p>`;
      groupsBox.querySelectorAll("details").forEach((d) => d.addEventListener("toggle", () => { d.open ? openGroups.add(d.dataset.group) : openGroups.delete(d.dataset.group); }));
      wireCourseActions(groupsBox);
    } else {
      count.textContent = `${rows.length} curso${rows.length === 1 ? "" : "s"}`;
      const body = document.querySelector("#courses-table");
      const slice = paginate(rows, "courses", "#courses-pager", renderCourses);
      body.innerHTML = slice.length ? slice.map(courseRow).join("") : empty(5, nothing);
      wireCourseActions(body);
    }
  }
  document.querySelectorAll("[data-view]").forEach((button) => button.addEventListener("click", () => { courseView = button.dataset.view; pages.courses = 1; renderCourses(); }));

  /* ---------- Editor de cursos ---------- */
  const EDITORS = {
    "course-form": { nuevo: "Nuevo curso", editar: "Editando curso", guardar: "Guardar curso", actualizar: "Guardar cambios", path: "/admin/cursos", ok: "Curso guardado.", numbers: ["cantidadMaterias"] },
  };
  function setEditorMode(form, item) {
    const cfg = EDITORS[form.getAttribute("id")]; // form.id devolvería el campo oculto name="id".
    form.querySelector("[data-editor-title]").textContent = item ? `${cfg.editar}: ${item.nombre || ""}` : cfg.nuevo;
    form.querySelector("button[type=submit]").textContent = item ? cfg.actualizar : cfg.guardar;
    form.classList.toggle("is-editing", Boolean(item));
  }
  function openEditor(formId, item) {
    const form = document.getElementById(formId);
    form.reset();
    form.elements.namedItem("id").value = "";
    for (const [key, value] of Object.entries(item || {})) {
      const field = form.elements.namedItem(key);
      if (field && value != null && typeof value !== "object") OficiaSelect.asignar(field, value);
    }
    setEditorMode(form, item);
    msg("course-form-message", "");
    form.classList.remove("is-hidden");
    form.scrollIntoView({ behavior: "smooth", block: "start" });
    setTimeout(() => form.querySelector("input:not([type=hidden])")?.focus({ preventScroll: true }), 350);
  }
  function closeEditor(formId) {
    const form = document.getElementById(formId);
    form.reset(); form.elements.namedItem("id").value = "";
    setEditorMode(form, null);
    form.classList.add("is-hidden");
  }
  document.querySelectorAll("[data-new]").forEach((b) => b.addEventListener("click", () => openEditor(b.dataset.new, null)));
  document.querySelectorAll("[data-close]").forEach((b) => b.addEventListener("click", () => closeEditor(b.dataset.close)));
  document.querySelector("#course-reset").addEventListener("click", () => openEditor("course-form", null));

  for (const formId of Object.keys(EDITORS)) {
    const cfg = EDITORS[formId];
    const messageId = "course-form-message";
    document.getElementById(formId).addEventListener("submit", async (event) => {
      event.preventDefault();
      const form = event.currentTarget;
      if (!form.checkValidity()) {
        const first = [...form.elements].find((el) => el.willValidate && !el.checkValidity());
        msg(messageId, first?.type === "url" ? "La URL debe empezar con https:// o http://." : "Completá los campos obligatorios (*).", "error");
        first?.focus(); return;
      }
      const raw = Object.fromEntries(new FormData(form).entries());
      const id = raw.id; delete raw.id;
      for (const key of cfg.numbers) raw[key] = raw[key] === "" ? null : Number(raw[key]);
      const button = form.querySelector("button[type=submit]"); button.disabled = true;
      try {
        await api(id ? `${cfg.path}/${id}` : cfg.path, { method: id ? "PUT" : "POST", body: JSON.stringify(snake(raw)) });
        closeEditor(formId);
        toast(cfg.ok, "success");
        await reloadAll();
      } catch (error) { msg(messageId, error.message, "error"); }
      finally { button.disabled = false; }
    });
  }

  // Si la sesión vence o se reemplaza con el panel abierto, se vuelve al ingreso.
  setInterval(async () => {
    if (panel.classList.contains("is-hidden") || document.hidden) return;
    try { await get("/auth/me"); } catch (error) { if (error.status === 401) showLogin("Tu sesión terminó. Ingresá de nuevo.", "error"); }
  }, 20000);

  establishSession();
})();
