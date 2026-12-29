package com.cineclick.dto;

import java.time.LocalDateTime;

public record EstadoDemoDTO(
    boolean lista,
    LocalDateTime siembra
) {
}
