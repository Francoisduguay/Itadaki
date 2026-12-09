package fr.epita.absolutecinema.itadaki.service;

import fr.epita.absolutecinema.itadaki.domain.Meal;
import fr.epita.absolutecinema.itadaki.repository.MealRepository;
import fr.epita.absolutecinema.itadaki.web.dto.DailyStats;
import fr.epita.absolutecinema.itadaki.web.dto.DailyStatsResponse;
import fr.epita.absolutecinema.itadaki.web.dto.SummaryResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Consumption statistics. Totals use each meal's current values (the latest
 * AI analysis or manual correction). Days are computed in Java rather than in
 * SQL to stay independent of the database's date functions.
 */
@Service
@Transactional(readOnly = true)
public class StatsService {

    static final int MAX_RANGE_DAYS = 366;

    private final MealRepository meals;
    private final Clock clock;
    private final double dailyCalorieGoal;

    public StatsService(MealRepository meals, Clock clock,
                        @Value("${itadaki.daily-calorie-goal:2000}") double dailyCalorieGoal) {
        this.meals = meals;
        this.clock = clock;
        this.dailyCalorieGoal = dailyCalorieGoal;
    }

    /** Totals per day, every day of [from, to] included. Defaults to the last 14 days. */
    public DailyStatsResponse daily(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(13);
        if (start.isAfter(end)) {
            throw new InvalidDateRangeException("'from' must be before or equal to 'to'");
        }
        if (ChronoUnit.DAYS.between(start, end) >= MAX_RANGE_DAYS) {
            throw new InvalidDateRangeException("The range cannot exceed " + MAX_RANGE_DAYS + " days");
        }
        return new DailyStatsResponse(start, end, dailyCalorieGoal, totalsPerDay(start, end));
    }

    public SummaryResponse summary() {
        LocalDate today = LocalDate.now(clock);
        List<DailyStats> week = totalsPerDay(today.minusDays(6), today);
        DailyStats todayStats = week.getLast();

        List<DailyStats> tracked = week.stream().filter(d -> d.meals() > 0).toList();
        double average = tracked.stream().mapToDouble(DailyStats::calories).average().orElse(0);

        double carbsKcal = 4 * week.stream().mapToDouble(DailyStats::carbsG).sum();
        double proteinKcal = 4 * week.stream().mapToDouble(DailyStats::proteinG).sum();
        double fatKcal = 9 * week.stream().mapToDouble(DailyStats::fatG).sum();
        double macroKcal = carbsKcal + proteinKcal + fatKcal;
        SummaryResponse.MacroSplit split = macroKcal == 0
                ? new SummaryResponse.MacroSplit(0, 0, 0)
                : new SummaryResponse.MacroSplit(pct(carbsKcal, macroKcal), pct(proteinKcal, macroKcal),
                pct(fatKcal, macroKcal));

        return new SummaryResponse(today, todayStats.calories(), todayStats.meals(), dailyCalorieGoal,
                Math.round(dailyCalorieGoal - todayStats.calories()), Math.round(average), tracked.size(),
                week.stream().mapToInt(DailyStats::meals).sum(), split);
    }

    private List<DailyStats> totalsPerDay(LocalDate start, LocalDate end) {
        Map<LocalDate, List<Meal>> byDay = new TreeMap<>();
        meals.findByUploadedAtGreaterThanEqualAndUploadedAtLessThanOrderByUploadedAtAsc(
                        start.atStartOfDay(clock.getZone()).toInstant(),
                        end.plusDays(1).atStartOfDay(clock.getZone()).toInstant())
                .forEach(m -> byDay.computeIfAbsent(LocalDate.ofInstant(m.getUploadedAt(), clock.getZone()),
                        d -> new ArrayList<>()).add(m));

        List<DailyStats> days = new ArrayList<>();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            List<Meal> dayMeals = byDay.getOrDefault(day, List.of());
            days.add(new DailyStats(day,
                    Math.round(dayMeals.stream().mapToDouble(Meal::getCalories).sum()),
                    round1(dayMeals.stream().mapToDouble(Meal::getCarbsG).sum()),
                    round1(dayMeals.stream().mapToDouble(Meal::getProteinG).sum()),
                    round1(dayMeals.stream().mapToDouble(Meal::getFatG).sum()),
                    dayMeals.size()));
        }
        return days;
    }

    private static double pct(double part, double total) {
        return round1(100 * part / total);
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
