package school.faang.user_service.dto.recommendation;

import java.util.List;

public record RecommendationSummaryDto(boolean writtenByMe, List<ConfirmedSkillDto> confirmedSkills) {
}
