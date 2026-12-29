package com.cineclick.service;

import com.cineclick.model.Sesion;
import com.cineclick.model.Usuario;
import com.cineclick.repository.SesionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

// El token es un valor al azar, no lleva datos adentro. Como las sesiones viven en la misma base que los usuarios,
// si la base se crea de nuevo ningun token anterior sirve (y no puede terminar apuntando a otro usuario).
@Service
@RequiredArgsConstructor
public class SesionService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final SesionRepository sesionRepository;
    private final Clock reloj;

    @Value("${cineclick.sesion.duracion-horas:168}")
    private long duracionHoras;

    @Transactional
    public String abrir(Usuario usuario) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        sesionRepository.borrarVencidas(ahora);

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Sesion sesion = new Sesion();
        sesion.setUsuario(usuario);
        sesion.setTokenHash(hash(token));
        sesion.setExpiraEn(ahora.plusHours(duracionHoras));
        sesionRepository.save(sesion);
        return token;
    }

    @Transactional(readOnly = true)
    public Optional<Long> usuarioDe(String token) {
        return sesionRepository.buscarUsuarioVigente(hash(token), LocalDateTime.now(reloj));
    }

    @Transactional
    public void cerrar(String token) {
        sesionRepository.borrarPorToken(hash(token));
    }

    @Transactional
    public void cerrarTodas(Long usuarioId) {
        sesionRepository.borrarPorUsuario(usuarioId);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
