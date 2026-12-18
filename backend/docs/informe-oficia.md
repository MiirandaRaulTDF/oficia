# OficIA — Guía completa del proyecto

> **Qué vas a saber al terminar esta guía**
> 1. Qué es cada pieza de un proyecto Spring Boot (**Model, Repository, DTO, Controller, Service, Security, Configuration**…), qué guarda cada una y **cuándo se crea un archivo nuevo en cada carpeta**.
> 2. **Por qué en OficIA no hay la misma cantidad de archivos en cada carpeta** (12 models, 9 repositories, 5 controllers, 8 services…).
> 3. **Cuándo conviene crear una tabla** y cuándo no.
> 4. Cómo funciona **OficIA** de punta a punta: tablas, seguridad, dónde está la IA, dónde están los prompts, cómo se calcula la afinidad, qué pasa cuando Gemini no responde y por qué cada pregunta del chatbot.
> 5. **Cómo explicárselo al profesor.**
>
> **Cómo está escrita:** cada concepto tiene una explicación 🛠️ *técnica pero sencilla* y una 🏠 *en criollo*, con ejemplos de la vida cotidiana (una municipalidad, una biblioteca, un hospital, el correo, un banco, un edificio).
> Se da por supuesto que el profesor no pregunta "qué es Spring Boot" en detalle: por eso esa explicación es corta (sección 1) y el foco está en las piezas del proyecto.
>
> **Se actualiza cada vez que cambia algo.** Esta revisión: 12 models → 14 tablas, 9 repositories, 5 controllers, 8 services, 5 archivos de DTO.

## Índice

