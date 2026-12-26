package school.faang.user_service.service.event;

import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import school.faang.user_service.common_messages.ErrorMessagesForEvent;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.user.UserDto;
import school.faang.user_service.entity.User;
import school.faang.user_service.entity.event.Event;
import school.faang.user_service.entity.event.EventStatus;
import school.faang.user_service.exception.RegistrationUserForEventException;
import school.faang.user_service.mapper.MapperUserDto;
import school.faang.user_service.repository.event.EventParticipationRepository;
import school.faang.user_service.repository.event.EventRepository;

import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static school.faang.user_service.common_messages.ErrorMessagesForEvent.USER_IS_ALREADY_REGISTERED_FORMAT;
import static school.faang.user_service.common_messages.ErrorMessagesForEvent.USER_IS_NOT_REGISTERED_FORMAT;

@Service
@RequiredArgsConstructor
public class EventParticipationService {
    private final EventParticipationRepository eventParticipationRepository;
    private final EventRepository eventRepository;
    private final MapperUserDto mapper;
    private final UserContext userContext;

    @Transactional
    public void registerParticipant(UUID eventId, UUID userId) {
        validateInputData(eventId, userId);
        Event event = findOpenEvent(eventId);
        List<User> users = getParticipantsByEventId(eventId);

        if (isUserRegisteredForEvent(users, userId)) {
            String errorMessage = MessageFormat.format(USER_IS_ALREADY_REGISTERED_FORMAT, userId, eventId);
            throw new RegistrationUserForEventException(errorMessage);
        }

        if (users.size() >= event.getMaxAttendees()) {
            throw new RegistrationUserForEventException("This event is full");
        }

        eventParticipationRepository.register(eventId, userId);
    }

    @Transactional
    public void unregisterParticipant(UUID eventId, UUID userId) {
        validateInputData(eventId, userId);
        List<User> users = getParticipantsByEventId(eventId);

        if (!isUserRegisteredForEvent(users, userId)) {
            String errorMessage = MessageFormat.format(USER_IS_NOT_REGISTERED_FORMAT, userId, eventId);
            throw new RegistrationUserForEventException(errorMessage);
        }

        eventParticipationRepository.unregister(eventId, userId);
    }

    public List<UserDto> getParticipant(UUID eventId) {
        validateEventId(eventId);
        return getParticipantsByEventId(eventId).stream().map(mapper::toDto).toList();
    }

    public long getParticipantsCount(UUID eventId) {
        validateEventId(eventId);
        return eventParticipationRepository.countParticipants(eventId);
    }

    private List<User> getParticipantsByEventId(UUID eventId) {
        return eventParticipationRepository.findAllParticipantsByEventId(eventId);
    }

    private boolean isUserRegisteredForEvent(List<User> users, UUID userId) {
        return users.stream()
                .anyMatch(curUser -> curUser.getId().equals(userId));
    }

    private Event findOpenEvent(UUID eventId) {
        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new EntityNotFoundException(String.format("Event %s not found", eventId)));
        boolean isClosed = event.getStatus() == EventStatus.CANCELED || event.getStatus() == EventStatus.COMPLETED
                || event.getEndDate().isBefore(LocalDateTime.now());
        if (isClosed) {
            throw new RegistrationUserForEventException("Registration for this event is closed");
        }
        return event;
    }

    private void validateInputData(UUID eventId, UUID userId) {
        validateEventId(eventId);
        validateUserId(userId);
        userContext.requireCurrentUser(userId);
    }

    private void validateEventId(UUID eventId) {
        if (eventId == null) {
            String errorMessage = ErrorMessagesForEvent.EVENT_ID_IS_NULL;
            throw new RegistrationUserForEventException(errorMessage);
        }
    }

    private void validateUserId(UUID userId) {
        if (userId == null) {
            String errorMessage = ErrorMessagesForEvent.USER_ID_IS_NULL;
            throw new RegistrationUserForEventException(errorMessage);
        }
    }
}
