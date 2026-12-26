package school.faang.user_service.service.event;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.entity.User;
import school.faang.user_service.entity.event.Event;
import school.faang.user_service.entity.event.EventStatus;
import school.faang.user_service.exception.ActionNotPermittedException;
import school.faang.user_service.exception.RegistrationUserForEventException;
import school.faang.user_service.mapper.MapperUserDto;
import school.faang.user_service.repository.event.EventParticipationRepository;
import school.faang.user_service.repository.event.EventRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventParticipationServiceTest {
    private final UUID eventId = new UUID(0L, 1L);
    private final UUID userId = new UUID(0L, 2L);
    private final UUID otherUserId = new UUID(0L, 3L);
    private final UserContext userContext = new UserContext();

    @Mock
    private EventParticipationRepository participationRepository;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private MapperUserDto mapper;

    private EventParticipationService service;
    private Event event;

    @BeforeEach
    void setUp() {
        service = new EventParticipationService(participationRepository, eventRepository, mapper, userContext);
        userContext.setUserId(userId);
        event = Event.builder().id(eventId).maxAttendees(1).status(EventStatus.PLANNED)
                .endDate(LocalDateTime.now().plusDays(1)).build();
    }

    @Test
    void registersForOpenEvent() {
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
        when(participationRepository.findAllParticipantsByEventId(eventId)).thenReturn(List.of());

        service.registerParticipant(eventId, userId);

        verify(participationRepository).register(eventId, userId);
    }

    @Test
    void doesNotRegisterWhenFull() {
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
        when(participationRepository.findAllParticipantsByEventId(eventId)).thenReturn(List.of(user(otherUserId)));

        assertNotRegistered(RegistrationUserForEventException.class, userId);
    }

    @Test
    void doesNotRegisterTwice() {
        event.setMaxAttendees(5);
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));
        // Another UUID object with the same value, as the database would return
        when(participationRepository.findAllParticipantsByEventId(eventId))
                .thenReturn(List.of(user(new UUID(0L, 2L))));

        assertNotRegistered(RegistrationUserForEventException.class, userId);
    }

    @Test
    void doesNotRegisterForPastOrCanceledEvent() {
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(event));

        event.setStatus(EventStatus.CANCELED);
        assertNotRegistered(RegistrationUserForEventException.class, userId);

        event.setStatus(EventStatus.PLANNED);
        event.setEndDate(LocalDateTime.now().minusDays(1));
        assertNotRegistered(RegistrationUserForEventException.class, userId);
    }

    @Test
    void doesNotRegisterForUnknownEvent() {
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.empty());

        assertNotRegistered(EntityNotFoundException.class, userId);
    }

    @Test
    void cannotRegisterOrUnregisterSomeoneElse() {
        assertNotRegistered(ActionNotPermittedException.class, otherUserId);
        assertThrows(ActionNotPermittedException.class, () -> service.unregisterParticipant(eventId, otherUserId));
        verify(participationRepository, never()).unregister(any(), any());
    }

    @Test
    void unregistersParticipant() {
        when(participationRepository.findAllParticipantsByEventId(eventId))
                .thenReturn(List.of(user(new UUID(0L, 2L))));

        service.unregisterParticipant(eventId, userId);

        verify(participationRepository).unregister(eventId, userId);
    }

    private void assertNotRegistered(Class<? extends Exception> reason, UUID participantId) {
        assertThrows(reason, () -> service.registerParticipant(eventId, participantId));
        verify(participationRepository, never()).register(any(), any());
    }

    private User user(UUID id) {
        return User.builder().id(id).build();
    }
}
