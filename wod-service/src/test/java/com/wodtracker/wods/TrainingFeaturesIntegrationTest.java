package com.wodtracker.wods;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wodtracker.wods.repository.BenchmarkRepository;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.repository.WodProposalRepository;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Benchmarks, personal records, proposals, statistics and user data deletion through the real security chain. */
@SpringBootTest
@AutoConfigureMockMvc
class TrainingFeaturesIntegrationTest {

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
    private WodResultRepository wodResultRepository;
    @Autowired
    private BenchmarkRepository benchmarkRepository;
    @Autowired
    private BenchmarkResultRepository benchmarkResultRepository;
    @Autowired
    private PersonalRecordRepository personalRecordRepository;
    @Autowired
    private WodProposalRepository proposalRepository;

    @AfterEach
    void cleanUp() {
        wodResultRepository.deleteAll();
        benchmarkResultRepository.deleteAll();
        personalRecordRepository.deleteAll();
        proposalRepository.deleteAll();
        wodRepository.deleteAll();
        benchmarkRepository.findByName("Nancy").ifPresent(benchmarkRepository::delete);
    }

    @Test
    void athleteTracksBenchmarkProgress() throws Exception {
        long fran = benchmarkRepository.findByName("Fran").orElseThrow().getId();

        perform(get("/api/benchmarks"), ANA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[?(@.name == 'Fran')].myBest").value(contains(nullValue())));

        perform(post("/api/benchmarks/" + fran + "/results"), ANA, "{\"result\":\"5:30\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.score").value(330));
        long best = id(perform(post("/api/benchmarks/" + fran + "/results"), ANA, "{\"result\":\"4:50@43kg\"}")
                .andExpect(status().isCreated()));
        perform(post("/api/benchmarks/" + fran + "/results"), ANA, "{\"result\":\"12+5\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.result").exists());

