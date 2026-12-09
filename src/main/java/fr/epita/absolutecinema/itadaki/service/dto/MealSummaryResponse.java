package fr.epita.absolutecinema.itadaki.service.dto;

import fr.epita.absolutecinema.itadaki.domain.Meal;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "A meal in the history, with its current nutrition values")
public record MealSummaryResponse(
        Long id,
        Instant uploadedAt,
        String dishName,
        double calories,
        double carbsG,
        double proteinG,
        double fatG,
        @Schema(description = "True when the current values come from a manual correction") boolean correctedByUser,
        @Schema(description = "Number of analyses / corrections made on this photo") int analysisCount,
        @Schema(example = "/api/meals/1/image") String imageUrl) {

    public static MealSummaryResponse from(Meal m) {
        return new MealSummaryResponse(m.getId(), m.getUploadedAt(), m.getDishName(), m.getCalories(),
                m.getCarbsG(), m.getProteinG(), m.getFatG(), m.isCorrectedByUser(), m.getAnalysisCount(),
                "/api/meals/" + m.getId() + "/image");
    }
}
