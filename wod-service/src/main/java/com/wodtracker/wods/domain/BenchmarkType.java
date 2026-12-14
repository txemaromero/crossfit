package com.wodtracker.wods.domain;

public enum BenchmarkType {
    FOR_TIME(ScoreKind.TIME),
    AMRAP(ScoreKind.ROUNDS_AND_REPS),
    EMOM(ScoreKind.ROUNDS);

    private final ScoreKind scoreKind;

    BenchmarkType(ScoreKind scoreKind) {
        this.scoreKind = scoreKind;
    }

    public ScoreKind scoreKind() {
        return scoreKind;
    }
}
