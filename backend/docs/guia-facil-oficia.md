# OficIA explicada fácil (para que la entienda hasta un niño)

> Esta es la versión **simple**. La versión técnica completa está en `docs/informe-oficia.md`.
> Si sabés qué es una tabla y qué es una página web, ya podés entender todo esto.

---

## 1. ¿Qué es OficIA?

Imaginá que una persona de Río Grande quiere cambiar de trabajo y no sabe qué curso hacer.

OficIA es como **una consejera amable**:

1. La persona le cuenta cosas: *"trabajé en cocina, tengo 28 años, me gusta la tecnología, tengo las tardes libres"*.
2. OficIA mira todos los cursos que tiene guardados y le pone a cada uno una **nota de 0 a 100** que dice cuánto le sirve a *esa* persona. Esa nota se llama **afinidad**.
3. Le pide ayuda a una **inteligencia artificial (Gemini, de Google)** para escribir un plan lindo y fácil de leer.
4. Guarda el plan en el **historial** de la persona.

Si Gemini no contesta, OficIA **no se rompe**: arma el plan ella sola con sus propias reglas y avisa "hoy no pude usar la IA".

---

## 2. El restaurante: cómo está armado el programa

Pensá en OficIA como **un restaurante**. Cada parte del programa es una persona que trabaja ahí.

| En el programa | En el restaurante | Qué hace (en simple) |
|---|---|---|
| **Frontend** (carpeta `static/`) | El salón y la carta | Lo que ve la persona en la pantalla: botones, formularios |
| **Controller** | El **mozo** | Atiende el pedido y lo lleva a la cocina. No cocina. |
| **DTO** | La **comanda** (papelito del pedido) | Un formulario con *solo* los datos necesarios |
| **Service** | El **cocinero** | Piensa y decide: calcula, revisa, habla con la IA |
| **Repository** | El **despensero** | Va a buscar y a guardar cosas en la heladera |
| **Model** (Entity) | La **ficha de cada ingrediente** | Dice cómo es cada cosa (un curso tiene nombre, duración…) |
| **Base de datos** (MySQL) | La **heladera** | Donde todo queda guardado |
| **Security** | El **portero** | Pregunta "¿tenés pulsera?" y decide quién pasa |
| **Configuration** | El **encargado** | Deja todo listo antes de abrir y atiende los reclamos |

**La regla de oro:** cada uno hace *solo lo suyo*.

```
Persona → Mozo (Controller) → Cocinero (Service) → Despensero (Repository) → Heladera (Base)
```

- El mozo **nunca** abre la heladera.
- El despensero **nunca** decide recetas.
- El cocinero **nunca** habla con el cliente.

A eso el profe le llama **"separación de responsabilidades"**.

### Palabras raras, explicadas

- **Anotación** (`@Service`, `@Entity`…): una **etiqueta** pegada a una clase. `@Service` dice "esto es un cocinero". `@Entity` dice "esto es una tabla".
- **Inyección de dependencias:** el encargado le **presenta** al mozo con el cocinero. Vos no los creás a mano: Spring los crea y se los da.
- **Transacción (`@Transactional`):** "o se hace todo o no se hace nada". Como pasar plata de una cuenta a otra: no puede salir de una y no llegar a la otra.
- **Validación:** el portero de la comanda: "este campo no puede estar vacío", "este número no puede ser negativo".

---

## 3. El viaje de un pedido (con una historia)

**Ana entra a OficIA y pide su ruta.**

1. Ana abre la página. El navegador baja las pantallas de `static/`.
2. Ana escribe su correo y clave y toca **Entrar**.
3. **El portero** (`SecurityConfig`) deja pasar ese pedido porque entrar es público.
4. **El mozo** (`AuthController`) revisa que el correo parezca un correo y que la clave no esté vacía.
5. **El cocinero** compara la clave con la que está guardada. (Ojo: la clave real **no** está guardada, ver sección 6).
6. Si está bien, el servidor le da a Ana una **pulsera** (una cookie). A partir de ahora Ana no tiene que escribir la clave en cada pantalla.
7. Ana llena el formulario y toca **Ver mi ruta**.
8. **El mozo** (`EvaluacionController`) recibe el formulario y se lo pasa al cocinero (`EvaluacionService`).
9. **El cocinero** hace tres cosas:
   - Le pone **nota** a cada curso (la afinidad).
   - Le manda los mejores a **Gemini** para que escriba el plan.
   - **Guarda** el resultado.
