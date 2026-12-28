package school.faang.user_service.service.recommendation;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.recommendation.RecommendationDto;
import school.faang.user_service.dto.recommendation.SaveRecommendationDto;
import school.faang.user_service.entity.Skill;
import school.faang.user_service.entity.User;
import school.faang.user_service.entity.recommendation.Recommendation;
import school.faang.user_service.entity.recommendation.SkillOffer;
import school.faang.user_service.exception.ActionNotPermittedException;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.mapper.recommendation.RecommendationMapper;
import school.faang.user_service.messaging.RecommendationEventPublisher;
import school.faang.user_service.messaging.achievement.ActivityChanged;
import school.faang.user_service.messaging.achievement.ActivityType;
import school.faang.user_service.messaging.notification.NotificationEvent;
import school.faang.user_service.messaging.notification.NotificationType;
import school.faang.user_service.repository.SkillRepository;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.recommendation.RecommendationRepository;
import school.faang.user_service.repository.recommendation.RecommendationRequestRepository;
import school.faang.user_service.repository.recommendation.SkillOfferRepository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {
    private final User author = User.builder().id(new UUID(0L, 1L)).build();
    private final User receiver = User.builder().id(new UUID(0L, 2L)).build();
    private final UUID recommendationId = new UUID(0L, 7L);
    private final Skill java = Skill.builder().id(new UUID(0L, 11L)).title("Java").build();
    private final Skill kafka = Skill.builder().id(new UUID(0L, 12L)).title("Kafka").build();
    private final UserContext userContext = new UserContext();

    @Mock
    private RecommendationRepository recommendationRepository;
    @Mock
    private RecommendationRequestRepository requestRepository;
    @Mock
    private RecommendationRequestService requestService;
    @Mock
    private SkillOfferRepository skillOfferRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RecommendationEventPublisher eventPublisher;
    @Mock
    private ApplicationEventPublisher events;

    private RecommendationService service;

    @BeforeEach
    void setUp() {
        service = new RecommendationService(recommendationRepository, requestRepository, requestService,
                skillOfferRepository, skillRepository, userRepository, Mappers.getMapper(RecommendationMapper.class), eventPublisher, userContext, events);
        userContext.setUserId(author.getId());
    }

    @Test
    void writesRecommendationAsLoggedInUser() {
        when(userRepository.findById(author.getId())).thenReturn(Optional.of(author));
        when(userRepository.findById(receiver.getId())).thenReturn(Optional.of(receiver));
        when(skillRepository.findAllByUserId(receiver.getId())).thenReturn(List.of(java, kafka));
        when(recommendationRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        RecommendationDto saved = service.save(receiver.getId(), dto(" Great ", java));

        assertEquals("Great", saved.content());
        assertEquals(author.getId(), saved.authorId());
        assertEquals(receiver.getId(), saved.receiverId());
        assertEquals(List.of(java.getId()), saved.confirmedSkillIds());
        verify(eventPublisher).publish(any());
        // The one who asked is the receiver of the recommendation
        verify(requestRepository).close(receiver.getId(), author.getId(), saved.id());
        verify(events).publishEvent(argThat((Object sent) -> sent instanceof NotificationEvent event && event.type() == NotificationType.RECOMMENDED
                && event.receiverId().equals(receiver.getId()) && event.actorId().equals(author.getId())));
        verify(events).publishEvent(new ActivityChanged(ActivityType.RECOMMENDATIONS, receiver.getId()));
    }

    @Test
    void changesExistingRecommendationInsteadOfAddingAnother() {
        Recommendation existing = existing();
        SkillOffer javaOffer = existing.getSkillOffers().get(0);
        when(userRepository.findById(receiver.getId())).thenReturn(Optional.of(receiver));
        when(recommendationRepository.findByAuthorIdAndReceiverId(author.getId(), receiver.getId()))
                .thenReturn(Optional.of(existing));
        when(skillRepository.findAllByUserId(receiver.getId())).thenReturn(List.of(java, kafka));
        when(recommendationRepository.save(existing)).thenReturn(existing);

        assertEquals(List.of(java.getId(), kafka.getId()),
                service.save(receiver.getId(), dto("Better", java, kafka)).confirmedSkillIds());
        assertSame(javaOffer, existing.getSkillOffers().get(0));
        assertEquals("Better", existing.getContent());

        assertEquals(List.of(kafka.getId()),
                service.save(receiver.getId(), dto("Better", kafka)).confirmedSkillIds());
        verifyNoInteractions(eventPublisher, events);
    }

    @Test
    void cannotRecommendYourselfOrUnknownPerson() {
        when(userRepository.findById(receiver.getId())).thenReturn(Optional.empty());

        assertThrows(DataValidationException.class, () -> service.save(author.getId(), dto("I'm great")));
        assertThrows(EntityNotFoundException.class, () -> service.save(receiver.getId(), dto("Great")));
        verify(recommendationRepository, never()).save(any());
    }

    @Test
    void cannotConfirmSkillThePersonDoesNotHave() {
        when(userRepository.findById(author.getId())).thenReturn(Optional.of(author));
        when(userRepository.findById(receiver.getId())).thenReturn(Optional.of(receiver));
        when(skillRepository.findAllByUserId(receiver.getId())).thenReturn(List.of(java));

        assertThrows(DataValidationException.class, () -> service.save(receiver.getId(), dto("Great", kafka)));
        verify(recommendationRepository, never()).save(any());
    }

    @Test
    void authorAndReceiverCanDelete() {
        Recommendation existing = existing();
        when(recommendationRepository.findByIdAndReceiverId(recommendationId, receiver.getId()))
                .thenReturn(Optional.of(existing));

        service.delete(receiver.getId(), recommendationId);
        userContext.setUserId(receiver.getId());
        service.delete(receiver.getId(), recommendationId);

        verify(recommendationRepository, times(2)).delete(existing);
        verify(events, times(2)).publishEvent(new ActivityChanged(ActivityType.RECOMMENDATIONS, receiver.getId()));
    }

    @Test
    void othersCannotDelete() {
        when(recommendationRepository.findByIdAndReceiverId(recommendationId, receiver.getId()))
                .thenReturn(Optional.of(existing()));
        userContext.setUserId(new UUID(0L, 9L));

        assertThrows(ActionNotPermittedException.class, () -> service.delete(receiver.getId(), recommendationId));
        verify(recommendationRepository, never()).delete(any());
    }

    private Recommendation existing() {
        Recommendation recommendation = Recommendation.builder().id(recommendationId).author(author)
                .receiver(receiver).content("Good").skillOffers(new ArrayList<>()).build();
        recommendation.addSkillOffer(SkillOffer.builder().skill(java).recommendation(recommendation).build());
        return recommendation;
    }

    private SaveRecommendationDto dto(String content, Skill... skills) {
        return new SaveRecommendationDto(content,
                Set.copyOf(Arrays.stream(skills).map(Skill::getId).toList()));
    }
}
