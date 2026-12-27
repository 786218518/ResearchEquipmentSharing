package edu.hebut.equipment.controller;

import edu.hebut.equipment.config.AuthContext;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.EnabledUpdateRequest;
import edu.hebut.equipment.model.Dtos.LoginRequest;
import edu.hebut.equipment.model.Dtos.LoginResponse;
import edu.hebut.equipment.model.Dtos.RegisterRequest;
import edu.hebut.equipment.model.Dtos.UnitDto;
import edu.hebut.equipment.model.Dtos.UserDto;
import edu.hebut.equipment.service.AuthService;
import edu.hebut.equipment.service.ContentService;
import edu.hebut.equipment.service.InstrumentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService authService;
    private final ContentService contentService;
    private final InstrumentService instrumentService;

    public AuthController(
            AuthService authService,
            ContentService contentService,
            InstrumentService instrumentService
    ) {
        this.authService = authService;
        this.contentService = contentService;
        this.instrumentService = instrumentService;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @PostMapping("/auth/register")
    public ResponseEntity<UserDto> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    @GetMapping("/auth/me")
    public UserDto me(HttpServletRequest request) {
        return AuthContext.requireUser(request);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        AuthContext.requireUser(request);
        authService.logout(AuthContext.getToken(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users")
    public List<UserDto> listUsers(HttpServletRequest request) {
        AuthContext.requireRole(request, Constants.ROLE_ADMIN);
        return contentService.listUsers();
    }

    @PatchMapping("/users/{id}/enabled")
    public UserDto setEnabled(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody EnabledUpdateRequest req
    ) {
        UserDto operator = AuthContext.requireRole(request, Constants.ROLE_ADMIN);
        return contentService.setUserEnabled(operator, id, req.enabled());
    }

    @GetMapping("/units")
    public List<UnitDto> listUnits() {
        return instrumentService.listUnits();
    }
}
