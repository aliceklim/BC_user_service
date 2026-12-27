package school.faang.user_service.dto.recommendation;

import java.util.UUID;

/** How many people confirmed that a user has this skill. */
public record ConfirmedSkillDto(UUID skillId, long count) {
}
