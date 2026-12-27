package edu.hebut.equipment.config;

import edu.hebut.equipment.model.Dtos.UserDto;
import edu.hebut.equipment.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private static final String BEARER_PREFIX = "Bearer ";
    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            if (!token.isEmpty()) {
                UserDto user = authService.resolveToken(token);
                if (user != null) {
                    request.setAttribute(AuthContext.ATTR_USER, user);
                    request.setAttribute(AuthContext.ATTR_TOKEN, token);
                }
            }
        }
        return true;
    }
}
