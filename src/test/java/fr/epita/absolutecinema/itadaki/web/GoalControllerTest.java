package fr.epita.absolutecinema.itadaki.web;

import fr.epita.absolutecinema.itadaki.repository.CalorieGoalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GoalControllerTest {

    private static final String PROFILE = """
            {"sex": "MALE", "age": 25, "heightCm": 180, "weightKg": 65, "activity": "MODERATE"}""";

    @Autowired
    MockMvc mvc;

    @Autowired
    CalorieGoalRepository goals;

    @BeforeEach
    void noSavedGoal() {
        goals.deleteAll();
    }

    @Test
    void defaultGoalComesFromTheProperties() throws Exception {
        mvc.perform(get("/api/goal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyCalories").value(2000))
                .andExpect(jsonPath("$.source").value("DEFAULT"));
    }

    @Test
    void manualGoalIsUsedByTheStatistics() throws Exception {
        mvc.perform(put("/api/goal").contentType(MediaType.APPLICATION_JSON).content("{\"dailyCalories\": 1800}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyCalories").value(1800))
                .andExpect(jsonPath("$.source").value("MANUAL"));

        mvc.perform(get("/api/stats/daily"))
                .andExpect(jsonPath("$.dailyCalorieGoal").value(1800));
        mvc.perform(get("/api/stats/summary"))
                .andExpect(jsonPath("$.dailyCalorieGoal").value(1800));
    }

    @Test
    void manualGoalOutOfRangeIsRejected() throws Exception {
        mvc.perform(put("/api/goal").contentType(MediaType.APPLICATION_JSON).content("{\"dailyCalories\": 100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.dailyCalories").exists());
    }

    @Test
    void estimateListsThePlans() throws Exception {
        mvc.perform(post("/api/goal/estimate").contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bmr").value(1655))
                .andExpect(jsonPath("$.maintenanceCalories").value(2425))
                .andExpect(jsonPath("$.options.length()").value(7))
                .andExpect(jsonPath("$.options[2].plan").value("LOSS"))
                .andExpect(jsonPath("$.options[2].kgPerWeek").value(-0.5))
                .andExpect(jsonPath("$.options[2].calories").value(1925));
    }

    @Test
    void chosenPlanIsComputedAndSavedWithTheProfile() throws Exception {
        mvc.perform(put("/api/goal/plan").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"profile\": " + PROFILE + ", \"plan\": \"LOSS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyCalories").value(1925))
                .andExpect(jsonPath("$.source").value("CALCULATED"))
                .andExpect(jsonPath("$.plan").value("LOSS"));

        mvc.perform(get("/api/goal"))
                .andExpect(jsonPath("$.dailyCalories").value(1925))
                .andExpect(jsonPath("$.profile.weightKg").value(65))
                .andExpect(jsonPath("$.profile.activity").value("MODERATE"));

        // Switching to a manual goal keeps the profile, to pre-fill the calculator next time
        mvc.perform(put("/api/goal").contentType(MediaType.APPLICATION_JSON).content("{\"dailyCalories\": 2100}"))
                .andExpect(jsonPath("$.plan").doesNotExist())
                .andExpect(jsonPath("$.profile.age").value(25));
    }

    @Test
    void invalidProfilesAreRejected() throws Exception {
        mvc.perform(post("/api/goal/estimate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sex\": \"MALE\", \"age\": 12, \"heightCm\": 180, \"weightKg\": 65, "
                                + "\"activity\": \"MODERATE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.age").exists());

        String lowProfile = """
                {"sex": "MALE", "age": 60, "heightCm": 160, "weightKg": 55, "activity": "SEDENTARY"}""";
        mvc.perform(put("/api/goal/plan").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"profile\": " + lowProfile + ", \"plan\": \"MILD_LOSS\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid profile"));
    }
}
