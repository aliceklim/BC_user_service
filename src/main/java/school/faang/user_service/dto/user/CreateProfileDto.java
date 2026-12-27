package school.faang.user_service.dto.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** What a new user fills in at the first login. The ID and the email come from the login token. */
public record CreateProfileDto(@NotBlank @Size(max = 64) String name,
                               @NotBlank @Size(max = 64) String surname,
                               @Size(max = 500) String aboutMe,
                               @NotBlank @Size(max = 32) String city,
                               @NotNull UUID countryId,
                               @Min(0) @Max(5) Integer experience) {
}
