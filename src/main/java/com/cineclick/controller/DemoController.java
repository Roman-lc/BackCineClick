package com.cineclick.controller;

import com.cineclick.dto.ComprobanteRequestDTO;
import com.cineclick.dto.EstadoDemoDTO;
import com.cineclick.dto.MailsDemoDTO;
import com.cineclick.model.Cliente;
import com.cineclick.repository.ClienteRepository;
import com.cineclick.service.ComprobanteDemoService;
import com.cineclick.service.EmailService;
import jakarta.servlet.http.HttpServletRequest;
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
@RequestMapping("/api/demo")
@RequiredArgsConstructor
public class DemoController {

    private final ClienteRepository clienteRepository;
    private final EmailService emailService;
    private final ComprobanteDemoService comprobanteService;

    // El registro del primer cliente cambia con cada siembra, asi que la identifica. Sin clientes no hay datos de demo.
    @GetMapping("/estado")
    public EstadoDemoDTO estado() {
        return clienteRepository.findFirstByOrderByIdAsc()
            .map(Cliente::getFechaRegistro)
            .map(siembra -> new EstadoDemoDTO(true, siembra))
            .orElseGet(() -> new EstadoDemoDTO(false, null));
    }

    // El front ofrece mandar mails solo si de verdad pueden salir
    @GetMapping("/mails")
    public MailsDemoDTO mails() {
        return new MailsDemoDTO(emailService.disponible());
    }

    @PostMapping("/compras/{compraId}/comprobante")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enviarComprobante(@PathVariable Long compraId, @Valid @RequestBody ComprobanteRequestDTO dto, HttpServletRequest request) {
        comprobanteService.enviar(compraId, dto.email(), request);
    }
}
