package school.faang.user_service.dto.recommendation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

/** The skills are the ones of the logged-in user that the other person should confirm. */
public record AskForRecommendationDto(
        @NotBlank(message = "Write a few words")
        @Size(max = 1000, message = "A message can be at most 1000 characters")
        String message,
        Set<UUID> skillIds) {
}
