package school.faang.user_service.dto.recommendation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

/** The author is always the logged-in user, and the receiver comes from the address. */
public record SaveRecommendationDto(
        @NotBlank(message = "Write a few words")
        @Size(max = 4096, message = "A recommendation can be at most 4096 characters")
        String content,
        Set<UUID> confirmedSkillIds) {
}
