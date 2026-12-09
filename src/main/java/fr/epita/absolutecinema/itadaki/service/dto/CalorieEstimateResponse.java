package fr.epita.absolutecinema.itadaki.service.dto;

import fr.epita.absolutecinema.itadaki.domain.WeightPlan;
import fr.epita.absolutecinema.itadaki.service.CalorieCalculator;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Daily calorie needs for a profile, and the goals that can be chosen")
public record CalorieEstimateResponse(
        @Schema(description = "Basal metabolic rate (kcal per day)", example = "1655") int bmr,
        @Schema(description = "Calories that keep the weight stable", example = "2425") int maintenanceCalories,
        @Schema(description = "Recommended minimum intake: 1,500 kcal for men, 1,200 kcal for women")
        int minimumCalories,
        @Schema(description = "True when even a mild weight loss would go below the minimum: "
                + "no weight loss plan is offered, see a doctor first")
        boolean lowMaintenance,
        @Schema(description = "Maintenance first, then the weight loss plans (if offered), then the gain plans")
        List<PlanOption> options) {

    public record PlanOption(
            WeightPlan plan,
            @Schema(description = "Expected weight change per week, negative for a loss", example = "-0.5")
            double kgPerWeek,
            @Schema(example = "1925") int calories,
            @Schema(example = "79") int percentOfMaintenance,
            @Schema(description = "True when the plan goes below the recommended minimum") boolean belowMinimum) {
    }

    public static CalorieEstimateResponse from(CalorieCalculator.Estimate e) {
        return new CalorieEstimateResponse(e.bmr(), e.maintenance(), e.minimum(), e.lowMaintenance(),
                e.options().stream()
                        .map(o -> new PlanOption(o.plan(), o.plan().kgPerWeek(), o.calories(),
                                o.percentOfMaintenance(), o.belowMinimum()))
                        .toList());
    }
}
