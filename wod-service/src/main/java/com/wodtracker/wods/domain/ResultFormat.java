package com.wodtracker.wods.domain;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Canonical text format of a result, so that it can be stored as text and still be plotted and compared.
 *
 * <table>
 *   <caption>Formats</caption>
 *   <tr><th>Kind</th><th>Format</th><th>Examples</th><th>Score</th></tr>
 *   <tr><td>{@link ScoreKind#TIME}</td><td>{@code mm:ss}</td><td>{@code 05:30}, {@code 125:07}</td>
 *       <td>seconds (less is better)</td></tr>
 *   <tr><td>{@link ScoreKind#ROUNDS_AND_REPS}</td><td>{@code R+r}</td><td>{@code 12+5}, {@code 8+0}</td>
 *       <td>{@code R * 1000 + r} (more is better)</td></tr>
 *   <tr><td>{@link ScoreKind#ROUNDS}</td><td>{@code R}</td><td>{@code 10}</td><td>rounds (more is better)</td></tr>
 * </table>
 *
 * <p>Limits: up to 4 digits for minutes and rounds, up to 999 extra reps (so that {@code R * 1000 + r} keeps the
 * order of results) and loads from 0.01 to 999.99 kg with up to 2 decimals.
 *
 * <p>Any result may end with the load used, {@code " @ Nkg"} (e.g. {@code 05:30 @ 43kg}, {@code 12+5 @ 42.5kg}).
 * Parsing is lenient with spaces, one-digit minutes, upper-case {@code KG} and decimal commas, and always returns
 * the canonical text. The frontend mirrors these rules in {@code src/utils/resultFormat.js}.
 */
public final class ResultFormat {

    private static final Pattern WITH_WEIGHT =
            Pattern.compile("^(.*?)\\s*@\\s*(\\d{1,3}(?:[.,]\\d{1,2})?)\\s*kg$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME = Pattern.compile("^(\\d{1,4}):([0-5]\\d)$");
    private static final Pattern ROUNDS_AND_REPS = Pattern.compile("^(\\d{1,4})\\s*\\+\\s*(\\d{1,3})$");
    private static final Pattern ROUNDS = Pattern.compile("^(\\d{1,4})$");

    private ResultFormat() {
    }

    /**
     * Parses and normalizes a result.
     *
     * @throws InvalidResultException with a message for the athlete if the text is not valid for {@code kind}
     */
    public static ParsedResult parse(ScoreKind kind, String text) {
        if (text == null || text.isBlank()) {
            throw new InvalidResultException("El resultado es obligatorio");
        }
        String value = text.trim();
        BigDecimal weight = null;
        if (value.contains("@")) {
            Matcher matcher = WITH_WEIGHT.matcher(value);
            if (!matcher.matches()) {
                throw new InvalidResultException(
                        "El peso debe indicarse al final con el formato ' @ Nkg' (p. ej. 05:30 @ 43kg)");
            }
            value = matcher.group(1);
            weight = parseWeight(matcher.group(2));
        }
        ParsedResult score = switch (kind) {
            case TIME -> parseTime(value);
            case ROUNDS_AND_REPS -> parseRoundsAndReps(value);
            case ROUNDS -> parseRounds(value);
        };
        if (score.score() <= 0) {
            throw new InvalidResultException("El resultado debe ser mayor que cero");
        }
        return weight == null ? score
                : new ParsedResult(score.text() + " @ " + weight.toPlainString() + "kg", score.score(), weight);
    }

    private static ParsedResult parseTime(String value) {
        Matcher matcher = TIME.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidResultException(
                    "El resultado de un For Time debe ser un tiempo mm:ss (p. ej. 05:30), con peso opcional ' @ 43kg'");
        }
        int minutes = Integer.parseInt(matcher.group(1));
        int seconds = Integer.parseInt(matcher.group(2));
        return new ParsedResult("%02d:%02d".formatted(minutes, seconds), minutes * 60L + seconds, null);
    }

    private static ParsedResult parseRoundsAndReps(String value) {
        Matcher matcher = ROUNDS_AND_REPS.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidResultException("El resultado de un AMRAP debe tener el formato rondas+repeticiones "
                    + "(p. ej. 12+5), con peso opcional ' @ 43kg'");
        }
        int rounds = Integer.parseInt(matcher.group(1));
        int reps = Integer.parseInt(matcher.group(2));
        return new ParsedResult(rounds + "+" + reps, rounds * 1000L + reps, null);
    }

    private static ParsedResult parseRounds(String value) {
        Matcher matcher = ROUNDS.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidResultException("El resultado de un EMOM debe ser el número de rondas completadas "
                    + "(p. ej. 10), con peso opcional ' @ 43kg'");
        }
        int rounds = Integer.parseInt(matcher.group(1));
        return new ParsedResult(String.valueOf(rounds), rounds, null);
    }

    private static BigDecimal parseWeight(String text) {
        BigDecimal weight = new BigDecimal(text.replace(',', '.'));
        if (weight.signum() <= 0) {
            throw new InvalidResultException("El peso utilizado debe ser mayor que 0 kg");
        }
        BigDecimal normalized = weight.stripTrailingZeros();
        return normalized.scale() < 0 ? normalized.setScale(0) : normalized;
    }

    /**
     * @param text   canonical text, as stored in the database
     * @param score  numeric value used for charts and comparisons (see {@link ScoreKind})
     * @param weight load used in kg, or {@code null}
     */
    public record ParsedResult(String text, long score, BigDecimal weight) {
    }
}
