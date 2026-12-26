package school.faang.user_service.dto.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The parts of a profile that users can change themselves. Limits match CreateUserRequestDto and the users table. */
public record UpdateProfileDto(@NotBlank @Size(max = 64) String name,
                               @NotBlank @Size(max = 64) String surname,
                               @Size(max = 500) String aboutMe,
                               @NotBlank @Size(max = 32) String city,
                               @Min(0) @Max(5) Integer experience) {
}
