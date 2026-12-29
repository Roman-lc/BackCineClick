package com.cineclick.service;

import com.cineclick.model.Sesion;
import com.cineclick.model.Usuario;
import com.cineclick.repository.SesionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

// El token es un valor al azar, no lleva datos adentro. Como las sesiones viven en la misma base que los usuarios,
// si la base se crea de nuevo ningun token anterior sirve (y no puede terminar apuntando a otro usuario).
@Service
@RequiredArgsConstructor
public class SesionService {

    private final SesionRepository sesionRepository;
    private final Clock reloj;

    @Value("${cineclick.sesion.duracion-horas:168}")
    private long duracionHoras;

    @Transactional
    public String abrir(Usuario usuario) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        sesionRepository.borrarVencidas(ahora);

        String token = TokensSeguros.generar();

        Sesion sesion = new Sesion();
        sesion.setUsuario(usuario);
        sesion.setTokenHash(TokensSeguros.hash(token));
        sesion.setExpiraEn(ahora.plusHours(duracionHoras));
        sesionRepository.save(sesion);
        return token;
    }

    @Transactional(readOnly = true)
    public Optional<Long> usuarioDe(String token) {
        return sesionRepository.buscarUsuarioVigente(TokensSeguros.hash(token), LocalDateTime.now(reloj));
    }

    @Transactional
    public void cerrar(String token) {
        sesionRepository.borrarPorToken(TokensSeguros.hash(token));
    }

    @Transactional
    public void cerrarTodas(Long usuarioId) {
        sesionRepository.borrarPorUsuario(usuarioId);
    }

    // Al cambiar la contraseña queda abierta solo la sesion desde la que se cambio
    @Transactional
    public void cerrarOtras(Long usuarioId, String tokenActual) {
        sesionRepository.borrarOtras(usuarioId, tokenActual == null ? "" : TokensSeguros.hash(tokenActual));
    }
}
