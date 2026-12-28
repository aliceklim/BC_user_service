package school.faang.user_service.dto.mentorship;

import java.util.List;
import java.util.UUID;

/** The mentors and mentees of a user. myRequest is what the logged-in user asked them, if they can't ask again yet. */
public record MentorshipDto(List<UUID> mentorIds, List<UUID> menteeIds, MentorshipRequestDto myRequest) {
}
