package fr.epita.absolutecinema.itadaki.service;

import fr.epita.absolutecinema.itadaki.domain.ActivityLevel;
import fr.epita.absolutecinema.itadaki.domain.BodyProfile;
import fr.epita.absolutecinema.itadaki.domain.Sex;
import fr.epita.absolutecinema.itadaki.domain.WeightPlan;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Expected values are the ones shown by calculator.net's calorie calculator for the same inputs. */
class CalorieCalculatorTest {

    private static BodyProfile profile(Sex sex, int age, double height, double weight, ActivityLevel activity) {
        return new BodyProfile(sex, age, height, weight, activity);
    }

    @Test
    void mifflinStJeorMatchesCalculatorNet() {
        var estimate = CalorieCalculator.estimate(
                profile(Sex.MALE, 25, 180, 65, ActivityLevel.MODERATE));

        assertThat(estimate.bmr()).isEqualTo(1655);
        assertThat(estimate.maintenance()).isEqualTo(2425);
        assertThat(estimate.minimum()).isEqualTo(1500);
        assertThat(estimate.lowMaintenance()).isFalse();
        assertThat(estimate.options()).containsExactly(
                new CalorieCalculator.Option(WeightPlan.MAINTAIN, 2425, 100, false),
                new CalorieCalculator.Option(WeightPlan.MILD_LOSS, 2175, 90, false),
                new CalorieCalculator.Option(WeightPlan.LOSS, 1925, 79, false),
                new CalorieCalculator.Option(WeightPlan.EXTREME_LOSS, 1425, 59, true),
                new CalorieCalculator.Option(WeightPlan.MILD_GAIN, 2675, 110, false),
                new CalorieCalculator.Option(WeightPlan.GAIN, 2925, 121, false),
                new CalorieCalculator.Option(WeightPlan.FAST_GAIN, 3425, 141, false));
    }

    @Test
    void womenUseTheirOwnMinimum() {
        var estimate = CalorieCalculator.estimate(
                profile(Sex.FEMALE, 30, 165, 60, ActivityLevel.SEDENTARY));

        assertThat(estimate.maintenance()).isEqualTo(1584);
        assertThat(estimate.minimum()).isEqualTo(1200);
        assertThat(estimate.options()).extracting(CalorieCalculator.Option::belowMinimum)
                .containsExactly(false, false, true, true, false, false, false);
    }

    @Test
    void noWeightLossPlanWhenMaintenanceIsLow() {
        BodyProfile low = profile(Sex.MALE, 60, 160, 55, ActivityLevel.SEDENTARY);
        var estimate = CalorieCalculator.estimate(low);

        assertThat(estimate.maintenance()).isEqualTo(1506);
        assertThat(estimate.lowMaintenance()).isTrue();
        assertThat(estimate.options()).extracting(CalorieCalculator.Option::plan)
                .isEqualTo(List.of(WeightPlan.MAINTAIN, WeightPlan.MILD_GAIN, WeightPlan.GAIN, WeightPlan.FAST_GAIN));
        assertThatThrownBy(() -> CalorieCalculator.caloriesFor(low, WeightPlan.MILD_LOSS))
                .isInstanceOf(InvalidProfileException.class);
    }
}
