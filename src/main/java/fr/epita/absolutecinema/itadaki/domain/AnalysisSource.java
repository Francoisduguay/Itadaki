package fr.epita.absolutecinema.itadaki.domain;

/** Who produced a {@link MealAnalysis}. */
public enum AnalysisSource {
    /** Estimate produced by the multimodal model. */
    AI,
    /** Values entered by hand by the user. */
    USER_CORRECTION
}
