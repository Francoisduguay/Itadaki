package fr.epita.absolutecinema.itadaki.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * The user's daily calorie goal. The application has no user accounts, so
 * there is a single row, with id {@link #SINGLE_ID}.
 */
@Entity
@Table(name = "calorie_goal")
public class CalorieGoal {

    public static final long SINGLE_ID = 1L;

    @Id
    private Long id = SINGLE_ID;

    @Column(nullable = false)
    private int dailyCalories;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GoalSource source;

    /** The chosen plan when the goal was calculated, null when it was entered by hand. */
    @Enumerated(EnumType.STRING)
    private WeightPlan plan;

    /** The last profile given to the calculator, kept to pre-fill the form. */
    @Embedded
    private BodyProfile profile;

    @Column(nullable = false)
    private Instant updatedAt;

    protected CalorieGoal() {
    }

    public static CalorieGoal empty() {
        return new CalorieGoal();
    }

    public void setManual(int dailyCalories, Instant now) {
        this.dailyCalories = dailyCalories;
        this.source = GoalSource.MANUAL;
        this.plan = null;
        this.updatedAt = now;
    }

    public void setCalculated(int dailyCalories, BodyProfile profile, WeightPlan plan, Instant now) {
        this.dailyCalories = dailyCalories;
        this.source = GoalSource.CALCULATED;
        this.profile = profile;
        this.plan = plan;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public int getDailyCalories() {
        return dailyCalories;
    }

    public GoalSource getSource() {
        return source;
    }

    public WeightPlan getPlan() {
        return plan;
    }

    public BodyProfile getProfile() {
        return profile;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
