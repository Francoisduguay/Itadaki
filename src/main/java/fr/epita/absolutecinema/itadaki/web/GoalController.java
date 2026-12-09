package fr.epita.absolutecinema.itadaki.web;

import fr.epita.absolutecinema.itadaki.service.CalorieCalculator;
import fr.epita.absolutecinema.itadaki.service.GoalService;
import fr.epita.absolutecinema.itadaki.service.dto.BodyProfileDto;
import fr.epita.absolutecinema.itadaki.service.dto.CalorieEstimateResponse;
import fr.epita.absolutecinema.itadaki.service.dto.GoalResponse;
import fr.epita.absolutecinema.itadaki.service.dto.ManualGoalRequest;
import fr.epita.absolutecinema.itadaki.service.dto.PlanGoalRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/goal")
@Tag(name = "Calorie goal", description = "Daily calorie goal, entered by hand or calculated from a profile")
public class GoalController {

    private final GoalService goalService;

    public GoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @GetMapping
    @Operation(summary = "Current daily calorie goal",
            description = "Until a goal is saved, the itadaki.daily-calorie-goal property is used (source DEFAULT).")
    public GoalResponse get() {
        return goalService.saved().map(GoalResponse::from)
                .orElseGet(() -> GoalResponse.defaultGoal(goalService.defaultDailyCalories()));
    }

    @PutMapping
    @Operation(summary = "Set the goal by hand")
    @ApiResponse(responseCode = "400", description = "Missing value, or outside 500-10,000 kcal",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public GoalResponse setManual(@Valid @RequestBody ManualGoalRequest request) {
        return GoalResponse.from(goalService.setManual(request.dailyCalories()));
    }

    @PostMapping("/estimate")
    @Operation(summary = "Calculate the daily calorie needs of a profile",
            description = "BMR from the Mifflin-St Jeor equation times the activity factor gives "
                    + "the maintenance calories; each plan then adds or removes 250, 500 or 1,000 kcal per day, "
                    + "as on calculator.net. Nothing is saved.")
    @ApiResponse(responseCode = "400", description = "Invalid profile",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CalorieEstimateResponse estimate(@Valid @RequestBody BodyProfileDto profile) {
        return CalorieEstimateResponse.from(CalorieCalculator.estimate(profile.toProfile()));
    }

    @PutMapping("/plan")
    @Operation(summary = "Choose a plan as the goal",
            description = "Saves the profile and the plan; the daily calories are computed by the server.")
    @ApiResponse(responseCode = "400", description = "Invalid profile, or a weight loss plan the profile does not allow",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public GoalResponse setPlan(@Valid @RequestBody PlanGoalRequest request) {
        return GoalResponse.from(goalService.setCalculated(request.profile().toProfile(), request.plan()));
    }
}
