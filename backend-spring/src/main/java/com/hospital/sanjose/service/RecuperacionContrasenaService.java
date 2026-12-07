package com.hospital.sanjose.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.dto.PasswordRecoveryRequest;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.PasswordResetTokenRepository;
import com.hospital.sanjose.repository.UsuarioRepository;

@Service
public class RecuperacionContrasenaService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;
    private static final int EXPIRATION_MINUTES = 15;
    private static final int REQUEST_COOLDOWN_SECONDS = 60;

    private final UsuarioRepository usuarios;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final String publicBaseUrl;
    private final String mailFrom;

    public RecuperacionContrasenaService(
            UsuarioRepository usuarios,
            PasswordResetTokenRepository tokens,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            @Value("${app.public-base-url}") String publicBaseUrl,
            @Value("${app.mail-from}") String mailFrom) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
        this.mailFrom = mailFrom;
    }

    public void solicitar(String correo) {
        String normalizedEmail = correo.trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarios.findByCorreo(normalizedEmail).orElse(null);
        if (usuario == null || usuario.getEstado() != EstadoUsuario.ACTIVO) {
            return;
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (tokens.findCreatedAt(usuario.getId())
                .filter(createdAt -> createdAt.plusSeconds(REQUEST_COOLDOWN_SECONDS).isAfter(now))
                .isPresent()) {
            return;
        }

        String rawToken = createToken();
        tokens.saveOrReplace(
                usuario.getId(),
                hashToken(rawToken),
                now.plusMinutes(EXPIRATION_MINUTES),
                now);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(usuario.getCorreo());
        message.setSubject("Recuperacion de contrasena - Hospital San Jose");
        message.setText("""
                Recibimos una solicitud para restablecer tu contrasena.

                Token de un solo uso (valido por 15 minutos):
                %s

                Envia este token al endpoint:
                POST %s/api/auth/recovery/complete

                Si no solicitaste este cambio, ignora este correo.
                """.formatted(rawToken, publicBaseUrl));

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            tokens.deleteByUserId(usuario.getId());
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo enviar el correo de recuperacion. Intenta mas tarde.",
                    exception);
        }
    }

    @Transactional
    public void completar(PasswordRecoveryRequest request) {
        if (!request.nuevaContrasena().equals(request.confirmarContrasena())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Las contrasenas no coinciden.");
        }

        String correo = request.correo().trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarios.findByCorreo(correo)
                .filter(candidate -> candidate.getEstado() == EstadoUsuario.ACTIVO)
                .orElseThrow(RecuperacionContrasenaService::invalidToken);
        String tokenHash = hashToken(request.token());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (!tokens.hasValidToken(usuario.getId(), tokenHash, now)) {
            throw invalidToken();
        }

        usuario.actualizarClave(passwordEncoder.encode(request.nuevaContrasena()));
        usuarios.save(usuario);
        tokens.deleteByUserId(usuario.getId());
    }

    private static String createToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no esta disponible.", exception);
        }
    }

    private static ResponseStatusException invalidToken() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "El token no es valido o expiro.");
    }
}
