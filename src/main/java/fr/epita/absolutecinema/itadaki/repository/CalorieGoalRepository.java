package fr.epita.absolutecinema.itadaki.repository;

import fr.epita.absolutecinema.itadaki.domain.CalorieGoal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CalorieGoalRepository extends JpaRepository<CalorieGoal, Long> {
}
