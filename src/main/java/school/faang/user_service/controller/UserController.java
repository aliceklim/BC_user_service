package school.faang.user_service.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.user.CreateProfileDto;
import school.faang.user_service.dto.user.UpdateProfileDto;
import school.faang.user_service.dto.user.UserDto;
import school.faang.user_service.filter.user.UserFilterDto;
import school.faang.user_service.service.UserService;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final UserContext userContext;

    @GetMapping("/premium")
    public ResponseEntity<Page<UserDto>> getPremiumUsers(@RequestBody UserFilterDto userFilterDto, Pageable pageable) {
        Page<UserDto> users = userService.getPremiumUsers(userFilterDto, pageable);
        return ResponseEntity.ok(users);
    }

    @GetMapping
    public Page<UserDto> getUsers(@Parameter(description = "Words to find in names, cities, countries and skills")
                                  @RequestParam(required = false) String search,
                                  @ParameterObject
                                  @PageableDefault(size = 20, sort = {"name", "surname", "id"}) Pageable pageable) {
        return userService.getUsers(search, pageable);
    }

    @GetMapping("/{userId}")
    public UserDto getUser(@PathVariable UUID userId) {
        return userService.getUser(userContext.getUserId(), userId);
    }

    /** Creates the profile after the first login. */
    @PostMapping("/me")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto createProfile(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token,
                                 @RequestBody @Valid CreateProfileDto profile) {
        return userService.createProfile(userContext.getUserId(), token.getClaimAsString("email"), profile);
    }

    /** Changes the profile of the logged-in user, so nobody can edit someone else's. */
    @PutMapping("/me")
    public UserDto updateProfile(@RequestBody @Valid UpdateProfileDto profile) {
        return userService.updateProfile(userContext.getUserId(), profile);
    }
}
