package fr.epita.absolutecinema.itadaki.domain;

/**
 * The goals offered once the maintenance calories are known. As on
 * calculator.net, each rate is a fixed daily offset from the maintenance calories.
 */
public enum WeightPlan {
    MAINTAIN(0, 0),
    MILD_LOSS(-0.25, -250),
    LOSS(-0.5, -500),
    EXTREME_LOSS(-1, -1000),
    MILD_GAIN(0.25, 250),
    GAIN(0.5, 500),
    FAST_GAIN(1, 1000);

    private final double kgPerWeek;
    private final int dailyOffset;

    WeightPlan(double kgPerWeek, int dailyOffset) {
        this.kgPerWeek = kgPerWeek;
        this.dailyOffset = dailyOffset;
    }

    /** Expected weight change per week, negative for a loss. */
    public double kgPerWeek() {
        return kgPerWeek;
    }

    /** Calories added to (or removed from) the maintenance calories each day. */
    public int dailyOffset() {
        return dailyOffset;
    }

    public boolean isLoss() {
        return dailyOffset < 0;
    }
}