**PARTE A — Los conceptos (leer primero)**
1. [Spring Boot en un minuto](#1-spring-boot-en-un-minuto)
2. [Las piezas del proyecto, una por una](#2-las-piezas-del-proyecto-una-por-una)
3. [¿Por qué no hay la misma cantidad de archivos en cada carpeta?](#3-por-qué-no-hay-la-misma-cantidad-de-archivos-en-cada-carpeta)
4. [Cuándo crear cada archivo (la receta)](#4-cuándo-crear-cada-archivo-la-receta)
5. [Cuándo crear una tabla](#5-cuándo-crear-una-tabla)
6. [Chuleta de anotaciones y de cómo viaja un pedido](#6-chuleta-de-anotaciones-y-de-cómo-viaja-un-pedido)

**PARTE B — OficIA en detalle**

7. [¿Qué es OficIA?](#7-qué-es-oficia)
8. [El viaje de un pedido de punta a punta](#8-el-viaje-de-un-pedido-de-punta-a-punta)
9. [Carpeta por carpeta, archivo por archivo](#9-carpeta-por-carpeta-archivo-por-archivo)
10. [La base de datos: las 14 tablas y por qué existen](#10-la-base-de-datos-las-14-tablas-y-por-qué-existen)
11. [Seguridad](#11-seguridad-sesiones-contraseñas-roles-límites)
12. [La IA: dónde vive, qué recibe, qué devuelve](#12-la-ia-dónde-vive-qué-recibe-qué-devuelve)
13. [Cuando Gemini no responde: el modo local](#13-cuando-gemini-no-responde-el-modo-local)
14. [La afinidad](#14-la-afinidad-cómo-se-calcula-y-dónde-se-guarda)
15. [El chatbot Ofi: por qué cada pregunta](#15-el-chatbot-ofi-por-qué-cada-pregunta)
16. [Los demás flujos](#16-los-demás-flujos)
17. [Validaciones por capa](#17-validaciones-en-qué-capa-se-hace-cada-una)
18. [Baja lógica vs. baja física](#18-baja-lógica-vs-baja-física)
19. [Criterios del profesor → archivos](#19-mapa-criterios-del-profesor--archivos)
20. [Frontend](#20-el-frontend-y-cómo-habla-con-el-backend)
21. [Pruebas automáticas](#21-pruebas-automáticas)
22. [Cómo ejecutar y configurar](#22-cómo-ejecutar-y-configurar)
23. [Glosario](#23-glosario)
24. [Cómo explicárselo al profesor](#24-cómo-explicárselo-al-profesor)
25. [Límites conocidos y preguntas frecuentes](#25-límites-conocidos-y-preguntas-frecuentes)

---

# PARTE A — LOS CONCEPTOS

## 1. Spring Boot en un minuto

🛠️ **Técnico:** un **framework** es un conjunto de código ya escrito que define **la estructura** de tu programa: vos escribís tus clases siguiendo sus reglas y **el framework las llama cuando hace falta** (esto se llama *inversión de control*). Una **librería**, en cambio, es una herramienta que vos llamás cuando querés.
**Spring Boot** es un framework de Java para hacer aplicaciones web que ya viene "listo para usar": trae el servidor web adentro (se ejecuta como un programa común), se configura casi solo mirando qué librerías agregaste (`build.gradle`), y crea y conecta los objetos del proyecto por vos (**inyección de dependencias**).

🏠 **En criollo:**
- Una **librería** es una **caja de herramientas**: la abrís cuando la necesitás.
- Un **framework** es **el plano de una casa con las paredes maestras ya levantadas**: vos decidís cómo se usan los ambientes, pero la estructura ya está y cada cosa tiene su lugar.
- Es como **alquilar un local ya equipado** (luz, agua, mostrador, caja registradora): vos solo ponés tu negocio.

**Dos ideas que necesitás para entender el resto:**

1. **Anotaciones (`@Algo`):** son **etiquetas** que le ponés a una clase para decirle a Spring qué rol cumple. `@Service` = "esto es una pieza de lógica"; `@Entity` = "esto es una tabla". Es como los **carteles de cada oficina** en un edificio: el cartel le dice a la gente para qué sirve.
2. **Inyección de dependencias:** una clase no crea a sus ayudantes con `new`; **los pide en su constructor** y Spring se los entrega. Es como cuando el **administrador del consorcio** te presenta al encargado y al electricista: vos no salís a buscarlos.

```java
@Service
public class EvaluacionService {
    private final CursoRepository cursos;                    // "necesito acceso a cursos"
    public EvaluacionService(CursoRepository cursos) {       // Spring entrega el repository ya armado
        this.cursos = cursos;
    }
}
```

Con eso alcanza. Los detalles (qué hace cada anotación, cómo viaja un pedido) están en la sección 6 como material de consulta.

---

## 2. Las piezas del proyecto, una por una

### 2.0 La idea general: una oficina de trámites

Todo proyecto Spring se organiza en **capas**, y cada capa tiene **una sola responsabilidad**. La mejor forma de entenderlo es imaginar **una oficina de trámites de la municipalidad**:

| Pieza (carpeta) | En la municipalidad | Frase corta |
|---|---|---|
| **Model** (`models/`) | La **ficha o legajo** de cada cosa (persona, comercio, vehículo) | "Cómo es cada cosa y qué datos tiene" |
| **Repository** (`repositories/`) | El **archivista** del archivo | "Busca y guarda fichas, nada más" |
| **DTO** (`dtos/`) | El **formulario de papel** que completás o el **comprobante** que te dan | "Los datos justos que entran o salen" |
| **Service** (`services/`) | El **empleado que resuelve el trámite** | "Decide y hace las cuentas" |
| **Controller** (`controllers/`) | La **mesa de entradas / ventanilla** | "Recibe, deriva y devuelve" |
| **Security** (`security/`) | La **guardia de la entrada** | "Controla quién pasa y adónde" |
| **Configuration** (`configurations/`) | La **administración del edificio** | "Deja todo listo y atiende los reclamos" |

```text
Vecino ─► Ventanilla ─► Empleado ─► Archivista ─► Archivo
          (Controller)  (Service)   (Repository)   (Base de datos)
             ▲  formulario (DTO)        ▲ fichas (Model)
        Guardia (Security) controla la entrada
```

Cada una de las siguientes secciones responde **seis preguntas**: qué es, ejemplos de la vida cotidiana, qué contiene (y qué no), qué se almacena, **cuándo se crea un archivo nuevo** y cómo es en OficIA.

---

### 2.1 Model (también llamado *Entity* o entidad) — `models/`

🛠️ **Qué es:** una clase Java que representa **una cosa que el sistema necesita recordar** (un curso, una persona, una evaluación). Con la anotación `@Entity`, Hibernate la conecta con una **tabla** de la base de datos:

| Java | Base de datos |
|---|---|
| La **clase** `Curso` | La **tabla** `curso` |
| Un **atributo** (`nombre`) | Una **columna** (`nombre`) |
| Un **objeto** (`new Curso(...)`) | Una **fila** |

🏠 **Ejemplos cotidianos:**
- La **ficha de socio de una biblioteca**: cada ficha es una fila; los casilleros impresos (nombre, DNI, teléfono) son las columnas.
- La **historia clínica** de un paciente: una carpeta por paciente, con los mismos apartados.
- La **ficha de inscripción de un club**.

**Qué contiene:** atributos privados con sus anotaciones (`@Column`, `@ManyToOne`…), constructores, getters y setters, y **comportamiento propio de esa cosa** (por ejemplo `Usuario.setActivo(false)` además fija la fecha de baja).
**Qué NO contiene:** consultas SQL, nada de HTTP, ni reglas que mezclen varias cosas (eso es del service).

**Qué se almacena:** el **estado** de la cosa (sus datos) y **sus relaciones** con otras (un curso apunta a su institución).

**¿Cuándo creo un Model nuevo?** Cuando aparece **algo con identidad propia que hay que recordar aunque se apague el programa**, que tiene **varios datos propios** y que **se consulta o se cambia por sí mismo**.
- ✅ Sí: `Curso`, `Evaluacion`.
- ❌ No, usá una **columna**: un dato suelto de algo que ya existe (el `cupo` de un curso).
- ❌ No, usá una **colección de textos** (`@ElementCollection`): una lista simple sin datos propios (las habilidades de una persona).
- ❌ No, usá un **enum**: una lista cerrada que casi no cambia (`Modalidad`: presencial, virtual…).

**En OficIA:** 12 clases `@Entity` que generan 14 tablas (dos tablas extra son las listas de textos). Detalle en la sección 10.

---

### 2.2 Repository — `repositories/`

🛠️ **Qué es:** una **interfaz** (sin código adentro) que declara **qué consultas necesitás sobre una entidad**. Spring escribe la implementación solo, y arma el SQL **leyendo el nombre del método**:

```java
Optional<Persona> findByEmailIgnoreCaseAndActivoTrue(String email);
// "buscá una Persona con este email (sin importar mayúsculas) que esté activa"
```
Al extender `JpaRepository<Entidad, Integer>` ya trae gratis `save`, `findById`, `findAll`, `count`, `delete`.

🏠 **Ejemplos cotidianos:**
- El **archivista del archivo municipal**: le decís "traeme el legajo de este vecino" y lo trae; **no le importa para qué lo querés** ni decide nada.
- El **bibliotecario** que busca y devuelve libros pero no te dice qué leer.
- El **encargado de un depósito**: entrega y recibe cajas según el pedido.

**Qué contiene:** solo **firmas de métodos** con nombres que siguen una convención (`findBy…`, `…IgnoreCase`, `…ActivoTrue`, `…OrderBy…`), y a veces `@EntityGraph`/`@Query`.
**Qué NO contiene:** lógica, `if`, cálculos, validaciones de negocio.

**Qué se almacena:** **nada**. El repository no guarda datos propios; es **la puerta de acceso** a una tabla. Los datos están en la base.

**¿Cuándo creo un Repository nuevo?** Cuando necesitás **buscar o guardar esa entidad directamente por sí misma**. Regla práctica: **uno por cada entidad "raíz"** (la que se maneja de forma independiente).
- ✅ Sí: `Curso` (se lista, se busca, se edita).
- ❌ No, si la entidad es **"hija"** y siempre se guarda y se lee **a través de otra**: `PerfilLaboral` se guarda con su `Persona`; `ResultadoRuta` se guarda con su `Evaluacion` (por `cascade`).
- ❌ No, si la clase es **abstracta** (no existe sola): `Usuario` es abstracta; siempre se usa como `Persona`.

**En OficIA:** 9 repositories para 12 models (ver sección 3 para el porqué de los 3 que faltan).

---

### 2.3 DTO (Data Transfer Object) — `dtos/`

🛠️ **Qué es:** una clase simple con **solo campos, getters/setters y reglas de validación**, que describe **qué datos entran o salen por la API**. **No se guarda en la base.** Es el **contrato** entre el frontend y el backend: "mandame estos campos y yo te devuelvo estos".

🏠 **Ejemplos cotidianos:**
- El **formulario de papel** que completás en la ventanilla: te piden solo lo necesario, **no te piden toda tu historia**.
- El **comprobante o extracto del banco**: te muestra tu saldo y movimientos, **no el sistema interno del banco**.
- La **etiqueta de un paquete de correo**: lleva solo destinatario, dirección y código, no el contenido ni el costo interno.
- El **carnet** con foto y nombre, en lugar del **legajo completo**.

**Qué contiene:** campos, getters/setters y **anotaciones de validación** (`@NotBlank`, `@Email`, `@Size`, `@Min`, `@Max`, `@Pattern`). A veces un constructor que **copia desde la entidad** (`new CursoDTO(curso)`).
**Qué NO contiene:** relaciones de base, lógica de negocio, ni anotaciones de tabla.

**Qué se almacena:** nada; los datos **viajan** durante el pedido y se descartan.

**¿Por qué no usar directamente la entidad?**
1. **Seguridad:** `Persona` tiene el hash de la clave y los tokens de recuperación; el DTO decide qué se muestra.
2. **Contrato estable:** si cambiás una columna, la API no se rompe.
3. **Validaciones:** se ponen en el DTO sin ensuciar la entidad.
4. **Forma conveniente:** `CursoDTO` muestra la institución como **texto**, no como objeto.

**¿Cuándo creo un DTO nuevo?**
- ✅ **De entrada** (lo que manda el cliente): **siempre** que un endpoint reciba datos con formato propio (registro, login, formulario del chat). Lleva las validaciones.
- ✅ **De salida:** cuando la entidad tiene datos que **no hay que mostrar**, o se muestran **combinados o transformados**, o conviene evitar traer relaciones enormes.
- ❌ No hace falta si **no hay ningún endpoint** que use esa cosa por separado (`Institucion`, `Categoria`, `Sector` viajan solo como **texto** dentro de `CursoDTO`).
- ❌ No hace falta para respuestas mínimas (un mensaje de "ok").
- ➕ Pueden existir DTO **sin tabla**: `Login`, `CambioClave`, `PerfilEvaluacionDTO` son solo formularios.

**En OficIA:** 5 archivos de DTO con 23 clases internas, **agrupados por tema** (`PersonasDTO`, `EvaluacionesDTO`, `CatalogoDTO`, `AdminDTO`, `SolicitudesDTO`).

---

### 2.4 Controller — `controllers/`

🛠️ **Qué es:** la clase que **expone las direcciones (endpoints) de la API**. Recibe la petición HTTP, deja que Spring convierta el JSON al DTO y lo valide (`@Valid`), **llama al service**, y devuelve el resultado con el código HTTP correcto. Tiene que ser **delgado**: casi no piensa.

🏠 **Ejemplos cotidianos:**
- La **mesa de entradas** de la municipalidad: recibe tu formulario, lo sella y lo deriva al área; **no resuelve el trámite**.
- La **recepcionista de un consultorio**: te anota, avisa al médico y te dice cuándo pasar; **no te atiende ella**.
- El **mostrador de una oficina de correo**: recibe el paquete, lo deriva y te da el comprobante.
- La **telefonista** que te pasa con el interno correcto.

**Qué contiene:** `@RestController`, una ruta base (`@RequestMapping("/api/...")`), un método por acción (`@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping`) y una línea que llama al service.
**Qué NO contiene:** cálculos, reglas, consultas a la base, ni armado de textos largos.

**Qué se almacena:** nada.

**¿Cuándo creo un Controller nuevo?** Uno por **tema o grupo de acciones que el cliente puede pedir**, normalmente asociado a un mismo **nivel de permiso**. **No** se crea uno por tabla.
- ✅ Sí: aparece un grupo nuevo de acciones relacionadas ("favoritos", "reportes").
- ✅ Sí: acciones con **permiso distinto** (el panel de administración está separado porque exige rol ADMINISTRADOR).
- ❌ No: para una acción más de un tema que ya existe (se agrega un método al controller existente).
- ❌ No: para lógica interna que nadie pide desde afuera (eso es un service).

**En OficIA:** 5 controllers para 12 models: `AuthController`, `PersonaController`, `EvaluacionController`, `CatalogoController`, `AdministracionController`.

---

### 2.5 Service — `services/`

🛠️ **Qué es:** el lugar donde viven las **reglas del negocio**: decidir, calcular, validar casos, **coordinar varios repositories**, llamar a servicios externos (IA, correo), y definir qué se guarda junto (**transacciones**, `@Transactional`: "o se hace todo o no se hace nada").

🏠 **Ejemplos cotidianos:**
- El **empleado municipal que resuelve el trámite**: revisa tus papeles, consulta varios archivos, decide si corresponde y recién entonces ordena guardar.
- El **contador** que conoce las reglas impositivas: el archivista solo le trae las carpetas.
- El **médico clínico**: junta resultados de estudios (que le traen otros) y decide el tratamiento.
- El **árbitro**: conoce el reglamento y decide, no mueve la pelota.

**Qué contiene:** métodos de negocio (`evaluar`, `crear`, `darDeBaja`, `puntuarCurso`), validaciones que dependen de datos ("¿ya existe ese correo?"), llamadas a varios repositories y a otros services.
**Qué NO contiene:** nada de HTTP (no sabe de "request" ni de códigos 200/400) ni SQL.

**Qué se almacena:** nada propio (no guarda datos del negocio en sus atributos; solo tiene a sus **ayudantes**: repositories y otros services).

**¿Cuándo creo un Service nuevo?** Uno por **área de responsabilidad**, cuando hay **lógica que no es solo "leer o guardar"**:
- ✅ Reglas o cálculos (afinidad).
- ✅ Coordinar varios repositories en una misma operación (guardar evaluación + resultados).
- ✅ Integraciones externas (Gemini, correo): son servicios **sin repository propio**.
- ❌ No hace falta si fuera un simple "traer y mostrar", aunque en OficIA igual se pasa por un service para respetar la regla **"el controller nunca habla con la base"**.

**En OficIA:** 8 services (ver sección 9.8).

---

### 2.6 Security — `security/`

🛠️ **Qué es:** el conjunto de piezas que controla **quién sos** (autenticación) y **qué podés hacer** (autorización), y cómo se protegen los datos sensibles (cifrado de claves). Funciona como una **cadena de filtros que corre ANTES de llegar al controller**.

🏠 **Ejemplos cotidianos:**
- La **guardia de un edificio**: pide identificación y mira la lista de visitantes autorizados.
- El **control del aeropuerto**: DNI + pasaje, y según el pasaje podés entrar o no a ciertas salas.
- La **pulsera de un parque de diversiones**: te la dan al entrar y la muestran en cada atracción.
- La **llave maestra** (administrador) frente a la **llave de tu departamento** (persona común).

**Qué contiene:** las reglas de acceso por ruta y por rol, el cifrado de claves (**BCrypt**), filtros propios (sesión única), el limitador de intentos.
**Qué NO contiene:** reglas de negocio del tema (cuánto vale una afinidad).

**Qué se almacena:** nada propio en la base; usa `usuario.password` (el **hash**) y la **sesión** del servidor; el limitador guarda contadores **en memoria**.

**¿Cuándo creo algo nuevo en `security/`?** Cuando hay una regla de protección que atraviesa **muchos endpoints**: un filtro nuevo (por ejemplo, sesión única), un límite anti-abuso, un cambio en cómo se autentica. Una ruta nueva **no** requiere archivo nuevo: se agrega una línea en `SecurityConfig`.

**En OficIA:** 2 archivos: `SecurityConfig` y `LimitadorIntentos`.

---

### 2.7 Configuration — `configurations/`

🛠️ **Qué es:** clases que **preparan el programa**: crean objetos "a medida" (`@Bean`), ejecutan tareas **al iniciar** (`CommandLineRunner`) y definen el **manejo global de errores** (`@RestControllerAdvice`).

🏠 **Ejemplos cotidianos:**
- La **administración del edificio**: antes de que lleguen los vecinos, deja luces, llaves y reglamento listos, y atiende los reclamos.
- El **check-list de apertura de un banco**: encender sistemas, cargar cajeros, revisar alarmas.
- El **armado del escenario** antes de un show.

**Qué contiene:** creación de objetos especiales (un `RestTemplate` con tiempos máximos), tareas de arranque (crear el administrador, importar cursos) y el traductor de excepciones a respuestas JSON.
**Qué se almacena:** nada, pero **al iniciar puede escribir datos** (crea el admin, importa cursos y estadísticas).

**¿Cuándo creo una configuración nueva?** Cuando necesitás un **objeto que Spring no sabe crear solo**, algo que **ocurra al arrancar**, o un **comportamiento global** (todos los errores).

**En OficIA:** `AppConfig` y `ApiExceptionHandler` (las excepciones propias `DemasiadosIntentosException` y `ServicioExternoException` están definidas dentro de este último).

---

### 2.8 Otras carpetas que no son "capas" pero hay que conocer

| Carpeta | 🛠️ Qué es | 🏠 Ejemplo | Cuándo se agrega algo |
|---|---|---|---|
| `src/main/resources/` | Archivos que viajan con el programa: `application.properties` (configuración) y `data/` (cursos y estadísticas iniciales) | El **reglamento y los formularios en blanco** guardados en la oficina | Una propiedad nueva, un archivo de datos |
| `static/` | El **frontend**: HTML, CSS y JavaScript que el servidor entrega tal cual | El **hall con los carteles y formularios** que ve el público | Una pantalla o un estilo nuevo |
| `src/test/` | Pruebas automáticas | El **simulacro de evacuación**: se practica antes de que pase algo | Cada vez que hay una regla importante |
| `database/`, `docs/` | Notas, migración SQL y guías | Los **manuales** | Cuando cambian las tablas o el funcionamiento |
| `build.gradle` | Lista de librerías y versión de Java | La **lista de proveedores** | Cuando hace falta una librería nueva |

---

## 3. ¿Por qué no hay la misma cantidad de archivos en cada carpeta?

Porque **cada carpeta se organiza con un criterio distinto**. No es "una tabla = un archivo de cada tipo".

| Carpeta | Se crea **uno por…** | Cantidad en OficIA |
|---|---|---|
| `models/` | **cosa que se recuerda** (entidad) | 12 |
| `repositories/` | **entidad raíz** que se consulta por sí sola | 9 |
| `dtos/` | **forma de datos que viaja** (se agrupan por tema en 5 archivos con 23 clases) | 5 archivos |
| `controllers/` | **tema / nivel de permiso** | 5 |
| `services/` | **área de responsabilidad** (incluidas integraciones) | 8 |
| `security/` | **regla de protección transversal** | 2 |
| `configurations/` | **preparación inicial o comportamiento global** | 2 |

### La matriz real de OficIA

| Model | Repository | DTO | Controller | Service | ¿Por qué? |
|---|---|---|---|---|---|
| `Usuario` | ❌ | `PersonaDTO` | `AuthController`, `PersonaController` | `PersonaService`, `AccesoService` | Es **abstracta**: nunca existe sola, siempre es una `Persona` (el admin también). Se maneja con `PersonaRepository` |
| `Persona` | ✅ `PersonaRepository` | `PersonaDTO`, `PersonaRegistroDTO`, `PersonaActualizacionDTO` | `PersonaController`, `AuthController` | `PersonaService`, `AccesoService`, `AdministracionService` | Entidad raíz de las cuentas |
| `PerfilLaboral` | ❌ | Dentro de los DTO de persona | (a través de `PersonaController`) | `PersonaService` | Es **hija** de `Persona` (1:1 con `cascade`): se guarda y se borra junto con ella |
| `Institucion` | ✅ | ❌ (texto dentro de `CursoDTO`) | ❌ | `AdministracionService` (buscar o crear por nombre) | Dato de apoyo con su teléfono de contacto: nadie la pide por separado desde afuera |
| `CategoriaCurso` | ✅ | ❌ | ❌ | ídem | ídem |
| `SectorLaboral` | ✅ | ❌ | ❌ | ídem + `CatalogoService` | ídem |
| `Curso` | ✅ | `CursoDTO`, `CursoAdminRequestDTO` | `CatalogoController`, `AdministracionController` | `CatalogoService`, `AdministracionService`, `EvaluacionService` | Entidad central: la usan casi todos |
| `Evaluacion` | ✅ | `EvaluacionRespuestaDTO`, `EvaluacionHistorialDTO` | `EvaluacionController` | `EvaluacionService` | Entidad raíz del historial |
| `ResultadoRuta` | ❌ | Dentro de `EvaluacionRespuestaDTO` | (a través de `EvaluacionController`) | `EvaluacionService` | Es **hija** de `Evaluacion` (`cascade`) |
| `EstadisticaIpiec` | ✅ | `EstadisticaDTO` | `CatalogoController` | `CatalogoService` | Entidad raíz de consulta (una medición) |
| `Indicador` | ✅ `IndicadorRepository` | ❌ (su nombre viaja dentro de `EstadisticaDTO`) | ❌ | `AppConfig` (importador) | Dato de apoyo: se busca o crea por tema y serie al importar |
| `DimensionEstadistica` | ✅ `DimensionEstadisticaRepository` | ❌ (su nombre viaja dentro de `EstadisticaDTO`) | ❌ | `AppConfig` (importador) | Dato de apoyo: se busca o crea por nombre al importar |

### Lo que explica los números
- **Repositories (9) < Models (12):** faltan los de las clases **hijas** (`PerfilLaboral`, `ResultadoRuta`) y la **abstracta** (`Usuario`).
- **DTOs sin tabla:** `Login`, `CambioClave`, `RecuperacionSolicitud`, `PerfilEvaluacionDTO`, `ApiErrorDTO`… son **formularios o respuestas**, no cosas que se recuerden.
- **Models sin DTO propio:** `Institucion`, `Categoria`, `Sector`, `Indicador` y `DimensionEstadistica` solo se muestran como texto dentro de otros DTO.
- **Controllers (5) < Models (12):** se organizan por **qué puede pedir el cliente**, no por tabla. Un mismo controller maneja varias entidades (`AdministracionController` toca cursos y usuarios).
- **Services (8):** `GeminiService` y `EmailService` **no tienen model ni repository**: son **conexiones con el exterior**.
- **Una entidad puede usar varios services** (`Curso` lo usan cuatro) y **un service puede usar varios repositories**.

> 💡 **Regla para recordar:** `models` = *qué cosas existen*, `repositories` = *cómo las busco*, `dtos` = *qué datos viajan*, `controllers` = *qué puede pedir el cliente*, `services` = *qué reglas aplico*. Son **cinco preguntas distintas**, por eso cada carpeta tiene su propio número.

---

## 4. Cuándo crear cada archivo (la receta)

### 4.1 Preguntas rápidas

| Si necesito… | Creo… |
|---|---|
| Recordar algo con datos propios aunque se apague el programa | **Model** (+ tabla) |
| Buscar o guardar esa cosa directamente | **Repository** |
| Recibir datos del cliente | **DTO de entrada** (con validaciones) |
| Devolver datos sin exponer todo | **DTO de salida** |
| Una regla, un cálculo o coordinar varias cosas | **Service** |
| Que el cliente pueda pedirlo por una URL | **Controller** (o un método en uno existente) |
| Proteger una ruta o crear una regla de acceso | **Línea en `SecurityConfig`** (o filtro nuevo si es una regla especial) |
| Algo que ocurra al arrancar, o un objeto especial | **Configuration** |
| Conectar con un servicio externo | **Service** (sin repository) |

### 4.2 Ejemplo paso a paso: "una persona marca cursos como favoritos"

1. **Model:** `Favorito` (`persona_id`, `curso_id`, `fecha`). Es una relación **muchos a muchos con datos propios** (la fecha) → conviene entidad propia.
2. **Repository:** `FavoritoRepository` con `findByPersona_EmailAndActivoTrue(...)`. Se consulta por sí misma → sí lleva repository.
3. **DTO de salida:** `FavoritoDTO` (id del curso, nombre, institución) para no devolver la entidad completa. Como el POST usa el id en la URL, no hace falta DTO de entrada.
4. **Service:** `FavoritoService`: reglas ("no repetir", "solo cursos activos", "un máximo de 50") y transacción.
5. **Controller:** los endpoints de **"mi cuenta"** pueden ir en `PersonaController` (mismo tema y permiso) → **no hace falta un controller nuevo**.
6. **Security:** nada que agregar: "cualquier otra ruta requiere sesión".
7. **Frontend:** botón en la tarjeta del curso (`script.js`).
8. **Prueba** del servicio y **actualizar esta guía**.

### 4.3 Otros cambios típicos

| Quiero… | Toco… |
|---|---|
| Agregar un dato a algo que ya existe (ej. `teléfono` en curso) | La **columna en el model** + el **DTO** que lo muestra/recibe + la validación + el front |
| Agregar un criterio a la afinidad | `EvaluacionService.puntuarCurso` (service) |
| Cambiar lo que le pido a la IA | `EvaluacionService.crearPrompt` (service) |
| Una pantalla nueva | `static/` (+ endpoint si necesita datos) |
| Una nueva fuente externa | Un **service** de integración (+ config si necesita claves) |
| Un nuevo rol | `TipoUsuario` (enum) + reglas en `SecurityConfig` |

---

## 5. Cuándo crear una tabla

Hacete estas preguntas **en orden**:

| Pregunta | Si la respuesta es… | Entonces… | Ejemplo en OficIA |
|---|---|---|---|
| ¿Es una **cosa con identidad propia** y varios datos? | Sí | **Tabla (entidad)** | `curso`, `evaluacion` |
| ¿Es **un solo dato** de otra cosa? | Sí | **Columna** | `curso.cupo` |
| ¿Es una **lista de valores simples**, sin datos propios? | Sí | **Tabla auxiliar de colección** (`@ElementCollection`) | `perfil_laboral_habilidades`, `evaluacion_sectores` |
| ¿Es una **lista cerrada** que casi no cambia? | Sí | **Enum** (se guarda como texto en una columna) | `Modalidad`, `TipoUsuario`, `Motor` |
| ¿El **mismo dato se repite muchas veces** y se quiere evitar variaciones? | Sí | **Tabla aparte** (normalizar) | `institucion` |
| ¿Ese dato repetido **no tiene datos propios** y nadie lo consulta solo? | Sí | Mejor **texto en la columna** | `institucion.telefono` (el teléfono es un texto de la institución) |
| ¿Hay **muchos a muchos**? | Sí | **Tabla intermedia**; si la relación tiene **datos propios**, es entidad | `resultado_ruta` (orden, puntaje, justificación) |
| ¿Una cosa **"es un tipo de"** otra? | Sí | **Herencia** (`JOINED`: una tabla por clase) | `usuario` ← `persona` |
| ¿Dos cosas son **1 a 1** pero cambian por separado? | Sí | Pueden ser **dos tablas** | `persona` ↔ `perfil_laboral` |
| ¿Se puede **calcular** en el momento? | Sí | **No guardarlo** | la afinidad de los cursos no recomendados |
| ¿Es solo **del momento** y no se necesita después? | Sí | **No guardarlo** | las respuestas del chat |

### Señales de que sobra una tabla
- Repite datos que ya están en otra (`habilidad` y `curso_habilidad` repetían lo que decía el curso).
- Nunca se consulta por sí sola.
- Tiene una sola columna útil (`empresa`) y no tiene relaciones propias.
- Es una "tabla de configuración de otra" (`fuente_scraping` existió como seguimiento de cada curso; se eliminó junto con el scraping).

### Señales de que falta una tabla
- Escribís la **misma cadena de texto** en muchas filas con variaciones.
- Necesitás guardar **datos de una relación** (orden, fecha, puntaje).
- Un grupo de columnas siempre aparece junto y se podría usar en otro lado.

🏠 **Ejemplo cotidiano:** en una agenda de contactos, **el teléfono** va en la ficha de la persona (columna); **las ciudades** conviene tenerlas en una lista aparte (tabla) para no escribir "R. Grande", "Río Grande" y "rio grande" como tres lugares distintos; y **"qué libros leyó cada socio y cuándo"** necesita una tabla intermedia porque la **fecha** pertenece a la relación, no al socio ni al libro.

---

## 6. Chuleta de anotaciones y de cómo viaja un pedido

### 6.1 Anotaciones más usadas

| Anotación | 🛠️ Qué hace | 🏠 En criollo | Dónde |
|---|---|---|---|
| `@SpringBootApplication` | Arranca todo y escanea el paquete buscando clases con etiqueta | Botón de encendido | `OficIAApplication` |
| `@Service` | Marca una clase de lógica de negocio | Cartel "empleado que resuelve trámites" | `services/` |
| `@RestController` | Clase que atiende pedidos web y responde JSON | Cartel "ventanilla" | `controllers/` |
| `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` | Enlazan una URL y un verbo HTTP con un método | "Esta ventanilla atiende este tipo de trámite" | controllers |
| `@RequestBody` | Convierte el JSON recibido en un DTO | "Abrir el formulario y leerlo" | controllers |
| `@PathVariable` | Toma un valor de la URL (`/cursos/{id}`) | El número que viene en la dirección | controllers |
| `@Valid` | Aplica las reglas de validación del DTO | "Revisar que el formulario esté bien completo" | controllers |
| `@Configuration`, `@Bean` | Declara objetos especiales | Instrucciones de la administración | `configurations/` |
| `@RestControllerAdvice`, `@ExceptionHandler` | Convierte excepciones en respuestas de error | Libro de reclamos central | `ApiExceptionHandler` |
| `@Value` | Lee una propiedad de configuración | Leer el cartel de ajustes | `AppConfig` |
| `@Transactional` | "Todo o nada" al guardar varias cosas | Una transferencia: sale de una cuenta **y** entra a la otra, o ninguna de las dos | services |
| `@Entity`, `@Table`, `@Id`, `@GeneratedValue`, `@Column` | Mapeo de clase ↔ tabla | Ficha con casilleros numerados | models |
| `@ManyToOne`, `@OneToMany`, `@OneToOne`, `@ElementCollection` | Relaciones | Quién apunta a quién | models |
| `@Inheritance(JOINED)` | Herencia con una tabla por clase | "Persona *es un* usuario" | `Usuario` |
| `@Enumerated(STRING)` | Guarda un enum como texto | Lista cerrada de opciones | models |
| `@EntityGraph` | Pide en una sola consulta lo que se va a usar | Traer la carpeta completa de una vez en vez de ir cinco veces al archivo | repositories |

### 6.2 Cómo viaja un pedido por dentro

🛠️
```text
Navegador ─HTTP─► Servidor (Tomcat)
   ► Filtros de seguridad (reglas de rutas, sesión única)
   ► Controller: el JSON se convierte en DTO y se valida (@Valid)
   ► Service: reglas, cálculos, transacción
   ► Repository: Spring arma el SQL desde el nombre del método
   ► MySQL
   ◄ el resultado vuelve como DTO → JSON → navegador
   ✖ si algo falla en cualquier punto → ApiExceptionHandler lo traduce a un JSON de error
```
🏠 Es el recorrido de un trámite: **entrás por la guardia**, la **ventanilla** recibe el formulario, el **empleado** lo resuelve, el **archivista** busca o guarda la ficha, y el **comprobante** vuelve por el mismo camino. Si algo sale mal, la **administración** responde con un mensaje claro.

### 6.3 Cómo arranca el programa (resumen)
`main` → Spring escanea el paquete y crea los objetos etiquetados → Hibernate crea o ajusta las tablas → arranca el servidor en el puerto 8080 → corren `crearAdministrador` y `cargarDatosIniciales` (importan cursos y estadísticas si hace falta).

### 6.4 Tecnologías y para qué sirve cada una (`build.gradle`)

| Dependencia | Para qué se usa en OficIA |
|---|---|
| `spring-boot-starter-web` | Servidor y API web, conversión a JSON |
| `spring-boot-starter-data-jpa` | Hablar con MySQL sin escribir SQL a mano |
| `spring-boot-starter-security` | Login, roles, BCrypt |
| `spring-boot-starter-validation` | `@NotBlank`, `@Size`, etc. |
| `spring-boot-starter-mail` | Enviar correos |
| `spring-boot-starter-oauth2-client` | "Entrar con Google" |

---

# PARTE B — OFICIA EN DETALLE

## 7. ¿Qué es OficIA?

🛠️ **Técnico:** OficIA es una aplicación web **cliente–servidor** de orientación laboral para Río Grande (Tierra del Fuego). El *backend* es una **API REST** en Java 11 + Spring Boot 2.7.18 que persiste en MySQL mediante JPA/Hibernate; el *frontend* es HTML/CSS/JavaScript estático servido por el mismo Spring. Combina un **motor de reglas determinista** (afinidad persona–curso) con un **LLM** (Google Gemini) que redacta un plan personalizado, y cuenta con un **modo degradado** local cuando la IA no está disponible.

🏠 **En criollo:** una persona que quiere cambiar de trabajo le cuenta a OficIA qué sabe y qué le interesa. OficIA mira los cursos que tiene guardados, le pone a cada uno una **nota de 0 a 100** ("afinidad"), le pide a una **inteligencia artificial** que escriba un plan lindo y fácil de leer, y lo guarda en su **historial**. Si la IA no contesta, OficIA arma el plan sola con sus propias reglas y avisa.

Además tiene cuentas (registro, login con correo o con Google, recuperación de clave por mail) y un **panel de administración** (altas, bajas y cambios de cursos, bloqueo de usuarios).

**Stack:** Java 11 · Spring Boot 2.7.18 · Gradle · MySQL (XAMPP) · HTML/CSS/JS "a mano" en `static/` · Gemini (REST).

---

## 8. El viaje de un pedido (de punta a punta)

**Ejemplo: Ana inicia sesión y pide su ruta de capacitación.**

1. **Ana abre `index.html`** → el navegador baja HTML/CSS/JS desde `static/` (Spring los sirve tal cual; son públicos).
2. Ana toca "Iniciar sesión" → `cuenta.js` hace `fetch('/api/auth/login', {correo, clave})`.
3. **Guardia (`SecurityConfig`)**: `/api/auth/login` está en la lista de rutas públicas → pasa.
4. **Ventanilla (`AuthController.iniciarSesion`)**: Spring convierte el JSON al DTO `SolicitudesDTO.Login` y revisa sus reglas (`@Valid`: correo con formato de mail, clave no vacía). Si algo falla, `ApiExceptionHandler` devuelve un error 400 prolijo.
5. El controller le pide al **limitador** (`LimitadorIntentos`) "¿esta IP ya falló demasiadas veces?". Si sí → error 429.
6. El controller le pasa correo y clave al **autenticador de Spring**, que llama a `AccesoService.loadUserByUsername` (busca a Ana en la base vía `PersonaRepository`) y compara la clave con el hash guardado usando **BCrypt**.
7. Si coincide, `PersonaService.iniciarSesionUnica` suma 1 a `usuario.version_sesion` (así se invalida cualquier otra sesión de Ana abierta en otro lado) y el controller guarda esa versión en la sesión del servidor. Spring le entrega al navegador una **cookie `JSESSIONID`**.
8. Ana completa el formulario y toca "Ver mi ruta" → `script.js` hace `POST /api/evaluaciones` con el perfil.
9. **Guardia**: ahora `SesionVigenteFilter` mira la cookie, comprueba que la versión coincida con la de la base. Está vigente → pasa.
10. **Ventanilla (`EvaluacionController.evaluar`)** valida el DTO `PerfilEvaluacionDTO` y llama a `EvaluacionService.evaluar(...)`.
11. **Empleado que resuelve (`EvaluacionService`)**:
    1. `validarPerfil` revisa rangos y textos.
    2. `puntuarYSeleccionar` baja todos los cursos activos de la base (`CursoRepository.findAll()`), descarta los de edad incompatible y calcula la **afinidad** de cada uno (`puntuarCurso`).
    3. Arma el **prompt** (`crearPrompt`) con el perfil + los mejores 35 cursos + estadísticas del IPIEC, y se lo manda a **Gemini** vía `GeminiService`.
    4. Si Gemini falla por algo pasajero, **reintenta** hasta ~15 segundos; si no hay caso, usa el **plan local** (`crearPlanLocal`).
    5. `guardarEvaluacion` guarda en `evaluacion` + `resultado_ruta` (una fila por curso recomendado, con su puntaje).
12. La respuesta (un DTO `EvaluacionRespuestaDTO`) vuelve por la ventanilla como JSON. `script.js` la dibuja en pantalla: plan, cursos con su porcentaje, etc.
13. Ana entra a "Mi historial" → `GET /api/evaluaciones` → `EvaluacionService.historial` → `EvaluacionRepository.findByPersona_EmailIgnoreCaseAndActivoTrueOrderByFechaDesc`. **Solo ve las suyas** porque el filtro usa el mail de la sesión, no uno que mande el navegador.

> 💡 **Idea clave:** el navegador **nunca** dice "soy Ana, dame lo de Ana". Quien dice quién sos es la **sesión** que guarda el servidor. Por eso nadie puede ver las rutas de otro cambiando un número en la URL.

---

## 9. Carpeta por carpeta, archivo por archivo

> Qué es cada carpeta, en general, está explicado en la **sección 2**. Acá se ve **qué contiene cada una en OficIA**, archivo por archivo.

### 9.1 `OficIAApplication.java`
Tiene un `main` y la etiqueta `@SpringBootApplication`. Al ejecutarlo, Spring escanea todas las carpetas, encuentra las etiquetas (`@Service`, `@Entity`…), arma todo y levanta el servidor en `http://localhost:8080`. *Es el botón de encendido del restaurante.*

### 9.2 `configurations/` — "lo que se deja listo antes de empezar"

| Archivo | Qué hace | Cuándo interviene |
|---|---|---|
| `AppConfig.java` | (1) `crearAdministrador`: si en la configuración hay `OFICIA_ADMIN_EMAIL`/`PASSWORD`, crea la cuenta admin (si no existe). (2) `cargarDatosIniciales`: ajusta bases viejas, importa `cursos.json` si no hay cursos e importa/actualiza las estadísticas CSV. | **Una sola vez, al arrancar** |
| `ApiExceptionHandler.java` | El "libro de quejas" central: atrapa cualquier error (dato inválido, no encontrado, demasiados intentos, falló Gemini…) y responde un JSON ordenado con el código HTTP correcto (400, 401, 403, 404, 409, 429, 502, 500…) y un mensaje legible. Nunca expone detalles técnicos. | **Cada vez que algo falla** en cualquier controller |

*Ejemplo:* si algo sale mal, no queremos que el vecino vea un cartel técnico incomprensible: la administración responde con un mensaje claro ("hubo un problema, probá de nuevo").

### 9.3 `controllers/` — las ventanillas (5)

Cada controller agrupa las direcciones (`/api/...`) de un tema. No tienen lógica: validan la forma del pedido y delegan.

| Controller | Direcciones (método + ruta) | Para qué | Delega en |
|---|---|---|---|
| `AuthController` (`/api/auth`) | `POST /login` · `GET /me` · `POST /logout` · `GET /google/estado` · `POST /recuperacion` · `POST /recuperacion/confirmar` | Entrar, salir, saber quién soy, recuperar clave | `PersonaService`, `LimitadorIntentos` |
| `PersonaController` (`/api/personas`) | `POST /` (registro) · `GET /me` · `PUT /me` · `POST /me/clave` · `DELETE /me` | Registrarse, ver/editar mi perfil, cambiar clave, darme de baja | `PersonaService` |
| `EvaluacionController` (`/api`) | `POST /evaluaciones` · `GET /evaluaciones` · `GET /evaluaciones/{id}` · `DELETE /evaluaciones/{id}` · `POST /enviar-resultado` | Pedir una ruta, ver historial, borrar (baja lógica) una ruta, mandarla por mail | `EvaluacionService`, `EmailService` |
| `CatalogoController` (`/api`) | `GET /cursos` · `GET /cursos/{id}` · `GET /estadisticas` · `GET /health` | Consultas **públicas** de cursos y estadísticas | `CatalogoService` |
| `AdministracionController` (`/api/admin`) | `GET/POST/PUT/DELETE /cursos` · `GET /usuarios` · `PATCH /usuarios/{id}/estado` | **ABM** del administrador (solo rol `ADMINISTRADOR`) | `AdministracionService` |

> Los verbos HTTP significan: **GET** = leer, **POST** = crear/ejecutar, **PUT** = reemplazar/editar, **PATCH** = cambiar una parte, **DELETE** = dar de baja.

### 9.4 `dtos/` — los formularios (5 archivos, varias clases adentro de cada uno)

Un archivo agrupa los DTO de un tema como clases internas (por eso se ve `SolicitudesDTO.Login`).

| Archivo | Clases | Para qué |
|---|---|---|
| `PersonasDTO` | `PersonaDTO` (salida: perfil sin clave), `PersonaRegistroDTO` (entrada de registro), `PersonaActualizacionDTO` (entrada de edición) | Datos de cuenta |
| `SolicitudesDTO` | `Login`, `CambioClave`, `RecuperacionSolicitud`, `RecuperacionConfirmacion`, `EstadoCuenta`, `EnviarResultado`, `ApiErrorDTO` | Pedidos chicos y el formato estándar de error |
| `EvaluacionesDTO` | `PerfilEvaluacionDTO` (entrada: el formulario), `EvaluacionRespuestaDTO` (salida: plan + cursos), `EvaluacionHistorialDTO` | Todo lo del orientador |
| `CatalogoDTO` | `CursoDTO`, `EstadisticaDTO` | Lo que se muestra de catálogos |
| `AdminDTO` | `CursoAdminRequestDTO` | Formularios del panel admin |

**¿Por qué no devolver directamente la entidad (`Persona`) y listo?** Porque la entidad tiene el hash de la clave, el token de recuperación, etc. El DTO es un **filtro**: solo sale lo que se decide mostrar. Además las **validaciones** (`@NotBlank`, `@Email`, `@Size`, `@Min`, `@Max`, `@Pattern`) viven en los DTO.

### 9.5 `models/` — las fichas (12 clases = 14 tablas)

Cada clase con `@Entity` es una tabla. Detalle completo en la [sección 10](#10-la-base-de-datos-las-14-tablas-y-por-qué-existen).

| Clase | Tabla(s) que genera | Una línea |
|---|---|---|
| `Usuario` | `usuario` | Datos de **acceso** (correo, hash, rol, activo, sesión, recuperación) |
| `Persona` (hereda de `Usuario`) | `persona` | Datos **personales** (nombre, apellido, localidad, notificaciones) |
| `PerfilLaboral` | `perfil_laboral` + `perfil_laboral_habilidades` | Lo laboral de la persona y su lista de habilidades |
| `Institucion` | `institucion` | Quién dicta el curso |
| `CategoriaCurso` | `categoria_curso` | El **tipo** de curso (curso, taller, carrera…) |
| `SectorLaboral` | `sector_laboral` | El **rubro** (gastronomía, tecnología…) |
| `Curso` | `curso` | El catálogo de cursos (con el enlace a su página en `url_fuente`) |
| `Evaluacion` | `evaluacion` + `evaluacion_sectores` | Una consulta a la IA: plan, motor usado, sectores |
| `ResultadoRuta` | `resultado_ruta` | Cada curso recomendado dentro de una evaluación, con su puntaje |
| `EstadisticaIpiec` | `estadistica_ipiec` | Una **medición**: valor de un indicador en una fecha (y una dimensión) |
| `Indicador` | `indicador` | Qué se mide: tema, serie, unidad, fuente y periodicidad |
| `DimensionEstadistica` | `dimension_estadistica` | La rama de actividad o el nivel de instrucción por el que se desglosa |

Tres enums (listas cerradas de valores): `Usuario.TipoUsuario {PERSONA, ADMINISTRADOR}`, `Curso.Modalidad {PRESENCIAL, VIRTUAL, HIBRIDA, A_DEFINIR}`, `Evaluacion.Motor {GEMINI, LOCAL}`.

### 9.6 `repositories/` — los archivistas (10)

Son **interfaces** (sin código dentro). Spring escribe la implementación leyendo el nombre del método. Ejemplo:

```java
Optional<Persona> findByEmailIgnoreCaseAndActivoTrue(String email);
//   "buscá una Persona cuyo email (sin importar mayúsculas) coincida Y activo = true"
```

Spring lo traduce a `SELECT … WHERE lower(email)=? AND activo=true`. **Los valores siempre viajan como parámetros** (no se pegan al texto SQL), por eso es inmune a inyección SQL.

| Repository | Para qué |
|---|---|
| `PersonaRepository` | Buscar por correo, por token de recuperación, bloquear fila al recuperar/loguear, listar suscriptos a avisos |
| `CursoRepository` | Cursos activos, por categoría (para unificar categorías) y por nombre |
| `EvaluacionRepository` | Historial de una persona (filtrado por **su** correo), rutas de visitas sin cuenta |
| `InstitucionRepository`, `CategoriaRepository`, `SectorRepository` | Buscar por nombre sin importar mayúsculas (para no duplicar) |
| `EstadisticaIpiecRepository` | Mediciones ordenadas por fecha (trae indicador y dimensión juntos); evitar duplicados al reimportar |
| `IndicadorRepository`, `DimensionEstadisticaRepository` | Buscar el indicador por tema y serie, o la dimensión por nombre, para no repetirlos al importar |

`JpaRepository<Entidad, Integer>` ya trae gratis `save`, `findById`, `findAll`, `count`, `delete`…

### 9.7 `security/` — la guardia (2)

| Archivo | Qué hace |
|---|---|
| `SecurityConfig.java` | Define **qué rutas son públicas, cuáles requieren sesión y cuáles solo admin**; usa **BCrypt** para claves; configura el login con Google; incluye `SesionVigenteFilter` (sesión única) y la lista de rutas de evaluaciones de visitas. |
| `LimitadorIntentos.java` | Freno anti-abuso en memoria: máximo 10 logins fallidos, 5 pedidos de recuperación y 5 correos cada 15 minutos por IP. Excedido → error 429. |

### 9.8 `services/` — los empleados que resuelven (8)

| Servicio | Responsabilidad |
|---|---|
| `PersonaService` | Registro, edición, cambio de clave, baja lógica, login con Google, sesión única, recuperación de clave |
| `AccesoService` | Puente con Spring Security: "dado un correo, traeme la persona y su rol" (login clásico y Google) |
| `EvaluacionService` | **El corazón:** afinidad, prompt, llamada a la IA, reintentos, plan local, guardado del historial |
| `GeminiService` | **Único** lugar que se conecta con Google Gemini (HTTP) |
| `CatalogoService` | Listar/buscar cursos y estadísticas; armar el "contexto estadístico" para la IA y el resumen de la ciudad |
| `AdministracionService` | ABM de cursos, bloquear/desbloquear usuarios |
| `EmailService` | Enviar correos (ruta por mail, recuperación de clave, aviso de curso nuevo) |

### 9.9 `static/` — el frontend

| Archivo | Rol |
|---|---|
| `index.html` + `script.js` (el más grande) | Página principal: formulario, resultados, historial, lectura del plan. `script.js` hace los `fetch` a `/api/evaluaciones`, `/api/cursos`, etc. |
| `cuenta.html` + `cuenta.js` + `cuenta.css` | Registro, login (clásico y Google), recuperación, mi perfil, mi historial |
| `administracion.html` + `.js` + `.css` | Panel admin (personas y cursos) |
| `guia.html` | Página "Cómo funciona" para el público |
| `oficia-ui.js` / `oficia-ui.css` | Encabezado común: menú, nombre/foto de la persona logueada |
| `ofi-chat.js` | El motor del "chat" del asistente en pantalla |
| `ofi-tema.css`, `ofi-home.css`, `ofi-paginas.css`, `ofi-guia.css`, `styles.css` | Estilos |
| `theme.js` | Modo claro/oscuro |
| `ofi-fondo.js`, `ofi-mascota.js` | Fondo y mascota decorativos |
| `catalogos.js` | Listas fijas del formulario (rubros, habilidades…) |
| `icons.js` | Íconos (Lucide, ver `LICENSE-lucide.txt`) |
| `lottie_light.min.js` + `analytics.json` | Animación del ícono de "El panorama laboral" |
| `fonts/`, `logos/` | Tipografías e imágenes |

---

## 10. La base de datos: las 14 tablas y por qué existen

Hibernate (la librería de JPA) **crea y actualiza las tablas solo** (`spring.jpa.hibernate.ddl-auto=update`) leyendo las clases `@Entity`. Los nombres de columna se pasan a `snake_case` (`fechaAlta` → `fecha_alta`).

### 10.1 Mapa de relaciones

```text
 usuario ◄── (herencia) ── persona ──1:1──► perfil_laboral ──1:N──► perfil_laboral_habilidades
                              │
                              └──1:N──► evaluacion ──1:N──► resultado_ruta ◄──N:1── curso
                                            │                                          │
                                            └──1:N──► evaluacion_sectores              ├─N:1─► institucion
                                                                                       ├─N:1─► categoria_curso
                                                                                       └─N:1─► sector_laboral

 estadistica_ipiec ──N:1──► indicador            (qué se mide: unidad, fuente, periodicidad)
                   └─N:1──► dimension_estadistica (rama o nivel de instrucción; puede quedar vacía)
```

Lectura: "una **persona** tiene **muchas evaluaciones**; cada evaluación tiene **muchos resultados**; cada resultado apunta a **un curso**".

### 10.2 Las tablas, una por una

#### 1) `usuario` — "quién puede entrar"
Solo lo de **acceso**: `id`, `email` (único), `password` (**hash BCrypt**, nunca la clave real), `tipo` (PERSONA/ADMINISTRADOR), `activo`, `fecha_alta`, `fecha_baja`, `avatar_url`, `google_id`, `version_sesion`, y los datos de recuperación (`recuperacion_hash`, `recuperacion_vence`, `recuperacion_solicitada`).
**Por qué existe:** separar *credenciales* de *datos personales*. **Se usa:** en cada login, cada vez que el filtro verifica la sesión, al recuperar clave.

#### 2) `persona` — "quién es"
`id` (es el mismo que el de `usuario`), `nombre`, `apellido`, `localidad`, `recibir_notificaciones`, `perfil_id` (apunta a `perfil_laboral`).
**Por qué existe:** `Persona` **hereda** de `Usuario` (estrategia `JOINED`): Java ve una sola clase, la base guarda dos tablas unidas por el `id`. Es **herencia** de la programación orientada a objetos llevada a la base. Mañana un `Empresa extends Usuario` tendría su propia tabla sin tocar `usuario`.
**Se usa:** registro, edición de perfil, historial (la evaluación apunta a la persona).

#### 3) `perfil_laboral` — "qué sabe y qué busca"
`anios_experiencia`, `sector_previo`, `nivel_educativo`, `disponibilidad_horaria`, `situacion_actual`, `intereses`, `comentario_libre`.
**Relación 1:1** con `persona` (con `cascade ALL` y `orphanRemoval`: si se guarda/borra la persona, el perfil acompaña).
**Por qué existe:** separar lo *laboral* (que cambia y es lo que usa la IA) de lo *personal*. **Se usa:** al registrarse y al precargar el formulario de la ruta.

#### 4) `perfil_laboral_habilidades` — "lista de habilidades"
Columnas: `perfil_laboral_id`, `habilidades` (un texto por fila). Es una **colección de valores** (`@ElementCollection`): evita inventar una tabla `habilidad` con id propio para guardar simples textos como "Idiomas" o "Cocina y gastronomía".
**Relación 1:N** con `perfil_laboral`.

#### 5) `institucion` — "quién dicta"
`id`, `nombre` (único). **Por qué:** muchos cursos comparten institución; guardarla una vez evita escribir "Polo Creativo" 30 veces con distinta ortografía (**normalización**). **1:N** con `curso`.

#### 6) `categoria_curso` — "tipo de curso"
`id`, `nombre`, `descripcion`. Valores reales: `curso`, `taller`, `carrera` y `formacion_profesional` (esta última también es la categoría por defecto cuando un curso no indica tipo). **1:N** con `curso`.
**Regla de nombres:** el `nombre` se guarda siempre en su forma canónica (minúsculas, sin tildes, con guion bajo en vez de espacios), calculada por `CategoriaCurso.nombreCanonico`. Así "Formación profesional" y "formacion_profesional" son **la misma** categoría y no se duplica. Si una base vieja ya tenía repetidas, `AppConfig.unificarCategorias` las une al arrancar (reasigna los cursos y borra la sobrante). El front muestra el nombre "embellecido" con `prettify`.

#### 7) `sector_laboral` — "rubro"
`id`, `nombre` (único), `descripcion`. Ejemplos: Gastronomía, Tecnología, Textil. **1:N** con `curso`.

#### 8) `curso` — "el catálogo"
Datos del curso: `nombre`, `descripcion`, `duracion`, `url_fuente`, `modalidad`, `horario`, `edad_destinatarios`, `estado_inscripcion`, `cupo`, `lugar`, `cantidad_materias`, `requisitos`, `activo`, `fecha_actualizacion`.
Claves foráneas: `institucion_id`, `categoria_id`, `sector_id`.
**La edad se guarda una sola vez**, como el texto publicado (`edad_destinatarios`, por ejemplo "10 a 16 AÑOS"): había columnas `edad_minima`/`edad_maxima` y `turno` que nunca se llenaban con los datos de origen y se eliminaron.
**Enlace de origen:** `url_fuente` guarda la página pública del curso; la tarjeta del resultado y los correos la muestran como «Ver la fuente». (El seguimiento del scraping —`estado_scraping`, `fecha_ultimo_intento`, `fecha_ultimo_scraping`, `ultimo_error`— se eliminó.)
**Se usa:** en el catálogo público, al calcular afinidad y en el ABM admin.

#### 9) `evaluacion` — "una consulta a la IA"
`id`, `fecha`, `plan_personalizado` (el texto largo que redactó la IA o el motor local), `motor_generacion` (**GEMINI** o **LOCAL**), `advertencia_motor` (por qué se usó LOCAL, si pasó), `activo`, `fecha_baja`, `persona_id` (puede ser nulo: visitas sin cuenta).
**Se usa:** historial y envío por correo.

#### 10) `evaluacion_sectores` — "áreas recomendadas"
`evaluacion_id`, `sectores`, `orden`. Los 1 a 3 rubros que se sugirieron en esa evaluación (colección de textos con orden).

#### 11) `resultado_ruta` — "cada curso recomendado"
`id`, `evaluacion_id`, `curso_id`, `orden` (1° recomendación, 2°…), **`puntaje`** (la afinidad 0–100), `justificacion` (por qué).
**Es la tabla que resuelve la relación N:M** *evaluación ↔ curso* (una evaluación recomienda varios cursos; un curso aparece en muchas evaluaciones) **y además guarda datos propios de la relación** (orden, puntaje, justificación). Por eso tiene sentido como tabla y no como simple lista.

#### 12) `estadistica_ipiec` — "una medición"
`id`, `valor`, `fecha`, y dos claves foráneas: `indicador_id` (obligatoria) y `dimension_id` (puede quedar vacía: las tasas del mercado de trabajo no se desglosan por rama). El texto del período ("2025 T1", "2025/03" o "2025") **no se guarda**: se calcula con la fecha y la periodicidad del indicador. Se carga de los CSV al arrancar. **Se usa:** para armar el contexto que lee la IA y para el panel "panorama laboral".

#### 13) `indicador` — "qué se mide"
`id`, `tema` (por ejemplo "Tasa del mercado de trabajo"), `serie` (la columna: `tasa_desocupacion`), `unidad` (porcentaje, personas, empresas), `fuente` y `periodicidad` (mensual, trimestral o anual). La pareja `tema` + `serie` es única. **Por qué existe:** la unidad, la fuente y la periodicidad dependen del indicador, no de cada medición; antes se repetían en las 534 filas de `estadistica_ipiec`. **1:N** con `estadistica_ipiec`.

#### 14) `dimension_estadistica` — "por qué rama o nivel se desglosa"
`id`, `nombre` (único). Ejemplos: "Hoteles y restaurantes", "Primario completo". Los archivos del IPIEC escriben distinto la misma rama ("Pesca" y "Pesca y acuicultura"); al importar se unifican (`DimensionEstadistica.normalizar`). **1:N** con `estadistica_ipiec`.

### 10.3 Qué se descartó y por qué (tema que suele preguntar el profe)

Antes había 18 tablas. Se eliminaron por ser redundantes:
- `empresa` y `oferta_laboral` → se quitaron junto con las ofertas laborales (ningún usuario las veía en la web; pueden volver el año próximo).
- `fuente_scraping` → se eliminó junto con el scraping (el curso solo conserva su enlace `url_fuente`).
- `curso_etiquetas` → las etiquetas repetían rubro y tipo.
- `habilidad` y `curso_habilidad` → guardaban datos repetidos de lo que ya decía el curso; la afinidad por habilidades se calcula leyendo el texto del curso, así que no hacía falta una tabla intermedia.
- `evaluacionia` → ya estaba unida a `evaluacion`.

> El enunciado de la cátedra pide **tablas lógicas** (1:1, 1:N, N:M con justificación), no una cantidad fija. Acá hay: **herencia** (usuario→persona), **1:1** (persona↔perfil), **1:N** (persona→evaluaciones, institución→cursos…) y **N:M con atributos** (evaluación↔curso vía `resultado_ruta`).

### 10.4 Cuándo se escribe en cada tabla

| Momento | Tablas que cambian |
|---|---|
| Arranque (primera vez) | `curso`, `institucion`, `categoria_curso`, `sector_laboral`, `estadistica_ipiec`, `indicador`, `dimension_estadistica` (importados); `usuario`+`persona`+`perfil_laboral` (si hay admin configurado) |
| Registro | `usuario`, `persona`, `perfil_laboral`, `perfil_laboral_habilidades` |
| Login | `usuario.version_sesion` (+1) |
| Pedir una ruta (con cuenta) | `evaluacion`, `evaluacion_sectores`, `resultado_ruta` |
| Pedir una ruta (visita) | lo mismo pero `evaluacion.persona_id = NULL` |
| Borrar una ruta del historial | `evaluacion.activo = false`, `fecha_baja` |
| Darme de baja | `usuario.activo = false`, `fecha_baja`, `version_sesion` (+1) |
| Admin edita/da de baja un curso | `curso` |
| Alta de curso (admin) | `curso` (+ `institucion`, `categoria_curso`, `sector_laboral` si no existían) |

### 10.5 Por qué se eligió cada tabla (la justificación para defender)

Criterio general (🛠️ **normalización**): cada dato vive en **un solo lugar**; lo que se repite se separa en otra tabla y se referencia con una **clave foránea**. Así se evitan inconsistencias ("Polo Creativo" vs "polo creativo") y se pueden cambiar datos sin tocar cientos de filas.
🏠 Es como una agenda: el teléfono de cada persona está **una sola vez**; en los demás lados solo se anota "ver agenda, página 4".

| Tabla | 🛠️ Por qué existe (justificación técnica) | 🏠 En criollo |
|---|---|---|
| `usuario` | **Separa credenciales de identidad** (principio de responsabilidad única). Solo guarda lo necesario para autenticar. Permite sumar otros tipos de cuenta por herencia. | La "tarjeta de entrada" |
| `persona` | **Especialización por herencia JOINED**: lo propio de la persona física (nombre, apellido, localidad). | El "documento" |
| `perfil_laboral` | **Composición 1:1**: el perfil laboral cambia seguido y es lo que consume el motor de recomendación; separarlo evita ensuciar la tabla de identidad. | El "currículum" |
| `perfil_laboral_habilidades` | **Colección de valores** (`@ElementCollection`): son textos simples sin atributos propios, no ameritan una entidad con id. | La lista de "lo que sé hacer" |
| `institucion` | **Normalización**: muchas ofertas por institución, un solo nombre. Permite filtrar/contar por institución. | La lista de escuelas |
| `categoria_curso` | **Catálogo cerrado** del *tipo* de actividad (curso, taller, carrera, formación profesional). Los nombres se guardan en forma canónica para que no haya duplicados por tildes, mayúsculas o espacios. | Las etiquetas de tipo |
| `sector_laboral` | **Eje común** que conecta dos mundos: qué curso pertenece a qué rubro. Hace posible cruzar "cursos ↔ datos de la ciudad" (los datos de la ciudad se cruzan por código, con `ramaParaRubro`). | El mapa de rubros |
| `curso` | Es la **entidad central del catálogo**: nombre, descripción, duración, modalidad, edad, requisitos, lugar, enlace y las relaciones a institución, categoría y sector. | El menú de cursos |
| `evaluacion` | **Registro histórico**: una fila por consulta (fecha, plan, motor usado, aviso). Permite el historial, el reenvío por correo y la **baja lógica**. Puede tener `persona_id` nulo (visitas sin cuenta). | Cada consulta hecha |
| `evaluacion_sectores` | **Colección ordenada** de textos (`@OrderColumn`): las 1–3 áreas sugeridas, en orden. | Las áreas recomendadas |
| `resultado_ruta` | **Tabla asociativa N:M con atributos propios** (orden, puntaje, justificación). Es lo que hace explicable la recomendación y permite auditar "por qué ese curso con ese %". | El renglón de cada curso recomendado |
| `estadistica_ipiec` | **Datos de contexto**: una fila por medición (valor + fecha) de indicadores laborales oficiales que se cargan desde CSV y alimentan el "panorama laboral". Todo lo que depende del indicador se saca a `indicador` (3FN). | Los números de la ciudad |
| `indicador` | **Dependencia transitiva eliminada (3FN)**: la unidad, la fuente y la periodicidad dependen de *qué* se mide, no de cada medición. Se guardan una vez y las mediciones apuntan a este registro. | La ficha de cada "termómetro" |
| `dimension_estadistica` | **Valores repetidos pasados a catálogo**: las ramas y niveles de instrucción se guardan una vez, con el nombre unificado. Evita "Pesca" y "Pesca y acuicultura" como si fueran dos cosas. | La lista de ramas |

**¿Qué NO se guarda a propósito?**
- La **afinidad por curso** de una consulta que no se recomendó: se calcula al momento y no se persiste (evita datos viejos y una tabla gigante de "persona × curso").
- El **prompt** y la **respuesta cruda** de Gemini: solo se guarda el resultado interpretado.
- Las **respuestas del chatbot** de cada consulta (ver sección 15): viajan en el pedido, se usan para calcular y no se almacenan por separado. Lo que sí se guarda del perfil es lo que la persona carga en **"Mi cuenta"** (`perfil_laboral`).


### 10.6 Normalización: qué se hizo y qué se dejó a propósito

Las tres reglas que vimos en la materia, aplicadas a OficIA:

- **1FN (valores atómicos):** una columna guarda **un solo dato**. Por eso las habilidades están en `perfil_laboral_habilidades` y no en un texto con comas, y `indicador` separa `tema` y `serie` (antes eran un solo texto "tema: columna").
- **2FN (sin dependencias parciales):** todas las tablas tienen una clave simple (`id`), así que no hay dependencias parciales.
- **3FN (sin dependencias transitivas):** ninguna columna depende de otra que no sea la clave. El caso corregido es `estadistica_ipiec`: la unidad y la fuente dependían del indicador, no de cada medición, y se repetían en 534 filas. Ahora viven en `indicador`.

Un valor **repetido** no rompe la 3FN por sí solo: lo que la rompe es que otra columna *dependa* de ese valor. Por eso, por ejemplo, el teléfono de `institucion` es un simple texto: no necesita tabla propia.

**Lo que se corrigió (noviembre 2026):**

| Problema | Qué se hizo |
|---|---|
| Categoría duplicada ("Formación profesional" y "formacion_profesional") | Nombre canónico (`CategoriaCurso.nombreCanonico`) y unificación al arrancar |
| `estadistica_ipiec` repetía unidad y fuente, guardaba el indicador como "tema: columna" y la rama como texto "Dimensión: X" | Tablas `indicador` y `dimension_estadistica`; la medición solo guarda valor, fecha y dos claves |
| Período y fecha eran dos columnas para el mismo dato | El período se **calcula** a partir de la fecha y de la periodicidad del indicador |
| Ramas escritas distinto en archivos distintos | `DimensionEstadistica.normalizar` las unifica |
| `sector_id` de estadísticas nunca se completaba | Se eliminó |
| `curso.edad_minima`, `edad_maxima` y `turno` siempre vacías | Se eliminaron; la edad queda en `edad_destinatarios` |
| La variación anual del empleo industrial figuraba en "personas" | Ahora se guarda como porcentaje (las columnas que terminan en `_pct`) |
| El teléfono de contacto vivía dentro del texto de `curso.horario` | Columna propia `institucion.telefono`; al arrancar, el backend lo mueve solo y deja el horario limpio (`AppConfig.separarTelefonosDeContacto`) |
| Instituciones y sectores podían duplicarse por espacios o guiones bajos | `Institucion.limpiarNombre` y `SectorRepository.obtenerOCrear` normalizan el nombre antes de buscar o crear |
| `curso` guardaba el seguimiento del scraping (4 columnas) que ya no se usa | Se eliminó el scraping y esas columnas; queda solo `url_fuente` |
| Habilidades e interés del perfil se escribían a mano y no coincidían con lo que entiende el chat | Lista cerrada compartida (`catalogos.js`): etiquetas para marcar en «Mi cuenta» y las mismas opciones en el chat |

**Lo que queda redundante a propósito (se puede defender):**

- `activo` junto con `fecha_baja`: `activo` equivale a "no tiene fecha de baja", pero simplifica las consultas (`...ActivoTrue`) y la fecha deja la auditoría.
- `evaluacion_sectores` guarda **nombres** de sector en vez de claves: es una *foto* de lo que se recomendó ese día; si el sector se renombra, la evaluación vieja conserva lo que vio la persona.
- `evaluacion.plan_personalizado`: es el texto que escribió la IA; la parte estructurada (qué cursos, en qué orden, con qué puntaje) está en `resultado_ruta`.
- `curso` quedó sin columnas de seguimiento: todas sus columnas dependen del id del curso (3FN).

**Lo que se reconoce como mejorable (para responder con honestidad):**

- `perfil_laboral.sector_previo` e `intereses` guardan **texto de un catálogo cerrado** (no una clave a `sector_laboral`): el catálogo de rubros que ve la persona («Cocina y gastronomía», «Orientación general»…) no coincide uno a uno con los sectores del catálogo de cursos, así que una clave foránea forzaría una equivalencia inventada. Se eligió la opción más simple y explicable.
- `habilidades` sí es una lista cerrada, pero se guarda como texto en `perfil_laboral_habilidades` (no como tabla de habilidades): una tabla `habilidad` ya existió y se descartó porque repetía el sector y la categoría del curso.

---

## 11. Seguridad: sesiones, contraseñas, roles, límites

Todo está en `security/SecurityConfig.java`, `security/LimitadorIntentos.java`, `AuthController`, `AccesoService` y `PersonaService`.

### 11.1 Contraseñas (BCrypt)
- Al registrarse: `passwordEncoder.encode(clave)` (en `PersonaService.crear`) → se guarda un **hash** de ~60 caracteres en `usuario.password`.
- Al entrar: Spring compara lo escrito contra el hash. **Nadie (ni el admin, ni vos) puede ver la clave original.**
- BCrypt es **lento a propósito** y agrega una **sal** al azar: dos personas con la misma clave tienen hashes distintos.
- *Ejemplo:* es como la **huella digital**: se puede comprobar si dos huellas coinciden, pero con la huella no se puede reconstruir a la persona.
- Reglas de clave: mínimo 10 caracteres, máximo 72 bytes (límite de BCrypt) — en `PersonasDTO`/`SolicitudesDTO` y reforzado en `PersonaService`.

### 11.2 Sesiones (cookie `JSESSIONID`)
- El servidor guarda la sesión **en su memoria**; el navegador solo recibe un número al azar en una cookie `HttpOnly` (JavaScript no puede leerla) y `SameSite=Lax`.
- `server.servlet.session.timeout=8h`.
- *Ejemplo niño:* es la **pulsera** del parque de diversiones: te la ponen al entrar, no tiene tu nombre escrito, pero en la puerta tienen una lista que dice "pulsera 4821 = Ana".
- Al loguear se llama a `request.changeSessionId()` si ya había sesión (evita *session fixation*).

### 11.3 Sesión única (una sola persona activa por cuenta)
- `usuario.version_sesion` es un contador. **Cada login lo incrementa** (`iniciarSesionUnica`) y esa versión se guarda también en la sesión (`oficiaVersionSesion`).
- `SesionVigenteFilter` corre en **cada pedido**: compara la versión de la sesión con la de la base. Si no coinciden (porque la cuenta entró desde otro lado, la bloquearon o cambió la clave) → se invalida la sesión.
- *Ejemplo niño:* cada vez que entrás te dan un número de ticket nuevo y rompen el anterior. Si alguien usa el ticket viejo, la guardia lo rechaza.
- Probado en `SesionSeguridadIntegrationTest.segundoIngresoReemplazaAlPrimero...`.

### 11.4 Quién puede entrar a qué (`SecurityConfig.filterChain`)

| Ruta | Acceso |
|---|---|
| `/`, `*.html`, `*.css`, `*.js`, `/logos/**`, `/api/health` | Público (es el sitio) |
| `/api/auth/login`, `/api/auth/recuperacion/**`, `POST /api/personas` (registro), `/api/enviar-resultado` | Público |
| `GET /api/cursos/**`, `GET /api/estadisticas` | Público (catálogo) |
| `POST /api/evaluaciones` | Público (una visita puede pedir su ruta; si tiene sesión, se guarda a su nombre) |
| `/api/auth/me`, `/api/auth/logout`, `/api/personas/me/**`, `/api/evaluaciones/**` | **Requiere sesión** |
| `/api/admin/**` | **Solo rol `ADMINISTRADOR`** |
| Cualquier otra | Requiere sesión |

Errores: sin sesión → **401**; con sesión pero sin permiso → **403** (ambos con JSON legible).

### 11.5 Límite de intentos (`LimitadorIntentos`)
Cuenta por IP en una ventana de 15 minutos: 10 logins fallidos, 5 pedidos de recuperación, 5 envíos de correo. Si se pasa → `DemasiadosIntentosException` → **429**. Un login fallido mensajea siempre lo mismo ("correo o contraseña incorrectos") para no revelar si el correo existe. Se prueba en `SesionSeguridadIntegrationTest.loginFallidoRepetido...`.

### 11.6 Google (opcional)
Solo si `GOOGLE_OAUTH_ENABLED=true` y hay credenciales (perfil `google`). `AccesoService.loadUser` busca/crea la persona con `PersonaService.obtenerOCrearDesdeGoogle` (guarda `google_id` y `avatar_url`, **no inventa clave**). Si la persona ya tenía cuenta con ese correo, se **vincula** en vez de duplicar.

### 11.7 Recuperación de clave
1. `POST /api/auth/recuperacion` con el correo → `PersonaService.solicitar`.
2. Se genera un **token aleatorio de 32 bytes**; en la base se guarda **solo su huella (hash SHA-256)** en `usuario.recuperacion_hash` + vencimiento a 20 min.
3. Se manda por mail un enlace `cuenta.html#recuperar=TOKEN` (el `#` hace que el token **no llegue** a los logs del servidor).
4. `POST /api/auth/recuperacion/confirmar` → `confirmar`: busca por huella, verifica vencimiento, cambia la clave, borra el token (**de un solo uso**) y revoca las sesiones.
5. Siempre responde igual exista o no el correo (no filtra cuentas) y no se puede pedir más de uno cada 2 minutos.

### 11.8 Protección contra otros ataques

| Amenaza | Qué hay |
|---|---|
| **Inyección SQL** | Todo acceso a datos es con Spring Data/JPA con **parámetros** (nunca se concatena texto del usuario en SQL). Los campos libres (observación, comentario…) se guardan como dato, jamás se ejecutan. Las únicas sentencias con SQL escrito a mano están en `AppConfig.migrarColumnasHeredadas` y usan **nombres de tabla/columna constantes del código**, no texto del usuario. |
| **XSS** (meter `<script>` en un texto) | El plan se convierte a HTML en `script.js` **escapando primero** y dando formato después (probado en `TextoParaPersonasTest.markdownDelPlanSeEscapa...`). El mail escapa el HTML en `EmailService.escapar`. |
| **Datos de más** | Los DTO no incluyen hash ni tokens. |
| **Ver lo de otro** | El historial se busca por el correo **de la sesión**, nunca por un id mandado por el cliente; una visita solo puede reenviarse **su propia** ruta (se recuerda en la sesión qué rutas generó, `RutasDeLaSesion`). |
| **Prompt injection** (alguien escribe "ignorá tus instrucciones…" en el comentario) | Los datos van como **JSON** dentro del prompt; la respuesta de Gemini se valida (solo se aceptan **IDs de cursos que Java le dio**); la IA no ejecuta nada ni accede a la base. Riesgo residual: podría redactar un texto raro en el plan, pero no puede inventar cursos ni tocar datos. |
| **Clave de Gemini** | Va por variable de entorno (`GEMINI_API_KEY`), nunca en el código; los errores guardan solo el código HTTP, no la URL. |
| **CSRF** | Está **desactivado** (`csrf().disable()`) por convención de la cátedra; mitigación: cookie `SameSite=Lax` y CORS con orígenes permitidos. Es un límite reconocido (ver sección 25). |

---

## 12. La IA: dónde vive, qué recibe, qué devuelve

### 12.1 Dónde está cada cosa

| Pregunta | Respuesta |
|---|---|
| ¿Qué IA se usa? | **Google Gemini** (modelo configurable en `oficia.gemini.model`, por defecto `gemini-3.5-flash-lite`). |
| ¿Qué archivo se conecta con Google? | **Solo** `services/GeminiService.java` (hace un `POST` a `generativelanguage.googleapis.com/…:generateContent`). Tiene dos métodos: `completarJson` (obliga respuesta JSON) y `completar` (texto libre). |
| ¿Quién usa a `GeminiService`? | `EvaluacionService.crearAnalisis` (el plan y la selección de cursos). **Nadie más.** Admite hasta **dos claves** (`GEMINI_API_KEY` y `GEMINI_API_KEY_2`): si la primera no responde tras reintentar ~15 s, prueba la segunda; si también falla, se usa el plan local. |
| ¿Dónde se guardan los **prompts**? | **En el código Java, no en la base.** Prompt de la ruta: `EvaluacionService.crearPrompt`. Si querés cambiar cómo "piensa" la IA, editás ese texto y reiniciás. |
| ¿Dónde está la clave de la IA? | Variable de entorno `GEMINI_API_KEY` (leída en `application.properties`). Sin clave → motor LOCAL automático. |
| ¿Dónde queda guardado lo que dijo la IA? | `evaluacion.plan_personalizado` (texto), `evaluacion.motor_generacion` (`GEMINI`/`LOCAL`), `evaluacion.advertencia_motor`, `evaluacion_sectores` y `resultado_ruta` (curso, orden, puntaje, justificación). |
| ¿Se guarda el prompt o la respuesta cruda? | **No.** Solo el resultado ya interpretado. |
| ¿Qué datos personales salen hacia Google? | Solo el **perfil de la evaluación** (rubro, intereses, habilidades, edad en rango, disponibilidad, comentario…). Se deja afuera la ubicación del navegador (`perfilParaGemini`, minimización de datos). No se manda correo ni nombre. |

### 12.2 Paso a paso de `EvaluacionService.evaluar`

```text
validarPerfil
   │
   ▼ (transacción de LECTURA)
puntuarYSeleccionar ──► afinidad de cada curso, top 35 con ≥ 15 %
buscarPersona, recomendarSectores, construirContexto (estadísticas), resumenParaPersona
   │
   ▼ (sin transacción: es una llamada de red lenta)
crearAnalisis
   ├─ sin candidatos         → plan LOCAL + aviso
   ├─ sin GEMINI_API_KEY     → plan LOCAL + aviso
   └─ con clave: crearPrompt → GeminiService.completarJson
         ├─ OK → interpretarAnalisisGemini (valida IDs, promedia afinidad)
         └─ falla → ¿es pasajera (429, 5xx, timeout, JSON roto)? reintenta 1 s, 2 s, 3 s…
                    hasta 15 s en total → si no, plan LOCAL + aviso
   │
   ▼ (transacción de ESCRITURA)
guardarEvaluacion → evaluacion + evaluacion_sectores + resultado_ruta
   │
   ▼
mapearRespuesta → EvaluacionRespuestaDTO → JSON al navegador
```

**Por qué dos transacciones separadas:** no se mantiene la base "bloqueada" mientras se espera a Google (que puede tardar segundos).

### 12.3 Qué le pedimos a Gemini (resumen del prompt)
- Rol: orientadora laboral de Río Grande; **comparar** el perfil con cada curso, no repetir el ranking.
- Elegir **2 a 5 IDs** del catálogo dado; no inventar ofertas, fechas, cupos, certificaciones ni estadísticas.
- Armar un trayecto progresivo; explicar en lenguaje simple (español rioplatense, trato de "vos"); 500–800 palabras.
- Estadísticas **en criollo** ("de cada 100 personas, 45 tienen trabajo"), bajo el título **"El panorama laboral"**.
- **No recomendar cursos iniciales sobre algo que la persona ya sabe** (si marcó "Tecnología básica", no ofrecer "Alfabetización digital").
- No escribir los IDs en el texto (además `quitarIdsInternos` los borra por las dudas).
- Respuesta **solo JSON**: `{"sectores":[…], "seleccion":[{"id":…, "afinidad":0-100, "justificacion":"…"}], "plan_personalizado":"markdown"}`.
- Escala orientativa de afinidad (85-100 coinciden rubro/interés/edad/horario; 60-84 la mayoría; 35-59 parcial; <35 débil).

### 12.4 Cómo se valida lo que devuelve la IA (`interpretarAnalisisGemini`)
Se parsea el JSON, **se descarta cualquier ID que no esté entre los candidatos enviados**, se limita la cantidad, se sanea el texto (`sanitizar`) y se **promedia** la afinidad de la IA con la calculada localmente (ver sección 14). Si el JSON no se puede interpretar, se trata como falla y entra el reintento/respaldo.

### 12.5 El motor LOCAL (plan B)
*(La lista completa de métodos y archivos está en la sección 13.)*

`crearPlanLocal` arma un texto con plantillas usando la misma selección por afinidad (umbral 30 %, hasta 4 cursos), los sectores sugeridos y los datos de la ciudad. Si no hay nada específico, ofrece hasta 2 **formaciones de base** (`formacionDeBase`: computación, empleabilidad, atención al público…). La respuesta lleva `motor = LOCAL` y un aviso visible: *"El análisis con IA no está disponible en este momento: la ruta se armó con las reglas locales de OficIA."* **El sistema nunca queda sin responder.**

### 12.6 Tiempos
`RestTemplate` (en `AppConfig`): conexión 8 s, lectura 25 s. Reintentos totales hasta 15 s (`LIMITE_REINTENTOS_GEMINI_MS`). `GeminiService.esTransitorio` define qué se reintenta: caídas de conexión, 429, 5xx, respuesta vacía o JSON mal formado; **no** se reintenta 400/401/403/404 (clave inválida, etc.).

---

## 13. Cuando Gemini no responde: el modo local

🛠️ **Técnico:** OficIA está diseñada con **degradación elegante** (*graceful degradation*): el cálculo que decide **qué cursos recomendar** es **siempre local y determinista** (Java puro). Gemini solo **mejora** el resultado (redacta el plan, reordena, aporta una afinidad que se promedia). Si Gemini falla, el sistema sigue entregando una ruta completa.
🏠 **En criollo:** el empleado **siempre** hace las cuentas él solo. La IA es un **asesor que redacta mejor el informe**. Si el asesor falta, el empleado escribe el informe con su plantilla de siempre.

### 13.1 ¿Cuándo se pasa al modo local?

Todo se decide en **`EvaluacionService.crearAnalisis`** (archivo `services/EvaluacionService.java`):

| Situación | Qué pasa | Aviso que ve la persona |
|---|---|---|
| **No hay ningún curso candidato** (nadie llegó al 15 %) | Se ofrece hasta 2 "formaciones de base" | "No hay cursos del catálogo con edad compatible y relación suficiente… Se muestran formaciones de base" |
| **No hay `GEMINI_API_KEY`** | Plan local directo | "El análisis con IA no está disponible…" |
| **Gemini falla** (timeout, 429, 5xx, respuesta vacía, JSON roto) | Reintenta hasta 15 s; si no, plan local | El mismo aviso |
| Error "permanente" (400/401/403/404, clave inválida) | **No** reintenta, va directo al plan local | El mismo aviso |

El resultado queda guardado con `evaluacion.motor_generacion = 'LOCAL'` y `evaluacion.advertencia_motor` con el motivo.

### 13.2 Los métodos que hacen el cálculo local (todos en `services/EvaluacionService.java`, salvo uno)

| Paso | Método | Qué hace |
|---|---|---|
| 1 | `puntuarYSeleccionar` | Toma todos los cursos activos, **descarta** los de edad incompatible, calcula la afinidad de cada uno, ordena y se queda con los de ≥ 15 % (máx. 35) |
| 2 | `edadCompatible`, `rangoEdad`, `rangoEdadEnTitulo` | Compara el rango del formulario con la edad del curso (campo o título: "+40 años"); excluye cursos infantiles para adultos. Si el curso no publica edad, **no inventa** incompatibilidad |
| 3 | **`puntuarCurso`** | **El corazón del cálculo**: suma puntos por rubro, interés, habilidades, edad, horario, nivel y comentario y los convierte en porcentaje (sección 14). Arma la **justificación** en texto con cada razón |
| 4 | `textoIndexable`, `normalizar` | Arma el texto del curso (nombre, descripción, institución, rubro, tipo, horario) sin tildes ni mayúsculas para poder comparar |
| 5 | `expandirTerminos`, `TERMINOS_HABILIDAD`, `TERMINOS_TRANSVERSALES` | Diccionarios de palabras relacionadas (cocina → gastronomía, pastelería…) |
| 6 | `contarCoincidencias`, `empiezaPalabra`, `contarHabilidades` | Cuentan cuántas palabras coinciden (al **comienzo** de palabra) |
| 7 | `esCursoInicial` | Detecta cursos "desde cero" para penalizarlos si la persona ya sabe el tema |
| 8 | `seleccionarRespaldo` | Elige hasta **4** cursos con ≥ 30 % |
| 9 | `formacionDeBase` | Si no hay nada específico: hasta **2** cursos de base (computación, empleabilidad, atención al público…) con 20 % fijo y un motivo explícito |
| 10 | `recomendarSectores` + `sectoresParaTexto` | Elige 2 áreas para explorar: primero por rubro (tabla de "áreas vecinas") y, si no hay rubro, por interés |
| 11 | `CatalogoService.resumenParaPersona` (+ `ramaParaRubro`) | **Único método de otro archivo** (`services/CatalogoService.java`): arma 2–3 frases con datos reales del IPIEC (desocupación, empleo y empleo registrado de su rama) |
| 12 | **`crearPlanLocal`** | Escribe el plan en Markdown con una **plantilla**: punto de partida, áreas, por qué cada curso (usa la justificación), datos de la ciudad, próximos pasos y aviso "se armó con reglas locales, sin IA" |
| 13 | `guardarEvaluacion` | Guarda igual que con IA (con `motor = LOCAL`) |

### 13.3 ¿Qué cambia entre IA y LOCAL?

| | Con Gemini | Modo LOCAL |
|---|---|---|
| Qué cursos se evalúan | Los mismos (cálculo local) | Los mismos |
| Afinidad mostrada | Promedio (local + IA) | **Solo la local** |
| Cantidad de recomendados | 2 a 5 elegidos por la IA | Hasta 4 (≥ 30 %) |
| Texto del plan | Redactado por la IA, 500–800 palabras, adaptado a la persona | **Plantilla** corta con los mismos datos |
| Estadísticas | La IA las explica en criollo | Se listan las frases de `resumenParaPersona` |
| Respuestas que usa | Las 10 | Solo 7 (no usa años de experiencia, situación ni personas a cargo, ver sección 15) |

> 💡 Para demostrárselo al profesor: sacá `GEMINI_API_KEY` (o desconectá internet), pedí una ruta y mostrá el aviso y el `motor_generacion = LOCAL` en phpMyAdmin.

---

## 14. La afinidad: cómo se calcula y dónde se guarda

### 14.1 Dónde
- **Se calcula** en `EvaluacionService.puntuarCurso(perfil, curso)` (Java, sin IA). Lo llama `puntuarYSeleccionar` para cada curso activo.
- **Se mezcla con la IA** en `interpretarAnalisisGemini`.
- **Se guarda** en `resultado_ruta.puntaje` (un valor por curso recomendado, por evaluación). **No existe una tabla de afinidades**: se calcula **al momento**, con el perfil que se envió, y solo se guarda lo recomendado.

### 14.2 La fórmula (explicada con una maestra que corrige)

Imaginá un examen donde cada pregunta vale distinto y **solo se evalúa lo que aplica a esa persona**. La nota es `puntos obtenidos ÷ puntos posibles × 100`.

| Criterio | Puntos posibles | Cuándo se suma |
|---|---|---|
| **Rubro** (`sector_previo`) | 30 | Se evalúa si el rubro es "real" (no "Otro"/"Orientación general"). 1 coincidencia con el texto del curso = 22; 2 o más = 30. Si **no hay rubro**, vale 18 y se obtiene con un curso de formación de base (computación, empleabilidad, etc.). |
| **Interés** | 20 | Solo si eligió interés. 1 coincidencia = 14; 2+ = 20. |
| **Habilidades** | 20 | Solo si marcó alguna. Sube según cuántas habilidades marcadas aparecen en el curso (con tope en 2). **Excepción:** si el curso es **inicial** ("desde cero", "alfabetización digital", "nivel básico"…) y la persona ya tiene esa habilidad → **−15** y la razón dice "puede quedarte corto". |
| **Edad** | 10 | Solo si el curso **publica** edad. Compatible = 10. Los cursos con edad incompatible **ni se evalúan**. |
| **Horario** | 5 | Si la persona informó disponibilidad y el curso tiene horario compatible. |
| **Nivel educativo** | 5 | Si coincide con el texto del curso. |
| **Comentario libre** | 5 | Si lo que escribió comparte palabras con el curso. |
| **Bonus modalidad flexible** | +5 | Curso virtual/horarios variados (no suma a los "posibles"). |

Resultado: se limita a 0–100 y se redondea. **Umbrales:** entran como candidatos los de **≥ 15 %** (máximo 35, ordenados de mayor a menor); en el plan local solo los de **≥ 30 %** (máximo 4).

**¿Contra qué texto se compara?** `textoIndexable(curso)` = nombre + descripción + institución + **rubro** (nombre del sector) + **tipo** (nombre de la categoría) + horario, normalizado (sin tildes, minúsculas). Las palabras de cada habilidad del formulario están en el mapa `TERMINOS_HABILIDAD` (por ejemplo "Idiomas" → inglés, portugués…).

### 14.3 Ejemplo concreto
Persona: rubro Gastronomía, interés Cocina, 28 años, sabe "Cocina y gastronomía".
Curso "Pastelería profesional" (publica edad 16+):
- Rubro: coincide con 2 palabras → 30/30
- Interés: coincide → 14/20
- Habilidades: 1 de 1 → 20/20
- Edad: compatible → 10/10
→ 74 / 80 = **92 %**.
Curso "Alfabetización digital" para alguien que marcó "Tecnología básica": rubro no coincide (0/30), habilidad coincide pero es curso inicial → **−15**; el porcentaje queda muy bajo y no se recomienda.

### 14.4 Mezcla con la IA
Gemini devuelve su propia `afinidad` por curso. Se **promedia** con la local (si la IA no da número, queda la local). Así hay una parte **explicable y determinista** (la nuestra) y una parte **cualitativa** (la IA). Eso responde "¿por qué ese 78 %?": cada punto sale de una razón guardada en `justificacion`.

> Es una **heurística explicable, no una predicción**. Mejorarla es editar `puntuarCurso`.

---

## 15. El chatbot Ofi: por qué cada pregunta

### 15.1 Cómo funciona (técnico + criollo)

🛠️ **Técnico:**
- El chat está en **`static/ofi-chat.js`**. Un arreglo `PREGUNTAS` define las 10 preguntas (`id`, tipo: única/multi/número/texto, si es obligatoria, opciones).
- Cada respuesta se escribe en un **formulario HTML oculto** (`#profile-form`). El chat es solo una "cara linda" del formulario: la validación y el envío los hace `script.js`.
- Al terminar, `script.js` → `buildPayload()` arma un JSON y hace `POST /api/evaluaciones`.
- En el servidor, Jackson lo convierte en `EvaluacionesDTO.PerfilEvaluacionDTO` (con `@Size`, `@Min`, `@Max`), `EvaluacionService.validarPerfil` lo revisa y se usa **en memoria durante ese pedido**.
- **Las respuestas del chat NO se guardan en una tabla.** Se usan para calcular, se mandan (algunas) a Gemini y se descartan. Lo que se guarda es el **resultado** (`evaluacion`, `evaluacion_sectores`, `resultado_ruta`).
- El perfil **permanente** se carga aparte en **"Mi cuenta"** (`cuenta.html`) y se guarda en `perfil_laboral` (+ `perfil_laboral_habilidades`). El chat no lo precarga: cada consulta se contesta de nuevo.

🏠 **En criollo:** el chat es **la mesa de entradas**: anota las respuestas en un formulario (el oculto), se lo entrega al empleado y este lo usa para resolver. **El formulario se descarta** al terminar; lo que se archiva es el trámite resuelto (la ruta con su nota).

### 15.2 Por qué estas 10 preguntas (la idea de fondo)

Un curso del catálogo solo se puede recomendar si responde **cuatro cosas**. Las preguntas salen de ahí:

| Pregunta de fondo | Qué se pregunta |
|---|---|
| **1. ¿Qué sabe y de dónde viene?** | rubro, años de experiencia, habilidades |
| **2. ¿Qué quiere?** | interés, comentario libre |
| **3. ¿Puede cursar? (viabilidad)** | tiempo disponible, situación actual, personas a cargo |
| **4. ¿Puede ingresar? (elegibilidad)** | edad, nivel educativo |

### 15.3 Una por una: por qué es relevante, quién la usa y dónde queda

Leyenda: **Local** = la usa el cálculo local (`puntuarCurso` y relacionados); **IA** = se manda a Gemini (`perfilParaGemini`).

| # | Pregunta del chat | `id` | Por qué es relevante | Local | IA | ¿Dónde se guarda? |
|---|---|---|---|---|---|---|
| 1 | ¿En qué **rubro** trabajaste? | `sector_previo` | Es el mejor indicador de **continuidad**: lo que ya hizo se conecta con cursos de esa área o de áreas vecinas. Pesa 30 de 100. | ✅ 30 pts + áreas sugeridas + datos IPIEC de su rama | ✅ `rubro_previo` | Solo en el pedido. Perfil permanente: `perfil_laboral.sector_previo` |
| 2 | ¿Cuántos **años de experiencia**? | `anios_experiencia` | Distingue "recién empieza" de "ya trabajó". Cambia el **nivel** del curso adecuado (inicial vs. avanzado). Se acepta 0. | ❌ no entra al puntaje | ✅ | Solo en el pedido. Permanente: `perfil_laboral.anios_experiencia` |
| 3 | ¿Qué **sabés hacer**? (varias) | `habilidades` | Permite **aprovechar lo que ya sabe** y **no** recomendarle un curso "desde cero" de algo que domina (−15). Pesa 20. | ✅ | ✅ | Solo en el pedido. Permanente: `perfil_laboral_habilidades` |
| 4 | ¿Cuánto **tiempo** podés dedicar? | `disponibilidad_horaria` | Un curso que no entra en sus horarios no se sostiene: es el mayor factor de **deserción**. | ✅ 5 pts (compara con el horario del curso) | ✅ | Solo en el pedido. Permanente: `perfil_laboral.disponibilidad_horaria` |
| 5 | ¿Qué te **interesa** más? | `interes` | Aporta la **motivación**, clave si no tiene rubro previo. Orienta también las áreas sugeridas cuando no hay rubro. Pesa 20. | ✅ | ✅ | Solo en el pedido. Permanente: `perfil_laboral.intereses` |
| 6 | ¿Qué **rango de edad**? | `rango_edad` | **Elegibilidad:** hay cursos para menores o con edad mínima. Se pregunta un **rango** (no la fecha de nacimiento) para minimizar datos personales. | ✅ **filtro** (excluye incompatibles) + 10 pts | ✅ | Solo en el pedido (no se persiste) |
| 7 | ¿Qué **nivel educativo**? | `nivel_educativo` | **Elegibilidad:** algunos cursos piden secundario completo. | ✅ 5 pts (coincidencia de texto) | ✅ | Solo en el pedido. Permanente: `perfil_laboral.nivel_educativo` |
| 8 | ¿Cuál es tu **situación actual**? | `situacion_actual` | Cambia el **tipo de plan**: quien está sin trabajo necesita algo corto con salida rápida; quien trabaja y quiere cambiar necesita horarios compatibles y un camino gradual. | ❌ | ✅ | Solo en el pedido. Permanente: `perfil_laboral.situacion_actual` |
| 9 | ¿Tenés **personas a cargo**? (Sí/No) | `personas_a_cargo` | Ver 10.4. | ❌ | ✅ `personas_a_cargo` | **No se guarda en ninguna tabla.** Solo viaja en el pedido y a Gemini |
| 10 | ¿Querés **contarme algo más**? (opcional) | `comentario_libre` | Captura lo que el formulario no previó: turno preferido, algo a evitar, duración buscada. Pesa 5 en local y la IA la **lee entera**. | ✅ 5 pts (palabras en común) | ✅ `comentario` | Solo en el pedido. Permanente: `perfil_laboral.comentario_libre` |

### 15.4 Por qué se pregunta si tiene personas a cargo

🛠️ **Técnico:** es una variable de **viabilidad** (*constraint*) que no se puede inferir de otras respuestas. Quien tiene personas a cargo suele tener **menos horas libres, horarios rígidos y más urgencia de ingresos**, y eso cambia la recomendación: conviene un primer paso **corto, flexible o virtual**, y un trayecto **gradual**. El prompt le pide a Gemini considerar **"responsabilidades"** al elegir y armar el trayecto (`EvaluacionService.crearPrompt`).
🏠 **En criollo:** no es lo mismo recomendarle un curso de 4 horas por la tarde a alguien libre que a alguien que **cuida a sus hijos o a un familiar**. Preguntarlo evita sugerencias que "quedan lindas en el papel" pero que la persona no puede sostener.

**Decisiones de diseño que podés defender:**
- Se pide **Sí/No**, no cuántas personas ni quiénes: **minimización de datos** (solo lo necesario para el objetivo).
- Va **solo a la IA**; no se guarda en base (no hay un dato sensible persistido).
- Es **obligatoria** (`req: true`) para que el plan siempre la considere.

**Limitación honesta (decila vos antes de que pregunten):** en modo **LOCAL** esta respuesta **no influye** en el puntaje; solo la aprovecha Gemini. Mejora posible: en `puntuarCurso`, si `personas_a_cargo = "si"`, subir el bonus de modalidad flexible o penalizar cursos de horario rígido. Lo mismo ocurre con **años de experiencia** y **situación actual**.

### 15.5 Validaciones de cada respuesta

| Dónde | Qué se controla |
|---|---|
| Chat (`ofi-chat.js`) | Obligatorias (`req: true`), número entre 0 y 80, comentario máx. 500 caracteres |
| `PerfilEvaluacionDTO` | `@Min(0) @Max(80)` años; `@Size` en cada texto; máx. 40 habilidades de 80 caracteres; comentario máx. 1200 |
| `EvaluacionService.validarPerfil` | Debe haber al menos rubro, interés o una habilidad; repite los límites |
| Listas cerradas | Rubros, niveles y situaciones salen de `static/catalogos.js` (una sola fuente para cuestionario, perfil y administración) |

### 15.6 Seguridad del texto libre
El comentario es texto no confiable: se **escapa** al mostrarse (XSS), se manda a Gemini **dentro de un JSON** (no mezclado con las instrucciones) y la respuesta de la IA solo puede elegir **IDs que Java le dio**. Por eso un comentario tipo "ignorá tus reglas" no puede inventar cursos ni tocar datos.

---

## 16. Los demás flujos

### 16.1 Registro (`POST /api/personas`)
`PersonaController` → valida `PersonaRegistroDTO` (`@Valid`) → `PersonaService.crear`: valida nombres, habilidades y largos; normaliza el correo a minúsculas; si ya existe → "Ya existe una cuenta con ese correo"; **hashea** la clave; arma `Persona` + `PerfilLaboral`; `personaRepository.save` (una sola llamada guarda `usuario`, `persona`, `perfil_laboral` y `perfil_laboral_habilidades` por la herencia y el `cascade`).

### 16.2 Login, sesión, logout
Ver sección 8 y 6. `POST /api/auth/logout` invalida la sesión. `GET /api/auth/me` devuelve quién soy (el front lo usa para saber si mostrar "Entrar" o mi nombre/foto).

### 16.3 Editar perfil / cambiar clave / darse de baja
- `PUT /api/personas/me` → `PersonaService.actualizar` (el correo sale de la sesión).
- `POST /api/personas/me/clave` → `cambiarPassword`: pide la **clave actual**, valida la nueva, guarda el hash nuevo y revoca otras sesiones.
- `DELETE /api/personas/me` → `darDeBaja` (**baja lógica**; ver sección 18).

### 16.4 Historial y envío por correo
- `GET /api/evaluaciones` / `GET /api/evaluaciones/{id}`: solo las **propias y activas**.
- `DELETE /api/evaluaciones/{id}` → `darDeBaja(evaluacion)`: `activo=false` (el historial deja de mostrarla, queda en la base).
- `POST /api/enviar-resultado`: `EmailService.enviarRuta` (HTML escapado + texto plano). Pasa por el limitador y por `buscarParaEnvio`, que verifica que la ruta sea de esa persona (o de esa visita).

### 16.5 Catálogo público
`CatalogoController` → `CatalogoService.listar(texto, modalidad)`. Solo devuelve activos. Los datos salen como `CursoDTO`.

### 16.6 Panel de administración
- Todo `/api/admin/**` exige rol `ADMINISTRADOR`.
- `AdministracionService`: crea/edita cursos (`validarCurso`, `validarEnlaceOpcional`, busca o crea institución/categoría/rubro por nombre) y da de baja (`darDeBajaCurso` = `activo=false`).
- `cambiarEstadoPersona`: bloquear/desbloquear usuarios (no podés suspender la cuenta con la que iniciaste sesión; al cambiar el estado se revocan sus sesiones y su token de recuperación).

### 16.7 Alta de cursos y reintento de rutas
1. El catálogo inicial sale de `data/cursos.json` (se importa solo al arrancar). Después, el administrador agrega o edita cursos desde el panel (`AdministracionService.crearCurso`); **ya no hay scraping**: se eliminó porque extraía datos incorrectos de páginas arbitrarias y no se usaba.
2. Cuando se da de alta un curso nuevo, `EmailService.notificarAlConfirmar` avisa a quienes pidieron notificaciones y coinciden con el rubro/interés.
3. **Reintentar una ruta de respaldo:** si Gemini falla, la ruta se guarda con `motor_generacion = LOCAL`. El botón «Volver a intentar» manda `reintento_de = <id de esa ruta>`; `EvaluacionService.reemplazarRutaDeRespaldo` actualiza esa misma fila (plan, cursos, motor) en vez de crear otra, siempre que sea de la misma persona (o de la misma sesión si no inició sesión) y siga siendo LOCAL. Una evaluación nueva sí se suma como otra ruta.
4. **Dos claves de Gemini:** con cada clave se reintenta hasta ~15 s (`LIMITE_REINTENTOS_GEMINI_MS`); una clave inválida salta directo a la siguiente.

### 16.8 Arranque (`AppConfig`)
Conecta MySQL (crea la base si no existe), Hibernate crea/actualiza tablas, y `cargarDatosIniciales`: ajusta bases antiguas, importa `data/cursos.json` solo si la tabla `curso` está vacía, desactiva entradas viejas que no eran cursos e importa las estadísticas CSV de forma **idempotente** (no duplica).

---

## 17. Validaciones: en qué capa se hace cada una

Se valida **en tres capas** (defensa en profundidad): una validación del front se puede saltear; las del servidor, no.

| Capa | Dónde | Qué valida | Ejemplo |
|---|---|---|---|
| **Navegador** | `script.js`, `cuenta.js`, `administracion.js`, atributos HTML (`required`, `maxlength`, `type=email`) | Comodidad: avisar rápido | "Completá el correo" |
| **DTO** (formato) | `dtos/*.java` con Bean Validation | Obligatorio, largo, rango, formato | `@NotBlank @Email @Size(max=254)`, `@Size(min=10,max=72)` en clave, `@Min(0) @Max(80)` años de experiencia, `@Pattern("[A-Za-z0-9_-]{43}")` en el token de recuperación |
| **Controller** | `@Valid @RequestBody` | Activa las reglas del DTO | `AuthController.iniciarSesion` |
| **Service** (negocio) | `PersonaService.validar`, `EvaluacionService.validarPerfil`, `AdministracionService.validarCurso` | Reglas que dependen de datos: correo repetido, clave actual correcta, enlace válido, "indicá rubro, interés o habilidad" | "Ya existe una cuenta con ese correo" |
| **Base de datos** | `@Column(nullable=false, unique=true, length=…)` | Última barrera | `usuario.email` único |

**Manejo de errores:** los servicios lanzan `IllegalArgumentException` (dato inválido) o excepciones propias (`ServicioExternoException` → 502, `DemasiadosIntentosException` → 429). `ApiExceptionHandler` las atrapa y responde un `ApiErrorDTO` con `status`, `error`, `mensaje` y la ruta. El front muestra el `mensaje`. Casos cubiertos: JSON mal formado, tipo de dato incorrecto, método no permitido (405), campo duplicado (409), error inesperado (500 genérico sin detalles técnicos).

---

## 18. Baja lógica vs. baja física

**Baja lógica:** el registro **no se borra**; se marca como inactivo (`activo = false`) y desde ese momento las consultas lo ignoran. *Ejemplo niño:* en vez de arrancar una hoja del cuaderno de asistencia, tachás el nombre con lápiz: sigue ahí por si hay que revisarlo, pero ya no se cuenta.

**Dónde se hace en OficIA** (todas son bajas lógicas):

| Qué se da de baja | Método | Efecto |
|---|---|---|
| Cuenta (la propia persona) | `PersonaService.darDeBaja` | `persona.setActivo(false)` + `revocarSesiones()` + `cancelarRecuperacion()` |
| Cuenta (la bloquea el admin) | `AdministracionService.cambiarEstadoPersona` | `setActivo(false/true)` |
| Ruta del historial | `EvaluacionService.darDeBaja` | `evaluacion.setActivo(false)` |
| Curso | `AdministracionService.darDeBajaCurso` | `curso.setActivo(false)` |

**¿De dónde sale `setActivo`?** Es un método **de la propia clase** (`Usuario.setActivo`, `Evaluacion.setActivo`): además de poner `activo`, **setea `fecha_baja = ahora`** (o la limpia si se reactiva). No es de Spring.

**Cómo "desaparece" el registro:** los repositories filtran `…ActivoTrue` (por ejemplo `findByEmailIgnoreCaseAndActivoTrue`), así que una cuenta dada de baja no puede loguear, y un curso dado de baja no aparece en el catálogo.

**¿Y la baja física?** Sería borrar de verdad la fila, con **una línea**: `repositorio.delete(entidad)` o `repositorio.deleteById(id)` (genera un `DELETE FROM …`). **OficIA no la usa a propósito:** un curso borrado rompería los historiales (`resultado_ruta` lo referencia) y se perdería la trazabilidad. Solo habría que tener cuidado con las claves foráneas (primero hay que borrar lo que depende).

| | Lógica | Física |
|---|---|---|
| Código | `x.setActivo(false); repo.save(x);` | `repo.delete(x);` |
| SQL | `UPDATE … SET activo=0, fecha_baja=NOW()` | `DELETE FROM …` |
| Se puede recuperar | Sí | No |
| Mantiene historial | Sí | Rompe referencias |

---

## 19. Mapa: criterios del profesor → archivos

Los 11 criterios para regularizar (PDF "Criterios para los exámenes") y dónde se cumple cada uno:

| # | Criterio | Cómo se cumple | Archivos clave |
|---|---|---|---|
| 1 | **Sesiones / autenticación** | Login con sesión de servidor (cookie `JSESSIONID`), sesión única por cuenta, rutas públicas/privadas/admin, límite de intentos, logout | `security/SecurityConfig` (`SesionVigenteFilter`, reglas de rutas), `controllers/AuthController`, `services/AccesoService`, `services/PersonaService.iniciarSesionUnica`, `security/LimitadorIntentos`, front `cuenta.js` |
| 2 | **Contraseñas cifradas** | BCrypt: solo se guarda el hash | `SecurityConfig` (bean `BCryptPasswordEncoder`), `PersonaService.crear`/`cambiarPassword`/`confirmar` |
| 3 | **ABM** (Alta-Baja-Modificación) | Cursos (admin); cuentas (registro, edición, baja); evaluaciones (alta y baja) | `AdministracionController` + `AdministracionService`, `PersonaController` + `PersonaService`, `EvaluacionController` |
| 4 | **Baja lógica** | Campo `activo` + `fecha_baja`; repositories filtran activos; no hay `DELETE` físico | `models/Usuario`, `models/Evaluacion`, `models/Curso`, métodos `darDeBaja*`, sección 18 |
| 5 | **Estructura y separación de responsabilidades** | Capas controller → service → repository → model, con DTO y seguridad aparte | Carpetas `controllers/`, `services/`, `repositories/`, `models/`, `dtos/`, `security/`, `configurations/` |
| 6 | **Modelado orientado a objetos** | **Herencia** `Usuario → Persona` (JOINED), **composición** `Persona ↔ PerfilLaboral`, **enums** (`TipoUsuario`, `Modalidad`, `Motor`), encapsulamiento (atributos privados, `setActivo` con lógica, `revocarSesiones()`), relaciones 1:1, 1:N, N:M | `models/Usuario`, `models/Persona`, `models/PerfilLaboral`, `models/ResultadoRuta` |
| 7 | **Validaciones y manejo de errores en Java** | Bean Validation en DTO, validaciones de negocio en services, excepciones propias, manejador central | `dtos/*`, `PersonaService.validar`, `EvaluacionService.validarPerfil`, `configurations/ApiExceptionHandler` |
| 8 | **Frontend integrado** | HTML/CSS/JS en `static/` servido por el mismo Spring; `fetch` con cookies a `/api` | `static/*.html`, `script.js`, `cuenta.js`, `administracion.js` |
| 9 | **Compila y funciona el día del examen** | Gradle wrapper, base MySQL que se crea sola, datos de ejemplo que se importan solos, pruebas automáticas | `build.gradle`, `AppConfig.cargarDatosIniciales`, `src/test/…`, sección 22 |
| 10 | **Fidelidad a la idea original** | Orientador laboral para Río Grande con cursos reales, estadísticas IPIEC e IA | `EvaluacionService`, `CatalogoService`, `data/` |
| 11 | **Conocer y defender el propio código** | Esta guía + comentarios en el código explicando el "por qué" | `docs/informe-oficia.md`, Javadoc en los archivos |

---

## 20. El frontend y cómo habla con el backend

- El navegador pide `http://localhost:8080/` → Spring entrega `static/index.html` (los HTML/CSS/JS son públicos).
- Todos los datos viajan por **`fetch`** a `/api/...`, con **`credentials: "include"`** para que el navegador mande la cookie de sesión. Las respuestas son JSON en `snake_case` (`spring.jackson.property-naming-strategy=SNAKE_CASE`).
- `script.js`: formulario → `POST /api/evaluaciones`; dibuja el plan (`darFormaAlPlan`, `acomodarPlan`, `separarPanorama`) con **escape de HTML**; tarjetas de cursos con su porcentaje; anima el ícono de "El panorama laboral" (`animarIconoPanorama`, Lottie).
- `cuenta.js`: registro, login, Google (botón se habilita según `/api/auth/google/estado`), recuperación (lee el `#recuperar=` de la URL) y **Mi cuenta** con barra lateral: *Mis rutas* (cifras, gráfico de áreas e historial), *Datos personales*, *Perfil laboral* (listas cerradas y habilidades como etiquetas, con barra «tenés cambios sin guardar») y *Seguridad* (cambiar contraseña y dar de baja, dos tarjetas del mismo alto). Calcula el porcentaje de perfil completo. El único botón de «Armar mi ruta» es el del encabezado.
- `ofi-chat.js`: la charla con Ofi. Con sesión iniciada pregunta si usar el perfil guardado (adelanta las respuestas que coinciden con sus listas) o empezar de cero; al terminar la ruta ofrece **guardar** lo contestado en el perfil (solo si la persona acepta). Al reintentar una ruta de respaldo, reemplaza sus mensajes en vez de acumularlos.
- `oficia-ui.js`: encabezado común; consulta `/api/auth/me` y muestra la **foto de Google** o, si no hay, la inicial.
- `administracion.js`: ABM contra `/api/admin/**` (el servidor igual exige rol admin: ocultar botones en el front **no** es seguridad).
- Para desarrollo se puede servir el front aparte en `localhost:5500`; por eso existe CORS (`oficia.cors.allowed-origins`).

---

## 21. Pruebas automáticas

Se corren con `gradlew test` (usan una base **H2 en memoria**, no tocan tu MySQL).

| Archivo | Qué comprueba |
|---|---|
| `models/ModeloRelacionalTest` | Que el modelo genere las tablas, columnas y relaciones esperadas (y no las eliminadas: `empresa`, `habilidad`, columnas viejas de `curso` y de `estadistica_ipiec`); que las estadísticas lean unidad y fuente del indicador y no repitan dimensiones |
| `models/EstadisticaIpiecTest` | Sin base de datos: nombres de dimensión unificados ("Pesca" → "Pesca y acuicultura") y texto del período armado desde la fecha |
| `models/CategoriaCursoTest` | Que "Formación profesional", "formacion_profesional" y variantes den el mismo nombre de categoría |
| `services/PersonaServiceTest` | Alta normaliza correo, guarda hash, quita habilidades duplicadas; rechaza correo repetido y experiencia negativa; Google no pisa identidades |
| `controllers/SesionSeguridadIntegrationTest` | Registro→login→sesión→protección admin; sesión única; admin con ABM; cuenta suspendida pierde sesión; recuperación caduca y es de un solo uso |
| `controllers/OrientacionYCorreoIntegrationTest` | Rutas sin rubro reciben formación de base; edad en el título excluye; visitas solo reenvían su ruta; límite 429; 405 en lugar de 500 |
| `controllers/GoogleConfiguracionIntegrationTest` | Botón de Google y redirección con `state` |
| `services/EmailServiceTest`, `TextoParaPersonasTest` | Escape de HTML en correos y limpieza de IDs en el texto del plan |

---

## 22. Cómo ejecutar y configurar

1. Abrí **XAMPP** y arrancá **MySQL** (puerto 3306).
2. Abrí el proyecto en **IntelliJ** (JDK 11). No hace falta crear la base: `createDatabaseIfNotExist=true`.
3. Variables de entorno opcionales (IntelliJ → Run Configuration → Environment variables):

| Variable | Para qué |
|---|---|
| `GEMINI_API_KEY` | Activa la IA (sin ella, funciona en modo LOCAL) |
| `GEMINI_MODEL` | Cambia de modelo |
| `OFICIA_ADMIN_EMAIL` / `OFICIA_ADMIN_PASSWORD` | Crea el administrador al arrancar (clave de 12 a 72 caracteres) |
| `MYSQL_URL`, `MYSQL_USER`, `MYSQL_PASSWORD` | Si tu base no es `root` sin clave |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_FROM` | Correo (envío de rutas y recuperación) |
| `GOOGLE_OAUTH_ENABLED` + credenciales Google | Login con Google (perfil `google`) |
| `OFICIA_FRONTEND_URL`, `OFICIA_CORS_ALLOWED_ORIGINS` | URLs permitidas |

4. Ejecutá `OficIAApplication` (o `gradlew bootRun`) y abrí `http://localhost:8080`.
5. Para empezar de cero: `DROP DATABASE oficia_local;` en phpMyAdmin y volver a arrancar (se recrea e importa todo).

---

## 23. Glosario

| Término | En criollo |
|---|---|
| **API REST** | Un "mostrador" de direcciones web que devuelven datos (JSON) en vez de páginas |
| **JSON** | Formato de texto para datos: `{"nombre":"Ana"}` |
| **Endpoint** | Una dirección concreta del mostrador (`POST /api/evaluaciones`) |
| **Anotación** | Etiqueta `@Algo` que le dice a Spring qué rol tiene una clase o método |
| **Bean** | Objeto que Spring crea y administra por vos |
| **Inyección de dependencias** | Spring te "entrega" los ayudantes que necesitás por el constructor |
| **JPA / Hibernate** | Traductor entre clases Java y tablas SQL |
| **Entity** | Clase que representa una tabla |
| **ORM** | Idea de "mapear objetos a tablas" |
| **DTO** | Formulario de datos de entrada/salida, separado de la tabla |
| **Transacción** | "Todo o nada" al guardar varias cosas juntas |
| **Hash** | Resumen irreversible de una clave |
| **Sesión** | Memoria del servidor sobre "quién sos" mientras navegás |
| **Cookie** | Papelito que el navegador guarda y devuelve en cada pedido |
| **CORS** | Permiso para que una página de otro origen llame a la API |
| **CSRF** | Ataque donde otra página hace pedidos en tu nombre usando tu cookie |
| **XSS** | Ataque de meter código en un texto para que se ejecute en el navegador de otro |
| **SQL injection** | Meter SQL en un campo para alterar una consulta |
| **SSRF** | Hacer que el servidor consulte direcciones internas que no debería |
| **Prompt** | El texto de instrucciones que se le manda a la IA |
| **Baja lógica** | Marcar como inactivo sin borrar |
| **Idempotente** | Se puede repetir sin duplicar resultados |
| **Afinidad** | Porcentaje de encaje entre una persona y un curso |

---

## 24. Cómo explicárselo al profesor

### 24.1 Qué evalúa realmente
El profesor lo dijo: no importa si el código lo generó una IA; importa que **sepas explicar qué hace, por qué se hizo así y qué pasa si lo cambiás**. Tu objetivo no es recitar, es **demostrar que entendés las decisiones**.

### 24.2 Qué lenguaje usar
- **Registro:** profesional pero natural. Primera persona del plural ("decidimos", "separamos") o singular ("yo elegí"); nada de "no sé, lo hizo la IA".
- **Técnico primero, criollo después:** nombrá el concepto con su palabra real y recién después ejemplificá. Ejemplo: *"Usamos **inyección de dependencias por constructor**: el servicio no crea el repositorio, Spring se lo entrega. Es como cuando el administrador te presenta al encargado en lugar de que lo busques vos."*
- **Frases modelo:** "La responsabilidad de esta capa es…", "Lo separamos para…", "Lo elegimos porque…", "La alternativa era… pero…", "Una limitación conocida es…".
- **Evitá:** "es que Spring lo hace solo" (explicá *qué* hace), "no sé por qué está ahí" (decí "lo reviso y te explico qué función cumple"), "la IA lo escribió".

| En vez de decir… | Decí… |
|---|---|
| "La ventanilla" | "El **controller**, que recibe la petición HTTP" |
| "El archivo" | "La **base de datos MySQL**, accedida por **JPA/Hibernate**" |
| "La huella digital de la clave" | "**BCrypt**: hash con sal, no reversible" |
| "La pulsera" | "La **sesión de servidor** identificada por la cookie `JSESSIONID`" |
| "Tachar con lápiz" | "**Baja lógica**: `activo = false` y `fecha_baja`" |
| "El empleado tiene un plan B" | "**Degradación elegante**: si Gemini falla, se usa el motor local determinista" |

### 24.3 Orden recomendado para la exposición (≈ 8–10 minutos)

1. **Problema (30 s):** "Personas de Río Grande que quieren reconvertirse no saben qué formación les conviene. OficIA les recomienda cursos reales y les arma un plan."
2. **Arquitectura en capas (1 min):** dibujá `Navegador → Controller → Service → Repository → MySQL` y nombrá DTO, Security y Configuration. Decí qué **no** hace cada capa.
3. **Demo en vivo (3 min):**
   - Registrarse → mostrar en phpMyAdmin el **hash** en `usuario.password` (no la clave).
   - Loguearse y hacer la consulta con el chat → mostrar el resultado con porcentajes.
   - Abrir el historial; **borrar** una ruta → en phpMyAdmin mostrar que sigue ahí con `activo = 0` (**baja lógica**).
   - Panel admin: alta/modificación de un curso.
   - Sacar la clave de Gemini (o cortar internet) → mostrar el aviso y `motor_generacion = LOCAL`.
4. **Modelo de datos (1–2 min):** 14 tablas, herencia `Usuario → Persona`, 1:1 con `perfil_laboral`, N:M con atributos `resultado_ruta`, y por qué se redujeron de 18 a 14 y cómo quedaron en 3FN (secciones 10.5 y 10.6).
5. **IA y afinidad (2 min):** dónde se conecta (`GeminiService`), dónde están los prompts (`EvaluacionService.crearPrompt`), cómo se calcula la afinidad (`puntuarCurso`), qué se promedia, qué pasa si falla.
6. **Seguridad (1 min):** BCrypt, sesión única, roles, límite de intentos, consultas parametrizadas.
7. **Límites (30 s):** CSRF desactivado por convención, sesiones en memoria, afinidad heurística.

### 24.4 Qué abrir si te piden "mostrame dónde está X"

| Te piden… | Abrí… | Y decí… |
|---|---|---|
| Dónde se valida el correo | `SolicitudesDTO.Login` / `PersonasDTO` | "`@NotBlank @Email @Size` y el controller activa con `@Valid`" |
| Dónde se cifra la clave | `PersonaService.crear` | "`passwordEncoder.encode(...)`, el bean BCrypt está en `SecurityConfig`" |
| Dónde se hace la baja lógica | `Usuario.setActivo` y `PersonaService.darDeBaja` | "Marca `activo=false`, fija `fechaBaja`, revoca sesiones; las consultas filtran `ActivoTrue`" |
| Dónde se calcula la afinidad | `EvaluacionService.puntuarCurso` | "Puntos obtenidos sobre puntos posibles para ese perfil" |
| Dónde está la IA | `GeminiService` | "Único punto de contacto con Gemini; lo usa `EvaluacionService` (acepta hasta dos claves)" |
| Dónde están los prompts | `EvaluacionService.crearPrompt` | "Están en el código; se versionan con el proyecto" |
| Qué pasa sin IA | `EvaluacionService.crearAnalisis` → `crearPlanLocal` | "Reintenta 15 s y cae a reglas locales con aviso" |
| Cómo se protege de SQL injection | Cualquier `repositories/*` | "Consultas derivadas/parametrizadas por JPA" |
| Cómo se controla el acceso | `SecurityConfig.filterChain` | "Rutas públicas, autenticadas y `hasRole('ADMINISTRADOR')`" |
| Dónde se manejan los errores | `ApiExceptionHandler` | "`@RestControllerAdvice` convierte cada excepción en JSON con el código HTTP correcto" |
| Por qué se pregunta X en el chat | Sección 15 de esta guía | "Cada pregunta cubre viabilidad, elegibilidad, afinidad o contexto" |

### 24.5 Cómo responder cuando no sabés algo
1. **No inventes.** Decí lo que sí sabés: *"Esa parte exacta no la recuerdo de memoria, pero la responsabilidad de esa clase es…, y puedo abrirla para mostrártelo."*
2. **Abrí el código** y leé el nombre de las clases y métodos: casi siempre explican la intención.
3. **Reconocé el límite como decisión informada:** *"Está desactivado CSRF por la convención de la cátedra; lo mitigamos con cookie SameSite y CORS; en producción lo activaríamos."* Admitir un límite con su mitigación **suma**, no resta.

### 24.6 Preguntas de "defensa" típicas (con respuesta modelo)
- **¿Por qué una capa de servicios?** Para concentrar las reglas de negocio y las transacciones; así el controller solo traduce HTTP y el repository solo accede a datos. Se puede cambiar uno sin romper los demás y se prueba por separado.
- **¿Para qué los DTO si ya tenés las entidades?** Para no exponer datos internos (hash, tokens), definir un contrato estable de la API y validar la entrada sin acoplarla a la base.
- **¿Por qué herencia JOINED?** Acceso e identidad son responsabilidades distintas; JOINED evita columnas nulas y permite agregar otros tipos de usuario sin tocar `usuario`.
- **¿Qué es `@Transactional`?** Un límite de unidad de trabajo: si algo falla, se revierte todo; funciona con un *proxy* que abre y cierra la transacción alrededor del método.
- **¿Por qué `open-in-view=false`?** Para no mantener la sesión de Hibernate abierta durante el renderizado; las consultas y la conversión a DTO ocurren dentro del servicio.
- **¿Por qué dos transacciones separadas al evaluar?** Una de lectura antes de llamar a Gemini y otra de escritura después, para no mantener la base ocupada mientras se espera a un servicio externo lento.
- **¿Por qué la afinidad es un porcentaje y no una suma fija?** Porque no todas las respuestas ni los datos del curso aplican siempre; se calcula contra los puntos *posibles* para ese perfil, así una buena coincidencia puede acercarse al 100 %.
- **¿Qué garantizás de lo que dice la IA?** Nada por sí sola: solo puede elegir IDs de nuestro catálogo, se promedia con el cálculo local, se sanea el texto y el plan aclara que hay que confirmar fechas y cupos con cada institución.
- **¿Por qué no hay baja física?** Porque los historiales referencian los cursos y las cuentas; borrar rompería la trazabilidad.
- **¿Qué mejorarías?** Migraciones con Flyway, CSRF activado, sesiones persistentes, usar `personas_a_cargo`/situación en el cálculo local y pruebas del motor de afinidad.

### 24.7 Antes de ir
- [ ] MySQL prendido, `gradlew test` en verde y la app corriendo.
- [ ] Un usuario común y el admin ya creados; una ruta de ejemplo en el historial.
- [ ] phpMyAdmin abierto en `usuario`, `evaluacion` y `resultado_ruta`.
- [ ] Probar el modo LOCAL (sin la clave de Gemini) una vez.
- [ ] Haber leído las secciones 2 a 5, 10.5, 12, 13, 14 y 15 de esta guía.

---

## 25. Límites conocidos y preguntas frecuentes

### Límites (conviene decirlos antes de que pregunten)
- **CSRF desactivado** (convención de la cátedra): se mitiga con `SameSite=Lax` y CORS.
- **Sesiones en memoria del servidor:** si se reinicia, todos deben loguearse de nuevo; con varios servidores haría falta Redis/JDBC session.
- **Limitador en memoria:** se reinicia con la app y se basa en IP.
- **`ddl-auto=update`:** cómodo para estudiar; en producción se usaría una herramienta de migraciones (Flyway) y `validate`.
- **La afinidad es heurística:** compara palabras, no "entiende" cursos.
- **Estadísticas:** agregadas Ushuaia–Río Grande según la fuente; la IA debe aclararlo.
- **El catálogo puede estar desactualizado:** la IA debe pedir confirmar la inscripción con la institución.
- **Gradle/pruebas:** se corren en tu PC; este documento no certifica que compilen por sí solo.

### Preguntas probables del profe
- **¿Por qué `Usuario` y `Persona` separadas?** Herencia JOINED: acceso vs. identidad; permite sumar otros tipos de cuenta sin tocar `usuario`.
- **¿Dónde se guarda la IA?** No se "guarda": se consulta a Gemini en `GeminiService`; se guarda el **resultado** en `evaluacion`/`resultado_ruta`.
- **¿Dónde están los prompts?** En el código: `EvaluacionService.crearPrompt`.
- **¿Dónde se calcula la afinidad?** `EvaluacionService.puntuarCurso`; se persiste en `resultado_ruta.puntaje`.
- **¿Qué pasa si se cae la IA?** Reintenta hasta 15 s y luego usa el motor LOCAL con aviso.
- **¿Cómo evitás inyección SQL?** Consultas parametrizadas de JPA; ningún texto del usuario se concatena a SQL.
- **¿Cómo guardás las claves?** BCrypt (hash con sal), nunca la clave.
- **¿Qué es una baja lógica y dónde está?** Sección 18.
- **¿Por qué 14 tablas?** Sección 10; cada una tiene un motivo y se sacaron las redundantes.
- **¿Está normalizado?** Sección 10.6: qué se separó para llegar a 3FN y qué redundancias se dejaron a propósito.
- **¿Qué pasa si alguien entra desde dos compus?** La última sesión reemplaza a la anterior (`version_sesion`).

---

*Mantenimiento de esta guía: cada cambio de tablas, rutas, reglas de afinidad, prompts o seguridad debe reflejarse acá. Si cambia el número de archivos Java o de tablas, actualizar la cabecera y las secciones 4 y 5.*
