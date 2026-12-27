package school.faang.user_service.messaging.achievement;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import school.faang.user_service.messaging.notification.BackgroundKafkaTemplate;
import school.faang.user_service.repository.SubscriptionRepository;
import school.faang.user_service.repository.goal.GoalRepository;
import school.faang.user_service.repository.recommendation.RecommendationRepository;

import java.time.Instant;
import java.util.UUID;

/**
 * Publish an ActivityChanged with Spring's ApplicationEventPublisher, inside a transaction.
 * The total is counted in the background once the change is saved, so users never wait for it.
 */
@Component
public class ActivityPublisher {
    private final BackgroundKafkaTemplate kafkaTemplate;
    private final SubscriptionRepository subscriptionRepository;
    private final RecommendationRepository recommendationRepository;
    private final GoalRepository goalRepository;
    private final String topic;

    public ActivityPublisher(BackgroundKafkaTemplate kafkaTemplate,
                             SubscriptionRepository subscriptionRepository,
                             RecommendationRepository recommendationRepository,
                             GoalRepository goalRepository,
                             @Value("${achievements.topic}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.subscriptionRepository = subscriptionRepository;
        this.recommendationRepository = recommendationRepository;
        this.goalRepository = goalRepository;
        this.topic = topic;
    }

    @TransactionalEventListener
    public void send(ActivityChanged change) {
        kafkaTemplate.sendCounted(topic, () -> new ActivityTotalEvent(
                change.type(), change.userId(), count(change.type(), change.userId()), Instant.now()));
    }

    private long count(ActivityType type, UUID userId) {
        return switch (type) {
            case FOLLOWERS -> subscriptionRepository.findFollowersAmountByFolloweeId(userId);
            case RECOMMENDATIONS -> recommendationRepository.countByReceiverId(userId);
            case GOALS_COMPLETED -> goalRepository.countCompletedGoalsPerUser(userId);
        };
    }
}
