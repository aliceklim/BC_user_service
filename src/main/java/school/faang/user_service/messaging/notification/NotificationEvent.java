package school.faang.user_service.messaging.notification;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;
import java.util.UUID;

/** Tells notification_service that the receiver should hear about something. */
public record NotificationEvent(NotificationType type,
                                UUID receiverId,
                                UUID actorId,
                                @JsonFormat(shape = JsonFormat.Shape.STRING) Instant createdAt) {

    public NotificationEvent(NotificationType type, UUID receiverId, UUID actorId) {
        this(type, receiverId, actorId, Instant.now());
    }
}
