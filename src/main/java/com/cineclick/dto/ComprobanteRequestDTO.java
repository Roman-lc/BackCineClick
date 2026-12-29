package com.cineclick.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ComprobanteRequestDTO(
    @NotBlank(message = "Ingresá tu email")
    @Email(message = "Ingresá un email válido")
    @Size(max = 120, message = "El email es demasiado largo")
    String email
) {
}
