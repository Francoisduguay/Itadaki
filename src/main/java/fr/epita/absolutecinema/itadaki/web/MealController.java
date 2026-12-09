package fr.epita.absolutecinema.itadaki.web;

import fr.epita.absolutecinema.itadaki.service.MealService;
import fr.epita.absolutecinema.itadaki.service.dto.CorrectionRequest;
import fr.epita.absolutecinema.itadaki.service.dto.MealDetailResponse;
import fr.epita.absolutecinema.itadaki.service.dto.MealSummaryResponse;
import fr.epita.absolutecinema.itadaki.service.dto.PageResponse;
import fr.epita.absolutecinema.itadaki.service.dto.ReanalyzeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.Duration;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/meals")
@Tag(name = "Meals", description = "Photo upload, AI analysis, corrections and history")
public class MealController {

    private final MealService mealService;

    public MealController(MealService mealService) {
        this.mealService = mealService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a plate photo and analyse it",
            description = "The multimodal model names the dish, lists the ingredients and estimates carbs, "
                    + "proteins, fats and calories. Can take up to a minute when the model runs on CPU.")
    @ApiResponse(responseCode = "201", description = "Meal analysed and saved")
    @ApiResponse(responseCode = "400", description = "Missing or unsupported file",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "No food on the photo",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "The AI model failed",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<MealDetailResponse> upload(
            @Parameter(description = "Photo of the plate (JPEG, PNG or WebP, max 10 MB)")
            @RequestPart("image") MultipartFile image,
            @Parameter(description = "Optional information to help the AI, e.g. \"vegetarian lasagna, half portion\"")
            @RequestParam(value = "hint", required = false) String hint) {
        MealDetailResponse meal = mealService.analyzeNewMeal(image, hint);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").build(meal.id()))
                .body(meal);
    }

    @GetMapping
    @Operation(summary = "History of the meals, newest first",
            description = "Optionally filtered on a date range (inclusive, yyyy-MM-dd).")
    public PageResponse<MealSummaryResponse> history(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return mealService.history(from, to, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "A meal with all its analyses and corrections")
    @ApiResponse(responseCode = "404", description = "Unknown meal",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public MealDetailResponse get(@PathVariable Long id) {
        return mealService.get(id);
    }

    @GetMapping("/{id}/image")
    @Operation(summary = "The uploaded photo")
    @ApiResponse(responseCode = "200", content = {
            @Content(mediaType = "image/jpeg"), @Content(mediaType = "image/png"), @Content(mediaType = "image/webp")})
    public ResponseEntity<byte[]> image(@PathVariable Long id) {
        MealService.ImageData image = mealService.image(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePrivate())
                .body(image.data());
    }

    @PostMapping("/{id}/reanalyze")
    @Operation(summary = "Tell the AI it was wrong and get a second analysis",
            description = "The previous answer and the user's correction are sent to the model with the photo. "
                    + "The new analysis becomes the meal's current values; older ones are kept in the history.")
    public MealDetailResponse reanalyze(@PathVariable Long id, @Valid @RequestBody ReanalyzeRequest request) {
        return mealService.reanalyze(id, request.hint());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Correct the estimate by hand",
            description = "Stored as a USER_CORRECTION analysis. Calories are computed from the macros "
                    + "(4/4/9 kcal per gram) when left empty.")
    public MealDetailResponse correct(@PathVariable Long id, @Valid @RequestBody CorrectionRequest request) {
        return mealService.correct(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a meal, its photo and its analyses")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        mealService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
