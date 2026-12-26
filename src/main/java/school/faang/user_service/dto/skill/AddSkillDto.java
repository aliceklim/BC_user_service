package school.faang.user_service.dto.skill;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddSkillDto(
        @NotBlank(message = "Title can't be empty")
        @Size(max = 64, message = "Title must be at most 64 characters")
        String title
) {
}
