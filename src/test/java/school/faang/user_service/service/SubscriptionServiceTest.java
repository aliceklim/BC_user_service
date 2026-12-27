package school.faang.user_service.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.mapper.UserMapper;
import school.faang.user_service.messaging.achievement.ActivityChanged;
import school.faang.user_service.messaging.achievement.ActivityType;
import school.faang.user_service.messaging.notification.NotificationEvent;
import school.faang.user_service.messaging.notification.NotificationType;
import school.faang.user_service.repository.SubscriptionRepository;
import school.faang.user_service.repository.UserRepository;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {
    private static final String FOLLOWER = "00000000-0000-0000-0000-000000000001";
    private final UUID followerId = UUID.fromString(FOLLOWER);
    private final UUID followeeId = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;

    private SubscriptionService subscriptionService;

    @Mock
    private ApplicationEventPublisher events;

    @BeforeEach
    void setUp() {
        subscriptionService = new SubscriptionService(subscriptionRepository, userRepository, List.of(), userMapper, events);
    }

    @Test
    void followsExistingUser() {
        when(userRepository.existsById(followerId)).thenReturn(true);
        when(userRepository.existsById(followeeId)).thenReturn(true);

        subscriptionService.followUser(followerId, followeeId);

        verify(subscriptionRepository).followUser(followerId, followeeId);
        verify(events, never()).publishEvent(any());
    }

    @Test
    void tellsPersonAboutNewFollower() {
        when(userRepository.existsById(followerId)).thenReturn(true);
        when(userRepository.existsById(followeeId)).thenReturn(true);
        when(subscriptionRepository.followUser(followerId, followeeId)).thenReturn(1);

        subscriptionService.followUser(followerId, followeeId);

        verify(events).publishEvent(argThat((Object sent) -> sent instanceof NotificationEvent event && event.type() == NotificationType.FOLLOWED
                && event.receiverId().equals(followeeId) && event.actorId().equals(followerId)));
        verify(events).publishEvent(new ActivityChanged(ActivityType.FOLLOWERS, followeeId));
    }

    @Test
    void doesNotFollowUnknownUser() {
        when(userRepository.existsById(followerId)).thenReturn(true);
        when(userRepository.existsById(followeeId)).thenReturn(false);

        assertThrows(EntityNotFoundException.class, () -> subscriptionService.followUser(followerId, followeeId));
        verifyNoInteractions(subscriptionRepository);
    }

    @Test
    void doesNotFollowYourself() {
        // A second object with the same value, as two parts of one request would be
        UUID sameId = UUID.fromString(FOLLOWER);

        assertThrows(DataValidationException.class, () -> subscriptionService.followUser(followerId, sameId));
        verifyNoInteractions(subscriptionRepository);
    }

    @Test
    void unfollowsUser() {
        subscriptionService.unfollowUser(followerId, followeeId);

        verify(subscriptionRepository).unfollowUser(followerId, followeeId);
        verify(events).publishEvent(new ActivityChanged(ActivityType.FOLLOWERS, followeeId));
    }
}
