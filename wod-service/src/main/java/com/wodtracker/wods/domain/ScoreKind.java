package com.wodtracker.wods.domain;

/** How a result is scored, shared by {@link WodType} and the benchmark types. */
public enum ScoreKind {

    /** {@code mm:ss}; the score is the time in seconds and less is better. */
    TIME(true),
    /** {@code R+r}; the score is {@code rounds * 1000 + reps} and more is better. */
    ROUNDS_AND_REPS(false),
    /** {@code R}; the score is the number of rounds and more is better. */
    ROUNDS(false);

    private final boolean lowerIsBetter;

    ScoreKind(boolean lowerIsBetter) {
        this.lowerIsBetter = lowerIsBetter;
    }

    public boolean lowerIsBetter() {
        return lowerIsBetter;
    }

    /** Whether {@code candidate} beats {@code reference}. */
    public boolean isBetter(long candidate, long reference) {
        return lowerIsBetter ? candidate < reference : candidate > reference;
    }
}
