package com.cineclick.service;

import com.cineclick.exception.RecursoNoEncontradoException;
import com.cineclick.exception.ReglaNegocioException;
import com.cineclick.exception.ServicioNoDisponibleException;
import com.cineclick.model.Compra;
import com.cineclick.model.EstadoPago;
import com.cineclick.model.Usuario;
import com.cineclick.repository.CompraRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

/**
 * En la demo se compra con cuentas de prueba, que no reciben mails: el visitante puede pedir el comprobante en su
 * direccion. Solo se usa para ese envio, no se guarda.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComprobanteDemoService {

    public static final int MAXIMO_ENVIOS = 5;
    public static final Duration VENTANA_ENVIOS = Duration.ofMinutes(15);

    private final SesionUsuario sesion;
    private final CompraRepository compraRepository;
    private final ComprobantePdfService pdfService;
    private final EmailService emailService;
    private final LimitadorDeIntentos limitador;

    @Transactional(readOnly = true)
    public void enviar(Long compraId, String email, HttpServletRequest request) {
        Usuario usuario = sesion.actual(request);
        // Ni siquiera un administrador: la cuenta admin de la demo es publica y ve las compras de todos
        Compra compra = compraRepository.findById(compraId)
            .filter(c -> c.getCliente().getUsuario().getId().equals(usuario.getId()))
            .orElseThrow(() -> new RecursoNoEncontradoException("Compra no encontrada con id " + compraId));
        if (compra.getPago() == null || compra.getPago().getEstado() != EstadoPago.APROBADO) {
            throw new ReglaNegocioException("Esta compra no tiene un pago aprobado");
        }
        String destino = email.trim();
        emailService.exigirDisponible(destino);
        // Sin el email en la clave: el limite es por IP, para que no se pueda recorrer una lista de direcciones
        limitador.verificarYRegistrar(LimitadorDeIntentos.clave("comprobante", "", request), MAXIMO_ENVIOS, VENTANA_ENVIOS);

        boolean enviado;
        try {
            enviado = emailService.enviarAdjunto(destino, "Tus entradas de prueba de CineClick - Compra " + compraId,
                "Este mail lo pidió alguien que está probando CineClick, un proyecto académico. La compra es de prueba: "
                    + "no se cobró nada y las entradas no son reales.\n\nEn el PDF adjunto están las entradas, cada una con su código QR, y el comprobante, que no es una factura fiscal.\n\n"
                    + "Si no lo pediste, ignorá este mensaje: tu dirección no quedó guardada en CineClick.",
                pdfService.generar(compra.getPago()), "entradas-cineclick-" + compraId + ".pdf");
        } catch (Exception e) {
            log.error("No se pudo enviar el comprobante de prueba de la compra {}", compraId, e);
            enviado = false;
        }
        if (!enviado) {
            throw new ServicioNoDisponibleException("No pudimos mandar las entradas. Probá de nuevo más tarde.");
        }
    }
}
