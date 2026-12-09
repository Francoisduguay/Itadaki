package fr.epita.absolutecinema.itadaki.ai;

/**
 * Consistency check between macros and calories, using the Atwater factors
 * (4 kcal/g for carbohydrates and proteins, 9 kcal/g for fats).
 *
 * <p>Small vision models often return calories that do not match their own
 * macros. Macros are easier to estimate from ingredient weights, so when the
 * two disagree too much the calories are recomputed from the macros.
 */
public final class NutritionMath {

    /** Maximum accepted relative gap between declared and computed calories. */
    public static final double TOLERANCE = 0.15;

    private NutritionMath() {
    }

    public static double atwaterCalories(double carbsG, double proteinG, double fatG) {
        return 4 * carbsG + 4 * proteinG + 9 * fatG;
    }

    /**
     * Returns the calories to keep.
     *
     * @param declaredCalories calories given by the model or the user, may be null
     */
    public static CalorieCheck reconcile(Double declaredCalories, double carbsG, double proteinG, double fatG) {
        double computed = atwaterCalories(carbsG, proteinG, fatG);
        if (computed <= 0) {
            double kept = declaredCalories == null ? 0 : Math.max(0, declaredCalories);
            return new CalorieCheck(Math.round(kept), false);
        }
        if (declaredCalories == null || declaredCalories <= 0
                || Math.abs(declaredCalories - computed) / computed > TOLERANCE) {
            return new CalorieCheck(Math.round(computed), true);
        }
        return new CalorieCheck(Math.round(declaredCalories), false);
    }

    /** Rounds grams to one decimal and clamps negative values to zero. */
    public static double grams(double value) {
        return Math.round(Math.max(0, value) * 10) / 10.0;
    }

    /**
     * @param calories kcal kept for the meal
     * @param adjusted true when they were recomputed from the macros
     */
    public record CalorieCheck(double calories, boolean adjusted) {
    }
}
