package com.wodtracker.wods.domain;

public enum WodType {
    FOR_TIME(ScoreKind.TIME),
    AMRAP(ScoreKind.ROUNDS_AND_REPS),
    EMOM(ScoreKind.ROUNDS);

    private final ScoreKind scoreKind;

    WodType(ScoreKind scoreKind) {
        this.scoreKind = scoreKind;
    }

    public ScoreKind scoreKind() {
        return scoreKind;
    }
}
