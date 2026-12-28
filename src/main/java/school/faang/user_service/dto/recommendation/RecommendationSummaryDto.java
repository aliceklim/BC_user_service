package school.faang.user_service.dto.recommendation;

import java.util.List;

/**
 * writtenByMe: the logged-in user recommended this person. writtenForMe: this person recommended them.
 * myRequest is what the logged-in user asked this person, if they can't ask again yet.
 */
public record RecommendationSummaryDto(boolean writtenByMe,
                                       boolean writtenForMe,
                                       RecommendationRequestDto myRequest,
                                       List<ConfirmedSkillDto> confirmedSkills) {
}
