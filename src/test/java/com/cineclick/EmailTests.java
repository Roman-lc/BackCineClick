package com.cineclick;

import com.cineclick.dto.ButacaResponseDTO;
import com.cineclick.dto.ClienteRequestDTO;
import com.cineclick.dto.CompraRequestDTO;
import com.cineclick.dto.CompraResponseDTO;
import com.cineclick.dto.EntradaSolicitadaDTO;
import com.cineclick.dto.FuncionResponseDTO;
import com.cineclick.dto.LoginRequestDTO;
import com.cineclick.dto.LoginResponseDTO;
import com.cineclick.dto.PagoRequestDTO;
import com.cineclick.model.GeneroCliente;
import com.cineclick.model.MetodoPago;
import com.cineclick.model.TipoEntrada;
import com.cineclick.repository.CineRepository;
import com.cineclick.repository.PagoRepository;
import com.cineclick.service.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.sun.net.httpserver.HttpServer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Con un Brevo falso en localhost, para ver exactamente que se manda sin mandar nada
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EmailTests {

    private static final String PASSWORD = "prueba1234";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<JsonNode> ENVIADOS = new CopyOnWriteArrayList<>();
    private static volatile int respuestaDeBrevo = 201;
    private static HttpServer brevo;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private CineRepository cineRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private PagoRepository pagoRepository;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry propiedades) throws IOException {
        brevo = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        brevo.createContext("/v3/smtp/email", pedido -> {
            if ("clave-de-prueba".equals(pedido.getRequestHeaders().getFirst("api-key"))
                && pedido.getRequestHeaders().containsKey("Content-Length")) {
                ENVIADOS.add(JSON.readTree(pedido.getRequestBody()));
            }
            byte[] cuerpo = respuestaDeBrevo == 401 ? "{\"code\":\"unauthorized\"}".getBytes() : new byte[0];
            pedido.sendResponseHeaders(respuestaDeBrevo, cuerpo.length == 0 ? -1 : cuerpo.length);
            pedido.getResponseBody().write(cuerpo);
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
        // El cliente por defecto no puede leer un 401 a un POST
        rest.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());
        ENVIADOS.clear();
        respuestaDeBrevo = 201;
    }

    @Test
    void laCompraMandaLasEntradasConSuQrYElComprobante() throws Exception {
        String email = emailNuevo();
        LoginResponseDTO sesion = registrar(email);
        Long compraId = comprar(sesion);

        assertThat(ENVIADOS).hasSize(1);
        JsonNode mail = ENVIADOS.get(0);
        assertThat(mail.at("/to/0/email").asText()).isEqualTo(email);
        assertThat(mail.at("/sender/email").asText()).isEqualTo("remitente@ejemplo.com.ar");
        assertThat(mail.at("/attachment/0/name").asText()).isEqualTo("entradas-cineclick-" + compraId + ".pdf");
        byte[] pdf = Base64.getDecoder().decode(mail.at("/attachment/0/content").asText());
        String codigo = compraDe(sesion, compraId).entradas().get(0).codigoQr();
        try (PDDocument documento = PDDocument.load(pdf)) {
            assertThat(new PDFTextStripper().getText(documento)).contains("Wildwood", "Butaca ", codigo, "Comprobante de pago", "Total pagado");
            BufferedImage hoja = new PDFRenderer(documento).renderImageWithDPI(0, 150);
            int ancho = hoja.getWidth();
            int alto = hoja.getHeight();
            RGBLuminanceSource pixeles = new RGBLuminanceSource(ancho, alto, hoja.getRGB(0, 0, ancho, alto, null, 0, ancho));
            assertThat(new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(pixeles))).getText()).isEqualTo(codigo);
        }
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
    void siBrevoRechazaLaClaveElErrorDiceElMotivo() {
        respuestaDeBrevo = 401;

        assertThatThrownBy(() -> emailService.enviar(emailNuevo(), "Asunto", "Texto"))
            .hasMessageContaining("401").hasMessageContaining("unauthorized");
    }

    @Test
    void lasDireccionesDeEjemploNoRecibenNada() {
        comprar(registrar("nueva@cineclick.com"));
        comprar(registrar("alguien@correo.example"));

        ResponseEntity<String> respuesta = recuperar("admin@cineclick.com");
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).contains("direcciones de ejemplo");
        assertThat(ENVIADOS).isEmpty();
    }

    @Test
    void elEnlaceDeRecuperacionLlegaYSirve() {
        String email = emailNuevo();
        registrar(email);
        recuperar(email);

        assertThat(ENVIADOS).hasSize(1);
        String enlace = enlaceDelMail();
        assertThat(enlace).startsWith("http://localhost:5173/restablecer?token=");
        assertThat(rest.postForEntity("/api/auth/restablecer",
            Map.of("token", enlace.split("token=")[1], "password", "otraClave123"), String.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(login(email, "otraClave123")).isNotNull();
    }

    @Test
    void elTopePorCasillaCortaSinRevelarSiElMailExiste() {
        String usuario = "tope" + UUID.randomUUID().toString().substring(0, 8);
        registrar(usuario + "@gmail.com");
        registrar(usuario + "+otra@gmail.com");
        ResponseEntity<String> sinCuenta = recuperar(emailNuevo());

        recuperar(usuario + "@gmail.com");
        recuperar(usuario + "+otra@gmail.com");
        ResponseEntity<String> pasadoElTope = recuperar(usuario + "@gmail.com");
        assertThat(pasadoElTope.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED).isEqualTo(sinCuenta.getStatusCode());
        assertThat(pasadoElTope.getBody()).isEqualTo(sinCuenta.getBody());
        assertThat(ENVIADOS).hasSize(2);
    }

    @Test
    void elCambioDeEmailMandaElEnlaceYAvisaSiLaDireccionNoRecibeMails() {
        LoginResponseDTO sesion = registrar(emailNuevo());
        String nuevo = emailNuevo();

        assertThat(cambiarEmail(sesion, nuevo).getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(ENVIADOS).hasSize(1);
        assertThat(ENVIADOS.get(0).at("/to/0/email").asText()).isEqualTo(nuevo);
        assertThat(enlaceDelMail()).startsWith("http://localhost:5173/cuenta/confirmar-email?token=");
        assertThat(cambiarEmail(sesion, "otra@cineclick.com").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ENVIADOS).hasSize(1);
    }

    @Test
    void elVisitantePideElComprobanteDeSuCompraEnSuMail() {
        LoginResponseDTO cuentaDePrueba = registrar("demo-" + UUID.randomUUID() + "@cineclick.com");
        Long compraId = comprar(cuentaDePrueba);
        assertThat(ENVIADOS).isEmpty();
        assertThat(rest.getForObject("/api/demo/mails", String.class)).contains("\"activos\":true");

        String visitante = emailNuevo();
        assertThat(pedirComprobante(cuentaDePrueba, compraId, visitante).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(ENVIADOS).hasSize(1);
        assertThat(ENVIADOS.get(0).at("/to/0/email").asText()).isEqualTo(visitante);
        assertThat(ENVIADOS.get(0).at("/attachment/0/name").asText()).endsWith(compraId + ".pdf");

        LoginResponseDTO otro = registrar(emailNuevo());
        LoginResponseDTO admin = login("admin@cineclick.com", "admin123");
        assertThat(pedirComprobante(otro, compraId, visitante).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(pedirComprobante(admin, compraId, visitante).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rest.postForEntity("/api/demo/compras/" + compraId + "/comprobante", Map.of("email", visitante), String.class).getStatusCode())
            .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(pedirComprobante(cuentaDePrueba, compraId, "no-es-un-mail").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ENVIADOS).hasSize(1);

        respuestaDeBrevo = 500;
        assertThat(pedirComprobante(cuentaDePrueba, compraId, emailNuevo()).getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        respuestaDeBrevo = 201;
        for (int i = 0; i < 3; i++) {
            assertThat(pedirComprobante(cuentaDePrueba, compraId, emailNuevo()).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
        assertThat(pedirComprobante(cuentaDePrueba, compraId, emailNuevo()).getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    private ResponseEntity<String> pedirComprobante(LoginResponseDTO sesion, Long compraId, String email) {
        return rest.postForEntity("/api/demo/compras/" + compraId + "/comprobante", conSesion(sesion, Map.of("email", email)), String.class);
    }

    private static String emailNuevo() {
        return "persona-" + UUID.randomUUID() + "@ejemplo.com.ar";
    }

    private static String enlaceDelMail() {
        return ENVIADOS.get(0).get("htmlContent").asText().replaceAll("(?s).*href=\"([^\"]+)\".*", "$1");
    }

    private LoginResponseDTO registrar(String email) {
        Long cineId = cineRepository.findByActivoTrue().get(0).getId();
        ResponseEntity<String> respuesta = rest.postForEntity("/api/clientes", new ClienteRequestDTO("Cliente", "Prueba", email, PASSWORD,
            "1122334455", LocalDate.of(1990, 5, 20), cineId, GeneroCliente.OTRO, true), String.class);
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return login(email, PASSWORD);
    }

    private LoginResponseDTO login(String email, String password) {
        ResponseEntity<LoginResponseDTO> respuesta = rest.postForEntity("/api/auth/login", new LoginRequestDTO(email, password), LoginResponseDTO.class);
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        return respuesta.getBody();
    }

    private ResponseEntity<String> recuperar(String email) {
        return rest.postForEntity("/api/auth/recuperar", Map.of("email", email), String.class);
    }

    private ResponseEntity<String> cambiarEmail(LoginResponseDTO sesion, String nuevo) {
        return rest.postForEntity("/api/usuarios/me/email", conSesion(sesion, Map.of("email", nuevo, "contrasena", PASSWORD)), String.class);
    }

    private static <T> HttpEntity<T> conSesion(LoginResponseDTO sesion, T cuerpo) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(sesion.token());
        return new HttpEntity<>(cuerpo, headers);
    }

    private CompraResponseDTO compraDe(LoginResponseDTO sesion, Long compraId) {
        return rest.exchange("/api/compras/" + compraId, HttpMethod.GET, conSesion(sesion, null), CompraResponseDTO.class).getBody();
    }

    private Long comprar(LoginResponseDTO sesion) {
        Long funcionId = rest.getForObject("/api/funciones", FuncionResponseDTO[].class)[0].id();
        ButacaResponseDTO[] butacas = rest.getForObject("/api/funciones/" + funcionId + "/butacas-disponibles", ButacaResponseDTO[].class);
        Long libre = Arrays.stream(butacas).filter(ButacaResponseDTO::disponible).findFirst().orElseThrow().id();
        CompraResponseDTO compra = rest.postForObject("/api/compras", conSesion(sesion, new CompraRequestDTO(sesion.clienteId(), funcionId,
            List.of(libre), List.of(new EntradaSolicitadaDTO(TipoEntrada.GENERAL, 1)), null)), CompraResponseDTO.class);
        ResponseEntity<String> pago = rest.postForEntity("/api/compras/" + compra.id() + "/pagos",
            conSesion(sesion, new PagoRequestDTO(MetodoPago.TARJETA_CREDITO, "Visa", "4242", true)), String.class);
        assertThat(pago.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(pago.getBody()).contains("APROBADO");
        return compra.id();
    }
}
