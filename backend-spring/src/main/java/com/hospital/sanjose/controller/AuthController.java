package com.hospital.sanjose.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hospital.sanjose.dto.ApiError;
import com.hospital.sanjose.dto.LoginRequest;
import com.hospital.sanjose.dto.LoginResponse;
import com.hospital.sanjose.dto.PasswordRecoveryRequest;
import com.hospital.sanjose.service.RecuperacionContrasenaService;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.AutenticacionService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AutenticacionService autenticacionService;
    private final RecuperacionContrasenaService recuperacionService;
    private final SecurityContextRepository contextRepository;

    public AuthController(
            AutenticacionService autenticacionService,
            RecuperacionContrasenaService recuperacionService,
            SecurityContextRepository contextRepository) {
        this.autenticacionService = autenticacionService;
        this.recuperacionService = recuperacionService;
        this.contextRepository = contextRepository;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Authentication authentication;
        try {
            authentication = autenticacionService.autenticar(body.correo(), body.clave());
        } catch (AuthenticationException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError("Correo o contrasena incorrectos."));
        }

        request.getSession(true);
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);

        UsuarioUserDetails usuario = (UsuarioUserDetails) authentication.getPrincipal();
        return ResponseEntity.ok(new LoginResponse(
                usuario.id(),
                usuario.nombres(),
                usuario.correo(),
                usuario.rol()));
    }

    @GetMapping("/me")
    public LoginResponse currentUser(Authentication authentication) {
        UsuarioUserDetails usuario = (UsuarioUserDetails) authentication.getPrincipal();
        return new LoginResponse(
                usuario.id(),
                usuario.nombres(),
                usuario.correo(),
                usuario.rol());
    }

    @PostMapping("/recovery/request")
    public ResponseEntity<ApiMessage> requestRecovery(@Valid @RequestBody RecoveryRequest body) {
        recuperacionService.solicitar(body.correo());
        return ResponseEntity.accepted()
                .body(new ApiMessage("Si el correo esta registrado, recibiras instrucciones."));
    }

    @PostMapping("/recovery/complete")
    public ResponseEntity<Void> completeRecovery(
            @Valid @RequestBody PasswordRecoveryRequest body) {
        recuperacionService.completar(body);
        return ResponseEntity.noContent().build();
    }

    public record RecoveryRequest(
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Email
            @jakarta.validation.constraints.Size(max = 120) String correo) {}

    public record CsrfResponse(String token, String headerName) {}
    public record ApiMessage(String mensaje) {}
}
