package fr.epita.absolutecinema.itadaki.service;

import fr.epita.absolutecinema.itadaki.domain.BodyProfile;
import fr.epita.absolutecinema.itadaki.domain.Sex;
import fr.epita.absolutecinema.itadaki.domain.WeightPlan;

import java.util.Arrays;
import java.util.List;

/**
 * Daily calorie needs, computed like the calorie calculator of calculator.net:
 * <ol>
 *   <li>the basal metabolic rate (BMR) comes from the Mifflin-St Jeor equation, the calculator's default;</li>
 *   <li>the maintenance calories are the BMR times the activity factor;</li>
 *   <li>each {@link WeightPlan} adds or removes a fixed number of calories per day.</li>
 * </ol>
 * Below the recommended minimum (1,500 kcal for men, 1,200 kcal for women) a
 * plan is flagged. When even the mild weight loss would go below it, no loss
 * plan is offered at all.
 */
public final class CalorieCalculator {

    public static final int MINIMUM_MEN = 1500;
    public static final int MINIMUM_WOMEN = 1200;

    private CalorieCalculator() {
    }

    /** Mifflin-St Jeor: 10 W + 6.25 H - 5 A, plus 5 for men or minus 161 for women (kcal per day). */
    public static double bmr(BodyProfile p) {
        return 10 * p.weightKg() + 6.25 * p.heightCm() - 5 * p.age() + (p.sex() == Sex.MALE ? 5 : -161);
    }

    public static int minimumCalories(Sex sex) {
        return sex == Sex.MALE ? MINIMUM_MEN : MINIMUM_WOMEN;
    }

    public static Estimate estimate(BodyProfile profile) {
        double bmr = bmr(profile);
        int maintenance = (int) Math.round(bmr * profile.activity().factor());
        int minimum = minimumCalories(profile.sex());
        boolean lowMaintenance = maintenance + WeightPlan.MILD_LOSS.dailyOffset() < minimum;
        List<Option> options = Arrays.stream(WeightPlan.values())
                .filter(plan -> !(lowMaintenance && plan.isLoss()))
                .map(plan -> {
                    int calories = maintenance + plan.dailyOffset();
                    return new Option(plan, calories, (int) Math.round(100.0 * calories / maintenance),
                            calories < minimum);
                })
                .toList();
        return new Estimate((int) Math.round(bmr), maintenance, minimum, lowMaintenance, options);
    }

    /** The daily calories of a plan, refused when the plan is not offered for this profile. */
    public static int caloriesFor(BodyProfile profile, WeightPlan plan) {
        return estimate(profile).options().stream()
                .filter(o -> o.plan() == plan)
                .findFirst()
                .orElseThrow(() -> new InvalidProfileException(
                        "Maintenance calories are too low for a weight loss plan: see a doctor first"))
                .calories();
    }

    /**
     * @param bmr            basal metabolic rate, kcal per day
     * @param maintenance    calories that keep the weight stable
     * @param minimum        recommended minimum intake for this sex
     * @param lowMaintenance true when no weight loss plan is offered
     * @param options        the plans offered, maintenance first
     */
    public record Estimate(int bmr, int maintenance, int minimum, boolean lowMaintenance, List<Option> options) {
    }

    /**
     * @param percentOfMaintenance calories as a share of the maintenance calories
     * @param belowMinimum         true when the plan goes below the recommended minimum
     */
    public record Option(WeightPlan plan, int calories, int percentOfMaintenance, boolean belowMinimum) {
    }
}
