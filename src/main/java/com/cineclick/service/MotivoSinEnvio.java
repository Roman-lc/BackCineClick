package com.cineclick.service;

public enum MotivoSinEnvio {
    /** Falta configurar el servicio de mails. */
    DESACTIVADO,
    /** Cuenta del seed o dominio reservado: detras no hay una persona que haya puesto su mail. */
    CUENTA_DE_EJEMPLO,
    /** Se alcanzo el maximo diario de toda la app. */
    CUPO_DIARIO,
    /** Esa direccion ya recibio el maximo por dia. */
    CUPO_POR_DESTINO
}
