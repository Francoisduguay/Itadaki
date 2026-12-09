package fr.epita.absolutecinema.itadaki.ai;

import fr.epita.absolutecinema.itadaki.domain.IngredientPortion;
import fr.epita.absolutecinema.itadaki.domain.MealAnalysis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.util.StringUtils;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Sends meal photos to the multimodal model through Spring AI's
 * {@link ChatClient} and returns a structured {@link NutritionEstimate}.
 */
@Service
public class FoodVisionService {

    private static final Logger log = LoggerFactory.getLogger(FoodVisionService.class);

    private static final String SYSTEM_PROMPT = """
            You are Itadaki, an expert nutritionist and food recognition assistant.
            You receive a photo of a meal and must:
            1. Decide whether the photo shows food. If it does not, set containsFood to false,
               dishName to a short description of what you see, all numbers to 0 and confidence to LOW.
            2. Identify the dish and give it a short, common name.
            3. List the visible ingredients with their estimated weight in grams for the portion
               shown (assume one person's serving unless the photo clearly shows more).
            4. Estimate the total carbohydrates (carbsG), proteins (proteinG) and fats (fatG)
               of the whole portion, in grams.
            5. Estimate the total energy in kcal. It must be consistent with the macros:
               4 kcal per gram of carbohydrate or protein, 9 kcal per gram of fat.
            6. Give your confidence (LOW, MEDIUM or HIGH) and one short, friendly,
               practical health tip about this meal.
            Write dishName, the ingredient names and healthTip in {language}.
            Answer only with the requested JSON object.
            """;

    private final ChatClient chatClient;

    public FoodVisionService(ChatClient.Builder chatClientBuilder,
                             @Value("${itadaki.analysis-language:French}") String language) {
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT.replace("{language}", language))
                .build();
    }

    /** First analysis of a photo, optionally guided by a hint from the user. */
    public NutritionEstimate analyze(byte[] image, MimeType mimeType, String userHint) {
        String prompt = "Analyse this meal photo.";
        if (StringUtils.hasText(userHint)) {
            prompt += "\nThe user adds this information about the meal, trust it: \"" + userHint.strip() + "\"";
        }
        return call(prompt, image, mimeType);
    }

    /**
     * New analysis after the user said the previous one was wrong. The previous
     * answer and the user's correction are given to the model.
     */
    public NutritionEstimate reanalyze(byte[] image, MimeType mimeType, MealAnalysis previous, String correction) {
        String ingredients = previous.getIngredients().stream()
                .map(i -> i.getName() + " (" + Math.round(i.getGrams()) + " g)")
                .collect(Collectors.joining(", "));
        String prompt = """
                Analyse this meal photo again.
                Your previous analysis was WRONG according to the user. It said:
                - dish: %s
                - ingredients: %s
                - carbs %.0f g, proteins %.0f g, fats %.0f g, %.0f kcal
                The user's correction: "%s"
                The user knows what they ate: their correction about the dish, the ingredients
                or the portion size takes precedence over what you think you see.
                Produce a new, complete estimate that takes the correction into account.
                """.formatted(previous.getDishName(), ingredients.isEmpty() ? "none" : ingredients,
                previous.getCarbsG(), previous.getProteinG(), previous.getFatG(), previous.getCalories(),
                correction.strip());
        return call(prompt, image, mimeType);
    }

    /** Converts an estimate into ingredient entities, dropping empty names. */
    public static List<IngredientPortion> toIngredients(NutritionEstimate estimate) {
        return estimate.ingredients().stream()
                .filter(i -> StringUtils.hasText(i.name()))
                .map(i -> new IngredientPortion(i.name().strip(), NutritionMath.grams(i.grams())))
                .toList();
    }

    private NutritionEstimate call(String userText, byte[] image, MimeType mimeType) {
        RuntimeException lastError = null;
        // One retry: small models occasionally return an unusable answer.
        for (int attempt = 1; attempt <= 2; attempt++) {
            long start = System.currentTimeMillis();
            try {
                NutritionEstimate estimate = chatClient.prompt()
                        .user(u -> u.text(userText).media(mimeType, new ByteArrayResource(image)))
                        .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                        .call()
                        .entity(NutritionEstimate.class);
                log.info("Meal analysed in {} ms (attempt {})", System.currentTimeMillis() - start, attempt);
                if (estimate != null && StringUtils.hasText(estimate.dishName())) {
                    return estimate;
                }
                lastError = new AiAnalysisException("The model returned an empty analysis");
            } catch (RuntimeException e) {
                if (isTimeout(e)) {
                    throw new AiAnalysisException("The AI model did not answer in time", e, true);
                }
                if (isConnectionProblem(e)) {
                    throw new AiAnalysisException("The AI model is unreachable: is Ollama running?", e, false);
                }
                log.warn("Unusable answer from the model (attempt {}): {}", attempt, e.getMessage());
                lastError = e;
            }
        }
        throw new AiAnalysisException("The AI model returned an unusable answer", lastError, false);
    }

    private static boolean isTimeout(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }

    private static boolean isConnectionProblem(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ConnectException) {
                return true;
            }
            if (t.getMessage() != null && t.getMessage().toLowerCase(Locale.ROOT).contains("connection refused")) {
                return true;
            }
        }
        return false;
    }
}
