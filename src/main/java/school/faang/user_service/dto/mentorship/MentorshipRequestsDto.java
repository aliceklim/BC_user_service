package school.faang.user_service.dto.mentorship;

import java.util.List;

/** Received ones wait for your answer. Sent ones are open or were declined not long ago. */
public record MentorshipRequestsDto(List<MentorshipRequestDto> received, List<MentorshipRequestDto> sent) {
}
