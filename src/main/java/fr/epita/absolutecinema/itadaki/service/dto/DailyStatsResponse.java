package fr.epita.absolutecinema.itadaki.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Consumption day by day over a date range")
public record DailyStatsResponse(
        LocalDate from,
        LocalDate to,
        @Schema(description = "Daily calorie goal (kcal)") double dailyCalorieGoal,
        List<DailyStats> days) {
}