10. El plan vuelve a la pantalla de Ana.
11. Más tarde Ana mira su **historial** y ve solo **sus** rutas, nunca las de otra persona.

> 💡 El navegador **nunca** dice "soy Ana". Quien sabe que sos Ana es la **pulsera** (la sesión). Por eso nadie puede espiar lo de otro cambiando un número en la dirección.

---

## 4. Qué hay en cada carpeta

```
OficIA/
├── src/main/java/.../oficia/      ← todo el código Java
│   ├── OficIAApplication.java     ← el botón de encendido
│   ├── configurations/            ← el encargado
│   ├── controllers/               ← los mozos
│   ├── dtos/                      ← las comandas
│   ├── models/                    ← las fichas (tablas)
│   ├── repositories/              ← los despenseros
│   ├── security/                  ← el portero
│   └── services/                  ← los cocineros
├── src/main/resources/            ← ajustes y datos de arranque
├── src/test/                      ← pruebas automáticas
├── static/                        ← las pantallas (HTML, CSS, JS)
├── database/                      ← notas de la base
└── docs/                          ← las guías
```

### `OficIAApplication.java` — el botón de encendido
Cuando lo ejecutás, el programa arranca y abre el servidor en `http://localhost:8080`.

### `configurations/` — el encargado (2 archivos)
- **`AppConfig`**: al arrancar, crea el administrador (si lo configuraste) y carga los cursos y las estadísticas desde archivos.
- **`ApiExceptionHandler`**: el **libro de reclamos**. Si algo sale mal, responde con un mensaje amable en vez de mostrar errores feos.

### `controllers/` — los mozos (5)
| Mozo | De qué se encarga |
|---|---|
| `AuthController` | Entrar, salir, recuperar la clave |
| `PersonaController` | Registrarse, ver y editar mi perfil, darme de baja |
| `EvaluacionController` | Pedir mi ruta, ver mi historial, mandarla por mail |
| `CatalogoController` | Mostrar cursos y estadísticas (público) |
| `AdministracionController` | Cosas del administrador: cursos y usuarios |

Los verbos: **GET** = mirar, **POST** = crear, **PUT** = cambiar, **DELETE** = dar de baja.

### `dtos/` — las comandas (5)
`PersonasDTO`, `SolicitudesDTO`, `EvaluacionesDTO`, `CatalogoDTO`, `AdminDTO`.
Sirven para dos cosas: **(1)** pedir solo los datos que hacen falta y **(2)** no mostrar de más (por ejemplo, jamás sale la clave). Acá también están las reglas: "máximo 200 letras", "tiene que ser un mail".

### `models/` — las fichas (10)
`Usuario`, `Persona`, `PerfilLaboral`, `Institucion`, `CategoriaCurso`, `SectorLaboral`, `Curso`, `Evaluacion`, `ResultadoRuta`, `EstadisticaIpiec`.
Cada una es una tabla de la base (ver sección 5).

### `repositories/` — los despenseros (7)
Son "listas de pedidos" **sin código adentro**. Vos escribís el nombre y Spring entiende:

```java
findByEmailIgnoreCaseAndActivoTrue(email)
// "traeme a la persona con este mail, que esté activa"
```

Hay uno por cada tabla importante: `PersonaRepository`, `CursoRepository`, `EvaluacionRepository`, `InstitucionRepository`, `CategoriaRepository`, `SectorRepository`, `EstadisticaIpiecRepository`.

### `security/` — el portero (2)
- **`SecurityConfig`**: la lista de quién puede entrar adónde, y cómo se guardan las claves.
- **`LimitadorIntentos`**: si alguien prueba claves y claves sin parar, lo frena un rato.

### `services/` — los cocineros (8)
| Cocinero | Qué sabe hacer |
|---|---|
| `PersonaService` | Registrar, editar, dar de baja, recuperar clave |
| `AccesoService` | Ayudar al portero a reconocer a la persona |
| **`EvaluacionService`** | **El más importante**: nota de afinidad, hablar con la IA, guardar la ruta |
| `GeminiService` | El **único** que se conecta con Gemini |
| `CatalogoService` | Mostrar cursos y estadísticas |
| `AdministracionService` | Altas, bajas y cambios del administrador |
| `EmailService` | Mandar mails |

