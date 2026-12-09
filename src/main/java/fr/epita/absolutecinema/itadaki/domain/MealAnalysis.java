package fr.epita.absolutecinema.itadaki.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * One estimate of a meal's content: either an AI analysis (first try or a
 * re-analysis after user feedback) or a manual correction. Every estimate is
 * kept so the user can see the full history of a photo.
 */
@Entity
public class MealAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meal_id", nullable = false)
    private Meal meal;

    @Column(nullable = false)
    private int attempt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisSource source;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private String dishName;

    @ElementCollection
    @CollectionTable(name = "meal_analysis_ingredient", joinColumns = @JoinColumn(name = "analysis_id"))
    @OrderColumn(name = "position")
    private List<IngredientPortion> ingredients = new ArrayList<>();

    private double carbsG;
    private double proteinG;
    private double fatG;
    private double calories;

    /** Calories as returned by the model, before the consistency check. */
    private Double modelCalories;

    /** True when the calories were recomputed from the macros. */
    private boolean caloriesAdjusted;

    @Enumerated(EnumType.STRING)
    private Confidence confidence;

    @Column(length = 2000)
    private String healthTip;

    /** What the user told the app before this analysis (hint or correction note). */
    @Column(length = 1000)
    private String userHint;

    protected MealAnalysis() {
    }

    public MealAnalysis(AnalysisSource source, String dishName, List<IngredientPortion> ingredients,
                        double carbsG, double proteinG, double fatG, double calories) {
        this.source = source;
        this.dishName = dishName;
        this.ingredients = new ArrayList<>(ingredients);
        this.carbsG = carbsG;
        this.proteinG = proteinG;
        this.fatG = fatG;
        this.calories = calories;
        this.createdAt = Instant.now();
    }

    void attachTo(Meal meal, int attempt) {
        this.meal = meal;
        this.attempt = attempt;
    }

    public Long getId() {
        return id;
    }

    public Meal getMeal() {
        return meal;
    }

    public int getAttempt() {
        return attempt;
    }

    public AnalysisSource getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** For loading demo data with past dates. */
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getDishName() {
        return dishName;
    }

    public List<IngredientPortion> getIngredients() {
        return ingredients;
    }

    public double getCarbsG() {
        return carbsG;
    }

    public double getProteinG() {
        return proteinG;
    }

    public double getFatG() {
        return fatG;
    }

    public double getCalories() {
        return calories;
    }

    public Double getModelCalories() {
        return modelCalories;
    }

    public void setModelCalories(Double modelCalories) {
        this.modelCalories = modelCalories;
    }

    public boolean isCaloriesAdjusted() {
        return caloriesAdjusted;
    }

    public void setCaloriesAdjusted(boolean caloriesAdjusted) {
        this.caloriesAdjusted = caloriesAdjusted;
    }

    public Confidence getConfidence() {
        return confidence;
    }

    public void setConfidence(Confidence confidence) {
        this.confidence = confidence;
    }

    public String getHealthTip() {
        return healthTip;
    }

    public void setHealthTip(String healthTip) {
        this.healthTip = healthTip;
    }

    public String getUserHint() {
        return userHint;
    }

    public void setUserHint(String userHint) {
        this.userHint = userHint;
    }
}
