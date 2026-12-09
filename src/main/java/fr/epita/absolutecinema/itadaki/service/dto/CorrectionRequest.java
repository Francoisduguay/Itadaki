package fr.epita.absolutecinema.itadaki.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Manual correction of a meal's estimate")
public record CorrectionRequest(
        @Schema(example = "Pizza margherita") @NotBlank @Size(max = 255) String dishName,
        @Schema(description = "Leave empty to keep the ingredients of the latest analysis")
        List<@Valid IngredientDto> ingredients,
        @Schema(example = "90") @PositiveOrZero double carbsG,
        @Schema(example = "30") @PositiveOrZero double proteinG,
        @Schema(example = "25") @PositiveOrZero double fatG,
        @Schema(description = "Leave empty to compute them from the macros", example = "705")
        @PositiveOrZero Double calories,
        @Schema(example = "J'ai mangé la moitié") @Size(max = 1000) String note) {
}
