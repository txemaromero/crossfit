package com.wodtracker.wods.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodProposal;
import com.wodtracker.wods.repository.BenchmarkRepository;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.repository.WodProposalRepository;
import com.wodtracker.wods.repository.WodRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * The {@code demo} profile loads its data at start-up. It runs on its own in-memory database so that the demo data
 * never reaches the other tests.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:wodtracker_demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "app.demo.user-id=2"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("demo")
@Import(DemoDataInitializerTest.DemoConfig.class)
class DemoDataInitializerTest {

    private static final long DEMO_USER = 2L;

    @Autowired
    private DemoDataInitializer initializer;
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

    @Test
    void startUpLoadsTodaysWodAndTheHistoryOfTheDemoAthlete() {
        LocalDate today = LocalDate.now(clock);

        assertThat(wodRepository.findByDateAndApprovedTrueOrderByIdAsc(today)).hasSize(1);
        assertThat(wodRepository.findAll()).filteredOn(wod -> !wod.isApproved()).singleElement()
                .extracting(Wod::getDate).isEqualTo(today.plusDays(1));
        assertThat(wodResultRepository.countByUserId(DEMO_USER)).isEqualTo(11);
        assertThat(benchmarkResultRepository.countByUserId(DEMO_USER)).isEqualTo(9);
        assertThat(personalRecordRepository.countByUserId(DEMO_USER)).isEqualTo(15);
        assertThat(proposalRepository.findByUserIdOrderByCreatedAtDescIdDesc(DEMO_USER))
                .extracting(WodProposal::getStatus)
                .containsExactly(ProposalStatus.PENDING, ProposalStatus.REJECTED);
        assertThat(wodResultRepository.findCreatedAtSince(DEMO_USER, today.minusDays(29).atStartOfDay()))
                .as("all demo results fall inside the statistics window").hasSize(11);
    }

    @Test
    void runningAgainDoesNotDuplicateData() {
        long wods = wodRepository.count();

        initializer.run(new DefaultApplicationArguments());

        assertThat(wodRepository.count()).isEqualTo(wods);
        assertThat(wodResultRepository.countByUserId(DEMO_USER)).isEqualTo(11);
        assertThat(personalRecordRepository.countByUserId(DEMO_USER)).isEqualTo(15);
    }

    @Test
    void withoutDemoAthleteOnlyTodaysWodIsEnsured() {
        long wods = wodRepository.count();
        DemoDataInitializer withoutAthlete = new DemoDataInitializer(wodRepository, wodResultRepository,
                benchmarkRepository, benchmarkResultRepository, personalRecordRepository, proposalRepository,
                new DemoProperties(null), clock);

        withoutAthlete.run(new DefaultApplicationArguments());

        assertThat(wodRepository.count()).isEqualTo(wods);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Import({DemoDataInitializer.class, ClockConfig.class})
    @EnableConfigurationProperties(DemoProperties.class)
    static class DemoConfig {
    }
}
