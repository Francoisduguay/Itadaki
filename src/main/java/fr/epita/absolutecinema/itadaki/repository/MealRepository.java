package fr.epita.absolutecinema.itadaki.repository;

import fr.epita.absolutecinema.itadaki.domain.Meal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MealRepository extends JpaRepository<Meal, Long> {

    /** History, newest first, within [from, to). */
    Page<Meal> findByUploadedAtGreaterThanEqualAndUploadedAtLessThanOrderByUploadedAtDesc(
            Instant from, Instant to, Pageable pageable);

    /** Meals in [from, to), oldest first, used for the statistics. */
    List<Meal> findByUploadedAtGreaterThanEqualAndUploadedAtLessThanOrderByUploadedAtAsc(Instant from, Instant to);

    /** A meal with all its analyses (but not the image bytes). */
    @EntityGraph(attributePaths = "analyses")
    Optional<Meal> findWithAnalysesById(Long id);
}
