package school.faang.user_service.service.event;

import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.event.EventDto;
import school.faang.user_service.entity.User;
import school.faang.user_service.entity.event.Event;
import school.faang.user_service.exception.ActionNotPermittedException;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.mapper.EventMapper;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.event.EventParticipationRepository;
import school.faang.user_service.repository.event.EventRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {
    private static final LocalDateTime START = LocalDateTime.of(2030, 1, 1, 18, 0);

    private final UUID eventId = new UUID(0L, 1L);
    private final UUID ownerId = new UUID(0L, 2L);
    private final UserContext userContext = new UserContext();
    private final User owner = User.builder().id(ownerId).build();

    @Mock
    private UserRepository userRepository;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private EventParticipationRepository participationRepository;
    @Mock
    private EventMapper eventMapper;

    private EventService service;

    @BeforeEach
    void setUp() {
        service = new EventService(userRepository, eventRepository, participationRepository, eventMapper, userContext,
                List.of());
        userContext.setUserId(ownerId);
    }

    @Test
    void createsEventWithSavedOwnerAndWithoutSkills() {
        EventDto dto = EventDto.builder().userId(ownerId).startDate(START).endDate(START.plusHours(1)).build();
        Event event = Event.builder().id(eventId).build();
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(eventMapper.toEvent(dto)).thenReturn(event);

        service.create(dto);

        assertNull(event.getId(), "a sent ID must not overwrite another event");
        assertSame(owner, event.getOwner());
        assertEquals("", event.getDescription());
        assertEquals(List.of(), event.getRelatedSkills());
        verify(eventRepository).save(event);
    }

    @Test
    void doesNotCreateEventThatEndsBeforeItStarts() {
        EventDto dto = EventDto.builder().userId(ownerId).startDate(START).endDate(START).build();

        assertThrows(DataValidationException.class, () -> service.create(dto));
        verifyNoInteractions(eventRepository);
    }

    @Test
    void doesNotCreateEventForSomeoneElse() {
        EventDto dto = EventDto.builder().userId(new UUID(0L, 9L)).build();

        assertThrows(ActionNotPermittedException.class, () -> service.create(dto));
        verifyNoInteractions(eventRepository);
    }

    @Test
    void ownerDeletesEventTogetherWithRegistrations() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(Event.builder().owner(owner).build()));

        service.deleteEvent(eventId);

        InOrder order = inOrder(participationRepository, eventRepository);
        order.verify(participationRepository).unregisterAll(eventId);
        order.verify(eventRepository).deleteById(eventId);
    }

    @Test
    void othersCannotChangeOrDeleteEvent() {
        userContext.setUserId(new UUID(0L, 9L));
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(Event.builder().owner(owner).build()));

        assertThrows(ActionNotPermittedException.class, () -> service.deleteEvent(eventId));
        assertThrows(ActionNotPermittedException.class,
                () -> service.updateEvent(EventDto.builder().id(eventId).build()));
        verify(eventRepository, never()).deleteById(any());
        verify(eventRepository, never()).save(any());
    }
}
