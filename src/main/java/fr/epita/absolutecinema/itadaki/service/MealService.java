package fr.epita.absolutecinema.itadaki.service;

import fr.epita.absolutecinema.itadaki.ai.FoodVisionService;
import fr.epita.absolutecinema.itadaki.ai.NutritionEstimate;
import fr.epita.absolutecinema.itadaki.ai.NutritionMath;
import fr.epita.absolutecinema.itadaki.domain.AnalysisSource;
import fr.epita.absolutecinema.itadaki.domain.IngredientPortion;
import fr.epita.absolutecinema.itadaki.domain.Meal;
import fr.epita.absolutecinema.itadaki.domain.MealAnalysis;
import fr.epita.absolutecinema.itadaki.domain.MealImage;
import fr.epita.absolutecinema.itadaki.repository.MealRepository;
import fr.epita.absolutecinema.itadaki.service.dto.CorrectionRequest;
import fr.epita.absolutecinema.itadaki.service.dto.MealDetailResponse;
import fr.epita.absolutecinema.itadaki.service.dto.MealSummaryResponse;
import fr.epita.absolutecinema.itadaki.service.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Use cases of the application: analyse a new photo, re-analyse it after
 * user feedback, correct it by hand, browse the history.
 *
 * <p>Calls to the model can take a minute on CPU, so they are made outside
 * any database transaction; only the reads and writes around them are
 * transactional.
 */
@Service
public class MealService {

    private final MealRepository meals;
    private final FoodVisionService vision;
    private final TransactionTemplate tx;
    private final TransactionTemplate readOnlyTx;
    private final ZoneId zone = ZoneId.systemDefault();

    public MealService(MealRepository meals, FoodVisionService vision, PlatformTransactionManager txManager) {
        this.meals = meals;
        this.vision = vision;
        this.tx = new TransactionTemplate(txManager);
        this.readOnlyTx = new TransactionTemplate(txManager);
        this.readOnlyTx.setReadOnly(true);
    }

    /** Uploads a photo, lets the AI analyse it and stores the result. */
    public MealDetailResponse analyzeNewMeal(MultipartFile file, String hint) {
        byte[] bytes = readImage(file);
        MimeType mimeType = detectImageType(bytes);

        NutritionEstimate estimate = vision.analyze(bytes, mimeType, hint);
        if (!estimate.containsFood()) {
            throw new NotFoodException(estimate.dishName());
        }

        Meal meal = new Meal(file.getOriginalFilename(), new MealImage(mimeType.toString(), bytes));
        meal.applyAnalysis(toAnalysis(estimate, hint));
        return tx.execute(status -> MealDetailResponse.from(meals.save(meal)));
    }

    /** The user says the analysis is wrong: ask the AI again with the user's correction. */
    public MealDetailResponse reanalyze(Long mealId, String correction) {
        record Snapshot(byte[] image, MimeType mimeType, MealAnalysis previous) {
        }
        Snapshot snapshot = readOnlyTx.execute(status -> {
            Meal meal = findWithAnalyses(mealId);
            MealAnalysis previous = meal.latestAnalysis();
            previous.getIngredients().size(); // load before leaving the transaction
            return new Snapshot(meal.getImage().getData(),
                    MimeTypeUtils.parseMimeType(meal.getImage().getContentType()), previous);
        });

        NutritionEstimate estimate = vision.reanalyze(snapshot.image(), snapshot.mimeType(),
                snapshot.previous(), correction);
        if (!estimate.containsFood()) {
            throw new NotFoodException(estimate.dishName());
        }

        return tx.execute(status -> {
            Meal meal = findWithAnalyses(mealId);
            meal.applyAnalysis(toAnalysis(estimate, correction));
            meals.flush();
            return MealDetailResponse.from(meal);
        });
    }