### `static/` — las pantallas
- `index.html` + `script.js`: la página principal (el formulario y los resultados).
- `cuenta.html` + `cuenta.js`: registrarse, entrar, mi perfil, mi historial.
- `administracion.html` + `.js`: el panel del administrador.
- `guia.html`: la página "cómo funciona".
- El resto son estilos (`.css`), el modo claro/oscuro y adornos (íconos, animación).

---

## 5. Las 13 tablas (la heladera)

Una **tabla** es como una planilla: cada columna es un dato y cada fila es una cosa.

| # | Tabla | ¿Qué guarda? (en simple) |
|---|---|---|
| 1 | `usuario` | Los datos para **entrar**: correo, clave (mezclada), si está activo |
| 2 | `persona` | Los datos de **quién es**: nombre, apellido, localidad |
| 3 | `perfil_laboral` | Lo **laboral**: experiencia, estudios, intereses, tiempo libre |
| 4 | `perfil_laboral_habilidades` | La lista de cosas que la persona **sabe hacer** |
| 5 | `institucion` | **Quién dicta** el curso (ej. Polo Creativo) |
| 6 | `categoria_curso` | **Tipo** de curso (curso, taller, carrera) |
| 7 | `sector_laboral` | **Rubro** (gastronomía, tecnología, textil…) |
| 8 | `curso` | Todos los **cursos** |
| 9 | `evaluacion` | Cada vez que alguien **pide una ruta** (con el plan escrito) |
| 10 | `evaluacion_sectores` | Los rubros que se **sugirieron** en esa ruta |
| 11 | `resultado_ruta` | Cada **curso recomendado** en una ruta, con su nota |
| 12 | `estadistica_ipiec` | **Números** de la ciudad (empleo, desempleo…) |

### ¿Por qué hay tablas separadas? (un ejemplo)
Si en cada curso escribiéramos "Polo Creativo", algún día alguien escribiría "polo creativo" o "Polo Crea." y serían "tres instituciones distintas". Con la tabla `institucion` **se escribe una sola vez** y los cursos solo **apuntan** a ella.

### Las formas de relacionar tablas
- **Uno a uno (1:1):** una persona ↔ **un** perfil laboral. *(Como una persona y su documento.)*
- **Uno a muchos (1:N):** una institución → **muchos** cursos. Una persona → muchas evaluaciones. *(Como un colegio y sus alumnos.)*
- **Muchos a muchos (N:M):** una evaluación recomienda **muchos** cursos, y un curso aparece en **muchas** evaluaciones. Se resuelve con una tabla del medio: **`resultado_ruta`**. Y esa tabla guarda además la **nota** y el **por qué** de cada recomendación.
- **Herencia:** `Persona` "**es un tipo de**" `Usuario`. Todo usuario tiene correo y clave; la persona además tiene nombre y apellido. En Java se ve como una sola cosa, en la base son dos tablas (`usuario` y `persona`) unidas por el mismo número.

### Dibujito
```
usuario ◄─ (es un) ─ persona ─ 1 a 1 ─► perfil_laboral ─► habilidades
                        │
                        └─ 1 a muchos ─► evaluacion ─► resultado_ruta ◄─ curso
                                                                          │
                                    institución, categoría y rubro ◄──────┘
```

### ¿Por qué antes eran 18 y ahora son 12?
Sacamos las que repetían datos:
- `empresa` y `oferta_laboral` → se quitaron: las ofertas laborales no se mostraban en la web (pueden volver más adelante).
- `fuente_scraping` → se eliminó junto con el scraping (el curso solo conserva su enlace).
- `curso_etiquetas`, `habilidad`, `curso_habilidad` → repetían lo que ya decía el curso.
- `evaluacionia` → se unió con `evaluacion`.

---

## 6. Seguridad (el portero)

