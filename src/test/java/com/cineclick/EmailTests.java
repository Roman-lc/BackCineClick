package com.cineclick;

import com.cineclick.dto.ButacaResponseDTO;
import com.cineclick.dto.ClienteRequestDTO;
import com.cineclick.dto.ClienteResponseDTO;
import com.cineclick.dto.CompraRequestDTO;
import com.cineclick.dto.CompraResponseDTO;
import com.cineclick.dto.EntradaSolicitadaDTO;
import com.cineclick.dto.FuncionResponseDTO;
import com.cineclick.dto.LoginRequestDTO;
import com.cineclick.dto.PagoRequestDTO;
import com.cineclick.model.MetodoPago;
import com.cineclick.model.TipoEntrada;
import com.cineclick.repository.PagoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

// Con un Brevo falso en localhost, para ver exactamente que se manda sin mandar nada
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EmailTests {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<JsonNode> ENVIADOS = new CopyOnWriteArrayList<>();
    private static volatile int respuestaDeBrevo = 201;
    private static HttpServer brevo;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private PagoRepository pagoRepository;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry propiedades) throws IOException {
        brevo = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        brevo.createContext("/v3/smtp/email", pedido -> {
            if ("clave-de-prueba".equals(pedido.getRequestHeaders().getFirst("api-key"))) {
                ENVIADOS.add(JSON.readTree(pedido.getRequestBody()));
            }
            pedido.sendResponseHeaders(respuestaDeBrevo, -1);
            pedido.close();
        });
        brevo.start();
        propiedades.add("cineclick.mail.url", () -> "http://127.0.0.1:" + brevo.getAddress().getPort());
        propiedades.add("cineclick.mail.brevo-api-key", () -> "clave-de-prueba");
        propiedades.add("cineclick.mail.remitente", () -> "remitente@ejemplo.com.ar");
        propiedades.add("cineclick.mail.maximo-por-destino", () -> 2);
        propiedades.add("spring.datasource.url", () -> "jdbc:h2:mem:cineclick-mails;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @AfterAll
    static void apagar() {
        brevo.stop(0);
    }

    @BeforeEach
    void limpiar() {
        ENVIADOS.clear();
        respuestaDeBrevo = 201;
    }

    @Test
    void laCompraMandaElComprobanteEnPdf() {
        String email = emailNuevo();
        Long compraId = comprar(registrar(email));

        assertThat(ENVIADOS).hasSize(1);
        JsonNode mail = ENVIADOS.get(0);
        assertThat(mail.at("/to/0/email").asText()).isEqualTo(email);
        assertThat(mail.at("/sender/email").asText()).isEqualTo("remitente@ejemplo.com.ar");
        assertThat(mail.at("/attachment/0/name").asText()).isEqualTo("comprobante-cineclick-" + compraId + ".pdf");
        assertThat(new String(Base64.getDecoder().decode(mail.at("/attachment/0/content").asText()), 0, 5)).isEqualTo("%PDF-");
        assertThat(pagoRepository.findByCompraId(compraId).orElseThrow().getComprobanteEnviadoEn()).isNotNull();
    }

    @Test
    void siBrevoFallaLaCompraSeConfirmaIgual() {
        respuestaDeBrevo = 500;
        Long compraId = comprar(registrar(emailNuevo()));

        assertThat(ENVIADOS).hasSize(1);
        assertThat(pagoRepository.findByCompraId(compraId).orElseThrow().getComprobanteEnviadoEn()).isNull();
    }

    @Test
    void lasCuentasDeEjemploNoRecibenNada() {
        comprar(registrar("nueva@cineclick.com"));
        comprar(registrar("alguien@correo.example"));

        assertThat(recuperar("admin@cineclick.com")).contains("cuentas de prueba");
        assertThat(ENVIADOS).isEmpty();
    }

    @Test
    void elEnlaceDeRecuperacionCambiaLaPasswordUnaSolaVez() {
        String email = emailNuevo();
        registrar(email);
        recuperar(email);

        assertThat(ENVIADOS).hasSize(1);
        String enlace = ENVIADOS.get(0).get("htmlContent").asText().replaceAll("(?s).*href=\"([^\"]+)\".*", "$1");
        assertThat(enlace).startsWith("http://localhost:5173/restablecer-contrasena?token=");
        Map<String, String> cambio = Map.of("token", enlace.split("token=")[1], "nuevaPassword", "otraClave123");

        assertThat(rest.postForEntity("/api/auth/restablecer-password", cambio, String.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rest.postForEntity("/api/auth/login", new LoginRequestDTO(email, "otraClave123"), String.class).getStatusCode())
            .isEqualTo(HttpStatus.OK);
        assertThat(rest.postForEntity("/api/auth/restablecer-password", cambio, String.class).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void elTopePorCasillaCortaSinRevelarSiElMailExiste() {
        String usuario = "tope" + UUID.randomUUID().toString().substring(0, 8);
        registrar(usuario + "@gmail.com");
        registrar(usuario + "+otra@gmail.com");
        String respuestaSinRegistrar = recuperar(emailNuevo());

        recuperar(usuario + "@gmail.com");
        recuperar(usuario + "+otra@gmail.com");
        assertThat(recuperar(usuario + "@gmail.com")).isEqualTo(respuestaSinRegistrar);
        assertThat(ENVIADOS).hasSize(2);
    }

    private static String emailNuevo() {
        return "persona-" + UUID.randomUUID() + "@ejemplo.com.ar";
    }

    private Long registrar(String email) {
        ResponseEntity<ClienteResponseDTO> respuesta = rest.postForEntity("/api/clientes",
            new ClienteRequestDTO("Cliente", "Prueba", email, "1234", null), ClienteResponseDTO.class);
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return respuesta.getBody().id();
    }

    private String recuperar(String email) {
        ResponseEntity<String> respuesta = rest.postForEntity("/api/auth/recuperar-password", Map.of("email", email), String.class);
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        return respuesta.getBody();
    }

    private Long comprar(Long clienteId) {
        Long funcionId = rest.getForObject("/api/funciones", FuncionResponseDTO[].class)[0].id();
        ButacaResponseDTO[] butacas = rest.getForObject("/api/funciones/" + funcionId + "/butacas-disponibles", ButacaResponseDTO[].class);
        Long libre = List.of(butacas).stream().filter(ButacaResponseDTO::disponible).findFirst().orElseThrow().id();
        CompraResponseDTO compra = rest.postForObject("/api/compras", new CompraRequestDTO(clienteId, funcionId, List.of(libre),
            List.of(new EntradaSolicitadaDTO(TipoEntrada.GENERAL, 1)), null), CompraResponseDTO.class);
        ResponseEntity<String> pago = rest.postForEntity("/api/compras/" + compra.id() + "/pagos",
            new PagoRequestDTO(MetodoPago.TARJETA_CREDITO, "Visa", "4242", true), String.class);
        assertThat(pago.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(pago.getBody()).contains("APROBADO");
        return compra.id();
    }
}
