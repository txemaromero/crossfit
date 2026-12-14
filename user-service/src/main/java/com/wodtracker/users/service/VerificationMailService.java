package com.wodtracker.users.service;

import com.wodtracker.users.config.NotificationProperties;
import com.wodtracker.users.config.VerificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the e-mails with the verification link (D-50), asynchronously once the transaction commits: the welcome
 * e-mail of a sign-up and the new links asked for later. A delivery failure is logged and never affects the request;
 * the athlete can ask for another link. The token is never logged.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationMailService {

    static final String WELCOME_SUBJECT = "¡Bienvenido/a a crossfit! Confirma tu email";
    static final String RESENT_SUBJECT = "Confirma tu email en crossfit";
    static final String VERIFY_PATH = "/verify-email?token=";

    private final JavaMailSender mailSender;
    private final NotificationProperties properties;
    private final VerificationProperties verification;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserRegistered(UserRegisteredEvent event) {
        send(event.userId(), event.email(), WELCOME_SUBJECT, """
                Hola, %s:

                Tu cuenta de crossfit está casi lista. Confirma tu email (%s) abriendo este enlace:

                %s

                El enlace caduca en %d horas. Después podrás iniciar sesión para consultar el WOD del día, \
                registrar tus resultados y seguir la evolución de tus marcas.

                Si no has creado esta cuenta, ignora este mensaje.

                ¡Nos vemos en el box!
                El equipo de crossfit
                """.formatted(event.name(), event.email(), link(event.verificationToken()),
                verification.expirationHours()));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLinkResent(VerificationLinkResentEvent event) {
        send(event.userId(), event.email(), RESENT_SUBJECT, """
                Hola, %s:

                Este es tu nuevo enlace para confirmar el email de tu cuenta de crossfit:

                %s

                Caduca en %d horas y sustituye a los anteriores. Si no lo has pedido tú, ignora este mensaje.

                El equipo de crossfit
                """.formatted(event.name(), link(event.verificationToken()), verification.expirationHours()));
    }

    /** Page of the SPA that sends the token to {@code POST /api/auth/verify-email}. */
    String link(String token) {
        String base = properties.appUrl().endsWith("/")
                ? properties.appUrl().substring(0, properties.appUrl().length() - 1)
                : properties.appUrl();
        return base + VERIFY_PATH + token;
    }

    private void send(Long userId, String email, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(email);
        message.setSubject(subject);
        message.setText(text);
        try {
            mailSender.send(message);
            log.info("Verification e-mail sent to user {}", userId);
        } catch (MailException ex) {
            log.warn("Verification e-mail to user {} could not be sent: {}", userId, ex.getMessage());
        }
    }
}
