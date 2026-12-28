package school.faang.user_service.service.recommendation;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.recommendation.RecommendationRequestDto;
import school.faang.user_service.entity.RequestStatus;
import school.faang.user_service.entity.Skill;
import school.faang.user_service.entity.User;
import school.faang.user_service.entity.recommendation.RecommendationRequest;
import school.faang.user_service.entity.recommendation.SkillRequest;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.messaging.notification.NotificationEvent;
import school.faang.user_service.messaging.notification.NotificationType;
import school.faang.user_service.repository.SkillRepository;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.recommendation.RecommendationRepository;
import school.faang.user_service.repository.recommendation.RecommendationRequestRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendationRequestServiceTest {
    private static final UUID ALICE = new UUID(0L, 1L);
    private static final UUID BOB = new UUID(0L, 2L);
    private static final UUID REQUEST = new UUID(0L, 3L);
    private static final UUID JAVA = new UUID(0L, 11L);
    private static final LocalDateTime DECLINED_AT = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Mock
    private RecommendationRequestRepository requestRepository;
    @Mock
    private RecommendationRepository recommendationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private ApplicationEventPublisher events;
    private final UserContext userContext = new UserContext();
    private RecommendationRequestService service;

    @BeforeEach
    void setUp() {
        service = new RecommendationRequestService(requestRepository, recommendationRepository, userRepository,
                skillRepository, userContext, events);
        userContext.setUserId(ALICE);
        when(userRepository.existsById(ALICE)).thenReturn(true);
        when(userRepository.existsById(BOB)).thenReturn(true);
        when(skillRepository.findAllByUserId(ALICE)).thenReturn(List.of(Skill.builder().id(JAVA).build()));
        when(requestRepository.ask(any(), any(), any(), any())).thenReturn(1);
    }

    @Test
    void asksWithSkillsAndTellsTheOtherPerson() {
        service.ask(BOB, " Please ", Set.of(JAVA));

        ArgumentCaptor<UUID> requestId = ArgumentCaptor.forClass(UUID.class);
        verify(requestRepository).ask(requestId.capture(), eq(ALICE), eq(BOB), eq("Please"));
        verify(requestRepository).addSkill(requestId.getValue(), JAVA);
        verifyTold(NotificationType.RECOMMENDATION_REQUESTED, BOB, ALICE);
    }

    @Test
    void skillsAreOptionalButMustBeYourOwn() {
        service.ask(BOB, "Please", null);
        verify(requestRepository, never()).addSkill(any(), any());

        assertEquals("You can only choose skills from your profile", assertThrows(DataValidationException.class,
                () -> service.ask(BOB, "Please", Set.of(new UUID(0L, 12L)))).getMessage());
    }

    @Test
    void refusesToAskTwice() {
        when(requestRepository.ask(any(), any(), any(), any())).thenReturn(0);

        assertRefused("You already asked this person", BOB);
        verify(requestRepository, never()).addSkill(any(), any());
    }

    @Test
    void refusesToAskYourselfOrSomeoneWhoRecommendedYou() {
        when(recommendationRepository.existsByAuthorIdAndReceiverId(BOB, ALICE)).thenReturn(true);

        assertRefused("You can't recommend yourself", ALICE);
        assertRefused("This person already recommended you", BOB);
        verify(requestRepository, never()).ask(any(), any(), any(), any());
    }

    @Test
    void refusesToAskAgainSoonAfterANo() {
        when(requestRepository.findCurrentlySentBy(eq(ALICE), any()))
                .thenReturn(List.of(request(RequestStatus.REJECTED)));

        assertRefused("You can ask this person again on 1 June 2027", BOB);
        verify(requestRepository, never()).ask(any(), any(), any(), any());
    }

    @Test
    void refusesToAskUnknownPerson() {
        assertThrows(EntityNotFoundException.class, () -> service.ask(new UUID(0L, 9L), "Please", null));
        verifyNoInteractions(events);
    }

    @Test
    void declinesAndTellsTheOneWhoAsked() {
        userContext.setUserId(BOB);
        when(requestRepository.findByIdAndReceiverIdAndStatus(REQUEST, BOB, RequestStatus.PENDING))
                .thenReturn(Optional.of(request(RequestStatus.PENDING)));
        when(requestRepository.decline(eq(REQUEST), any(), any())).thenReturn(1);

        service.decline(REQUEST, "  ");

        verify(requestRepository).decline(eq(REQUEST), eq(null), any());
        verifyTold(NotificationType.RECOMMENDATION_DECLINED, ALICE, BOB);
    }

    @Test
    void nobodyElseCanDeclineAndNobodyTwice() {
        assertThrows(EntityNotFoundException.class, () -> service.decline(REQUEST, null));

        // It was answered or taken back between the two queries
        when(requestRepository.findByIdAndReceiverIdAndStatus(REQUEST, ALICE, RequestStatus.PENDING))
                .thenReturn(Optional.of(request(RequestStatus.PENDING)));
        assertThrows(EntityNotFoundException.class, () -> service.decline(REQUEST, null));

        verifyNoInteractions(events);
    }

    @Test
    void showsWhenToAskAgainOnlyForDeclinedRequests() {
        when(requestRepository.findCurrentlySentBy(eq(ALICE), any()))
                .thenReturn(List.of(request(RequestStatus.REJECTED)));
        RecommendationRequestDto declined = service.findOwnRequestTo(BOB).orElseThrow();
        assertEquals(DECLINED_AT.plusMonths(6), declined.askAgainAt());
        assertEquals(List.of(JAVA), declined.skillIds());

        when(requestRepository.findCurrentlySentBy(eq(ALICE), any()))
                .thenReturn(List.of(request(RequestStatus.PENDING)));
        assertNull(service.findOwnRequestTo(BOB).orElseThrow().askAgainAt());
        assertTrue(service.findOwnRequestTo(ALICE).isEmpty());
    }

    private void assertRefused(String reason, UUID authorId) {
        assertEquals(reason, assertThrows(DataValidationException.class,
                () -> service.ask(authorId, "Please", Set.of(JAVA))).getMessage());
        verifyNoInteractions(events);
    }

    private void verifyTold(NotificationType type, UUID receiverId, UUID actorId) {
        verify(events).publishEvent(argThat((Object sent) -> sent instanceof NotificationEvent event
                && event.type() == type && event.receiverId().equals(receiverId) && event.actorId().equals(actorId)));
    }

    private static RecommendationRequest request(RequestStatus status) {
        RecommendationRequest request = new RecommendationRequest();
        request.setId(REQUEST);
        request.setRequester(User.builder().id(ALICE).build());
        request.setReceiver(User.builder().id(BOB).build());
        request.setMessage("Please");
        request.setStatus(status);
        request.setCreatedAt(DECLINED_AT);
        request.setUpdatedAt(DECLINED_AT);
        request.setSkills(List.of(new SkillRequest(null, null, Skill.builder().id(JAVA).build())));
        return request;
    }
}