### La clave NO se guarda
Cuando te registrás, tu clave se pasa por una **licuadora** (se llama **BCrypt**) y solo se guarda el resultado. Después, al entrar, se licúa lo que escribís y se compara.
> Es como mezclar tu clave con una fruta al azar: podés comprobar si alguien trae la misma mezcla, pero **nadie puede volver a separar la fruta**. Ni siquiera el administrador.

### La pulsera (la sesión)
Al entrar, el servidor te da una **pulsera** (cookie). No tiene tu nombre; en la puerta hay una lista: "pulsera 4821 = Ana". El navegador la muestra en cada pedido.

### Una sola pulsera por persona
Cada vez que entrás, el servidor **cambia el número de tu ticket** (`version_sesion`). Si entrás desde otra compu, el ticket viejo deja de servir. El portero (`SesionVigenteFilter`) lo revisa en cada pedido.

### Quién entra adónde
| Zona | Quién |
|---|---|
| Pantallas, cursos, estadísticas | Cualquiera |
| Mi perfil, mi historial | Solo con sesión iniciada |
| Panel de administración | Solo el rol **ADMINISTRADOR** |

### Contra los que insisten
`LimitadorIntentos`: 10 claves equivocadas en 15 minutos desde la misma conexión y te frena un rato.

### Recuperar la clave
1. Pedís recuperar con tu mail.
2. El sistema inventa un **código largo al azar** y manda un enlace por mail.
3. En la base guarda solo una **huella** del código (no el código).
4. El enlace **vence a los 20 minutos** y **sirve una sola vez**.

### ¿Me pueden meter SQL en un campo (inyección SQL)?
**No.** Spring manda siempre lo que escribe el usuario como un **dato separado** de la orden. Si alguien escribe `'; DROP TABLE...` en "observación", se guarda como un texto raro y nada más.
> Es como una caja de sorpresas con tapa: lo que alguien mete adentro nunca se convierte en una orden.

---

## 7. La inteligencia artificial

| Pregunta | Respuesta fácil |
|---|---|
| ¿Qué IA usamos? | **Gemini**, de Google |
| ¿Qué archivo habla con ella? | Solo **`GeminiService`** |
| ¿Quién le pide cosas? | `EvaluacionService` (el plan). Acepta hasta **dos claves**: si la primera falla, prueba la segunda y recién después usa el plan local |
| ¿**Dónde están los prompts** (las instrucciones)? | **Escritos en el código Java**, no en la base. Están en `EvaluacionService.crearPrompt` |
| ¿Dónde está la clave de Gemini? | En una **variable de entorno**: `GEMINI_API_KEY` |
| ¿Dónde queda lo que dijo la IA? | En `evaluacion` (el plan, y si lo hizo `GEMINI` o `LOCAL`) y en `resultado_ruta` (cada curso con su nota y su razón) |
| ¿Se guarda la pregunta o la respuesta cruda? | No. Solo el resultado ya ordenado |
| ¿Qué datos mandamos a Google? | Solo el perfil de la evaluación. **No** el nombre ni el mail |

### Qué le decimos a Gemini
Más o menos: *"Sos una orientadora laboral de Río Grande. Mirá este perfil y estos cursos reales. Elegí entre 2 y 5. Explicá en lenguaje simple. No inventes nada. Contestá en un formato ordenado (JSON)."*

Dos reglas importantes:
- Que explique las estadísticas **en criollo** ("de cada 100 personas, 45 tienen trabajo").
- Que **no recomiende** un curso de "desde cero" sobre algo que la persona **ya sabe**.

### ¿Y si Gemini se cae?
1. Si el error es pasajero, **reintenta** (espera 1 segundo, luego 2, luego 3…) hasta **15 segundos**.
2. Si sigue sin andar, usa el **plan LOCAL** (armado con reglas propias) y muestra un aviso.
3. **Nunca se queda sin responder.**

### ¿Cómo evitamos que la IA invente cursos?
Revisamos lo que contesta: **solo aceptamos los números de curso que nosotros le dimos**. Si inventa uno, se descarta.

---

## 8. La afinidad (la nota de 0 a 100)

- **Se calcula en:** `EvaluacionService.puntuarCurso`. Es matemática hecha en Java, **sin IA**.
- **Se guarda en:** `resultado_ruta.puntaje`.
- No existe una tabla de "afinidades": se calcula **en el momento** cada vez que alguien pide su ruta.

