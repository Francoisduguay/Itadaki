package fr.epita.absolutecinema.itadaki.service.dto;

import fr.epita.absolutecinema.itadaki.domain.WeightPlan;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@Schema(description = "A profile and the chosen plan; the server computes the calories")
public record PlanGoalRequest(
        @NotNull @Valid BodyProfileDto profile,
        @Schema(example = "LOSS") @NotNull WeightPlan plan) {
}
