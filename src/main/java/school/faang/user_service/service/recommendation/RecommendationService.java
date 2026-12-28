package school.faang.user_service.service.recommendation;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.recommendation.RecommendationDto;
import school.faang.user_service.dto.recommendation.RecommendationSummaryDto;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Everyone can write one recommendation for each other user, and confirm skills that user has. */
@Service
@RequiredArgsConstructor
public class RecommendationService {
    private static final int PAGE_SIZE = 10;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final RecommendationRepository recommendationRepository;
    private final RecommendationRequestRepository requestRepository;
    private final RecommendationRequestService requestService;
    private final SkillOfferRepository skillOfferRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;
    private final RecommendationMapper recommendationMapper;
    private final RecommendationEventPublisher eventPublisher;
    private final UserContext userContext;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public Page<RecommendationDto> getReceived(UUID receiverId, int page) {
        return recommendationRepository.findAllByReceiverId(receiverId, PageRequest.of(page, PAGE_SIZE, NEWEST_FIRST))
                .map(recommendationMapper::toDto);
    }

    @Transactional(readOnly = true)
    public RecommendationSummaryDto getSummary(UUID receiverId) {
        UUID userId = userContext.getUserId();
        return new RecommendationSummaryDto(
                recommendationRepository.existsByAuthorIdAndReceiverId(userId, receiverId),
                recommendationRepository.existsByAuthorIdAndReceiverId(receiverId, userId),
                requestService.findOwnRequestTo(receiverId).orElse(null),
                skillOfferRepository.countConfirmedSkills(receiverId));
    }

    /** Writes the recommendation of the logged-in user, or changes it if there is one already. */
    @Transactional
    public RecommendationDto save(UUID receiverId, SaveRecommendationDto dto) {
        UUID authorId = userContext.getUserId();
        if (receiverId.equals(authorId)) {
            throw new DataValidationException("You can't recommend yourself");
        }
        User receiver = findUser(receiverId);
        Recommendation recommendation = recommendationRepository.findByAuthorIdAndReceiverId(authorId, receiverId)
                .orElseGet(() -> Recommendation.builder()
                        .author(findUser(authorId))
                        .receiver(receiver)
                        .skillOffers(new ArrayList<>())
                        .build());
        boolean isNew = recommendation.getId() == null;

        recommendation.setContent(dto.content().trim());
        confirmSkills(recommendation, dto.confirmedSkillIds() == null ? Set.of() : dto.confirmedSkillIds());
        Recommendation saved = recommendationRepository.save(recommendation);
        requestRepository.close(receiverId, authorId, saved.getId());
        if (isNew) {
            eventPublisher.publish(saved);
            events.publishEvent(new NotificationEvent(NotificationType.RECOMMENDED, receiverId, authorId));
            events.publishEvent(new ActivityChanged(ActivityType.RECOMMENDATIONS, receiverId));
        }
        return recommendationMapper.toDto(saved);
    }

    /** The receiver can delete it too, so that nobody is stuck with an unkind text on their profile. */
    @Transactional
    public void delete(UUID receiverId, UUID recommendationId) {
        Recommendation recommendation = recommendationRepository.findByIdAndReceiverId(recommendationId, receiverId)
                .orElseThrow(() -> new EntityNotFoundException(
                        String.format("Recommendation %s not found", recommendationId)));
        UUID userId = userContext.getUserId();
        if (!userId.equals(receiverId) && !userId.equals(recommendation.getAuthor().getId())) {
            throw new ActionNotPermittedException("Only the author and the receiver can delete a recommendation");
        }
        recommendationRepository.delete(recommendation);
        events.publishEvent(new ActivityChanged(ActivityType.RECOMMENDATIONS, receiverId));
    }

    private void confirmSkills(Recommendation recommendation, Set<UUID> skillIds) {
        List<Skill> confirmed = skillRepository.findAllByUserId(recommendation.getReceiver().getId()).stream()
                .filter(skill -> skillIds.contains(skill.getId()))
                .toList();
        if (confirmed.size() != skillIds.size()) {
            throw new DataValidationException("You can only confirm skills this person has");
        }
        List<SkillOffer> offers = recommendation.getSkillOffers();
        offers.removeIf(offer -> !skillIds.contains(offer.getSkill().getId()));
        List<UUID> alreadyConfirmed = offers.stream().map(offer -> offer.getSkill().getId()).toList();
        confirmed.stream()
                .filter(skill -> !alreadyConfirmed.contains(skill.getId()))
                .forEach(skill -> offers.add(
                        SkillOffer.builder().skill(skill).recommendation(recommendation).build()));
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(String.format("User %s not found", userId)));
    }
}
