package com.cineclick;

import com.cineclick.controller.DemoController;
import com.cineclick.dto.EstadoDemoDTO;
import com.cineclick.model.Cliente;
import com.cineclick.repository.ClienteRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EstadoDemoTests {

    private final ClienteRepository clientes = mock(ClienteRepository.class);
    private final DemoController controller = new DemoController(clientes, null, null);

    @Test
    void mientrasNoHayDatosLaDemoNoEstaLista() {
        when(clientes.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());

        assertThat(controller.estado()).isEqualTo(new EstadoDemoDTO(false, null));
    }

    @Test
    void conDatosInformaCuandoSeSembraron() {
        LocalDateTime siembra = LocalDateTime.of(2026, 6, 12, 11, 48);
        Cliente primero = new Cliente();
        primero.setFechaRegistro(siembra);
        when(clientes.findFirstByOrderByIdAsc()).thenReturn(Optional.of(primero));

        assertThat(controller.estado()).isEqualTo(new EstadoDemoDTO(true, siembra));
    }
}
