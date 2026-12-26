package school.faang.user_service.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.user.UpdateProfileDto;
import school.faang.user_service.dto.user.UserDto;
import school.faang.user_service.entity.User;
import school.faang.user_service.mapper.MapperUserDto;
import school.faang.user_service.messaging.MessagePublisher;
import school.faang.user_service.messaging.events.ProfileViewEvent;
import school.faang.user_service.profile_pic_generator.ProfilePicGenerator;
import school.faang.user_service.repository.UserRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    private final UUID userId = new UUID(0L, 1L);
    private final UpdateProfileDto profile = new UpdateProfileDto("Ann", "Lee", "Hello", "Paris", 4);

    @Mock
    private UserRepository userRepository;
    @Mock
    private MapperUserDto userMapper;
    @Mock
    private MessagePublisher<ProfileViewEvent> messagePublisher;
    @Mock
    private UserContext userContext;
    @Mock
    private ProfilePicGenerator profilePicGenerator;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, List.of(), userMapper, messagePublisher, userContext,
                profilePicGenerator);
    }

    @Test
    void updatesOnlyProfileFields() {
        User user = User.builder().id(userId).name("Old").surname("Name").email("old@example.com").phone("+1").build();
        UserDto expected = UserDto.builder().id(userId).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userMapper.toDto(user)).thenReturn(expected);

        assertSame(expected, userService.updateProfile(userId, profile));

        assertEquals("Ann", user.getName());
        assertEquals("Lee", user.getSurname());
        assertEquals("Hello", user.getAboutMe());
        assertEquals("Paris", user.getCity());
        assertEquals(4, user.getExperience());
        assertEquals("old@example.com", user.getEmail());
        assertEquals("+1", user.getPhone());
    }

    @Test
    void doesNotUpdateUnknownUser() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> userService.updateProfile(userId, profile));
    }
}
