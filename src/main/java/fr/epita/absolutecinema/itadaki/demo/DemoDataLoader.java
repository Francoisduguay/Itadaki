package fr.epita.absolutecinema.itadaki.demo;

import fr.epita.absolutecinema.itadaki.domain.AnalysisSource;
import fr.epita.absolutecinema.itadaki.domain.Confidence;
import fr.epita.absolutecinema.itadaki.domain.IngredientPortion;
import fr.epita.absolutecinema.itadaki.domain.Meal;
import fr.epita.absolutecinema.itadaki.domain.MealAnalysis;
import fr.epita.absolutecinema.itadaki.domain.MealImage;
import fr.epita.absolutecinema.itadaki.repository.MealRepository;
import fr.epita.absolutecinema.itadaki.service.MealService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty database with a few meals spread over the last days, so the
 * history and the charts have something to show. Only active with the
 * {@code demo} profile, which also uses its own database file.
 *
 * <p>The analyses in {@code demo/meals.json} were produced by the real
 * pipeline (gemma3:4b + calorie check) on the photos of {@code demo/photos};
 * they are replayed here so that starting the demo is instant. Dates are
 * relative to today.
 */
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final MealRepository meals;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public DemoDataLoader(MealRepository meals, JsonMapper jsonMapper, Clock clock) {
        this.meals = meals;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        if (meals.count() > 0) {
            log.info("Demo data not loaded: the database already contains meals");
            return;
        }
        List<DemoMeal> demoMeals;
        try (InputStream in = new ClassPathResource("demo/meals.json").getInputStream()) {
            demoMeals = jsonMapper.readValue(in, new TypeReference<>() {
            });
        }

        List<Meal> created = new ArrayList<>();
        for (DemoMeal demo : demoMeals) {
            byte[] photo = new ClassPathResource("demo/photos/" + demo.photo()).getContentAsByteArray();
            Meal meal = new Meal(demo.photo(),
                    new MealImage(MealService.detectImageType(photo).toString(), photo));
            Instant uploadedAt = dateOf(demo);
            meal.setUploadedAt(uploadedAt);
            for (DemoAnalysis a : demo.analyses()) {
                meal.applyAnalysis(toAnalysis(a, uploadedAt));
            }
            created.add(meal);
        }
        meals.saveAll(created);
        log.info("Demo data loaded: {} meals over the last {} days", created.size(),
                demoMeals.stream().mapToInt(DemoMeal::daysAgo).max().orElse(0) + 1);
    }

    /** The meal's date: {@code daysAgo} days before today at {@code time}, never in the future. */
    private Instant dateOf(DemoMeal demo) {
        Instant instant = LocalDate.now(clock).minusDays(demo.daysAgo()).atTime(demo.time())
                .atZone(clock.getZone()).toInstant();
        Instant now = clock.instant();
        return instant.isAfter(now) ? now.minus(demo.analyses().size() * 5L + 5, ChronoUnit.MINUTES) : instant;
    }

    private static MealAnalysis toAnalysis(DemoAnalysis a, Instant uploadedAt) {
        MealAnalysis analysis = new MealAnalysis(a.source(), a.dishName(),
                a.ingredients().stream().map(i -> new IngredientPortion(i.name(), i.grams())).toList(),
                a.carbsG(), a.proteinG(), a.fatG(), a.calories());
        analysis.setModelCalories(a.modelCalories());
        analysis.setCaloriesAdjusted(a.caloriesAdjusted());
        analysis.setConfidence(a.confidence());
        analysis.setHealthTip(a.healthTip());
        analysis.setUserHint(a.userHint());
        analysis.setCreatedAt(uploadedAt.plus(a.minutesAfterUpload(), ChronoUnit.MINUTES));
        return analysis;
    }

    record DemoMeal(String photo, int daysAgo, LocalTime time, List<DemoAnalysis> analyses) {
    }

    record DemoAnalysis(int minutesAfterUpload, AnalysisSource source, String dishName,
                        List<DemoIngredient> ingredients, double carbsG, double proteinG, double fatG,
                        double calories, Double modelCalories, boolean caloriesAdjusted,
                        Confidence confidence, String healthTip, String userHint) {
    }

    record DemoIngredient(String name, double grams) {
    }
}
