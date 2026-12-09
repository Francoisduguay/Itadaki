package fr.epita.absolutecinema.itadaki.service.dto;

import fr.epita.absolutecinema.itadaki.domain.AnalysisSource;
import fr.epita.absolutecinema.itadaki.domain.Confidence;
import fr.epita.absolutecinema.itadaki.domain.MealAnalysis;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "One estimate of a meal: an AI analysis or a manual correction")
public record AnalysisResponse(
        Long id,
        @Schema(description = "1 for the first analysis, then 2, 3...") int attempt,
        AnalysisSource source,
        Instant createdAt,
        String dishName,
        List<IngredientDto> ingredients,
        double carbsG,
        double proteinG,
        double fatG,
        @Schema(description = "Calories kept for this analysis (kcal)") double calories,
        @Schema(description = "Calories announced by the model, before the consistency check") Double modelCalories,
        @Schema(description = "True when calories were recomputed from the macros (4/4/9 kcal per gram)") boolean caloriesAdjusted,
        Confidence confidence,
        String healthTip,
        @Schema(description = "Hint or correction given by the user before this analysis") String userHint) {

    public static AnalysisResponse from(MealAnalysis a) {
        return new AnalysisResponse(a.getId(), a.getAttempt(), a.getSource(), a.getCreatedAt(), a.getDishName(),
                a.getIngredients().stream().map(i -> new IngredientDto(i.getName(), i.getGrams())).toList(),
                a.getCarbsG(), a.getProteinG(), a.getFatG(), a.getCalories(), a.getModelCalories(),
                a.isCaloriesAdjusted(), a.getConfidence(), a.getHealthTip(), a.getUserHint());
    }
}
