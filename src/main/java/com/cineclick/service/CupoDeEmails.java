package com.cineclick.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// La demo es publica y los registros no verifican el mail, asi que cualquiera puede escribir una direccion ajena.
// Estos topes evitan que se use para molestar a alguien o para agotar el plan gratuito.
// Se cuentan en memoria: vuelven a cero al reiniciar, y ahi queda como tope el del propio Brevo.
@Component
public class CupoDeEmails {

    // cineclick.com es un dominio real que no es nuestro; los demas estan reservados para ejemplos (RFC 2606)
    private static final List<String> DOMINIOS_DE_EJEMPLO = List.of(
        "cineclick.com", "example.com", "example.net", "example.org", "example", "test", "invalid", "localhost"
    );

    private final int maximoPorDia;
    private final int maximoPorDestino;
    private final Map<String, Integer> porDestino = new HashMap<>();
    private LocalDate dia = hoy();
    private int enviadosHoy;

    public CupoDeEmails(
        @Value("${cineclick.mail.maximo-por-dia:200}") int maximoPorDia,
        @Value("${cineclick.mail.maximo-por-destino:5}") int maximoPorDestino
    ) {
        this.maximoPorDia = maximoPorDia;
        this.maximoPorDestino = maximoPorDestino;
    }

    public synchronized Optional<MotivoSinEnvio> revisar(String destino) {
        reiniciarSiCambioElDia();
        if (esDeEjemplo(destino)) {
            return Optional.of(MotivoSinEnvio.CUENTA_DE_EJEMPLO);
        }
        if (enviadosHoy >= maximoPorDia) {
            return Optional.of(MotivoSinEnvio.CUPO_DIARIO);
        }
        if (porDestino.getOrDefault(casilla(destino), 0) >= maximoPorDestino) {
            return Optional.of(MotivoSinEnvio.CUPO_POR_DESTINO);
        }
        return Optional.empty();
    }

    public synchronized boolean quedaPorHoy() {
        reiniciarSiCambioElDia();
        return enviadosHoy < maximoPorDia;
    }

    private void reiniciarSiCambioElDia() {
        if (!hoy().equals(dia)) {
            dia = hoy();
            enviadosHoy = 0;
            porDestino.clear();
        }
    }

    /** Cuenta un envio. Los fallidos tambien cuentan, para no insistir contra un servicio caido. */
    public synchronized boolean reservar(String destino) {
        if (revisar(destino).isPresent()) {
            return false;
        }
        enviadosHoy++;
        porDestino.merge(casilla(destino), 1, Integer::sum);
        return true;
    }

    private static boolean esDeEjemplo(String destino) {
        String dominio = dominio(destino);
        return DOMINIOS_DE_EJEMPLO.stream().anyMatch(d -> dominio.equals(d) || dominio.endsWith("." + d));
    }

    // ana+1@gmail.com y a.n.a@gmail.com llegan a la misma casilla: cuentan como un solo destino
    private static String casilla(String destino) {
        String dominio = dominio(destino);
        String usuario = destino.trim().toLowerCase(Locale.ROOT).split("@")[0].replaceAll("\\+.*", "");
        if (dominio.equals("gmail.com") || dominio.equals("googlemail.com")) {
            usuario = usuario.replace(".", "");
            dominio = "gmail.com";
        }
        return usuario + "@" + dominio;
    }

    private static String dominio(String destino) {
        return destino.substring(destino.lastIndexOf('@') + 1).trim().toLowerCase(Locale.ROOT);
    }

    private static LocalDate hoy() {
        return LocalDate.now(ZoneOffset.UTC);
    }
}
