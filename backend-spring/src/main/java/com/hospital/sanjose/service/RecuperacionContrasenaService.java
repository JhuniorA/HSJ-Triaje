package com.hospital.sanjose.service;

import java.net.URLEncoder;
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
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.dto.PasswordRecoveryRequest;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.PasswordResetTokenRepository;
import com.hospital.sanjose.repository.UsuarioRepository;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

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

        String encodedEmail = URLEncoder.encode(usuario.getCorreo(), StandardCharsets.UTF_8);
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        String resetLink = "%s/nueva-password?token=%s&correo=%s".formatted(
                publicBaseUrl, encodedToken, encodedEmail);

        String htmlBody = """
                <div style="font-family: 'Segoe UI', Arial, sans-serif; max-width: 520px; margin: 0 auto; padding: 28px; border: 1px solid #e5e7eb; border-radius: 12px; background-color: #ffffff;">
                    <h2 style="color: #065f46; margin-top: 0; font-size: 20px;">Hospital San José - Recuperación de contraseña</h2>
                    <p style="color: #374151; font-size: 15px; line-height: 1.5;">
                        Recibimos una solicitud para restablecer la contraseña de tu cuenta. Haz clic en el siguiente botón para crear una nueva clave:
                    </p>
                    <div style="text-align: center; margin: 30px 0;">
                        <a href="%s"
                           style="background-color: #16a34a; color: #ffffff; padding: 14px 28px; text-decoration: none; border-radius: 8px; font-weight: 600; font-size: 15px; display: inline-block;">
                           Recuperar contraseña
                        </a>
                    </div>
                    <p style="color: #6b7280; font-size: 13px; line-height: 1.4;">
                        Este enlace es de un solo uso y caduca en 15 minutos. Si no solicitaste este cambio, puedes ignorar este mensaje con seguridad.
                    </p>
                </div>
                """.formatted(resetLink);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(mailFrom);
            helper.setTo(usuario.getCorreo());
            helper.setSubject("Recuperación de contraseña - Hospital San José");
            helper.setText(htmlBody, true);
            mailSender.send(message);
        } catch (MailException | MessagingException exception) {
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