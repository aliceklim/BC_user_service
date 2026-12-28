package school.faang.user_service.dto.recommendation;

import java.util.List;

/** Received ones wait for your answer. Sent ones are open or were declined not long ago. */
public record RecommendationRequestsDto(List<RecommendationRequestDto> received, List<RecommendationRequestDto> sent) {
}
