package com.cineclick.service;

import com.cineclick.dto.LoginRequestDTO;
import com.cineclick.dto.LoginResponseDTO;
import com.cineclick.exception.CredencialesInvalidasException;
import com.cineclick.model.Cliente;
import com.cineclick.model.Usuario;
import com.cineclick.repository.ClienteRepository;
import com.cineclick.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final PasswordEncoder passwordEncoder;
    private final SesionService sesionService;

    @Transactional
    public LoginResponseDTO login(LoginRequestDTO dto) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(dto.email())
            .orElseThrow(() -> new CredencialesInvalidasException("Email o password incorrectos"));
        if (!usuario.isActivo() || !passwordEncoder.matches(dto.password(), usuario.getPassword())) {
            throw new CredencialesInvalidasException("Email o password incorrectos");
        }
        return respuesta(usuario, sesionService.abrir(usuario));
    }

    // Datos actuales de quien tiene la sesion abierta. No devuelve el token: el navegador ya lo tiene.
    @Transactional(readOnly = true)
    public LoginResponseDTO sesionActual(Long usuarioId) {
        if (usuarioId == null) {
            throw new CredencialesInvalidasException("La sesion vencio");
        }
        return respuesta(usuarioRepository.findById(usuarioId).orElseThrow(), null);
    }

    private LoginResponseDTO respuesta(Usuario usuario, String token) {
        Long clienteId = clienteRepository.findByUsuarioEmailIgnoreCase(usuario.getEmail())
            .map(Cliente::getId)
            .orElse(null);
        return new LoginResponseDTO(
            usuario.getId(),
            clienteId,
            usuario.getNombre(),
            usuario.getApellido(),
            usuario.nombreCompleto(),
            usuario.getEmail(),
            usuario.getRol(),
            "Login correcto para usuario " + usuario.getRol(),
            token
        );
    }
}
