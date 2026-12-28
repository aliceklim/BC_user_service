package school.faang.user_service.dto.recommendation;

import school.faang.user_service.entity.RequestStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The requester would like the receiver to recommend them and to confirm these skills.
 * Only a declined request has the last two.
 */
public record RecommendationRequestDto(UUID id,
                                       UUID requesterId,
                                       UUID receiverId,
                                       String message,
                                       List<UUID> skillIds,
                                       RequestStatus status,
                                       LocalDateTime createdAt,
                                       String declineReason,
                                       LocalDateTime askAgainAt) {
}
