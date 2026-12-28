package school.faang.user_service.repository.mentorship;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import school.faang.user_service.entity.MentorshipRequest;
import school.faang.user_service.entity.RequestStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Each change says which status it expects, so two answers at the same moment can't both count. */
@Repository
public interface MentorshipRequestRepository extends CrudRepository<MentorshipRequest, UUID> {

    List<MentorshipRequest> findAllByReceiverIdAndStatusOrderByCreatedAtDesc(UUID receiverId, RequestStatus status);

    Optional<MentorshipRequest> findByIdAndReceiverIdAndStatus(UUID id, UUID receiverId, RequestStatus status);

    /** Open requests, and the ones that were declined after this moment. */
    @Query("""
            SELECT r FROM MentorshipRequest r
            WHERE r.requester.id = :requesterId
            AND (r.status = school.faang.user_service.entity.RequestStatus.PENDING
                OR r.status = school.faang.user_service.entity.RequestStatus.REJECTED AND r.updatedAt > :declinedAfter)
            ORDER BY r.createdAt DESC
            """)
    List<MentorshipRequest> findCurrentlySentBy(UUID requesterId, LocalDateTime declinedAfter);

    /** Returns 0 when there is an open request already. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO mentorship_request (requester_id, receiver_id, description, status)
            VALUES (:requesterId, :receiverId, :message, 0)
            ON CONFLICT DO NOTHING
            """)
    int ask(UUID requesterId, UUID receiverId, String message);

    @Modifying
    @Query("""
            UPDATE MentorshipRequest r SET r.status = :answer, r.rejectionReason = :reason, r.updatedAt = :now
            WHERE r.id = :id AND r.status = school.faang.user_service.entity.RequestStatus.PENDING
            """)
    int answer(UUID id, RequestStatus answer, String reason, LocalDateTime now);

    @Modifying
    @Query("""
            DELETE FROM MentorshipRequest r
            WHERE r.requester.id = :requesterId AND r.receiver.id = :receiverId
            AND r.status = school.faang.user_service.entity.RequestStatus.PENDING
            """)
    int takeBack(UUID requesterId, UUID receiverId);
}
