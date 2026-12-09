package fr.epita.absolutecinema.itadaki.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "A daily calorie goal entered by hand")
public record ManualGoalRequest(
        @Schema(example = "1800") @NotNull @Min(500) @Max(10000) Integer dailyCalories) {
}
