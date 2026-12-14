package com.wodtracker.wods.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.wodtracker.wods.domain.ResultFormat.ParsedResult;
import java.math.BigDecimal;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ResultFormatTest {

    @Nested
    class Time {

        @ParameterizedTest(name = "{0} -> {1} ({2} s)")
        @CsvSource({
                "05:30, 05:30, 330",
                "42:07, 42:07, 2527",
                "5:30, 05:30, 330",
                "00:01, 00:01, 1",
                "125:00, 125:00, 7500",
                "9999:59, 9999:59, 599999",
                "' 03:15 ', 03:15, 195"})
        void parsesAndNormalizes(String input, String canonical, long seconds) {
            ParsedResult parsed = ResultFormat.parse(ScoreKind.TIME, input);

            assertThat(parsed.text()).isEqualTo(canonical);
            assertThat(parsed.score()).isEqualTo(seconds);
            assertThat(parsed.weight()).isNull();
        }

        @ParameterizedTest
        @ValueSource(strings = {"5", "05:60", "05:3", "05:300", "-05:30", "05.30", "5m30s", "12+5", "aa:bb",
                "10000:00", ":30", "05:30:00"})
        void rejectsInvalidTimes(String input) {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.TIME, input))
                    .isInstanceOf(InvalidResultException.class)
                    .hasMessageContaining("mm:ss");
        }

        @Test
        void rejectsZeroTime() {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.TIME, "00:00"))
                    .isInstanceOf(InvalidResultException.class)
                    .hasMessage("El resultado debe ser mayor que cero");
        }
    }

    @Nested
    class RoundsAndReps {

        @ParameterizedTest(name = "{0} -> {1} ({2})")
        @CsvSource({
                "12+5, 12+5, 12005",
                "8+0, 8+0, 8000",
                "0+15, 0+15, 15",
                "' 12 + 5 ', 12+5, 12005",
                "007+03, 7+3, 7003",
                "20+999, 20+999, 20999"})
        void parsesAndNormalizes(String input, String canonical, long score) {
            ParsedResult parsed = ResultFormat.parse(ScoreKind.ROUNDS_AND_REPS, input);

            assertThat(parsed.text()).isEqualTo(canonical);
            assertThat(parsed.score()).isEqualTo(score);
        }

        @Test
        void moreRoundsAlwaysScoreHigherThanMoreReps() {
            long elevenRoundsMaxReps = ResultFormat.parse(ScoreKind.ROUNDS_AND_REPS, "11+999").score();
            long twelveRounds = ResultFormat.parse(ScoreKind.ROUNDS_AND_REPS, "12+0").score();

            assertThat(ScoreKind.ROUNDS_AND_REPS.isBetter(twelveRounds, elevenRoundsMaxReps)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"12", "12+", "+5", "12+1000", "12-5", "12+5+1", "05:30", "doce+5"})
        void rejectsInvalidValues(String input) {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.ROUNDS_AND_REPS, input))
                    .isInstanceOf(InvalidResultException.class)
                    .hasMessageContaining("rondas+repeticiones");
        }

        @Test
        void rejectsZeroResult() {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.ROUNDS_AND_REPS, "0+0"))
                    .isInstanceOf(InvalidResultException.class);
        }
    }

    @Nested
    class Rounds {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({"10, 10", "1, 1", "010, 10", "' 30 ', 30"})
        void parsesAndNormalizes(String input, String canonical) {
            ParsedResult parsed = ResultFormat.parse(ScoreKind.ROUNDS, input);

            assertThat(parsed.text()).isEqualTo(canonical);
            assertThat(parsed.score()).isEqualTo(Long.parseLong(canonical));
        }

        @ParameterizedTest
        @ValueSource(strings = {"10+2", "05:30", "diez", "-3", "1.5", "10000"})
        void rejectsInvalidValues(String input) {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.ROUNDS, input))
                    .isInstanceOf(InvalidResultException.class)
                    .hasMessageContaining("rondas completadas");
        }

        @Test
        void rejectsZeroRounds() {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.ROUNDS, "0"))
                    .isInstanceOf(InvalidResultException.class);
        }
    }

    @Nested
    class Weight {

        @ParameterizedTest(name = "{0}: {1} -> {2}")
        @CsvSource({
                "TIME, 05:30 @ 43kg, 05:30 @ 43kg, 43",
                "TIME, 5:30@43KG, 05:30 @ 43kg, 43",
                "ROUNDS_AND_REPS, 12+5 @ 42.5kg, 12+5 @ 42.5kg, 42.5",
                "ROUNDS_AND_REPS, '12+5 @ 42,50 kg', 12+5 @ 42.5kg, 42.5",
                "ROUNDS, 10 @ 40kg, 10 @ 40kg, 40",
                "ROUNDS, 10 @ 40.00kg, 10 @ 40kg, 40",
                "ROUNDS, 10 @ 0.5kg, 10 @ 0.5kg, 0.5",
                "ROUNDS, 10 @ 999.99kg, 10 @ 999.99kg, 999.99"})
        void parsesOptionalLoad(ScoreKind kind, String input, String canonical, String weight) {
            ParsedResult parsed = ResultFormat.parse(kind, input);

            assertThat(parsed.text()).isEqualTo(canonical);
            assertThat(parsed.weight()).isEqualByComparingTo(new BigDecimal(weight));
        }

        @ParameterizedTest
        @ValueSource(strings = {"05:30 @", "05:30 @ kg", "05:30 @ 43", "05:30 @ 43lb", "05:30 @ 1000kg",
                "05:30 @ 43.555kg", "05:30 @ -4kg", "@ 43kg 05:30"})
        void rejectsMalformedLoad(String input) {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.TIME, input))
                    .isInstanceOf(InvalidResultException.class);
        }

        @Test
        void rejectsZeroLoad() {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.TIME, "05:30 @ 0kg"))
                    .isInstanceOf(InvalidResultException.class)
                    .hasMessageContaining("mayor que 0 kg");
        }

        @Test
        void loadWithoutResultIsInvalid() {
            assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.TIME, "@ 43kg"))
                    .isInstanceOf(InvalidResultException.class)
                    .hasMessageContaining("mm:ss");
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void resultIsRequired(String input) {
        assertThatThrownBy(() -> ResultFormat.parse(ScoreKind.TIME, input))
                .isInstanceOf(InvalidResultException.class)
                .hasMessage("El resultado es obligatorio");
    }

    @Test
    void scoreKindsKnowWhichDirectionIsBetter() {
        assertThat(ScoreKind.TIME.isBetter(300, 330)).isTrue();
        assertThat(ScoreKind.TIME.isBetter(330, 300)).isFalse();
        assertThat(ScoreKind.ROUNDS.isBetter(11, 10)).isTrue();
        assertThat(ScoreKind.ROUNDS.isBetter(10, 10)).isFalse();
        assertThat(WodType.FOR_TIME.scoreKind()).isEqualTo(ScoreKind.TIME);
        assertThat(WodType.AMRAP.scoreKind()).isEqualTo(ScoreKind.ROUNDS_AND_REPS);
        assertThat(WodType.EMOM.scoreKind()).isEqualTo(ScoreKind.ROUNDS);
    }
}
