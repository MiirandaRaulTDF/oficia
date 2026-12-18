package ar.edu.cent35.oficia.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El plan de la ruta viene de Gemini: al pasarlo a HTML no debe poder inyectar etiquetas. */
class EmailServiceTest {
    @Test
    void markdownDelPlanSeEscapaAntesDeDarleFormato() {
        String html = EmailService.markdownBasico("## Tu plan <script>alert(1)</script>\n"
                + "- **Primer paso** con <b>etiqueta</b>\n"
                + "Texto final");
        // El correo usa estilos en línea; lo que importa es que el contenido del plan llegue escapado.
        assertTrue(html.contains("Tu plan &lt;script&gt;alert(1)&lt;/script&gt;</div>"));
        assertTrue(html.contains("<strong style=\"color:#111827\">Primer paso</strong> con &lt;b&gt;etiqueta&lt;/b&gt;</li>"));
        assertTrue(html.contains("Texto final</p>"));
        assertFalse(html.contains("<b>etiqueta"));
        assertFalse(html.contains("<script>"));
    }
}
