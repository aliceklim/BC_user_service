package school.faang.user_service.repository.recommendation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import school.faang.user_service.entity.recommendation.Recommendation;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface RecommendationRepository extends CrudRepository<Recommendation, UUID> {

    Page<Recommendation> findAllByReceiverId(UUID receiverId, Pageable pageable);

    Optional<Recommendation> findByAuthorIdAndReceiverId(UUID authorId, UUID receiverId);

    Optional<Recommendation> findByIdAndReceiverId(UUID id, UUID receiverId);

    long countByReceiverId(UUID receiverId);

    boolean existsByAuthorIdAndReceiverId(UUID authorId, UUID receiverId);
}
