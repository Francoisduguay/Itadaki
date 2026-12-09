package fr.epita.absolutecinema.itadaki.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Totals of one day (days without meals are included with zeros)")
public record DailyStats(
        LocalDate date,
        double calories,
        double carbsG,
        double proteinG,
        double fatG,
        int meals) {
}
