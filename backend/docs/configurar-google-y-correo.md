# OficIA: Google y correo, paso a paso

Revisión del proyecto y consulta de documentación oficial: 30 de octubre de 2026.
Carpeta del proyecto: `C:\Practicas Profesionalizantes - CENT35\OficIA`.

## 1. Qué quedó conectado y qué falta configurar

El frontend tiene pestañas separadas para iniciar sesión y crear cuenta. Google aparece con su icono oficial en ambas. Si falta la configuración, el botón queda visible pero deshabilitado, con una explicación. «Olvidé mi contraseña» abre una vista independiente con un botón para volver.

El backend ya implementa OAuth con Spring Security: redirige a Google, recibe un código, lo intercambia desde el servidor y consulta el perfil. Sólo acepta correo verificado y un identificador de Google. Crea o vincula la persona y abre una sesión de OficIA. No recibe la contraseña de Google. Una cuenta suspendida no puede entrar por este camino; una identidad Google diferente no reemplaza una vinculación existente. Un nuevo ingreso invalida la sesión anterior.

La recuperación ya usa enlaces aleatorios que vencen a los 20 minutos y sirven una sola vez. La base guarda la huella del enlace y contraseñas BCrypt, no el enlace ni la contraseña en texto plano. Al cambiar la contraseña, las sesiones anteriores dejan de servir.

**Falta hacer la configuración externa con tus cuentas y comprobar un ingreso y un correo reales.** Las pruebas automáticas no sustituyen esa comprobación.

Hay tres credenciales distintas:

| Dato | Para qué sirve | Quién lo proporciona |
|---|---|---|
| GOOGLE_CLIENT_ID y GOOGLE_CLIENT_SECRET | Iniciar sesión con Google | Google Cloud, cliente OAuth web |
| SMTP_USER y SMTP_PASSWORD | Enviar correo desde OficIA | La cuenta remitente de Gmail u otro proveedor SMTP |
| GEMINI_API_KEY | Generar el análisis de reconversión | Google AI Studio |

No se intercambian. Iniciar sesión con Google no da permiso para enviar correos desde la cuenta del visitante. Todos los correos de esta implementación salen de la cuenta remitente configurada por vos.

## 2. Preparar la ejecución local

1. Abrí el panel de XAMPP y presioná Start junto a MySQL. Apache no hace falta para ejecutar Spring; sí puede servirte para abrir phpMyAdmin.
2. Abrí IntelliJ IDEA y elegí File → Open.
3. Seleccioná `C:\Practicas Profesionalizantes - CENT35\OficIA`, donde está `build.gradle`, y esperá la sincronización de Gradle.
4. En File → Project Structure → Project, comprobá que el SDK sea Java 11.
5. En Settings → Build, Execution, Deployment → Build Tools → Gradle, seleccioná también un Gradle JVM de Java 11.
6. La base configurada por defecto es `oficia_local`, usuario `root` y contraseña vacía. Si tu XAMPP tiene otra contraseña, usá MYSQL_PASSWORD como se explica abajo. No cambies ni borres Tamizaje.
7. En la ventana Gradle, buscá Tasks → application → bootRun. Podés ejecutarlo una vez para que aparezca su configuración. Detenelo antes de cambiar variables.

Usaremos Spring para servir también el frontend: `http://localhost:8080`. No necesitás ejecutar Node, React ni un segundo servidor para esta opción. No abras el HTML con doble clic.

## 3. Crear el cliente Google

