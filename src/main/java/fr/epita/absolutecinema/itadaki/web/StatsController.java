package fr.epita.absolutecinema.itadaki.web;

import fr.epita.absolutecinema.itadaki.service.StatsService;
import fr.epita.absolutecinema.itadaki.service.dto.DailyStatsResponse;
import fr.epita.absolutecinema.itadaki.service.dto.SummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/stats")
@Tag(name = "Statistics", description = "Evolution of the consumption")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/daily")
    @Operation(summary = "Calories and macros day by day",
            description = "Every day of the range is returned, with zeros when nothing was eaten. "
                    + "Defaults to the last 14 days; at most 366 days.")
    public DailyStatsResponse daily(
            @Parameter(description = "First day (yyyy-MM-dd), default: 13 days before 'to'")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Last day (yyyy-MM-dd), default: today")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statsService.daily(from, to);
    }

    @GetMapping("/summary")
    @Operation(summary = "Today's total compared with the goal, and the last 7 days")
    public SummaryResponse summary() {
        return statsService.summary();
    }
}
