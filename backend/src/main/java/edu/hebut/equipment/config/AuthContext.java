package edu.hebut.equipment.config;

import edu.hebut.equipment.model.Dtos.UserDto;
import jakarta.servlet.http.HttpServletRequest;

public final class AuthContext {
    public static final String ATTR_USER = "CURRENT_AUTH_USER";
    public static final String ATTR_TOKEN = "CURRENT_AUTH_TOKEN";

    private AuthContext() {
    }

    public static UserDto getUser(HttpServletRequest request) {
        Object user = request.getAttribute(ATTR_USER);
        return user instanceof UserDto dto ? dto : null;
    }

    public static UserDto requireUser(HttpServletRequest request) {
        UserDto user = getUser(request);
        if (user == null) {
            throw ApiException.unauthorized("请先登录");
        }
        return user;
    }

    public static UserDto requireRole(HttpServletRequest request, String... roles) {
        UserDto user = requireUser(request);
        for (String role : roles) {
            if (role.equals(user.role())) {
                return user;
            }
        }
        throw ApiException.forbidden("无权执行此操作");
    }

    public static String getToken(HttpServletRequest request) {
        Object token = request.getAttribute(ATTR_TOKEN);
        return token instanceof String s ? s : null;
    }
}
