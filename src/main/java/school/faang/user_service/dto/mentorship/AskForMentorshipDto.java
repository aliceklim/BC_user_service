package school.faang.user_service.dto.mentorship;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskForMentorshipDto(
        @NotBlank(message = "Write a few words")
        @Size(max = 1000, message = "A message can be at most 1000 characters")
        String message) {
}
