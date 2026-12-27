package school.faang.user_service.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import school.faang.user_service.dto.user.CreateProfileDto;
import school.faang.user_service.dto.user.UpdateProfileDto;
import school.faang.user_service.entity.contact.PreferredContact;
import school.faang.user_service.mapper.MapperUserDto;
import school.faang.user_service.messaging.MessagePublisher;
import school.faang.user_service.messaging.events.ProfileViewEvent;
import school.faang.user_service.dto.user.UserDto;
import school.faang.user_service.entity.Country;
import school.faang.user_service.entity.User;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.filter.user.UserFilterDto;
import school.faang.user_service.filter.user.UserFilter;
import school.faang.user_service.repository.CountryRepository;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.UserSearch;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class UserService {
    private static final int MAX_SEARCH_LENGTH = 100;

    private static final int MAX_EMAIL_LENGTH = 64;

    private final UserRepository userRepository;
    private final List<UserFilter> userFilters;
    private final MapperUserDto userMapper;
    private final MessagePublisher<ProfileViewEvent> profileViewEventMessagePublisher;
    private final CountryRepository countryRepository;

    /** Creates the profile of a user who has just signed up in Keycloak. */
    @Transactional
    public UserDto createProfile(UUID userId, String email, CreateProfileDto profile) {
        if (userRepository.existsById(userId)) {
            throw new DataValidationException("You already have a profile");
        }
        if (email == null || email.length() > MAX_EMAIL_LENGTH) {
            throw new DataValidationException("Your account needs an email of up to " + MAX_EMAIL_LENGTH + " characters");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DataValidationException("Another profile already uses this email");
        }
        Country country = countryRepository.findById(profile.countryId())
                .orElseThrow(() -> new DataValidationException("Unknown country"));

        User user = userRepository.save(User.builder()
                .id(userId)
                .username(email)
                .email(email)
                .name(profile.name())
                .surname(profile.surname())
                .aboutMe(profile.aboutMe())
                .city(profile.city())
                .country(country)
                .experience(profile.experience())
                .active(true)
                .build());

        return userMapper.toDtoWithContacts(user);
    }

    @Transactional(readOnly = true)
    public Page<UserDto> getUsers(String search, Pageable pageable) {
        if (search == null || search.isBlank()) {
            return userRepository.findAll(pageable).map(userMapper::toDto);
        }
        if (search.length() > MAX_SEARCH_LENGTH) {
            throw new DataValidationException("Search for at most " + MAX_SEARCH_LENGTH + " characters");
        }
        return userRepository.findAll(UserSearch.matching(search), pageable).map(userMapper::toDto);
    }

    @Transactional(readOnly = true)
    public Page<UserDto> getPremiumUsers(UserFilterDto userFilterDto, Pageable pageable) {
        return applyFilter(userRepository.findPremiumUsers(), userFilterDto, pageable);
    }

    private Page<UserDto> applyFilter(Stream<User> userList, UserFilterDto userFilterDto, Pageable pageable) {
        List<User> filteredUsers = userFilters.stream()
                .filter(userFilter -> userFilter.isApplicable(userFilterDto))
                .flatMap(userFilter -> userFilter.apply(userList, userFilterDto))
                .toList();

        int page = pageable.getPageNumber();
        int pageSize = pageable.getPageSize();
        int start = Math.min(page * pageSize, filteredUsers.size());
        int end = Math.min(start + pageSize, filteredUsers.size());
        List<UserDto> paginatedDtos = filteredUsers.subList(start, end).stream()
                .map(userMapper::toDto)
                .toList();

        return new PageImpl<>(paginatedDtos, pageable, filteredUsers.size());
    }

    @Transactional(readOnly = true)
    public UserDto getUser(UUID currentUserId , UUID userId) {
        String message = String.format("Entity with ID %s not found", userId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(message));
        // Reading by another service is not a profile view
        if (currentUserId != null) {
            profileViewEventMessagePublisher.publish(new ProfileViewEvent(currentUserId, userId,
                    PreferredContact.EMAIL));
        }
//        profileViewEventMessagePublisher.publish(new ProfileViewEvent(currentUserId, userId,
//                user.getContactPreference().getPreference()));

        return userId.equals(currentUserId) ? userMapper.toDtoWithContacts(user) : userMapper.toDto(user);
    }

    @Transactional
    public UserDto updateProfile(UUID userId, UpdateProfileDto profile) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(String.format("Entity with ID %s not found", userId)));

        user.setName(profile.name());
        user.setSurname(profile.surname());
        user.setAboutMe(profile.aboutMe());
        user.setCity(profile.city());
        user.setExperience(profile.experience());

        return userMapper.toDtoWithContacts(user);
    }
}
