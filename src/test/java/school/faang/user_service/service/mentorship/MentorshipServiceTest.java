package school.faang.user_service.service.mentorship;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.mentorship.MentorshipRequestDto;
import school.faang.user_service.entity.MentorshipRequest;
import school.faang.user_service.entity.RequestStatus;
import school.faang.user_service.entity.User;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.messaging.notification.NotificationEvent;
import school.faang.user_service.messaging.notification.NotificationType;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.mentorship.MentorshipRepository;
import school.faang.user_service.repository.mentorship.MentorshipRequestRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MentorshipServiceTest {
    private static final UUID ALICE = new UUID(0L, 1L);
    private static final UUID BOB = new UUID(0L, 2L);
    private static final UUID REQUEST = new UUID(0L, 3L);
    private static final LocalDateTime DECLINED_AT = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Mock
    private MentorshipRepository mentorshipRepository;
    @Mock
    private MentorshipRequestRepository requestRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ApplicationEventPublisher events;
    private final UserContext userContext = new UserContext();
    private MentorshipService service;

    @BeforeEach
    void setUp() {
        service = new MentorshipService(mentorshipRepository, requestRepository, userRepository, userContext, events);
        userContext.setUserId(ALICE);
        when(userRepository.existsById(ALICE)).thenReturn(true);
        when(userRepository.existsById(BOB)).thenReturn(true);
    }

    @Test
    void asksAndTellsTheOtherPerson() {
        when(requestRepository.ask(ALICE, BOB, "Teach me Kafka")).thenReturn(1);

        service.ask(BOB, " Teach me Kafka ");

        verifyTold(NotificationType.MENTORSHIP_REQUESTED, BOB, ALICE);
    }

    @Test
    void refusesToAskTwice() {
        when(requestRepository.ask(ALICE, BOB, "Please")).thenReturn(0);

        assertRefused("You already asked this person", BOB);
    }

    @Test
    void refusesToAskYourselfOrYourMentor() {
        when(mentorshipRepository.isMentorOf(BOB, ALICE)).thenReturn(true);

        assertRefused("You can't be your own mentor", ALICE);
        assertRefused("This person is already your mentor", BOB);
        verify(requestRepository, never()).ask(any(), any(), any());
    }

    @Test
    void refusesToAskAgainSoonAfterANo() {
        when(requestRepository.findCurrentlySentBy(eq(ALICE), any())).thenReturn(List.of(declined()));

        assertRefused("You can ask this person again on 1 March 2027", BOB);
        verify(requestRepository, never()).ask(any(), any(), any());
    }

    @Test
    void refusesToAskUnknownPerson() {
        assertThrows(EntityNotFoundException.class, () -> service.ask(new UUID(0L, 9L), "Please"));
        verifyNoInteractions(events);
    }

    @Test
    void acceptingMakesThemMentorAndMentee() {
        userContext.setUserId(BOB);
        when(requestRepository.findByIdAndReceiverIdAndStatus(REQUEST, BOB, RequestStatus.PENDING))
                .thenReturn(Optional.of(request(RequestStatus.PENDING)));
        when(requestRepository.answer(eq(REQUEST), eq(RequestStatus.ACCEPTED), eq(null), any())).thenReturn(1);

        service.accept(REQUEST);

        verify(mentorshipRepository).start(BOB, ALICE);
        verifyTold(NotificationType.MENTORSHIP_ACCEPTED, ALICE, BOB);
    }

    @Test
    void decliningKeepsTheReasonOnlyWhenThereIsOne() {
        userContext.setUserId(BOB);
        when(requestRepository.findByIdAndReceiverIdAndStatus(REQUEST, BOB, RequestStatus.PENDING))
                .thenReturn(Optional.of(request(RequestStatus.PENDING)));
        when(requestRepository.answer(eq(REQUEST), eq(RequestStatus.REJECTED), any(), any())).thenReturn(1);

        service.decline(REQUEST, "  ");

        verify(requestRepository).answer(eq(REQUEST), eq(RequestStatus.REJECTED), eq(null), any());
        verify(mentorshipRepository, never()).start(any(), any());
        verifyTold(NotificationType.MENTORSHIP_DECLINED, ALICE, BOB);
    }

    @Test
    void nobodyElseCanAnswerAndNobodyTwice() {
        assertThrows(EntityNotFoundException.class, () -> service.accept(REQUEST));
        assertThrows(EntityNotFoundException.class, () -> service.decline(REQUEST, null));

        // Someone answered or took it back between the two queries
        when(requestRepository.findByIdAndReceiverIdAndStatus(REQUEST, ALICE, RequestStatus.PENDING))
                .thenReturn(Optional.of(request(RequestStatus.PENDING)));
        assertThrows(EntityNotFoundException.class, () -> service.accept(REQUEST));

        verifyNoInteractions(mentorshipRepository, events);
    }

    @Test
    void endsTheRightMentorship() {
        service.endWithMentor(BOB);
        verify(mentorshipRepository).end(BOB, ALICE);

        service.endWithMentee(BOB);
        verify(mentorshipRepository).end(ALICE, BOB);
    }

    @Test
    void showsWhenToAskAgainOnlyForDeclinedRequests() {
        when(requestRepository.findCurrentlySentBy(eq(ALICE), any())).thenReturn(List.of(declined()));
        MentorshipRequestDto declined = service.getMentorship(BOB).myRequest();
        assertEquals("No time", declined.declineReason());
        assertEquals(DECLINED_AT.plusMonths(3), declined.askAgainAt());

        when(requestRepository.findCurrentlySentBy(eq(ALICE), any()))
                .thenReturn(List.of(request(RequestStatus.PENDING)));
        assertNull(service.getMentorship(BOB).myRequest().askAgainAt());
        assertNull(service.getMentorship(ALICE).myRequest());
    }

    private void assertRefused(String reason, UUID mentorId) {
        assertEquals(reason,
                assertThrows(DataValidationException.class, () -> service.ask(mentorId, "Please")).getMessage());
        verifyNoInteractions(events);
    }

    private void verifyTold(NotificationType type, UUID receiverId, UUID actorId) {
        verify(events).publishEvent(argThat((Object sent) -> sent instanceof NotificationEvent event
                && event.type() == type && event.receiverId().equals(receiverId) && event.actorId().equals(actorId)));
    }

    private static MentorshipRequest request(RequestStatus status) {
        return new MentorshipRequest(REQUEST, "Please", User.builder().id(ALICE).build(),
                User.builder().id(BOB).build(), status, null, DECLINED_AT, DECLINED_AT);
    }

    private static MentorshipRequest declined() {
        MentorshipRequest request = request(RequestStatus.REJECTED);
        request.setRejectionReason("No time");
        return request;
    }
}
