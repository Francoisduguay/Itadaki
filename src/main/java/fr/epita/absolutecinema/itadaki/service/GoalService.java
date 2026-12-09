package fr.epita.absolutecinema.itadaki.service;

import fr.epita.absolutecinema.itadaki.domain.BodyProfile;
import fr.epita.absolutecinema.itadaki.domain.CalorieGoal;
import fr.epita.absolutecinema.itadaki.domain.WeightPlan;
import fr.epita.absolutecinema.itadaki.repository.CalorieGoalRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

/**
 * The daily calorie goal: entered by hand, or calculated from the user's
 * profile and a weight plan. Until one is saved, the
 * {@code itadaki.daily-calorie-goal} property is used.
 */
@Service
@Transactional(readOnly = true)
public class GoalService {

    private final CalorieGoalRepository goals;
    private final Clock clock;
    private final int defaultDailyCalories;

    public GoalService(CalorieGoalRepository goals, Clock clock,
                       @Value("${itadaki.daily-calorie-goal:2000}") int defaultDailyCalories) {
        this.goals = goals;
        this.clock = clock;
        this.defaultDailyCalories = defaultDailyCalories;
    }

    /** The saved goal, empty while the default one is in use. */
    public Optional<CalorieGoal> saved() {
        return goals.findById(CalorieGoal.SINGLE_ID);
    }

    public int defaultDailyCalories() {
        return defaultDailyCalories;
    }

    /** The goal used by the statistics. */
    public int dailyCalories() {
        return saved().map(CalorieGoal::getDailyCalories).orElse(defaultDailyCalories);
    }

    @Transactional
    public CalorieGoal setManual(int dailyCalories) {
        CalorieGoal goal = saved().orElseGet(CalorieGoal::empty);
        goal.setManual(dailyCalories, clock.instant());
        return goals.save(goal);
    }

    /** Saves the goal of the chosen plan; the calories are computed here, never taken from the client. */
    @Transactional
    public CalorieGoal setCalculated(BodyProfile profile, WeightPlan plan) {
        int calories = CalorieCalculator.caloriesFor(profile, plan);
        CalorieGoal goal = saved().orElseGet(CalorieGoal::empty);
        goal.setCalculated(calories, profile, plan, clock.instant());
        return goals.save(goal);
    }
}
