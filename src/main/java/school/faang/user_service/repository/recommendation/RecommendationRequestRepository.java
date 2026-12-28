package school.faang.user_service.repository.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import school.faang.user_service.entity.RequestStatus;
import school.faang.user_service.entity.recommendation.RecommendationRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Each change says which status it expects, so two answers at the same moment can't both count. */
@Repository
public interface RecommendationRequestRepository extends JpaRepository<RecommendationRequest, UUID> {

    List<RecommendationRequest> findAllByReceiverIdAndStatusOrderByCreatedAtDesc(UUID receiverId, RequestStatus status);

    Optional<RecommendationRequest> findByIdAndReceiverIdAndStatus(UUID id, UUID receiverId, RequestStatus status);

    /** Open requests, and the ones that were declined after this moment. */
    @Query("""
            SELECT r FROM RecommendationRequest r
            WHERE r.requester.id = :requesterId
            AND (r.status = school.faang.user_service.entity.RequestStatus.PENDING
                OR r.status = school.faang.user_service.entity.RequestStatus.REJECTED AND r.updatedAt > :declinedAfter)
            ORDER BY r.createdAt DESC
            """)
    List<RecommendationRequest> findCurrentlySentBy(UUID requesterId, LocalDateTime declinedAfter);

    /** Returns 0 when there is an open request already. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO recommendation_request (id, requester_id, receiver_id, message, status)
            VALUES (:id, :requesterId, :receiverId, :message, 0)
            ON CONFLICT DO NOTHING
            """)
    int ask(UUID id, UUID requesterId, UUID receiverId, String message);

    @Modifying
    @Query(nativeQuery = true, value = "INSERT INTO skill_request (request_id, skill_id) VALUES (:requestId, :skillId)")
    void addSkill(UUID requestId, UUID skillId);

    @Modifying
    @Query("""
            UPDATE RecommendationRequest r
            SET r.status = school.faang.user_service.entity.RequestStatus.REJECTED,
                r.rejectionReason = :reason, r.updatedAt = :now
            WHERE r.id = :id AND r.status = school.faang.user_service.entity.RequestStatus.PENDING
            """)
    int decline(UUID id, String reason, LocalDateTime now);

    /** Closes the open request when the recommendation is written. Saves the new recommendation first. */
    @Modifying(flushAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE recommendation_request SET status = 1, recommendation_id = :recommendationId, updated_at = now()
            WHERE requester_id = :requesterId AND receiver_id = :receiverId AND status = 0
            """)
    void close(UUID requesterId, UUID receiverId, UUID recommendationId);

    /** The database deletes the requested skills too. */
    @Modifying
    @Query(nativeQuery = true, value = """
            DELETE FROM recommendation_request
            WHERE requester_id = :requesterId AND receiver_id = :receiverId AND status = 0
            """)
    void takeBack(UUID requesterId, UUID receiverId);
}
