package com.wodtracker.wods.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodResult;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.WodFilter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Runs against the Flyway schema on H2 in PostgreSQL mode (no Hibernate-generated DDL). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class WodRepositoryTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 21);

    @Autowired
    private WodRepository wodRepository;
    @Autowired
    private WodResultRepository resultRepository;
    @Autowired
    private TestEntityManager entityManager;

    private Wod fran;
    private Wod cindy;

    @BeforeEach
    void setUp() {
        resultRepository.deleteAll();
        wodRepository.deleteAll();
        fran = wodRepository.save(wod("Fran", WodType.FOR_TIME, DAY, true));
        cindy = wodRepository.save(wod("Cindy", WodType.AMRAP, DAY.minusDays(3), true));
        wodRepository.save(wod("Borrador", WodType.EMOM, DAY, false));
        wodRepository.save(wod("Futuro", WodType.FOR_TIME, DAY.plusDays(7), true));
    }

    @Test
    void filtersByDateRangeTypeAndApproval() {
        var sort = PageRequest.of(0, 10, Sort.by("date", "name"));

        assertThat(names(new WodFilter(DAY.minusDays(3), DAY, null), true, sort)).containsExactly("Cindy", "Fran");
        assertThat(names(new WodFilter(DAY.minusDays(3), DAY, null), false, sort))
                .containsExactly("Cindy", "Borrador", "Fran");
        assertThat(names(new WodFilter(null, null, WodType.FOR_TIME), true, sort)).containsExactly("Fran", "Futuro");
        assertThat(names(new WodFilter(DAY.plusDays(1), null, null), true, sort)).containsExactly("Futuro");
        assertThat(names(new WodFilter(null, null, null), true, sort)).hasSize(3);
    }

    @Test
    void todayOnlyReturnsApprovedWods() {
        assertThat(wodRepository.findByDateAndApprovedTrueOrderByIdAsc(DAY)).extracting(Wod::getName)
                .containsExactly("Fran");
    }

    @Test
    void deletingAWodCascadesToItsResults() {
        resultRepository.save(result(5L, fran, "04:05"));
        resultRepository.save(result(5L, cindy, "12+5"));
        entityManager.flush();
        entityManager.clear();

        wodRepository.deleteById(fran.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(resultRepository.findAll()).extracting(r -> r.getWod().getId()).containsExactly(cindy.getId());
        assertThat(resultRepository.existsByWodId(fran.getId())).isFalse();
    }

    @Test
    void resultQueriesPerUser() {
        resultRepository.save(result(5L, fran, "04:05"));
        resultRepository.save(result(5L, cindy, "12+5"));
        resultRepository.save(result(6L, fran, "03:30"));

        assertThat(resultRepository.existsByUserIdAndWodId(5L, fran.getId())).isTrue();
        assertThat(resultRepository.findByUserIdAndWodIdIn(5L, List.of(fran.getId()))).hasSize(1);
        var history = resultRepository.findByUserId(5L, PageRequest.of(0, 10, Sort.by("wod.date")));
        assertThat(history.getContent()).extracting(r -> r.getWod().getName()).containsExactly("Cindy", "Fran");

        assertThat(resultRepository.deleteByUserId(5L)).isEqualTo(2);
        assertThat(resultRepository.findAll()).extracting(WodResult::getUserId).containsExactly(6L);
    }

    private List<String> names(WodFilter filter, boolean approvedOnly, PageRequest page) {
        return wodRepository.findAll(WodSpecifications.matching(filter, approvedOnly), page).map(Wod::getName)
                .getContent();
    }

    private static Wod wod(String name, WodType type, LocalDate date, boolean approved) {
        Wod wod = new Wod();
        wod.setName(name);
        wod.setDescription("Descripción de " + name);
        wod.setType(type);
        wod.setDate(date);
        wod.setApproved(approved);
        return wod;
    }

    private static WodResult result(Long userId, Wod wod, String value) {
        WodResult result = new WodResult();
        result.setUserId(userId);
        result.setWod(wod);
        result.setResult(value);
        result.setCreatedAt(LocalDateTime.of(2026, 3, 21, 10, 0));
        return result;
    }
}
