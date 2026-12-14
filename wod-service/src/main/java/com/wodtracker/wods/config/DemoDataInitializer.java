package com.wodtracker.wods.config;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.domain.PersonalRecord;
import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodProposal;
import com.wodtracker.wods.domain.WodResult;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.repository.BenchmarkRepository;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.repository.WodProposalRepository;
import com.wodtracker.wods.repository.WodRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code demo} profile. On every start it makes sure there is an approved WOD for today; the first time (while the
 * demo athlete {@code DEMO_USER_ID} has no data) it also loads four weeks of WODs with results, benchmark results,
 * personal records and proposals, so that the history, charts and statistics have something to show.
 */
@Slf4j
@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {

    private static final LocalTime TRAINING_TIME = LocalTime.of(19, 30);

    private static final List<DemoWod> TODAY_TEMPLATES = List.of(
            new DemoWod("Chipper del día", """
                    Por tiempo:
                    - 50 Wall-ball shots (9/6 kg)
                    - 40 Box jumps (60/50 cm)
                    - 30 Kettlebell swings (24/16 kg)
                    - 20 Burpees
                    - 10 Thrusters (43/29 kg)""", WodType.FOR_TIME, 0, null),
            new DemoWod("AMRAP del día", """
                    AMRAP de 15 minutos:
                    - 10 Power cleans (60/40 kg)
                    - 15 Toes-to-bar
                    - 20 Double-unders""", WodType.AMRAP, 0, null),
            new DemoWod("EMOM del día", """
                    EMOM de 16 minutos:
                    - Minuto 1: 12 Calorías de remo
                    - Minuto 2: 10 Push-ups
                    - Minuto 3: 8 Front squats (60/40 kg)
                    - Minuto 4: descanso""", WodType.EMOM, 0, null));

    private static final List<DemoWod> PAST_WODS = List.of(
            new DemoWod("Patas de acero", """
                    Por tiempo:
                    - 50 Wall-ball shots (9/6 kg)
                    - 40 Box jumps (60/50 cm)
                    - 30 Kettlebell swings (24/16 kg)
                    - 20 Burpees""", WodType.FOR_TIME, 26, "14:32"),
            new DemoWod("Triplete", """
                    AMRAP de 15 minutos:
                    - 10 Power cleans (60/40 kg)
                    - 15 Toes-to-bar
                    - 20 Double-unders""", WodType.AMRAP, 23, "6+12 @ 60kg"),
            new DemoWod("EMOM de fuerza", """
                    EMOM de 12 minutos:
                    - Minutos impares: 3 Front squats (80 % 1RM)
                    - Minutos pares: 8 Strict pull-ups""", WodType.EMOM, 21, "12"),
            new DemoWod("Remo y burpees", """
                    5 rondas por tiempo:
                    - 500 m de remo
                    - 15 Burpees over the bar""", WodType.FOR_TIME, 19, "22:05"),
            new DemoWod("Gimnásticos", """
                    AMRAP de 12 minutos:
                    - 5 Handstand push-ups
                    - 10 Pistols
                    - 15 Pull-ups""", WodType.AMRAP, 16, "5+8"),
            new DemoWod("Técnica de arrancada", """
                    EMOM de 10 minutos:
                    - 2 Snatches (70 % 1RM)""", WodType.EMOM, 14, "10 @ 55kg"),
            new DemoWod("Sprint", """
                    21-15-9 repeticiones de:
                    - Calorías de assault bike
                    - Thrusters (43/29 kg)""", WodType.FOR_TIME, 12, "08:47 @ 43kg"),
            new DemoWod("Motor aeróbico", """
                    AMRAP de 20 minutos:
                    - 400 m de carrera
                    - 15 Wall-ball shots (9/6 kg)
                    - 10 Toes-to-bar""", WodType.AMRAP, 9, "5+20"),
            new DemoWod("Escalera de peso muerto", """
                    EMOM de 10 minutos:
                    - 5 Deadlifts (100/70 kg)
                    - 5 Burpees""", WodType.EMOM, 7, "9 @ 100kg"),
            new DemoWod("Engine", """
                    3 rondas por tiempo:
                    - 1000 m de remo
                    - 30 Air squats
                    - 20 Push-ups""", WodType.FOR_TIME, 5, "17:40"),
            new DemoWod("Cinco por cinco", """
                    AMRAP de 10 minutos:
                    - 5 Hang power cleans (50/35 kg)
                    - 5 Front squats
                    - 5 Push jerks""", WodType.AMRAP, 2, "6+3 @ 50kg"));

    private static final List<DemoBenchmarkResult> BENCHMARK_RESULTS = List.of(
            new DemoBenchmarkResult("Fran", 28, "06:45 @ 40kg"),
            new DemoBenchmarkResult("Fran", 15, "05:58 @ 43kg"),
            new DemoBenchmarkResult("Fran", 3, "05:21 @ 43kg"),
            new DemoBenchmarkResult("Cindy", 25, "15+8"),
            new DemoBenchmarkResult("Cindy", 11, "17+2"),
            new DemoBenchmarkResult("Cindy", 1, "18+10"),
            new DemoBenchmarkResult("Grace", 20, "04:30 @ 50kg"),
            new DemoBenchmarkResult("Grace", 6, "03:58 @ 52.5kg"),
            new DemoBenchmarkResult("Helen", 17, "11:20"));

    private static final List<DemoRecord> PERSONAL_RECORDS = List.of(
            new DemoRecord(ExerciseType.BACK_SQUAT, 27, "110"),
            new DemoRecord(ExerciseType.BACK_SQUAT, 18, "115"),
            new DemoRecord(ExerciseType.BACK_SQUAT, 8, "120"),
            new DemoRecord(ExerciseType.BACK_SQUAT, 2, "122.5"),
            new DemoRecord(ExerciseType.DEADLIFT, 26, "140"),
            new DemoRecord(ExerciseType.DEADLIFT, 13, "150"),
            new DemoRecord(ExerciseType.DEADLIFT, 4, "155"),
            new DemoRecord(ExerciseType.CLEAN, 24, "85"),
            new DemoRecord(ExerciseType.CLEAN, 10, "90"),
            new DemoRecord(ExerciseType.SNATCH, 22, "65"),
            new DemoRecord(ExerciseType.SNATCH, 9, "70"),
            new DemoRecord(ExerciseType.STRICT_PRESS, 21, "55"),
            new DemoRecord(ExerciseType.STRICT_PRESS, 6, "57.5"),
            new DemoRecord(ExerciseType.FRONT_SQUAT, 16, "95"),
            new DemoRecord(ExerciseType.PUSH_JERK, 12, "90"));

    private final WodRepository wodRepository;
    private final WodResultRepository wodResultRepository;
    private final BenchmarkRepository benchmarkRepository;
    private final BenchmarkResultRepository benchmarkResultRepository;
    private final PersonalRecordRepository personalRecordRepository;
    private final WodProposalRepository proposalRepository;
    private final DemoProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now(clock);
        ensureWodForToday(today);
        Long athleteId = properties.userId();
        if (athleteId == null) {
            log.warn("Profile demo is active but DEMO_USER_ID is not set: no demo history is loaded");
            return;
        }
        if (wodResultRepository.countByUserId(athleteId) > 0 || benchmarkResultRepository.countByUserId(athleteId) > 0
                || personalRecordRepository.countByUserId(athleteId) > 0) {
            return;
        }
        loadHistory(athleteId, today);
    }

    private void ensureWodForToday(LocalDate today) {
        if (!wodRepository.findByDateAndApprovedTrueOrderByIdAsc(today).isEmpty()) {
            return;
        }
        DemoWod template = TODAY_TEMPLATES.get(today.getDayOfYear() % TODAY_TEMPLATES.size());
        Wod wod = wodRepository.save(template.toWod(today, true));
        log.info("Demo WOD {} created for today ({})", wod.getId(), today);
    }

    private void loadHistory(Long athleteId, LocalDate today) {
        for (DemoWod demoWod : PAST_WODS) {
            LocalDate date = today.minusDays(demoWod.daysAgo());
            Wod wod = wodRepository.save(demoWod.toWod(date, true));
            WodResult result = new WodResult();
            result.setUserId(athleteId);
            result.setWod(wod);
            result.setResult(demoWod.result());
            result.setCreatedAt(date.atTime(TRAINING_TIME));
            wodResultRepository.save(result);
        }
        wodRepository.save(new DemoWod("Hero WOD (borrador)", """
                Por tiempo, por parejas:
                - 100 Pull-ups
                - 200 Push-ups
                - 300 Air squats""", WodType.FOR_TIME, -1, null).toWod(today.plusDays(1), false));

        for (DemoBenchmarkResult demoResult : BENCHMARK_RESULTS) {
            benchmarkRepository.findByName(demoResult.benchmark()).ifPresent(benchmark ->
                    benchmarkResultRepository.save(benchmarkResult(athleteId, benchmark, demoResult, today)));
        }

        for (DemoRecord demoRecord : PERSONAL_RECORDS) {
            PersonalRecord record = new PersonalRecord();
            record.setUserId(athleteId);
            record.setExercise(demoRecord.exercise());
            record.setWeight(new BigDecimal(demoRecord.weight()).setScale(2));
            record.setCreatedAt(today.minusDays(demoRecord.daysAgo()).atTime(TRAINING_TIME));
            personalRecordRepository.save(record);
        }

        proposalRepository.save(proposal(athleteId, "Tabata de core", """
                8 rondas de 20 s de trabajo y 10 s de descanso de cada ejercicio:
                - Hollow rocks
                - Sit-ups
                - Plancha""", WodType.EMOM, ProposalStatus.PENDING, today.minusDays(2)));
        proposalRepository.save(proposal(athleteId, "Maratón de burpees", """
                Por tiempo:
                - 300 Burpees""", WodType.FOR_TIME, ProposalStatus.REJECTED, today.minusDays(10)));
        log.info("Demo history loaded for athlete {}", athleteId);
    }

    private static BenchmarkResult benchmarkResult(Long athleteId, Benchmark benchmark, DemoBenchmarkResult demo,
                                                   LocalDate today) {
        BenchmarkResult result = new BenchmarkResult();
        result.setUserId(athleteId);
        result.setBenchmark(benchmark);
        result.setResult(demo.result());
        result.setCreatedAt(today.minusDays(demo.daysAgo()).atTime(TRAINING_TIME));
        return result;
    }

    private static WodProposal proposal(Long athleteId, String name, String description, WodType type,
                                        ProposalStatus status, LocalDate date) {
        WodProposal proposal = new WodProposal();
        proposal.setUserId(athleteId);
        proposal.setName(name);
        proposal.setDescription(description);
        proposal.setType(type);
        proposal.setStatus(status);
        proposal.setCreatedAt(LocalDateTime.of(date, LocalTime.NOON));
        return proposal;
    }

    private record DemoWod(String name, String description, WodType type, int daysAgo, String result) {

        Wod toWod(LocalDate date, boolean approved) {
            Wod wod = new Wod();
            wod.setName(name);
            wod.setDescription(description);
            wod.setType(type);
            wod.setDate(date);
            wod.setApproved(approved);
            return wod;
        }
    }

    private record DemoBenchmarkResult(String benchmark, int daysAgo, String result) {
    }

    private record DemoRecord(ExerciseType exercise, int daysAgo, String weight) {
    }
}
