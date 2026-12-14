package com.wodtracker.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.wodtracker.users.config.NotificationProperties;
import com.wodtracker.users.config.VerificationProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class VerificationMailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private VerificationMailService service;

    @BeforeEach
    void setUp() {
        service = new VerificationMailService(mailSender,
                new NotificationProperties("no-reply@crossfit.local", "https://box.example.com/"),
                new VerificationProperties(24));
    }

    private SimpleMailMessage sent() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }

    @Test
    void welcomeEmailCarriesTheVerificationLink() {
        service.onUserRegistered(new UserRegisteredEvent(4L, "ana@box.es", "Ana", "tok-123"));

        SimpleMailMessage message = sent();
        assertThat(message.getFrom()).isEqualTo("no-reply@crossfit.local");
        assertThat(message.getTo()).containsExactly("ana@box.es");
        assertThat(message.getSubject()).isEqualTo(VerificationMailService.WELCOME_SUBJECT);
        assertThat(message.getText()).contains("Hola, Ana", "ana@box.es",
                "https://box.example.com/verify-email?token=tok-123", "caduca en 24 horas");
    }

    @Test
    void resentEmailCarriesTheNewLink() {
        service.onLinkResent(new VerificationLinkResentEvent(4L, "ana@box.es", "Ana", "tok-456"));

        SimpleMailMessage message = sent();
        assertThat(message.getSubject()).isEqualTo(VerificationMailService.RESENT_SUBJECT);
        assertThat(message.getText()).contains("https://box.example.com/verify-email?token=tok-456",
                "sustituye a los anteriores");
    }

    @Test
    void linkWorksWithOrWithoutTrailingSlash() {
        VerificationMailService plain = new VerificationMailService(mailSender,
                new NotificationProperties("no-reply@crossfit.local", "http://localhost:8080"),
                new VerificationProperties(24));

        assertThat(plain.link("abc")).isEqualTo("http://localhost:8080/verify-email?token=abc");
        assertThat(service.link("abc")).isEqualTo("https://box.example.com/verify-email?token=abc");
    }

    @Test
    void eventsDoNotPrintTheirToken() {
        assertThat(new UserRegisteredEvent(4L, "ana@box.es", "Ana", "secret-token").toString())
                .doesNotContain("secret-token");
        assertThat(new VerificationLinkResentEvent(4L, "ana@box.es", "Ana", "secret-token").toString())
                .doesNotContain("secret-token");
    }

    @Test
    void deliveryFailureDoesNotPropagate() {
        doThrow(new MailSendException("SMTP caído")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatCode(() -> service.onUserRegistered(new UserRegisteredEvent(4L, "ana@box.es", "Ana", "t")))
                .doesNotThrowAnyException();
    }
}
