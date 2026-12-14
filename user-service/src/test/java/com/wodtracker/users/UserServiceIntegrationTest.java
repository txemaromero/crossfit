package com.wodtracker.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.exception.UpstreamServiceException;
import com.wodtracker.users.repository.UserRepository;
import com.wodtracker.users.service.WodServiceClient;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * End-to-end flows through the real security chain, real JWTs, Flyway schema on H2 (PostgreSQL mode) and the
 * initial administrator created at start-up. Only the SMTP server and wod-service are replaced by mocks.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UserServiceIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@test.local";
    private static final String ADMIN_PASSWORD = "Admin1234!";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private JavaMailSender mailSender;
    @MockitoBean
    private WodServiceClient wodServiceClient;

    @AfterEach
    void removeTestUsers() {
        userRepository.findAll().stream()
                .filter(user -> !user.getEmail().equals(ADMIN_EMAIL))
                .forEach(userRepository::delete);
    }

    @Test
    void initialAdministratorCanLogIn() throws Exception {
        JsonNode login = login(ADMIN_EMAIL.toUpperCase(), ADMIN_PASSWORD);

        assertThat(login.at("/user/role").asText()).isEqualTo("ADMIN");
        assertThat(login.at("/user/name").asText()).isEqualTo("Admin Test");
        assertThat(login.at("/tokenType").asText()).isEqualTo("Bearer");
        assertThat(login.at("/expiresIn").asLong()).isEqualTo(3600);
    }

    @Test
    void athleteRegistersLogsInAndManagesOwnProfile() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"Ana@Box.es","password":"secreto123","name":"Ana","weight":60,"height":165}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ana@box.es"))
                .andExpect(jsonPath("$.role").value("USER"));

        String link = verificationToken("ana@box.es");
        User stored = userRepository.findByEmail("ana@box.es").orElseThrow();
        assertThat(stored.getPassword()).startsWith("$2").isNotEqualTo("secreto123");
        assertThat(stored.isEmailVerified()).isFalse();
        assertThat(stored.getVerificationTokenHash()).hasSize(64).isNotEqualTo(link);

        // Until the link of the e-mail is opened, the right password is not enough.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123"}
                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        verifyEmail(link).andExpect(status().isNoContent());
        verifyEmail(link)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_LINK"));
        assertThat(userRepository.findByEmail("ana@box.es").orElseThrow().isEmailVerified()).isTrue();

        String token = token("ana@box.es", "secreto123");
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana"));

        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Ana María","weight":61.5,"height":165}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana María"))
                .andExpect(jsonPath("$.email").value("ana@box.es"));

        mockMvc.perform(put("/api/users/me/password").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"currentPassword":"secreto123","newPassword":"nuevaClave1"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123"}
                        """))
                .andExpect(status().isUnauthorized());
        assertThat(token("ana@box.es", "nuevaClave1")).isNotBlank();
    }

    @Test
    void aNewLinkReplacesThePreviousOneAndIsOnlySentToUnverifiedAccounts() throws Exception {
        register("luis@box.es");
        String first = verificationToken("luis@box.es");

        resend("LUIS@box.es");
        verify(mailSender, timeout(5000).times(2)).send(any(SimpleMailMessage.class));
        String second = verificationToken("luis@box.es");
        assertThat(second).isNotEqualTo(first);

        verifyEmail(first).andExpect(status().isBadRequest());
        verifyEmail(second).andExpect(status().isNoContent());
        assertThat(token("luis@box.es", "secreto123")).isNotBlank();

        // Same answer, and no e-mail, for verified and unknown accounts.
        resend("luis@box.es");
        resend("nadie@box.es");
        resend(ADMIN_EMAIL);
        verify(mailSender, after(500).times(2)).send(any(SimpleMailMessage.class));
    }

    @Test
    void duplicatedRegistrationIsRejected() throws Exception {
        register("luis@box.es");

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"LUIS@box.es","password":"secreto123","name":"Otro Luis"}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void athleteTokenIsForbiddenOnAdministration() throws Exception {
        register("luis@box.es");
        verifyEmail(verificationToken("luis@box.es")).andExpect(status().isNoContent());
        String token = token("luis@box.es", "secreto123");

        mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/admin/users/1").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());
        verify(wodServiceClient, never()).deleteUserData(anyLong(), anyString());
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        String token = token(ADMIN_EMAIL, ADMIN_PASSWORD);
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(tampered)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void administratorManagesUsers() throws Exception {
        String admin = token(ADMIN_EMAIL, ADMIN_PASSWORD);

        String created = mockMvc.perform(post("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"email":"coach@box.es","password":"coach1234","name":"Coach Pepa","role":"USER"}
                                """))
                .andExpect(status().isCreated())
                // Accounts created by an administrator need no verification.
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andReturn().getResponse().getContentAsString();
        long coachId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("q", "pepa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("coach@box.es"));

        mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .param("sort", "password"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/admin/users/" + coachId).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Coach Pepa","weight":70,"role":"ADMIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
        assertThat(login("coach@box.es", "coach1234").at("/user/role").asText()).isEqualTo("ADMIN");

        mockMvc.perform(delete("/api/admin/users/" + coachId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        verify(wodServiceClient).deleteUserData(eq(coachId), eq(admin));
        assertThat(userRepository.findById(coachId)).isEmpty();

        mockMvc.perform(get("/api/admin/users/" + coachId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void userIsKeptWhenWodServiceCannotDeleteTheirData() throws Exception {
        long userId = register("luis@box.es");
        String admin = token(ADMIN_EMAIL, ADMIN_PASSWORD);
        doThrow(new UpstreamServiceException("No se han podido eliminar los datos", null))
                .when(wodServiceClient).deleteUserData(eq(userId), any());

        mockMvc.perform(delete("/api/admin/users/" + userId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadGateway());

        assertThat(userRepository.findById(userId)).isPresent();
    }

    @Test
    void administratorCannotDeleteOrDemoteThemself() throws Exception {
        JsonNode login = login(ADMIN_EMAIL, ADMIN_PASSWORD);
        String admin = login.get("accessToken").asText();
        long adminId = login.at("/user/id").asLong();

        mockMvc.perform(delete("/api/admin/users/" + adminId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/admin/users/" + adminId).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Admin Test","role":"USER"}
                                """))
                .andExpect(status().isConflict());
        assertThat(userRepository.findById(adminId).map(User::getRole)).contains(Role.ADMIN);
    }

    @Test
    void publicInfrastructureEndpoints() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.servers[0].url").value("/"));
        mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    }

    @Test
    void swaggerUiWorksBehindTheNginxPrefix() throws Exception {
        mockMvc.perform(get("/swagger-ui.html").header("X-Forwarded-Prefix", "/swagger/user-service"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        containsString("/swagger/user-service/swagger-ui/index.html")));
        mockMvc.perform(get("/v3/api-docs/swagger-config").header("X-Forwarded-Prefix", "/swagger/user-service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configUrl").value("/swagger/user-service/v3/api-docs/swagger-config"))
                .andExpect(jsonPath("$.url").value("/swagger/user-service/v3/api-docs"));
    }

    @Test
    void browserWritesThroughNginxAreSameOrigin() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASSWORD));

        // A browser sends Origin on every POST. Nginx forwards the Host it used, port included: same origin.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.ORIGIN, "http://localhost:8080")
                        .header("X-Forwarded-Proto", "http")
                        .header("X-Forwarded-Host", "localhost:8080"))
                .andExpect(status().isOk());
        // Behind the optional TLS proxy (Caddy): Nginx forwards https and the public host.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.ORIGIN, "https://wod.example.com")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "wod.example.com"))
                .andExpect(status().isOk());
        // Without the port the request looks cross-origin, and only the Vite dev server is an allowed origin.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.ORIGIN, "http://localhost:8080")
                        .header("X-Forwarded-Proto", "http")
                        .header("X-Forwarded-Host", "localhost"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownRouteReturns404ProblemDetail() throws Exception {
        String token = token(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/no-existe").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe el recurso solicitado"));
    }

    private long register(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"secreto123\",\"name\":\"Luis\"}".formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    /** Token of the link in the last verification e-mail sent to {@code email}. */
    private String verificationToken(String email) {
        ArgumentCaptor<SimpleMailMessage> mails = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, timeout(5000).atLeastOnce()).send(mails.capture());
        String text = mails.getAllValues().stream()
                .filter(mail -> Arrays.asList(mail.getTo()).contains(email))
                .reduce((first, last) -> last)
                .orElseThrow()
                .getText();
        Matcher link = Pattern.compile("/verify-email\\?token=([A-Za-z0-9_-]+)").matcher(text);
        assertThat(link.find()).as("verification link in the e-mail").isTrue();
        return link.group(1);
    }

    private ResultActions verifyEmail(String token) throws Exception {
        return mockMvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("token", token))));
    }

    private void resend(String email) throws Exception {
        mockMvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isAccepted());
    }

    private JsonNode login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private String token(String email, String password) throws Exception {
        return login(email, password).get("accessToken").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
