package school.faang.user_service.dto.mentorship;

import school.faang.user_service.entity.RequestStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/** The requester would like the receiver to be their mentor. Only a declined request has the last two. */
public record MentorshipRequestDto(UUID id,
                                   UUID requesterId,
                                   UUID receiverId,
                                   String message,
                                   RequestStatus status,
                                   LocalDateTime createdAt,
                                   String declineReason,
                                   LocalDateTime askAgainAt) {
}