    /** The user enters the right values by hand. */
    public MealDetailResponse correct(Long mealId, CorrectionRequest request) {
        return tx.execute(status -> {
            Meal meal = findWithAnalyses(mealId);

            List<IngredientPortion> ingredients;
            if (request.ingredients() == null || request.ingredients().isEmpty()) {
                ingredients = new ArrayList<>(meal.latestAnalysis().getIngredients());
            } else {
                ingredients = request.ingredients().stream()
                        .map(i -> new IngredientPortion(i.name().strip(), NutritionMath.grams(i.grams())))
                        .toList();
            }

            double carbs = NutritionMath.grams(request.carbsG());
            double protein = NutritionMath.grams(request.proteinG());
            double fat = NutritionMath.grams(request.fatG());
            // The user's calories are trusted; they are only computed when left empty.
            NutritionMath.CalorieCheck check = request.calories() == null
                    ? NutritionMath.reconcile(null, carbs, protein, fat)
                    : new NutritionMath.CalorieCheck(Math.round(request.calories()), false);

            MealAnalysis correction = new MealAnalysis(AnalysisSource.USER_CORRECTION, request.dishName().strip(),
                    ingredients, carbs, protein, fat, check.calories());
            correction.setCaloriesAdjusted(check.adjusted());
            correction.setUserHint(StringUtils.hasText(request.note()) ? request.note().strip() : null);
            meal.applyAnalysis(correction);
            meals.flush();
            return MealDetailResponse.from(meal);
        });
    }

    public MealDetailResponse get(Long mealId) {
        return readOnlyTx.execute(status -> MealDetailResponse.from(findWithAnalyses(mealId)));
    }

    /** History, newest first. Dates are inclusive and both optional. */
    public PageResponse<MealSummaryResponse> history(LocalDate from, LocalDate to, int page, int size) {
        Instant start = from == null ? Instant.EPOCH : from.atStartOfDay(zone).toInstant();
        Instant end = to == null ? Instant.now().plusSeconds(86_400) : to.plusDays(1).atStartOfDay(zone).toInstant();
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100));
        return PageResponse.from(meals
                .findByUploadedAtGreaterThanEqualAndUploadedAtLessThanOrderByUploadedAtDesc(start, end, pageRequest)
                .map(MealSummaryResponse::from));
    }

    public ImageData image(Long mealId) {
        return readOnlyTx.execute(status -> {
            MealImage image = meals.findById(mealId).orElseThrow(() -> new MealNotFoundException(mealId)).getImage();
            return new ImageData(image.getContentType(), image.getData());
        });
    }

    public void delete(Long mealId) {
        tx.executeWithoutResult(status -> meals.delete(
                meals.findById(mealId).orElseThrow(() -> new MealNotFoundException(mealId))));
    }

    public record ImageData(String contentType, byte[] data) {
    }

    private Meal findWithAnalyses(Long mealId) {
        return meals.findWithAnalysesById(mealId).orElseThrow(() -> new MealNotFoundException(mealId));
    }

    private static MealAnalysis toAnalysis(NutritionEstimate estimate, String userHint) {
        double carbs = NutritionMath.grams(estimate.carbsG());
        double protein = NutritionMath.grams(estimate.proteinG());
        double fat = NutritionMath.grams(estimate.fatG());
        NutritionMath.CalorieCheck check = NutritionMath.reconcile(estimate.calories(), carbs, protein, fat);

        MealAnalysis analysis = new MealAnalysis(AnalysisSource.AI, estimate.dishName().strip(),
                FoodVisionService.toIngredients(estimate), carbs, protein, fat, check.calories());
        analysis.setModelCalories(estimate.calories());
        analysis.setCaloriesAdjusted(check.adjusted());
        analysis.setConfidence(estimate.confidence());
        analysis.setHealthTip(estimate.healthTip());
        analysis.setUserHint(StringUtils.hasText(userHint) ? userHint.strip() : null);
        return analysis;
    }

    private static byte[] readImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("Please upload a photo of your plate");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new InvalidImageException("The uploaded file could not be read");
        }
    }

    /**
     * Detects the image type from its first bytes rather than trusting the
     * Content-Type sent by the client. Only formats the model accepts are allowed.
     */
    public static MimeType detectImageType(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return MimeTypeUtils.IMAGE_JPEG;
        }
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return MimeTypeUtils.IMAGE_PNG;
        }
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return MimeType.valueOf("image/webp");
        }
        throw new InvalidImageException("Unsupported file: please upload a JPEG, PNG or WebP photo");
    }
}
