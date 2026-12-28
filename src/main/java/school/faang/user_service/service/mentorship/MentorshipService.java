package school.faang.user_service.service.mentorship;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.mentorship.MentorshipDto;
import school.faang.user_service.dto.mentorship.MentorshipRequestDto;
import school.faang.user_service.dto.mentorship.MentorshipRequestsDto;
import school.faang.user_service.entity.MentorshipRequest;
import school.faang.user_service.entity.RequestStatus;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.messaging.notification.NotificationEvent;
import school.faang.user_service.messaging.notification.NotificationType;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.mentorship.MentorshipRepository;
import school.faang.user_service.repository.mentorship.MentorshipRequestRepository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Users ask someone to be their mentor, and that person accepts or declines. Both can end it later. */
@Service
@RequiredArgsConstructor
public class MentorshipService {
    private static final int MONTHS_BEFORE_ASKING_AGAIN = 3;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final MentorshipRepository mentorshipRepository;
    private final MentorshipRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final UserContext userContext;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public MentorshipDto getMentorship(UUID userId) {
        validateUserExists(userId);
        return new MentorshipDto(mentorshipRepository.findMentorIds(userId), mentorshipRepository.findMenteeIds(userId),
                findOwnRequestTo(userId).orElse(null));
    }

    @Transactional(readOnly = true)
    public MentorshipRequestsDto getOwnRequests() {
        UUID userId = userContext.getUserId();
        return new MentorshipRequestsDto(
                requestRepository.findAllByReceiverIdAndStatusOrderByCreatedAtDesc(userId, RequestStatus.PENDING)
                        .stream().map(MentorshipService::toDto).toList(),
                findSentRequests());
    }

    @Transactional
    public void ask(UUID mentorId, String message) {
        UUID userId = userContext.getUserId();
        if (mentorId.equals(userId)) {
            throw new DataValidationException("You can't be your own mentor");
        }
        validateUserExists(userId);
        validateUserExists(mentorId);
        if (mentorshipRepository.isMentorOf(mentorId, userId)) {
            throw new DataValidationException("This person is already your mentor");
        }
        findOwnRequestTo(mentorId).map(MentorshipRequestDto::askAgainAt).ifPresent(date -> {
            throw new DataValidationException("You can ask this person again on " + DAY.format(date));
        });
        boolean isNew = requestRepository.ask(userId, mentorId, message.trim()) > 0;
        if (!isNew) {
            throw new DataValidationException("You already asked this person");
        }
        tell(mentorId, NotificationType.MENTORSHIP_REQUESTED);
    }

    /** Does nothing when the request was answered in the meantime. */
    @Transactional
    public void takeBack(UUID mentorId) {
        requestRepository.takeBack(userContext.getUserId(), mentorId);
    }

    @Transactional
    public void accept(UUID requestId) {
        UUID menteeId = answer(requestId, RequestStatus.ACCEPTED, null);
        mentorshipRepository.start(userContext.getUserId(), menteeId);
        tell(menteeId, NotificationType.MENTORSHIP_ACCEPTED);
    }

    @Transactional
    public void decline(UUID requestId, String reason) {
        String text = reason == null || reason.isBlank() ? null : reason.trim();
        UUID menteeId = answer(requestId, RequestStatus.REJECTED, text);
        tell(menteeId, NotificationType.MENTORSHIP_DECLINED);
    }

    @Transactional
    public void endWithMentor(UUID mentorId) {
        mentorshipRepository.end(mentorId, userContext.getUserId());
    }

    @Transactional
    public void endWithMentee(UUID menteeId) {
        mentorshipRepository.end(userContext.getUserId(), menteeId);
    }

    /** Only the person who was asked can answer. For everyone else the request does not exist. */
    private UUID answer(UUID requestId, RequestStatus answer, String reason) {
        UUID requesterId = requestRepository
                .findByIdAndReceiverIdAndStatus(requestId, userContext.getUserId(), RequestStatus.PENDING)
                .map(request -> request.getRequester().getId())
                .orElseThrow(MentorshipService::noOpenRequest);
        if (requestRepository.answer(requestId, answer, reason, LocalDateTime.now()) == 0) {
            throw noOpenRequest();
        }
        return requesterId;
    }

    private Optional<MentorshipRequestDto> findOwnRequestTo(UUID mentorId) {
        return findSentRequests().stream().filter(request -> request.receiverId().equals(mentorId)).findFirst();
    }

    private List<MentorshipRequestDto> findSentRequests() {
        LocalDateTime declinedAfter = LocalDateTime.now().minusMonths(MONTHS_BEFORE_ASKING_AGAIN);
        return requestRepository.findCurrentlySentBy(userContext.getUserId(), declinedAfter).stream()
                .map(MentorshipService::toDto).toList();
    }

    private void tell(UUID receiverId, NotificationType type) {
        events.publishEvent(new NotificationEvent(type, receiverId, userContext.getUserId()));
    }

    private void validateUserExists(UUID userId) {
        if (!userRepository.existsById(userId)) {
            throw new EntityNotFoundException(String.format("User %s not found", userId));
        }
    }

    private static EntityNotFoundException noOpenRequest() {
        return new EntityNotFoundException("This request is not open any more");
    }

    private static MentorshipRequestDto toDto(MentorshipRequest request) {
        boolean isDeclined = request.getStatus() == RequestStatus.REJECTED;
        return new MentorshipRequestDto(request.getId(), request.getRequester().getId(), request.getReceiver().getId(),
                request.getDescription(), request.getStatus(), request.getCreatedAt(), request.getRejectionReason(),
                isDeclined ? request.getUpdatedAt().plusMonths(MONTHS_BEFORE_ASKING_AGAIN) : null);
    }
}
