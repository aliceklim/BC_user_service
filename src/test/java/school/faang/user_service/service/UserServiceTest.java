package school.faang.user_service.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import school.faang.user_service.dto.user.UpdateProfileDto;
import school.faang.user_service.dto.user.UserDto;
import school.faang.user_service.dto.user.CreateProfileDto;
import school.faang.user_service.entity.Country;
import school.faang.user_service.entity.User;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.mapper.MapperUserDto;
import school.faang.user_service.messaging.MessagePublisher;
import school.faang.user_service.messaging.events.ProfileViewEvent;
import school.faang.user_service.repository.CountryRepository;
import school.faang.user_service.repository.UserRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.any;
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
    private CountryRepository countryRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, List.of(), userMapper, messagePublisher, countryRepository);
    }

    @Test
    void updatesOnlyProfileFields() {
        User user = User.builder().id(userId).name("Old").surname("Name").email("old@example.com").phone("+1").build();
        UserDto expected = UserDto.builder().id(userId).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userMapper.toDtoWithContacts(user)).thenReturn(expected);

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

    @Test
    void createsProfileWithIdAndEmailFromLogin() {
        Country country = Country.builder().id(new UUID(0L, 9L)).title("Italy").build();
        when(countryRepository.findById(country.getId())).thenReturn(Optional.of(country));
        when(userRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        userService.createProfile(userId, "ann@example.com", newProfile(country.getId()));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals(userId, saved.getValue().getId());
        assertEquals("ann@example.com", saved.getValue().getEmail());
        assertEquals("Ann", saved.getValue().getName());
        assertSame(country, saved.getValue().getCountry());
    }

    @Test
    void doesNotCreateSecondProfile() {
        when(userRepository.existsById(userId)).thenReturn(true);

        assertThrows(DataValidationException.class,
                () -> userService.createProfile(userId, "ann@example.com", newProfile(userId)));
        verify(userRepository, never()).save(any());
    }

    @Test
    void doesNotCreateProfileWithEmailOfSomeoneElse() {
        when(userRepository.existsByEmail("bob@example.com")).thenReturn(true);

        assertThrows(DataValidationException.class,
                () -> userService.createProfile(userId, "bob@example.com", newProfile(userId)));
        verify(userRepository, never()).save(any());
    }

    @Test
    void onlyOwnerSeesContacts() {
        User user = new User();
        UserDto own = UserDto.builder().email("ann@example.com").build();
        UserDto shared = UserDto.builder().build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userMapper.toDtoWithContacts(user)).thenReturn(own);
        when(userMapper.toDto(user)).thenReturn(shared);

        assertSame(own, userService.getUser(userId, userId));
        assertSame(shared, userService.getUser(new UUID(0L, 2L), userId));
        assertSame(shared, userService.getUser(null, userId));
    }

    @Test
    void readingByAnotherServiceIsNotAProfileView() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(new User()));

        userService.getUser(null, userId);

        verifyNoInteractions(messagePublisher);
    }

    private CreateProfileDto newProfile(UUID countryId) {
        return new CreateProfileDto("Ann", "Lee", null, "Rome", countryId, 2);
    }
}