### Cómo es la cuenta: el examen de la maestra
Cada pregunta vale distinto y **solo se cuentan las que aplican a esa persona**. La nota final es:

> **puntos que sacó ÷ puntos que podía sacar × 100**

| Pregunta | Vale | Cuándo suma |
|---|---|---|
| ¿El rubro de la persona aparece en el curso? | 30 | Si coincide (22 con una coincidencia, 30 con dos o más) |
| ¿Le interesa lo que enseña? | 20 | Si coincide con su interés |
| ¿Usa habilidades que ya tiene? | 20 | Si el curso aprovecha lo que ya sabe |
| ¿Sirve para su edad? | 10 | Solo si el curso dice la edad |
| ¿Coincide el horario? | 5 | Si tiene tiempo en ese horario |
| ¿Coincide con su nivel de estudios? | 5 | Si coincide |
| ¿Se relaciona con lo que contó? | 5 | Si comparte palabras con su comentario |
| Bonus: ¿es flexible o virtual? | +5 | Extra |

**Trampa que evitamos:** si el curso es "desde cero" (ej. Alfabetización Digital) y la persona **ya sabe** ese tema, **le restamos 15**. Sería como mandar a un adulto que sabe leer a la sala de "aprender el abecedario".

### Ejemplo
Persona: cocina, 28 años. Curso: "Pastelería profesional".
- Rubro coincide: 30 de 30
- Interés coincide: 14 de 20
- Habilidades: 20 de 20
- Edad compatible: 10 de 10

**74 de 80 = 92 %** 🎉

### Las dos notas se juntan
Gemini también da su propia nota. OficIA saca el **promedio** entre la suya y la de la IA.
- La de OficIA se puede **explicar** (cada punto tiene una razón guardada).
- La de la IA aporta una lectura más **humana**.

### Cortes
- Pasan a Gemini hasta **35** cursos con **15 %** o más.
- En el plan LOCAL se usan hasta **4** cursos con **30 %** o más.

---

## 9. Baja lógica y baja física

**Baja lógica:** no se borra nada, solo se **marca como inactivo**.
> Es como **tachar con lápiz** un nombre en la lista de asistencia. Sigue ahí por si hay que mirarlo, pero ya no se cuenta.

En el código:
```java
persona.setActivo(false);
```
`setActivo` **no es de Spring**: es un método que escribimos en la clase `Usuario`. Además de poner `activo = false`, guarda la **fecha de baja**.

Las búsquedas dicen `...ActivoTrue` ("solo los activos"), por eso un registro dado de baja **desaparece** de las pantallas.

| Qué se da de baja | Cómo |
|---|---|
| Una cuenta | `PersonaService.darDeBaja` |
| Una ruta del historial | `EvaluacionService.darDeBaja` |
| Un curso | `AdministracionService.darDeBajaCurso` |

**Baja física:** borrar la fila **de verdad** (como **arrancar la hoja** del cuaderno). También es una línea:
```java
repositorio.delete(entidad);   // genera DELETE FROM ...
```
**No la usamos a propósito:** si borráramos un curso, los historiales que lo recomendaron quedarían rotos.

---

## 10. Los demás recorridos (resumidos)

- **Registrarse:** formulario → `PersonaController` → `PersonaService.crear` (revisa los datos, pasa por la licuadora la clave, guarda `usuario` + `persona` + `perfil_laboral`).
- **Entrar con Google:** si hay cuenta con ese mail, se **vincula**; si no, se crea sin inventar clave. Se guarda la foto para el encabezado.
- **Mandar la ruta por mail:** `EmailService`. Solo podés mandar **tus** rutas.
- **Panel de administración:** solo el rol ADMINISTRADOR. Cursos: crear, cambiar y dar de baja. Usuarios: bloquear y desbloquear (no podés bloquearte a vos mismo).
- **Scraping:** se eliminó. Leer páginas web daba datos incorrectos y no se usaba; los cursos se cargan desde el catálogo inicial y desde el panel de administración.
- **Al arrancar:** crea las tablas, carga los cursos de `cursos.json` (solo si están vacíos) y las estadísticas desde archivos CSV (sin duplicar).

---

## 11. Las validaciones (el control en cada puerta)

