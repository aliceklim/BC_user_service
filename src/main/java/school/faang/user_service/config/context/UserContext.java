package school.faang.user_service.config.context;

import org.springframework.stereotype.Component;
import school.faang.user_service.exception.ActionNotPermittedException;

import java.util.UUID;

@Component
public class UserContext {

    private final ThreadLocal<UUID> userIdHolder = new ThreadLocal<>();

    public void setUserId(UUID userId) {
        userIdHolder.set(userId);
    }

    public UUID getUserId() {
        return userIdHolder.get();
    }

    /** Refuses the action when a user tries to do something on behalf of someone else. */
    public void requireCurrentUser(UUID userId) {
        if (userId == null || !userId.equals(getUserId())) {
            throw new ActionNotPermittedException("You can only do this for yourself");
        }
    }

    public void clear() {
        userIdHolder.remove();
    }
}
