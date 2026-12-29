package com.cineclick.controller;

import com.cineclick.dto.PagoRequestDTO;
import com.cineclick.dto.PagoResponseDTO;
import com.cineclick.service.AccesoCliente;
import com.cineclick.service.PagoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PagoController {

    private final PagoService pagoService;
    private final AccesoCliente accesoCliente;

    @PostMapping("/compras/{compraId}/pagos")
    @ResponseStatus(HttpStatus.CREATED)
    public PagoResponseDTO registrarPago(@PathVariable Long compraId, @Valid @RequestBody PagoRequestDTO dto) {
        accesoCliente.verificarCompra(compraId);
        return pagoService.registrarPago(compraId, dto);
    }

    @GetMapping("/pagos/{id}")
    public PagoResponseDTO obtener(@PathVariable Long id) {
        accesoCliente.verificarPago(id);
        return pagoService.buscarPorId(id);
    }
}
