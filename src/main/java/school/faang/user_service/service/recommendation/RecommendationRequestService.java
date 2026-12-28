package school.faang.user_service.service.recommendation;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.recommendation.RecommendationRequestDto;
import school.faang.user_service.dto.recommendation.RecommendationRequestsDto;
import school.faang.user_service.entity.RequestStatus;
import school.faang.user_service.entity.Skill;
import school.faang.user_service.entity.recommendation.RecommendationRequest;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.messaging.notification.NotificationEvent;
import school.faang.user_service.messaging.notification.NotificationType;
import school.faang.user_service.repository.SkillRepository;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.recommendation.RecommendationRepository;
import school.faang.user_service.repository.recommendation.RecommendationRequestRepository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Users ask someone to recommend them. Writing the recommendation closes the request, or that person declines. */
@Service
@RequiredArgsConstructor
public class RecommendationRequestService {
    private static final int MONTHS_BEFORE_ASKING_AGAIN = 6;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final RecommendationRequestRepository requestRepository;
    private final RecommendationRepository recommendationRepository;
    private final UserRepository userRepository;
    private final SkillRepository skillRepository;
    private final UserContext userContext;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public RecommendationRequestsDto getOwnRequests() {
        return new RecommendationRequestsDto(
                requestRepository.findAllByReceiverIdAndStatusOrderByCreatedAtDesc(
                        userContext.getUserId(), RequestStatus.PENDING)
                        .stream().map(RecommendationRequestService::toDto).toList(),
                findSentRequests());
    }

    /** What the logged-in user asked this person, if it is open or was declined not long ago. */
    @Transactional(readOnly = true)
    public Optional<RecommendationRequestDto> findOwnRequestTo(UUID authorId) {
        return findSentRequests().stream().filter(request -> request.receiverId().equals(authorId)).findFirst();
    }

    @Transactional
    public void ask(UUID authorId, String message, Set<UUID> skillIds) {
        UUID userId = userContext.getUserId();
        if (authorId.equals(userId)) {
            throw new DataValidationException("You can't recommend yourself");
        }
        validateUserExists(userId);
        validateUserExists(authorId);
        if (recommendationRepository.existsByAuthorIdAndReceiverId(authorId, userId)) {
            throw new DataValidationException("This person already recommended you");
        }
        findOwnRequestTo(authorId).map(RecommendationRequestDto::askAgainAt).ifPresent(date -> {
            throw new DataValidationException("You can ask this person again on " + DAY.format(date));
        });
        Set<UUID> requestedSkillIds = skillIds == null ? Set.of() : skillIds;
        validateOwnSkills(userId, requestedSkillIds);

        UUID requestId = UUID.randomUUID();
        boolean isNew = requestRepository.ask(requestId, userId, authorId, message.trim()) > 0;
        if (!isNew) {
            throw new DataValidationException("You already asked this person");
        }
        requestedSkillIds.forEach(skillId -> requestRepository.addSkill(requestId, skillId));
        tell(authorId, NotificationType.RECOMMENDATION_REQUESTED);
    }

    /** Does nothing when the request was answered in the meantime. */
    @Transactional
    public void takeBack(UUID authorId) {
        requestRepository.takeBack(userContext.getUserId(), authorId);
    }

    /** Only the person who was asked can decline. For everyone else the request does not exist. */
    @Transactional
    public void decline(UUID requestId, String reason) {
        UUID requesterId = requestRepository
                .findByIdAndReceiverIdAndStatus(requestId, userContext.getUserId(), RequestStatus.PENDING)
                .map(request -> request.getRequester().getId())
                .orElseThrow(RecommendationRequestService::noOpenRequest);
        String text = reason == null || reason.isBlank() ? null : reason.trim();
        if (requestRepository.decline(requestId, text, LocalDateTime.now()) == 0) {
            throw noOpenRequest();
        }
        tell(requesterId, NotificationType.RECOMMENDATION_DECLINED);
    }

    private List<RecommendationRequestDto> findSentRequests() {
        LocalDateTime declinedAfter = LocalDateTime.now().minusMonths(MONTHS_BEFORE_ASKING_AGAIN);
        return requestRepository.findCurrentlySentBy(userContext.getUserId(), declinedAfter).stream()
                .map(RecommendationRequestService::toDto).toList();
    }

    private void tell(UUID receiverId, NotificationType type) {
        events.publishEvent(new NotificationEvent(type, receiverId, userContext.getUserId()));
    }

    private void validateUserExists(UUID userId) {
        if (!userRepository.existsById(userId)) {
            throw new EntityNotFoundException(String.format("User %s not found", userId));
        }
    }

    private void validateOwnSkills(UUID userId, Set<UUID> skillIds) {
        List<UUID> ownSkillIds = skillRepository.findAllByUserId(userId).stream().map(Skill::getId).toList();
        if (!ownSkillIds.containsAll(skillIds)) {
            throw new DataValidationException("You can only choose skills from your profile");
        }
    }

    private static EntityNotFoundException noOpenRequest() {
        return new EntityNotFoundException("This request is not open any more");
    }

    private static RecommendationRequestDto toDto(RecommendationRequest request) {
        boolean isDeclined = request.getStatus() == RequestStatus.REJECTED;
        return new RecommendationRequestDto(request.getId(), request.getRequester().getId(),
                request.getReceiver().getId(), request.getMessage(),
                request.getSkills().stream().map(requested -> requested.getSkill().getId()).toList(),
                request.getStatus(), request.getCreatedAt(), request.getRejectionReason(),
                isDeclined ? request.getUpdatedAt().plusMonths(MONTHS_BEFORE_ASKING_AGAIN) : null);
    }
}
