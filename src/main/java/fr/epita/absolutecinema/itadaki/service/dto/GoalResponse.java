package fr.epita.absolutecinema.itadaki.service.dto;

import fr.epita.absolutecinema.itadaki.domain.CalorieGoal;
import fr.epita.absolutecinema.itadaki.domain.GoalSource;
import fr.epita.absolutecinema.itadaki.domain.WeightPlan;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "The daily calorie goal used by the statistics")
public record GoalResponse(
        @Schema(example = "1925") int dailyCalories,
        @Schema(description = "DEFAULT until a goal is saved") GoalSource source,
        @Schema(description = "The chosen plan when the goal was calculated") WeightPlan plan,
        @Schema(description = "The last profile given to the calculator, if any") BodyProfileDto profile,
        Instant updatedAt) {

    public static GoalResponse from(CalorieGoal g) {
        return new GoalResponse(g.getDailyCalories(), g.getSource(), g.getPlan(),
                BodyProfileDto.from(g.getProfile()), g.getUpdatedAt());
    }

    public static GoalResponse defaultGoal(int dailyCalories) {
        return new GoalResponse(dailyCalories, GoalSource.DEFAULT, null, null, null);
    }
}
