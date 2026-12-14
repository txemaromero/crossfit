package com.wodtracker.wods;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wodtracker.wods.repository.WodRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import com.wodtracker.wods.support.TestTokens;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end flows through the real security chain with HS256 tokens signed like user-service does, on the Flyway
 * schema over H2 (PostgreSQL mode).
 */
@SpringBootTest
@AutoConfigureMockMvc
class WodServiceIntegrationTest {

    private static final String ADMIN = TestTokens.admin(1);
    private static final String ANA = TestTokens.user(5);
    private static final String LUIS = TestTokens.user(6);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private Clock clock;
    @Autowired
    private WodRepository wodRepository;
    @Autowired
    private WodResultRepository resultRepository;

    @AfterEach
    void cleanUp() {
        resultRepository.deleteAll();
        wodRepository.deleteAll();
    }

    @Test
    void athleteCompletesTodaysWodAndManagesTheResult() throws Exception {
        long wodId = createWod("Fran", "FOR_TIME", LocalDate.now(clock), true);

        mockMvc.perform(get("/api/wods/today").header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Fran"))
                .andExpect(jsonPath("$[0].myResult").doesNotExist());

        String created = mockMvc.perform(post("/api/wods/" + wodId + "/results").header(HttpHeaders.AUTHORIZATION, ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"4:05 @ 40kg"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("04:05 @ 40kg"))
                .andReturn().getResponse().getContentAsString();
        long resultId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(get("/api/wods/today").header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(jsonPath("$[0].myResult.id").value(resultId));
        mockMvc.perform(get("/api/wods/today").header(HttpHeaders.AUTHORIZATION, LUIS))
                .andExpect(jsonPath("$[0].myResult").doesNotExist());

        mockMvc.perform(post("/api/wods/" + wodId + "/results").header(HttpHeaders.AUTHORIZATION, ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"03:50"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/results/" + resultId).header(HttpHeaders.AUTHORIZATION, LUIS)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"01:00"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/results/" + resultId).header(HttpHeaders.AUTHORIZATION, LUIS))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/results/" + resultId).header(HttpHeaders.AUTHORIZATION, ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"12+5"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.result").exists());
        mockMvc.perform(put("/api/results/" + resultId).header(HttpHeaders.AUTHORIZATION, ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"03:59"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("03:59"));

        mockMvc.perform(get("/api/results/me").header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].wodName").value("Fran"))
                .andExpect(jsonPath("$.content[0].wodType").value("FOR_TIME"));
        mockMvc.perform(get("/api/results/me").header(HttpHeaders.AUTHORIZATION, LUIS))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(delete("/api/results/" + resultId).header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(status().isNoContent());
        assertThat(resultRepository.count()).isZero();
    }

    @Test
    void athletesOnlySeeApprovedWods() throws Exception {
        LocalDate today = LocalDate.now(clock);
        createWod("Publicado", "AMRAP", today, true);
        long draftId = createWod("Borrador", "EMOM", today, false);

        mockMvc.perform(get("/api/wods").header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Publicado"));
        mockMvc.perform(get("/api/wods").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/wods/" + draftId).header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/wods/" + draftId + "/results").header(HttpHeaders.AUTHORIZATION, ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"10"}
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/wods/today").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void administratorManagesWodsAndDeletingOneRemovesItsResults() throws Exception {
        long wodId = createWod("Cindy", "AMRAP", LocalDate.now(clock).minusDays(1), true);
        mockMvc.perform(post("/api/wods/" + wodId + "/results").header(HttpHeaders.AUTHORIZATION, ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"18+7"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/wods/" + wodId).header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(wodJson("Cindy", "FOR_TIME",
                                LocalDate.now(clock), true)))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/wods/" + wodId).header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(wodJson("Cindy XL", "AMRAP",
                                LocalDate.now(clock), true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cindy XL"));

        mockMvc.perform(delete("/api/wods/" + wodId).header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/wods/" + wodId).header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isNoContent());
        assertThat(resultRepository.count()).isZero();
    }

    @Test
    void internalEndpointDeletesOnlyTheDataOfTheUser() throws Exception {
        long wodId = createWod("Grace", "FOR_TIME", LocalDate.now(clock), true);
        for (String token : new String[] {ANA, LUIS}) {
            mockMvc.perform(post("/api/wods/" + wodId + "/results").header(HttpHeaders.AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON).content("""
                                    {"result":"02:45"}
                                    """))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(delete("/api/internal/users/5/data").header(HttpHeaders.AUTHORIZATION, LUIS))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/internal/users/5/data").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/internal/users/5/data").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/results/me").header(HttpHeaders.AUTHORIZATION, ANA))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/results/me").header(HttpHeaders.AUTHORIZATION, LUIS))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void tokensFromAnotherIssuerAreRejected() throws Exception {
        String forged = ANA.substring(0, ANA.length() - 3) + "abc";

        mockMvc.perform(get("/api/wods/today").header(HttpHeaders.AUTHORIZATION, forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicInfrastructureEndpoints() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.servers[0].url").value("/"));
    }

    @Test
    void swaggerUiWorksBehindTheNginxPrefix() throws Exception {
        mockMvc.perform(get("/swagger-ui.html").header("X-Forwarded-Prefix", "/swagger/wod-service"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        containsString("/swagger/wod-service/swagger-ui/index.html")));
        mockMvc.perform(get("/v3/api-docs/swagger-config").header("X-Forwarded-Prefix", "/swagger/wod-service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configUrl").value("/swagger/wod-service/v3/api-docs/swagger-config"))
                .andExpect(jsonPath("$.url").value("/swagger/wod-service/v3/api-docs"));
    }

    @Test
    void browserWritesThroughNginxAreSameOrigin() throws Exception {
        long wodId = createWod("Grace", "FOR_TIME", LocalDate.now(clock), true);
        String results = "/api/wods/" + wodId + "/results";
        String body = """
                {"result":"3:10"}
                """;

        // A browser sends Origin on every POST. Nginx forwards the Host it used, port included: same origin.
        mockMvc.perform(post(results).header(HttpHeaders.AUTHORIZATION, ANA)
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.ORIGIN, "http://localhost:8080")
                        .header("X-Forwarded-Proto", "http")
                        .header("X-Forwarded-Host", "localhost:8080"))
                .andExpect(status().isCreated());
        // Behind the optional TLS proxy (Caddy): Nginx forwards https and the public host.
        mockMvc.perform(post(results).header(HttpHeaders.AUTHORIZATION, LUIS)
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.ORIGIN, "https://wod.example.com")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "wod.example.com"))
                .andExpect(status().isCreated());
        // Without the port the request looks cross-origin, and only the Vite dev server is an allowed origin.
        mockMvc.perform(post(results).header(HttpHeaders.AUTHORIZATION, TestTokens.user(7))
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.ORIGIN, "http://localhost:8080")
                        .header("X-Forwarded-Proto", "http")
                        .header("X-Forwarded-Host", "localhost"))
                .andExpect(status().isForbidden());
    }

    private long createWod(String name, String type, LocalDate date, boolean approved) throws Exception {
        String body = mockMvc.perform(post("/api/wods").header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(wodJson(name, type, date, approved)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private static String wodJson(String name, String type, LocalDate date, boolean approved) {
        return """
                {"name":"%s","description":"Descripción de %s","type":"%s","date":"%s","approved":%s}
                """.formatted(name, name, type, date, approved);
    }
}
