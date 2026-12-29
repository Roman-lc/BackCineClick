package com.cineclick.service;

import com.cineclick.config.CatalogoDemo;
import com.cineclick.exception.ReglaNegocioException;
import com.cineclick.model.Usuario;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Las cuentas de prueba las comparten todos los visitantes: si uno les cambia el email o la contraseña, o las
 * elimina, el acceso rápido del login deja de funcionar para los demás.
 */
@Component
public class ProteccionCuentasDemo {

    public static final String MENSAJE =
        "Esta es una cuenta de prueba compartida: no se puede cambiar su email ni su contraseña, ni eliminarla. Creá una cuenta propia para probarlo.";

    private static final List<String> EMAILS = List.of(
        CatalogoDemo.ADMIN.email(), CatalogoDemo.FRECUENTE.email(), CatalogoDemo.HOY_A_LA_NOCHE.email(),
        CatalogoDemo.SIN_COMPRAS.email(), CatalogoDemo.OCASIONAL.email());

    public boolean esDemo(Usuario usuario) {
        return EMAILS.stream().anyMatch(email -> email.equalsIgnoreCase(usuario.getEmail()));
    }

    public void verificar(Usuario usuario) {
        if (esDemo(usuario)) {
            throw new ReglaNegocioException(MENSAJE);
        }
    }
}
