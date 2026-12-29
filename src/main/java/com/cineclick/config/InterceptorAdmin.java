package com.cineclick.config;

import com.cineclick.service.AccesoAdmin;
import com.cineclick.service.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

// Resuelve quien hace el pedido a partir del token de sesion (Authorization: Bearer ...) y lo deja en el request.
// Es el unico lugar donde se decide el usuario: nada que mande el cliente por fuera del token cuenta.
@Component
@RequiredArgsConstructor
public class InterceptorAdmin implements HandlerInterceptor {

    public static final String USUARIO_ID = "cineclick.usuarioId";

    private static final String PREFIJO = "Bearer ";

    private final AccesoAdmin accesoAdmin;
    private final SesionService sesionService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod metodo) {
            String token = tokenDe(request);
            if (token != null) {
                sesionService.usuarioDe(token).ifPresent(id -> request.setAttribute(USUARIO_ID, id));
            }
            if (requiereAdmin(metodo)) {
                accesoAdmin.verificar(usuarioDe(request));
            }
        }
        return true;
    }

    // null si no hay sesion, o si el token vencio o no existe
    public static Long usuarioDe(HttpServletRequest request) {
        return (Long) request.getAttribute(USUARIO_ID);
    }

    public static String tokenDe(HttpServletRequest request) {
        String valor = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (valor == null || !valor.regionMatches(true, 0, PREFIJO, 0, PREFIJO.length())) {
            return null;
        }
        String token = valor.substring(PREFIJO.length()).trim();
        return token.isEmpty() ? null : token;
    }

    private static boolean requiereAdmin(HandlerMethod metodo) {
        return metodo.hasMethodAnnotation(SoloAdmin.class) || metodo.getBeanType().isAnnotationPresent(SoloAdmin.class);
    }
}
