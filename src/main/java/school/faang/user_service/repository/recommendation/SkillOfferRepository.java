package school.faang.user_service.repository.recommendation;

import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import school.faang.user_service.dto.recommendation.ConfirmedSkillDto;
import school.faang.user_service.entity.recommendation.SkillOffer;

import java.util.List;

@Repository
public interface SkillOfferRepository extends CrudRepository<SkillOffer, UUID> {

    @Query(nativeQuery = true, value = "INSERT INTO skill_offer (skill_id, recommendation_id) VALUES (?1, ?2) returning id")
    Long create(UUID skillId, UUID recommendationId);

    void deleteAllByRecommendationId(UUID recommendationId);

    @Query(nativeQuery = true, value = """
            SELECT COUNT(so.id) FROM skill_offer so
            JOIN recommendation r ON r.id = so.recommendation_id AND r.receiver_id = :userId
            WHERE so.skill_id = :skillId
            """)
    int countAllOffersOfSkill(UUID skillId, UUID userId);

    @Query("""
            SELECT new school.faang.user_service.dto.recommendation.ConfirmedSkillDto(so.skill.id, COUNT(so))
            FROM SkillOffer so
            WHERE so.recommendation.receiver.id = :receiverId
            GROUP BY so.skill.id
            """)
    List<ConfirmedSkillDto> countConfirmedSkills(UUID receiverId);

    @Query(value = """
            SELECT so FROM SkillOffer so
            JOIN so.recommendation r
            WHERE so.skill.id = :skillId AND r.receiver.id = :userId
            """)
    List<SkillOffer> findAllOffersOfSkill(UUID skillId, UUID userId);
}