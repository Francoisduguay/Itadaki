package fr.epita.absolutecinema.itadaki.service.dto;

import fr.epita.absolutecinema.itadaki.domain.ActivityLevel;
import fr.epita.absolutecinema.itadaki.domain.BodyProfile;
import fr.epita.absolutecinema.itadaki.domain.Sex;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "What the calorie calculator needs to know (same inputs as calculator.net, metric units)")
public record BodyProfileDto(
        @Schema(example = "MALE") @NotNull Sex sex,
        @Schema(description = "Years, 15 to 80", example = "25") @NotNull @Min(15) @Max(80) Integer age,
        @Schema(example = "180") @NotNull @DecimalMin("100") @DecimalMax("250") Double heightCm,
        @Schema(example = "65") @NotNull @DecimalMin("25") @DecimalMax("300") Double weightKg,
        @Schema(example = "MODERATE") @NotNull ActivityLevel activity) {

    public BodyProfile toProfile() {
        return new BodyProfile(sex, age, heightCm, weightKg, activity);
    }

    public static BodyProfileDto from(BodyProfile p) {
        return p == null ? null : new BodyProfileDto(p.sex(), p.age(), p.heightCm(), p.weightKg(), p.activity());
    }
}
