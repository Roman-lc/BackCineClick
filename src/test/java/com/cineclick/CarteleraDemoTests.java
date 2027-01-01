package com.cineclick;

import com.cineclick.config.ProgramadorDeFunciones;
import com.cineclick.model.Funcion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:cineclick-cartelera;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "cineclick.mail.brevo-api-key=",
    "cineclick.mail.remitente="
})
@ActiveProfiles("demo")
class CarteleraDemoTests {

    @Autowired
    private ProgramadorDeFunciones programador;

    // Dias que el seed todavia no programo, para no depender de la hora en que corre el test
    @Test
    @Transactional
    void aLasNueveDeLaNocheTodaviaHayVariedadDePeliculas() {
        LocalDate desde = LocalDate.now().plusDays(10);
        LocalDate hasta = desde.plusDays(6);
        List<Funcion> funciones = programador.programar(desde, hasta);

        for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(1)) {
            LocalDateTime noche = dia.atTime(21, 0);
            LocalDateTime medianoche = dia.plusDays(1).atStartOfDay();
            assertThat(funciones.stream()
                .filter(f -> !f.getFechaHoraInicio().isBefore(noche) && f.getFechaHoraInicio().isBefore(medianoche))
                .map(f -> f.getPelicula().getTitulo())
                .distinct())
                .as("peliculas con funcion desde las 21:00 del %s", dia)
                .hasSizeGreaterThanOrEqualTo(4);
        }
    }
}
