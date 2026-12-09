package fr.epita.absolutecinema.itadaki.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Today's consumption and the trend of the last 7 days")
public record SummaryResponse(
        LocalDate today,
        double todayCalories,
        int todayMeals,
        double dailyCalorieGoal,
        @Schema(description = "Goal minus today's calories (negative when the goal is exceeded)")
        double remainingToday,
        @Schema(description = "Average calories per tracked day over the last 7 days (today included)")
        double averageCaloriesLast7Days,
        @Schema(description = "Days with at least one meal over the last 7 days")
        int trackedDaysLast7Days,
        int mealsLast7Days,
        @Schema(description = "Share of calories coming from each macronutrient over the last 7 days")
        MacroSplit macroSplitLast7Days) {

    /** Percentages of energy from carbohydrates, proteins and fats (sum to 100, or all 0). */
    public record MacroSplit(double carbsPct, double proteinPct, double fatPct) {
    }
}
