package fr.epita.absolutecinema.itadaki.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "An ingredient and its estimated weight")
public record IngredientDto(
        @Schema(example = "Mozzarella") @NotBlank @Size(max = 255) String name,
        @Schema(example = "80") @PositiveOrZero double grams) {
}
