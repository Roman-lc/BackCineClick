package com.cineclick.controller;

import com.cineclick.config.InterceptorAdmin;
import com.cineclick.dto.LoginRequestDTO;
import com.cineclick.dto.LoginResponseDTO;
import com.cineclick.service.AuthService;
import com.cineclick.service.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SesionService sesionService;

    @PostMapping("/login")
    public LoginResponseDTO login(@Valid @RequestBody LoginRequestDTO dto, HttpServletRequest request) {
        return authService.login(dto, request);
    }

    @GetMapping("/sesion")
    public LoginResponseDTO sesion(@RequestAttribute(name = InterceptorAdmin.USUARIO_ID, required = false) Long usuarioId) {
        return authService.sesionActual(usuarioId);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        String token = InterceptorAdmin.tokenDe(request);
        if (token != null) {
            sesionService.cerrar(token);
        }
    }
}
