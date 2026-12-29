package com.cineclick.service;

import com.cineclick.exception.AccesoDenegadoException;
import com.cineclick.exception.CredencialesInvalidasException;
import com.cineclick.model.RolUsuario;
import com.cineclick.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccesoAdmin {

    private final UsuarioRepository usuarioRepository;

    public void verificar(Long usuarioId) {
        if (usuarioId == null) {
            throw new CredencialesInvalidasException("Inicia sesion como administrador para continuar");
        }
        boolean esAdmin = usuarioRepository.findById(usuarioId)
            .map(usuario -> usuario.isActivo() && usuario.getRol() == RolUsuario.ADMIN)
            .orElse(false);
        if (!esAdmin) {
            throw new AccesoDenegadoException("Solo un administrador puede ver esta informacion");
        }
    }
}
