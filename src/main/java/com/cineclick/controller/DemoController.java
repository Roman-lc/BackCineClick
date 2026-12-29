package com.cineclick.controller;

import com.cineclick.dto.EstadoDemoDTO;
import com.cineclick.model.Cliente;
import com.cineclick.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/demo")
@RequiredArgsConstructor
public class DemoController {

    private final ClienteRepository clienteRepository;

    // El servidor acepta pedidos antes de que termine el seed, que guarda todo en una sola transaccion: si ya hay
    // clientes, los datos estan completos. El registro del primero cambia con cada siembra, asi que la identifica.
    @GetMapping("/estado")
    public EstadoDemoDTO estado() {
        return clienteRepository.findFirstByOrderByIdAsc()
            .map(Cliente::getFechaRegistro)
            .map(siembra -> new EstadoDemoDTO(true, siembra))
            .orElseGet(() -> new EstadoDemoDTO(false, null));
    }
}
