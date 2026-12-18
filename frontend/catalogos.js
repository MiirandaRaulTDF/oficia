/*
 * Catálogos y select único de OficIA.
 * Todas las listas desplegables del sitio (cuestionario, perfil y administración) se
 * declaran igual en el HTML:
 *     <select class="oh-select" name="..." data-catalogo="rubros"></select>
 * y este archivo las completa con las mismas opciones y el mismo valor guardado,
 * así una persona ve y guarda siempre lo mismo sin importar desde qué pantalla cargue el dato.
 */
(function () {
  "use strict";

  const CATALOGOS = {
    rubros: [
      ["Orientación general", "Todavía no tengo un rubro definido"],
      ["Administración pública o privada", "Administración pública o privada"],
      ["Arte, cultura y diseño", "Arte, cultura y diseño"],
      ["Barbería, estética o belleza", "Barbería, estética o belleza"],
      ["Cocina y gastronomía", "Cocina y gastronomía"],
      ["Comercio y ventas", "Comercio y ventas"],
      ["Construcción y mantenimiento", "Construcción y mantenimiento"],
      ["Educación", "Educación"],
      ["Electrónica y tecnología", "Electrónica y tecnología"],
      ["Industria y manufactura", "Industria y manufactura"],
      ["Logística y transporte", "Logística y transporte"],
      ["Salud y cuidado de personas", "Salud y cuidado de personas"],
      ["Servicios, limpieza y cuidado", "Servicios, limpieza y cuidado"],
      ["Textil y confección", "Textil y confección"],
      ["Turismo y hotelería", "Turismo y hotelería"],
      ["Otro", "Otro"]
    ],
    niveles: [
      ["primario_completo", "Primario completo"],
      ["secundario_incompleto", "Secundario incompleto o en curso"],
      ["secundario_completo", "Secundario completo"],
      ["terciario_universitario_incompleto", "Terciario o universitario incompleto"],
      ["terciario_universitario_completo", "Terciario o universitario completo"]
    ],
    situaciones: [
      ["estudiante_o_recien_egresado", "Estudio o terminé de estudiar hace poco (terciario, universidad o secundario para adultos)"],
      ["desempleado_en_busqueda", "Sin trabajo o en búsqueda activa"],
      ["trabajador_activo_quiere_reconvertirse", "Trabajo y quiero cambiar de rubro"],
      ["trabajador_activo_quiere_aprender", "Trabajo y quiero aprender algo nuevo"],
      ["suspendido_con_sueldo", "Suspendido/a (con sueldo)"],
      ["trabajo_reducido_part_time", "Trabajo reducido o part-time"]
    ],
    tiempos: [
      ["completa", "Completa · gran parte del día"],
      ["media", "Media · algunas horas por día"],
      ["flexible", "Flexible · varía según la semana"],
      ["pocas_horas", "Pocas horas · unas horas por semana"]
    ],
    // Mismas opciones que le ofrece Ofi en el chat: [valor guardado, texto, ícono]. Lista cerrada: nadie escribe habilidades a mano.
    habilidades: [
      ["Tecnología básica y celular", "Tecnología básica y celular", "smartphone"], ["Office, planillas y correo", "Office, planillas y correo", "table"],
      ["Atención al público y ventas", "Atención al público y ventas", "shopping-bag"], ["Administración y caja", "Administración y caja", "receipt"],
      ["Cocina y gastronomía", "Cocina y gastronomía", "utensils"], ["Textil, costura o moldería", "Textil, costura o moldería", "shirt"],
      ["Barbería, estética o belleza", "Barbería, estética o belleza", "scissors"], ["Electricidad, gas o plomería", "Electricidad, gas o plomería", "zap"],
      ["Mantenimiento, reparación o herramientas", "Mantenimiento y reparación", "wrench"], ["Conducción, logística o reparto", "Conducción, logística o reparto", "truck"],
      ["Limpieza, orden y cuidado", "Limpieza, orden y cuidado", "broom"], ["Manualidades, arte o artesanía", "Manualidades, arte o artesanía", "palette"],
      ["Comunicación, redes o diseño", "Comunicación, redes o diseño", "megaphone"], ["Cuidado de personas o salud", "Cuidado de personas o salud", "heart"],
      ["Idiomas", "Idiomas", "globe"], ["Otro", "Otra habilidad", "sparkles"]
    ],
    // Interés principal (se guarda el texto corto; el chat lo reconoce por su palabra clave).
    intereses: [
      ["Tecnología", "Tecnología · computación, digital, programación"],
      ["Oficios", "Oficios · trabajos manuales y técnicos"],
      ["Servicios", "Servicios · atención, comercio, cuidado"],
      ["Sin definir", "Todavía no lo sé · quiero ver opciones"]
    ],
    modalidades: [
      ["A_DEFINIR", "A definir"],
      ["PRESENCIAL", "Presencial"],
      ["VIRTUAL", "Virtual"],
      ["HIBRIDA", "Híbrida (virtual y presencial)"]
    ],
    tiposCurso: [
      ["curso", "Curso"],
      ["taller", "Taller"],
      ["carrera", "Carrera o tecnicatura"],
      ["formacion_profesional", "Formación profesional"]
    ]
  };

  /** Crea una <option>; el texto se asigna con textContent para que nunca se interprete como HTML. */
  function opcion(valor, texto, extra) {
    const o = document.createElement("option");
    o.value = valor;
    o.textContent = texto;
    if (extra) Object.assign(o, extra);
    return o;
  }

  /** Completa un select con las opciones de su catálogo (data-catalogo) y, si corresponde, con el texto guía. */
  function llenar(select) {
    const lista = CATALOGOS[select.dataset.catalogo];
    if (!lista || select.dataset.listo === "1") return;
    select.textContent = "";
    if (!select.hasAttribute("data-sin-guia")) {
      // Si el campo es obligatorio la guía no se puede elegir; si es opcional, queda como "sin valor".
      select.appendChild(opcion("", select.dataset.guia || "Elegí una opción", { disabled: select.required, defaultSelected: true }));
    }
    lista.forEach(function (par) { select.appendChild(opcion(par[0], par[1])); });
    select.dataset.listo = "1";
  }

  /** Suma valores que no están en el catálogo (por ejemplo, rubros ya guardados en la base). */
  function extender(select, valores) {
    const existentes = new Set(Array.from(select.options).map(function (o) { return o.value.toLowerCase(); }));
    (valores || []).forEach(function (valor) {
      const texto = String(valor == null ? "" : valor).trim();
      if (!texto || existentes.has(texto.toLowerCase())) return;
      select.appendChild(opcion(texto, texto));
      existentes.add(texto.toLowerCase());
    });
  }

  /**
   * Asigna un valor a cualquier campo. En un select agrega la opción si hace falta, para no
   * perder datos guardados con el formato anterior (texto libre).
   */
  function asignar(campo, valor) {
    if (!campo) return;
    const texto = valor == null ? "" : String(valor);
    if (campo.tagName === "SELECT") {
      if (texto) extender(campo, [texto]);
      campo.value = texto;
    } else {
      campo.value = texto;
    }
  }

  /** Texto legible de un valor del catálogo, para mostrarlo en pantallas de lectura. */
  function etiqueta(catalogo, valor) {
    const par = (CATALOGOS[catalogo] || []).find(function (p) { return p[0] === valor; });
    return par ? par[1] : valor;
  }

  function iniciar() {
    document.querySelectorAll("select[data-catalogo]").forEach(llenar);
  }

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", iniciar);
  else iniciar();

  window.OficiaSelect = { llenar: llenar, extender: extender, asignar: asignar, etiqueta: etiqueta, catalogos: CATALOGOS };
})();
