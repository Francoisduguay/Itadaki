package fr.epita.absolutecinema.itadaki.domain;

/**
 * Activity factor applied to the basal metabolic rate (the same levels and
 * factors as the calorie calculator of calculator.net).
 *
 * <p>Exercise: 15-30 min of elevated heart rate activity. Intense exercise:
 * 45-120 min. Very intense exercise: 2 h or more.
 */
public enum ActivityLevel {
    /** Little or no exercise. */
    SEDENTARY(1.2),
    /** Exercise 1-3 times a week. */
    LIGHT(1.375),
    /** Exercise 4-5 times a week. */
    MODERATE(1.465),
    /** Daily exercise, or intense exercise 3-4 times a week. */
    ACTIVE(1.55),
    /** Intense exercise 6-7 times a week. */
    VERY_ACTIVE(1.725),
    /** Very intense exercise daily, or a physical job. */
    EXTRA_ACTIVE(1.9);

    private final double factor;

    ActivityLevel(double factor) {
        this.factor = factor;
    }

    public double factor() {
        return factor;
    }
}
