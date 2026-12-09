package fr.epita.absolutecinema.itadaki.service.dto;

import fr.epita.absolutecinema.itadaki.domain.Meal;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "A meal with its current values and the full history of its analyses")
public record MealDetailResponse(
        Long id,
        Instant uploadedAt,
        String originalFilename,
        String dishName,
        double calories,
        double carbsG,
        double proteinG,
        double fatG,
        boolean correctedByUser,
        String imageUrl,
        @Schema(description = "The latest analysis (the one the current values come from)") AnalysisResponse current,
        @Schema(description = "All analyses, oldest first") List<AnalysisResponse> analyses) {

    public static MealDetailResponse from(Meal m) {
        List<AnalysisResponse> analyses = m.getAnalyses().stream().map(AnalysisResponse::from).toList();
        return new MealDetailResponse(m.getId(), m.getUploadedAt(), m.getOriginalFilename(), m.getDishName(),
                m.getCalories(), m.getCarbsG(), m.getProteinG(), m.getFatG(), m.isCorrectedByUser(),
                "/api/meals/" + m.getId() + "/image", analyses.getLast(), analyses);
    }
}
