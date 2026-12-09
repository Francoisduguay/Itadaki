package fr.epita.absolutecinema.itadaki.domain;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * What the calorie calculator needs to know about the user.
 *
 * @param age      in years
 * @param heightCm height in centimetres
 * @param weightKg weight in kilograms
 */
@Embeddable
public record BodyProfile(
        @Enumerated(EnumType.STRING) Sex sex,
        int age,
        double heightCm,
        double weightKg,
        @Enumerated(EnumType.STRING) ActivityLevel activity) {
}