        perform(get("/api/benchmarks/" + fran), ANA)
                .andExpect(jsonPath("$.myBest.resultId").value(best))
                .andExpect(jsonPath("$.myBest.result").value("04:50 @ 43kg"));
        perform(get("/api/benchmarks/" + fran + "/results/me"), ANA)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].score").value(330))
                .andExpect(jsonPath("$[1].score").value(290));
        perform(get("/api/benchmarks/" + fran + "/results/me"), LUIS).andExpect(jsonPath("$.length()").value(0));

        perform(delete("/api/benchmark-results/" + best), LUIS).andExpect(status().isForbidden());
        perform(delete("/api/benchmark-results/" + best), ANA).andExpect(status().isNoContent());
        perform(get("/api/benchmarks/" + fran), ANA).andExpect(jsonPath("$.myBest.result").value("05:30"));
    }

    @Test
    void administratorManagesBenchmarks() throws Exception {
        String nancy = """
                {"name":"Nancy","description":"5 rondas: 400 m de carrera y 15 Overhead squats","type":"FOR_TIME"}
                """;
        perform(post("/api/benchmarks"), ANA, nancy).andExpect(status().isForbidden());
        long id = id(perform(post("/api/benchmarks"), ADMIN, nancy).andExpect(status().isCreated()));
        perform(post("/api/benchmarks"), ADMIN, nancy.replace("Nancy", "nancy")).andExpect(status().isConflict());
        perform(put("/api/benchmarks/" + id), ADMIN, nancy.replace("Nancy", "Fran")).andExpect(status().isConflict());

        perform(post("/api/benchmarks/" + id + "/results"), ANA, "{\"result\":\"12:00\"}")
                .andExpect(status().isCreated());
        perform(put("/api/benchmarks/" + id), ADMIN, nancy.replace("FOR_TIME", "AMRAP"))
                .andExpect(status().isConflict());

        perform(delete("/api/benchmarks/" + id), ADMIN).andExpect(status().isNoContent());
        assertThat(benchmarkResultRepository.count()).isZero();
    }

    @Test
    void athleteLogsPersonalRecords() throws Exception {
        perform(post("/api/personal-records"), ANA, "{\"exercise\":\"BACK_SQUAT\",\"weight\":110}")
                .andExpect(status().isCreated());
        long squat = id(perform(post("/api/personal-records"), ANA, "{\"exercise\":\"BACK_SQUAT\",\"weight\":117.5}")
                .andExpect(status().isCreated()));
        perform(post("/api/personal-records"), ANA, "{\"exercise\":\"DEADLIFT\",\"weight\":150}")
                .andExpect(status().isCreated());

        perform(get("/api/personal-records/me/best"), ANA)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].exercise").value("BACK_SQUAT"))
                .andExpect(jsonPath("$[0].weight").value(117.5));
        perform(get("/api/personal-records/me?exercise=BACK_SQUAT"), ANA)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].weight").value(110.0));

        perform(put("/api/personal-records/" + squat), LUIS, "{\"exercise\":\"BACK_SQUAT\",\"weight\":200}")
                .andExpect(status().isForbidden());
        perform(put("/api/personal-records/" + squat), ANA, "{\"exercise\":\"BACK_SQUAT\",\"weight\":118}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weight").value(118.0));
        perform(delete("/api/personal-records/" + squat), ANA).andExpect(status().isNoContent());
        perform(get("/api/personal-records/me"), LUIS).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void approvedProposalBecomesTodaysWod() throws Exception {
        String tabata = "{\"name\":\"Tabata de core\",\"description\":\"8 rondas de hollow rocks\",\"type\":\"EMOM\"}";
        long approvedId = id(perform(post("/api/proposals"), ANA, tabata).andExpect(status().isCreated()));
        long rejectedId = id(perform(post("/api/proposals"), ANA, tabata.replace("Tabata", "Otro tabata"))
                .andExpect(status().isCreated()));

        perform(get("/api/admin/proposals?status=PENDING"), ANA).andExpect(status().isForbidden());
        perform(get("/api/admin/proposals?status=PENDING"), ADMIN)
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].userId").value(5));

        perform(post("/api/admin/proposals/" + approvedId + "/approve"), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proposal.status").value("APPROVED"))
                .andExpect(jsonPath("$.wod.date").value(LocalDate.now(clock).toString()))
                .andExpect(jsonPath("$.wod.approved").value(true));
        perform(post("/api/admin/proposals/" + approvedId + "/approve"), ADMIN).andExpect(status().isConflict());
        perform(post("/api/admin/proposals/" + rejectedId + "/reject"), ADMIN)
                .andExpect(jsonPath("$.status").value("REJECTED"));
        perform(post("/api/admin/proposals/" + rejectedId + "/approve"), ADMIN, "{\"date\":\"2030-01-01\"}")
                .andExpect(status().isConflict());

        perform(get("/api/wods/today"), LUIS)
                .andExpect(jsonPath("$[0].name").value("Tabata de core"))
                .andExpect(jsonPath("$[0].type").value("EMOM"));
        perform(get("/api/proposals/me"), ANA)
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[1].status").value("APPROVED"));
    }

    @Test
    void statsAndUserDeletionCoverEveryKindOfData() throws Exception {
        long fran = benchmarkRepository.findByName("Fran").orElseThrow().getId();
        long wodId = id(perform(post("/api/wods"), ADMIN, """
                {"name":"Grace hoy","description":"30 Clean and Jerks","type":"FOR_TIME","date":"%s"}
                """.formatted(LocalDate.now(clock))).andExpect(status().isCreated()));
        perform(post("/api/wods/" + wodId + "/results"), ANA, "{\"result\":\"03:15\"}").andExpect(status().isCreated());
        perform(post("/api/benchmarks/" + fran + "/results"), ANA, "{\"result\":\"04:40\"}")
                .andExpect(status().isCreated());
        perform(post("/api/personal-records"), ANA, "{\"exercise\":\"SNATCH\",\"weight\":70}")
                .andExpect(status().isCreated());
        perform(post("/api/proposals"), ANA, "{\"name\":\"Remo\",\"description\":\"5x500 m\",\"type\":\"FOR_TIME\"}")
                .andExpect(status().isCreated());

        perform(get("/api/stats/me"), ANA)
                .andExpect(jsonPath("$.totals.wodsCompleted").value(1))
                .andExpect(jsonPath("$.totals.benchmarkResults").value(1))
                .andExpect(jsonPath("$.totals.personalRecords").value(1))
                .andExpect(jsonPath("$.weeklyActivity[-1:].wods").value(contains(1)))
                .andExpect(jsonPath("$.lastResult.kind").value("BENCHMARK"));

        perform(delete("/api/internal/users/5/data"), ADMIN).andExpect(status().isNoContent());

        perform(get("/api/stats/me"), ANA)
                .andExpect(jsonPath("$.totals.wodsCompleted").value(0))
                .andExpect(jsonPath("$.totals.benchmarkResults").value(0))
                .andExpect(jsonPath("$.totals.personalRecords").value(0))
                .andExpect(jsonPath("$.lastResult").doesNotExist());
        perform(get("/api/proposals/me"), ANA).andExpect(jsonPath("$.length()").value(0));
        perform(get("/api/wods/" + wodId), LUIS).andExpect(status().isOk());
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, token));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String token, String json)
            throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long id(ResultActions actions) throws Exception {
        JsonNode body = objectMapper.readTree(actions.andReturn().getResponse().getContentAsString());
        return body.get("id").asLong();
    }
}
