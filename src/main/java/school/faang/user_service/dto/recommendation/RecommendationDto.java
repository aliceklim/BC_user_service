package school.faang.user_service.dto.recommendation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record RecommendationDto(UUID id,
                                UUID authorId,
                                UUID receiverId,
                                String content,
                                List<UUID> confirmedSkillIds,
                                LocalDateTime createdAt) {
}
