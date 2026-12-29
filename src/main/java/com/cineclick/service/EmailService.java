package com.cineclick.service;

import com.cineclick.exception.DemasiadasSolicitudesException;
import com.cineclick.exception.ReglaNegocioException;
import com.cineclick.exception.ServicioNoDisponibleException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Envia por la API HTTPS de Brevo y no por SMTP: hay hostings gratuitos que bloquean los puertos SMTP.
// Sin BREVO_API_KEY o MAIL_REMITENTE no se envia nada y el resto de la app funciona igual.
@Service
public class EmailService {

    private final RestClient cliente;
    private final ObjectMapper json;
    private final CupoDeEmails cupo;
    private final String apiKey;
    private final String remitente;

    public EmailService(
        ObjectMapper json,
        CupoDeEmails cupo,
        @Value("${cineclick.mail.url}") String url,
        @Value("${cineclick.mail.brevo-api-key:}") String apiKey,
        @Value("${cineclick.mail.remitente:}") String remitente
    ) {
        this.json = json;
        this.cupo = cupo;
        this.apiKey = apiKey.trim();
        this.remitente = remitente.trim();
        // El envio ocurre dentro del pedido del usuario: si Brevo no responde, no lo hacemos esperar de mas
        // El cliente por defecto oculta el cuerpo de un 401, que es donde Brevo explica el rechazo
        JdkClientHttpRequestFactory conexion = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        conexion.setReadTimeout(Duration.ofSeconds(5));
        this.cliente = RestClient.builder().baseUrl(url).requestFactory(conexion).build();
    }

    /** Si el envio esta configurado y queda cupo por hoy. */
    public boolean disponible() {
        return !apiKey.isEmpty() && !remitente.isEmpty() && cupo.quedaPorHoy();
    }

    /** Por que no se le puede mandar un mail a esta direccion ahora, o vacio si se puede. No gasta cupo. */
    public Optional<MotivoSinEnvio> motivoSinEnvio(String destino) {
        if (apiKey.isEmpty() || remitente.isEmpty()) {
            return Optional.of(MotivoSinEnvio.DESACTIVADO);
        }
        return cupo.revisar(destino);
    }

    /** Para los mails que el usuario se queda esperando: le explica por que no le va a llegar. */
    public void exigirDisponible(String destino) {
        MotivoSinEnvio motivo = motivoSinEnvio(destino).orElse(null);
        if (motivo == null) {
            return;
        }
        throw switch (motivo) {
            case CUENTA_DE_EJEMPLO -> new ReglaNegocioException("Las direcciones de ejemplo no reciben mails. Usá tu correo para probarlo.");
            case CUPO_POR_DESTINO -> new DemasiadasSolicitudesException("Esa dirección ya recibió el máximo de mails por hoy. Probá mañana.");
            case DESACTIVADO, CUPO_DIARIO -> new ServicioNoDisponibleException("El envío de mails no está disponible en este momento. Probá más tarde.");
        };
    }

    /** Devuelve false si no correspondia enviarlo; lanza una excepcion si Brevo lo rechaza o no responde. */
    public boolean enviar(String destino, String asunto, String texto) {
        return enviar(destino, asunto, texto, null);
    }

    public boolean enviarAdjunto(String destino, String asunto, String texto, byte[] archivo, String nombre) {
        return enviar(destino, asunto, texto,
            Map.of("name", nombre, "content", Base64.getEncoder().encodeToString(archivo)));
    }

    private boolean enviar(String destino, String asunto, String texto, Map<String, String> adjunto) {
        if (motivoSinEnvio(destino).isPresent() || !cupo.reservar(destino)) {
            return false;
        }
        Map<String, Object> mensaje = new HashMap<>();
        mensaje.put("sender", Map.of("name", "CineClick (demo)", "email", remitente));
        mensaje.put("to", List.of(Map.of("email", destino)));
        mensaje.put("subject", asunto);
        mensaje.put("textContent", texto);
        mensaje.put("htmlContent", aHtml(texto));
        if (adjunto != null) {
            mensaje.put("attachment", List.of(adjunto));
        }
        cliente.post()
            .uri("/v3/smtp/email")
            .header("api-key", apiKey)
            .contentType(MediaType.APPLICATION_JSON)
            // Ya serializado, para que viaje con Content-Length y no en partes, que no todas las API aceptan
            .body(aJson(mensaje))
            .retrieve()
            .toBodilessEntity();
        return true;
    }

    private byte[] aJson(Map<String, Object> mensaje) {
        try {
            return json.writeValueAsBytes(mensaje);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo armar el mail", e);
        }
    }

    private static String aHtml(String texto) {
        String html = HtmlUtils.htmlEscape(texto, StandardCharsets.UTF_8.name())
            .replaceAll("(https?://\\S+)", "<a href=\"$1\">$1</a>")
            .replace("\n", "<br>");
        return "<html><body><p>" + html + "</p></body></html>";
    }
}
