package school.faang.user_service.dto.recommendation;

import jakarta.validation.constraints.Size;

public record DeclineRecommendationDto(
        @Size(max = 1000, message = "A reason can be at most 1000 characters")
        String reason) {
}
