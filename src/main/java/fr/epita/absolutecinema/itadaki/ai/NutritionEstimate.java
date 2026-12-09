package fr.epita.absolutecinema.itadaki.ai;

import fr.epita.absolutecinema.itadaki.domain.Confidence;

import java.util.List;

/**
 * Structured answer expected from the multimodal model. Spring AI turns this
 * record into a JSON schema that Ollama enforces on the model's output.
 *
 * @param containsFood false when the photo shows no food at all
 * @param dishName     short name of the dish
 * @param ingredients  visible ingredients with their estimated weight
 * @param carbsG       total carbohydrates of the portion, in grams
 * @param proteinG     total proteins of the portion, in grams
 * @param fatG         total fats of the portion, in grams
 * @param calories     total energy of the portion, in kcal
 * @param confidence   how sure the model is
 * @param healthTip    one short nutrition tip about the meal
 */
public record NutritionEstimate(
        boolean containsFood,
        String dishName,
        List<IngredientEstimate> ingredients,
        double carbsG,
        double proteinG,
        double fatG,
        double calories,
        Confidence confidence,
        String healthTip) {

    public record IngredientEstimate(String name, double grams) {
    }

    public List<IngredientEstimate> ingredients() {
        return ingredients == null ? List.of() : ingredients;
    }
}
