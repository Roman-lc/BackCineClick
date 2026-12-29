package com.cineclick.service;

import com.cineclick.config.InterceptorAdmin;
import com.cineclick.exception.AccesoDenegadoException;
import com.cineclick.exception.CredencialesInvalidasException;
import com.cineclick.exception.RecursoNoEncontradoException;
import com.cineclick.model.RolUsuario;
import com.cineclick.repository.ClienteRepository;
import com.cineclick.repository.CompraRepository;
import com.cineclick.repository.PagoRepository;
import com.cineclick.repository.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Los datos de un cliente los usa ese cliente o un administrador. Una compra o un pago ajenos responden el mismo
// 404 que uno que no existe.
@Component
@RequiredArgsConstructor
public class AccesoCliente {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final CompraRepository compraRepository;
    private final PagoRepository pagoRepository;
    private final HttpServletRequest request;

    public void verificarCliente(Long clienteId) {
        Long usuarioId = usuarioConSesion();
        if (esAdmin(usuarioId)) {
            return;
        }
        boolean esPropio = clienteRepository.findByUsuarioId(usuarioId)
            .map(cliente -> cliente.getId().equals(clienteId))
            .orElse(false);
        if (!esPropio) {
            throw new AccesoDenegadoException("No podes usar los datos de otro cliente");
        }
    }

    public void verificarCompra(Long compraId) {
        Long usuarioId = usuarioConSesion();
        if (!esAdmin(usuarioId) && !compraRepository.existsByIdAndClienteUsuarioId(compraId, usuarioId)) {
            throw new RecursoNoEncontradoException("Compra no encontrada con id " + compraId);
        }
    }

    public void verificarPago(Long pagoId) {
        Long usuarioId = usuarioConSesion();
        if (!esAdmin(usuarioId) && !pagoRepository.existsByIdAndCompraClienteUsuarioId(pagoId, usuarioId)) {
            throw new RecursoNoEncontradoException("Pago no encontrado con id " + pagoId);
        }
    }

    private Long usuarioConSesion() {
        Long usuarioId = InterceptorAdmin.usuarioDe(request);
        if (usuarioId == null) {
            throw new CredencialesInvalidasException("Inicia sesion para continuar");
        }
        return usuarioId;
    }

    private boolean esAdmin(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
            .map(usuario -> usuario.getRol() == RolUsuario.ADMIN)
            .orElse(false);
    }
}
