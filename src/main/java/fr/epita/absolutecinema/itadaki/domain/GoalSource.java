package fr.epita.absolutecinema.itadaki.domain;

/** Where the daily calorie goal comes from. */
public enum GoalSource {
    /** Nothing saved yet: the itadaki.daily-calorie-goal property is used. */
    DEFAULT,
    /** Entered directly by the user. */
    MANUAL,
    /** Computed from the user's body profile and the chosen weight plan. */
    CALCULATED
}
