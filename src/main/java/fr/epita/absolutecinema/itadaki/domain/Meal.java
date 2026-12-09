package fr.epita.absolutecinema.itadaki.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A photographed meal. The nutrition fields hold the values of the latest
 * analysis (AI or manual), which are the ones counted in the statistics.
 */
@Entity
@Table(indexes = @Index(name = "idx_meal_uploaded_at", columnList = "uploadedAt"))
public class Meal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant uploadedAt;

    private String originalFilename;

    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true, optional = false)
    @JoinColumn(name = "image_id", nullable = false, unique = true)
    private MealImage image;

    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("attempt ASC")
    private List<MealAnalysis> analyses = new ArrayList<>();

    @Column(nullable = false)
    private String dishName;

    private double carbsG;
    private double proteinG;
    private double fatG;
    private double calories;

    private boolean correctedByUser;

    private int analysisCount;

    protected Meal() {
    }

    public Meal(String originalFilename, MealImage image) {
        this.originalFilename = originalFilename;
        this.image = image;
        this.uploadedAt = Instant.now();
    }

    /** Adds an analysis and makes its values the meal's current values. */
    public void applyAnalysis(MealAnalysis analysis) {
        analysisCount++;
        analysis.attachTo(this, analysisCount);
        analyses.add(analysis);
        dishName = analysis.getDishName();
        carbsG = analysis.getCarbsG();
        proteinG = analysis.getProteinG();
        fatG = analysis.getFatG();
        calories = analysis.getCalories();
        correctedByUser = analysis.getSource() == AnalysisSource.USER_CORRECTION;
    }

    public MealAnalysis latestAnalysis() {
        return analyses.getLast();
    }

    public Long getId() {
        return id;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    /** For seeding demo data with a past date. */
    public void setUploadedAt(Instant uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public MealImage getImage() {
        return image;
    }

    public List<MealAnalysis> getAnalyses() {
        return analyses;
    }

    public String getDishName() {
        return dishName;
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

    public boolean isCorrectedByUser() {
        return correctedByUser;
    }

    public int getAnalysisCount() {
        return analysisCount;
    }
}
