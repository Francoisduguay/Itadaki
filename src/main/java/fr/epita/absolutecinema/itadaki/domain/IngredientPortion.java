package fr.epita.absolutecinema.itadaki.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** One ingredient seen on the plate, with its estimated weight. */
@Embeddable
public class IngredientPortion {

    @Column(name = "ingredient_name", nullable = false)
    private String name;

    @Column(name = "grams")
    private double grams;

    protected IngredientPortion() {
    }

    public IngredientPortion(String name, double grams) {
        this.name = name;
        this.grams = grams;
    }

    public String getName() {
        return name;
    }

    public double getGrams() {
        return grams;
    }
}