1. Entrá en [Google Cloud Console](https://console.cloud.google.com/) con la cuenta que administrará OficIA.
2. En el selector de proyecto de la barra superior, elegí **Nuevo proyecto / New project**.
3. Escribí `OficIA Local` como nombre. Elegí Sin organización si está disponible y usás una cuenta personal. Presioná Crear y después seleccioná ese proyecto. No selecciones Tamizaje.
4. Buscá **Google Auth Platform** en la barra de búsqueda. Abrí Overview / Descripción general.
5. Si aparece **Get started / Comenzar**, pulsalo.
6. En App information / Información de la aplicación, escribí `OficIA`. En User support email elegí tu correo de contacto.
7. En Audience / Público, seleccioná **External / Externo**, para permitir cuentas fuera de una organización educativa concreta.
8. En Contact information ingresá tu correo. Aceptá las condiciones que correspondan y terminá con Crear.
9. Entrá en **Audience** y mantené Testing / Pruebas mientras lo configurás. Si aparece Test users, agregá tu correo y el del profesor y guardá. La documentación actual contempla una excepción a la lista de pruebas cuando sólo se piden identidad básica, correo y perfil, como aquí. Igual conviene preparar los participantes y probar cada cuenta antes de mostrarlo.
10. En **Data Access / Acceso a los datos**, usá únicamente los permisos básicos `userinfo.email` y `userinfo.profile` si la consola te pide seleccionarlos. Guardá. El código solicita `email,profile`. No agregues Drive, Calendar ni Gmail: no los usamos.
11. Entrá en **Clients / Clientes** → **Create client / Crear cliente**. En interfaces anteriores está en APIs y servicios → Credenciales → Crear credenciales → ID de cliente OAuth.
12. Tipo de aplicación: **Web application / Aplicación web**. Nombre: `OficIA Spring local`.
13. En **Authorized redirect URIs / URI de redireccionamiento autorizados**, presioná Agregar URI y pegá exactamente:

    ```text
    http://localhost:8080/login/oauth2/code/google
    ```

14. No agregues una barra al final. Este destino pertenece al backend; no es `cuenta.html`. Los orígenes JavaScript no son necesarios para este flujo de servidor. No estamos usando One Tap ni un token de Google emitido desde JavaScript.
15. Presioná Crear. Copiá el **Client ID** y el **Client secret** para cargarlos en IntelliJ. El ID suele terminar en `.apps.googleusercontent.com`. Si descargás el JSON, guardalo fuera del proyecto y de GitHub.
16. No crees una cuenta de servicio ni una API key para este login: son tipos de credenciales diferentes.

La configuración de pantalla y público está documentada en [Google Auth Platform](https://support.google.com/cloud/answer/15544987?hl=en). El callback y el intercambio de código corresponden al [flujo OAuth de servidor](https://developers.google.com/identity/protocols/oauth2/web-server). El comportamiento de pruebas y publicación se detalla en [estados de la aplicación OAuth](https://developers.google.com/identity/protocols/oauth2/production-readiness/overview).

## 4. Poner las variables exactamente en IntelliJ

1. Detené OficIA con el cuadrado rojo si está corriendo.
2. Abrí **Run → Edit Configurations**.
3. En el panel izquierdo, elegí **Gradle → OficIA [bootRun]**. Es la configuración que ejecutás; no elijas `build`.
4. Si no ves Environment variables, abrí **Modify options** y activá **Environment variables**.
5. En esa fila, presioná el icono de edición situado al extremo derecho. Se abre una tabla con nombres y valores.
6. Agregá estas filas. Cada nombre va en Name y su contenido en Value; sin comillas:

| Name | Value |
|---|---|
| SPRING_PROFILES_ACTIVE | google |
| GOOGLE_CLIENT_ID | El Client ID copiado de Google |
| GOOGLE_CLIENT_SECRET | El Client secret copiado de Google |
| OFICIA_FRONTEND_URL | http://localhost:8080 |
| GEMINI_API_KEY | Tu clave de Google AI Studio, si vas a probar análisis con IA |
| MYSQL_USER | root, salvo que uses otro usuario |
| MYSQL_PASSWORD | Tu contraseña de MySQL, o vacío si XAMPP no tiene contraseña |

7. Conservá las variables del administrador que ya tenías. No pegues solamente una clave suelta en la casilla: cada valor necesita su nombre.
8. Guardá la tabla con OK, luego Apply y OK en la configuración.
9. Ejecutá otra vez **OficIA [bootRun]**. Esperá el mensaje `Started OficIAApplication` y que Tomcat escuche en 8080.
10. Abrí [la pantalla de cuenta](http://localhost:8080/cuenta.html). Si ves una versión anterior, usá Ctrl+F5.
11. Abrí [estado de Google](http://localhost:8080/api/auth/google/estado): debe responder `{"habilitado":true}`. Eso prueba que el perfil está activo; no confirma que el secreto sea correcto.
12. Volvé a cuenta, pulsá **Continuar con Google**, elegí tu cuenta y completá el consentimiento. Al volver, debe aparecer tu perfil con el correo y, cuando Google lo entrega, el avatar.
13. Cerrá sesión y repetí. Probá otro navegador para verificar la sesión única.

`.env.example` es sólo una lista de referencia. Spring no carga automáticamente un archivo `.env` del proyecto. Las variables de IntelliJ se aplican a esa ejecución; si usás el BAT, tenés que configurarlas también en el proceso que lo ejecuta. No marques «Store as project file» si eso va a guardar secretos dentro del repositorio.

## 5. Preparar Gmail para enviar correos

Podés usar una cuenta Gmail personal dedicada a OficIA. El destinatario puede ser Gmail, Outlook u otro correo válido; no necesita pagar ni crear una contraseña de aplicación. La contraseña de aplicación la crea únicamente la persona que administra la cuenta remitente.

1. Abrí [tu cuenta Google](https://myaccount.google.com/) con la cuenta que enviará los mensajes.
2. Entrá en **Seguridad** o **Seguridad e inicio de sesión**.
3. Buscá **Verificación en dos pasos**, abrila y completá la activación que Google te indique.
4. Entrá en [Contraseñas de aplicaciones](https://myaccount.google.com/apppasswords). Volvé a identificarte si lo pide.
5. Escribí `OficIA local` como nombre y presioná Crear.
6. Copiá el código de 16 caracteres que muestra Google. Al cargarlo como variable, quitá los espacios de separación. No uses tu contraseña habitual de Gmail.
7. Si no aparece esa opción, revisá que esté activa la verificación en dos pasos. Las cuentas institucionales, Protección Avanzada o determinadas configuraciones de llaves de seguridad pueden impedirla. En ese caso, usá una cuenta personal que la permita o un proveedor SMTP autorizado por tu institución; no desactives protecciones para forzarlo.

Google explica los requisitos y revocación de estas claves en [Contraseñas de aplicaciones](https://support.google.com/accounts/answer/185833). Esta implementación usa SMTP con esa clave; no implementa autorización OAuth para enviar correo.

## 6. Agregar SMTP en la misma configuración de IntelliJ

1. Detené el backend.
2. Volvé a Run → Edit Configurations → OficIA [bootRun] → Environment variables → icono de edición.
3. Agregá estas filas sin borrar las de Google:

| Name | Value |
|---|---|
| SMTP_HOST | smtp.gmail.com |
| SMTP_PORT | 587 |
| SMTP_USER | El correo Gmail completo que enviará los mensajes |
| SMTP_PASSWORD | La contraseña de aplicación de 16 caracteres, sin espacios |
| SMTP_FROM | El mismo correo que pusiste en SMTP_USER |
| SMTP_FROM_NAME | OficIA |
| SMTP_STARTTLS | true |
| OFICIA_FRONTEND_URL | http://localhost:8080 |

4. Guardá con OK → Apply → OK y ejecutá bootRun de nuevo.
5. No uses el puerto 465 con esta configuración: aquí usamos 587 y STARTTLS. [Configuración SMTP de Gmail](https://support.google.com/mail/answer/7104828).
6. No hace falta habilitar la API Gmail, POP ni IMAP para este envío SMTP. Tampoco hace falta que el usuario de OficIA inicie sesión con Google.

Las mismas variables habilitan **recuperación**, **envío del resultado** y **avisos de cursos**. No hay que crear tres servicios distintos.

## 7. Probar recuperación de principio a fin

1. Abrí `http://localhost:8080/cuenta.html` y elegí Crear cuenta.
2. Registrá un correo real al que tengas acceso y una contraseña de al menos 10 caracteres. BCrypt admite hasta 72 bytes; caracteres con acentos o emojis pueden ocupar varios bytes.
3. Cerrá sesión.
4. Elegí Iniciar sesión → **Olvidé mi contraseña**.
5. Ingresá ese correo y presioná Enviar enlace. La respuesta es genérica para no revelar si una cuenta existe.
6. Revisá Recibidos y Spam. Si no llega, mirá la consola de IntelliJ y los errores del apartado 10.
7. Abrí el enlace en el **mismo equipo donde está corriendo OficIA**. Un enlace localhost abierto en tu celular busca un servidor en el celular, no en tu PC.
8. Escribí y repetí una contraseña nueva. Guardá y luego iniciá sesión con ella.
9. Comprobá que la anterior ya no funcione y que el enlace usado no pueda reutilizarse.
10. Si vencieron 20 minutos, solicitá otro. Entre pedidos de una misma cuenta se deja un intervalo de dos minutos.

Una cuenta creada exclusivamente con Google no tiene contraseña local: su recuperación se realiza en Google. Si una cuenta local fue posteriormente vinculada con Google, conserva su contraseña local.

## 8. Probar el reporte por correo y los avisos

1. Volvé a Inicio y completá el cuestionario.
2. Esperá el resultado. Si Gemini no está configurado o falla, el sistema debe identificar el modo local; no confundas ese resultado con una llamada exitosa a IA.
3. Buscá la sección de guardar/enviar resultado.
4. Con sesión iniciada, verás el correo de tu cuenta y no necesitás escribir otro. El backend también impone ese destinatario, aunque alguien modifique el formulario.
5. Sin sesión, ingresá un correo válido en el campo que aparece.
6. Presioná Enviar y comprobá la llegada del mensaje. El servidor arma el correo a partir de la ruta guardada (el navegador sólo envía su ID): **no se adjunta un PDF**. Descargar/imprimir como PDF es otra acción del frontend. Sin cuenta, sólo podés enviarte una ruta generada en esa misma sesión del navegador; y hay un máximo de 5 envíos cada 15 minutos por dirección IP.
7. Para avisos, entrá en Mi cuenta, completá intereses/habilidades y activá «Recibir avisos de cursos relacionados con mi perfil». Guardá.
8. Un alta de curso compatible puede disparar el aviso según las reglas del servicio. No es un envío periódico ni una garantía de recibir todo el catálogo.

## 9. Costos, otras personas y publicación

Para esta prueba local no hace falta contratar Railway, Neon, Firebase ni Google Workspace. El login usa el cliente OAuth de Google directamente, no Firebase Authentication ni Identity Platform. La guía actual de Google indica que puede solicitar habilitar facturación al crear/configurar el proyecto: si sucede, revisá qué servicio estás habilitando y sus condiciones; no interpretes una cuenta de facturación como una suscripción necesaria a OficIA. No puedo prometer que ninguna cuenta reciba una solicitud de verificación o facturación. [Preparación del cliente OAuth](https://developers.google.com/identity/protocols/oauth2/web-server).

Gmail personal puede servir para una demostración de bajo volumen sin contratar Workspace, pero tiene límites y bloqueos antiabuso. La ayuda menciona errores al superar 500 mensajes diarios o 500 destinatarios en un mensaje; no es una capacidad garantizada de envío automático. Recuperaciones, reportes y avisos consumen la misma cuota de la cuenta. Para uso público sostenido, conviene evaluar un proveedor de correo transaccional y su tarifa vigente. [Límites de Gmail](https://support.google.com/mail/answer/22839).

Para que entren personas desde Internet, primero necesitás publicar el backend con HTTPS. Después:

1. Registrá en el cliente OAuth la URI `https://TU-DOMINIO/login/oauth2/code/google`, reemplazando TU-DOMINIO por el real.
2. Cambiá OFICIA_FRONTEND_URL por `https://TU-DOMINIO`, sin barra final.
3. Configurá las variables en el servidor, no sólo en IntelliJ, y SESSION_COOKIE_SECURE=true.
4. Revisá en Google Auth Platform → Audience la publicación y en Branding los datos de contacto, página principal y privacidad. Cumplí las verificaciones que solicite Google para tu caso.
5. Probá que el callback generado sea HTTPS; detrás de un proxy puede requerir configuración adicional de encabezados reenviados.
6. Probá desde otro equipo. Las cuentas institucionales pueden tener bloqueos impuestos por su administrador.

La excepción de identidad básica en Testing no significa que la app esté aprobada para producción. [Políticas de publicación](https://developers.google.com/identity/protocols/oauth2/production-readiness/policy-compliance).

Antes de abrirlo al público falta revisar CSRF, límites por IP de login/correo y protección antiabuso del envío anónimo. La sesión y BCrypt no sustituyen esas medidas. Esta revisión no publicó el proyecto ni certifica seguridad de producción.

## 10. Errores frecuentes y solución

| Lo que aparece | Qué revisar |
|---|---|
| Google aún no está habilitado | SPRING_PROFILES_ACTIVE=google en la ejecución que estás usando; reiniciar backend |
| No pudo conectar con el servidor | MySQL y bootRun iniciados; abrir localhost:8080, no file:// |
| redirect_uri_mismatch | URI exacta en Google: protocolo, localhost, puerto 8080 y ruta /login/oauth2/code/google |
| invalid_client | ID y secreto del mismo cliente web, sin comillas ni espacios; no usar GEMINI_API_KEY |
| access_denied | Consentimiento cancelado, público/configuración de pruebas o política de cuenta institucional |
| Vuelve con google=error | Cuenta suspendida, vínculo incompatible o fallo OAuth; revisar consola sin publicar secretos |
| Recuperación no configurada | SMTP_HOST, USER, PASSWORD y FROM; reiniciar la ejecución |
| SMTP 535 / Authentication failed | Contraseña de aplicación correcta y usuario completo; no contraseña normal |
| Timeout SMTP | Red permite conexión a smtp.gmail.com:587; revisar cortafuegos y estado del proveedor |
| Google funcionó pero no llegan correos | OAuth y SMTP son configuraciones independientes |
| Enlace no válido o vencido | Solicitar otro; usar el más reciente y no reutilizarlo |
| Correo abierto desde celular no carga OficIA | localhost apunta al celular; para acceso remoto necesitás despliegue y URLs públicas |

Para reemplazar una credencial, modificá su Value en IntelliJ, guardá y reiniciá bootRun. Un cambio de contraseña principal de Google puede revocar contraseñas de aplicación: generá otra y actualizá SMTP_PASSWORD. No cambies GOOGLE_CLIENT_SECRET ni GEMINI_API_KEY por esa contraseña.

## 11. Archivos para estudiar y comprobaciones

| Archivo | Responsabilidad |
|---|---|
| frontend/cuenta.html, cuenta.css, cuenta.js | Pestañas, icono Google, recuperación, perfil y animaciones |
| src/main/resources/application-google.properties | Activa OAuth y lee ID/secreto del entorno |
| security/SecurityConfig.java | Rutas, cookies, OAuth, callback y errores |
| services/OficiaOAuth2UserService.java | Verifica los datos recibidos de Google |
| services/PersonaService.java | Crea/vincula cuentas y administra sesiones |
| services/RecuperacionService.java | Token temporal, huella, cambio BCrypt y revocación |
| services/EmailService.java | Envíos SMTP y limpieza del HTML |
| controllers/EmailController.java | Elige destinatario de sesión o invitado |

Los paquetes Java de la tabla están bajo `src/main/java/ar/edu/cent35/oficia`.

Se verificó compilación Java 11, pruebas de sesión/recuperación y arranque del flujo OAuth con credenciales ficticias. La comprobación de interfaz usa Edge con respuestas de API simuladas: no envía correos ni inicia una cuenta Google real. La validación externa pendiente es seguir los pasos 4, 7 y 8 con tus credenciales.

Para la interfaz se usó CSS nativo: degradados, transiciones y animaciones desactivables con la preferencia del sistema. [MDN: movimiento reducido](https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-motion). React permite integración gradual, pero no es necesario para estas pantallas y agregaría otra cadena de construcción al proyecto académico. [Documentación React](https://react.dev/learn/add-react-to-an-existing-project).

El icono se descargó de Google y se conserva sin deformarlo ni animarlo por separado. [Guía de marca](https://developers.google.com/identity/branding-guidelines), [recurso original](https://developers.google.com/static/identity/images/g-logo.png).
