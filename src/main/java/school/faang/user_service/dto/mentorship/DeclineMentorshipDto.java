package school.faang.user_service.dto.mentorship;

import jakarta.validation.constraints.Size;

public record DeclineMentorshipDto(
        @Size(max = 1000, message = "A reason can be at most 1000 characters")
        String reason) {
}