Se revisa **en varios lugares**, como un edificio con varias puertas:

1. **Pantalla** (`script.js`, HTML): avisa rápido. *Se puede saltear.*
2. **DTO** (la comanda): `@NotBlank`, `@Email`, `@Size`, `@Min`, `@Max`.
3. **Controller:** el `@Valid` activa esas reglas.
4. **Service** (reglas de verdad): "ese correo ya existe", "la clave actual no coincide".
5. **Base de datos:** última barrera (`unique`, `nullable=false`).

Si algo está mal, `ApiExceptionHandler` responde con un mensaje claro y el código correcto (400 dato mal, 401 sin sesión, 403 sin permiso, 429 demasiados intentos…).

---

## 12. ¿Dónde se cumple lo que pidió el profe?

| # | Lo que pide | Dónde está |
|---|---|---|
| 1 | Sesiones / login | `SecurityConfig`, `AuthController`, `AccesoService`, `PersonaService.iniciarSesionUnica` |
| 2 | Claves cifradas | BCrypt en `SecurityConfig` y `PersonaService` |
| 3 | ABM (alta, baja, modificación) | `AdministracionController/Service`, `PersonaController/Service` |
| 4 | Baja lógica | campo `activo` en `Usuario`, `Evaluacion`, `Curso` |
| 5 | Estructura y separación | las carpetas `controllers`, `services`, `repositories`, `models`, `dtos`, `security` |
| 6 | Orientación a objetos | herencia `Usuario → Persona`, enums, relaciones 1:1, 1:N y N:M |
| 7 | Validaciones y errores | `dtos/`, los `validar...` de cada service, `ApiExceptionHandler` |
| 8 | Frontend integrado | carpeta `static/` y los `fetch` a `/api` |
| 9 | Que compile y ande | `build.gradle`, datos que se cargan solos, pruebas en `src/test` |
| 10 | Fidelidad a la idea | orientador laboral de Río Grande con cursos reales, estadísticas e IA |
| 11 | Defender el código | estas guías |

---

## 13. Cómo prenderlo

1. Prendé **MySQL** en XAMPP.
2. Abrí el proyecto en **IntelliJ**.
3. (Opcional) Poné estas variables: `GEMINI_API_KEY` (la IA), `OFICIA_ADMIN_EMAIL` y `OFICIA_ADMIN_PASSWORD` (el administrador).
4. Ejecutá `OficIAApplication` y abrí `http://localhost:8080`.
5. Para empezar de cero: `DROP DATABASE oficia_local;` en phpMyAdmin y volvé a arrancar.

Las pruebas se corren con `gradlew test`.

---

## 14. Si el profe pregunta…

- **¿Por qué `Usuario` y `Persona` separadas?** Una guarda lo de **entrar** y la otra lo de **quién es**. Es herencia, y mañana se puede sumar otro tipo de cuenta sin tocar la primera.
- **¿Dónde está la IA?** En `GeminiService`. Del resultado se guarda lo importante en `evaluacion` y `resultado_ruta`.
- **¿Dónde están los prompts?** En el código Java: `EvaluacionService.crearPrompt`.
- **¿Dónde se calcula la afinidad?** `EvaluacionService.puntuarCurso`; se guarda en `resultado_ruta.puntaje`.
- **¿Qué pasa si la IA se cae?** Reintenta hasta 15 segundos y después arma el plan con reglas propias.
- **¿Cómo cuidás las claves?** Con BCrypt: se guarda la mezcla, no la clave.
- **¿Y la inyección SQL?** Todo va como dato aparte, nunca pegado a la orden.
- **¿Qué es una baja lógica?** Marcar como inactivo en vez de borrar (sección 9).
- **¿Qué pasa si entro desde dos compus?** La última sesión reemplaza a la anterior.

### Cosas que conviene admitir antes de que pregunten
- **CSRF está desactivado** (así se usa en la cátedra); se compensa con una cookie `SameSite=Lax`.
- Las sesiones están en la **memoria** del servidor: si se reinicia, hay que volver a entrar.
- La afinidad compara **palabras**: es una regla explicable, no una predicción mágica.

---

*Esta guía se actualiza cada vez que cambiamos algo del proyecto.*
