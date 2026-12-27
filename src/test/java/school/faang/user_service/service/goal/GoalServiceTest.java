package school.faang.user_service.service.goal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.dto.goal.GoalDto;
import school.faang.user_service.entity.User;
import school.faang.user_service.entity.goal.Goal;
import school.faang.user_service.entity.goal.GoalStatus;
import school.faang.user_service.exception.ActionNotPermittedException;
import school.faang.user_service.mapper.GoalMapper;
import school.faang.user_service.messaging.GoalCompletedEventPublisher;
import school.faang.user_service.messaging.achievement.ActivityChanged;
import school.faang.user_service.messaging.achievement.ActivityType;
import school.faang.user_service.messaging.events.GoalCompletedEvent;
import school.faang.user_service.repository.SkillRepository;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.goal.GoalRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoalServiceTest {
    private final UUID goalId = new UUID(0L, 1L);
    private final User user = User.builder().id(new UUID(0L, 2L)).build();
    private final User otherUser = User.builder().id(new UUID(0L, 3L)).build();
    private final UserContext userContext = new UserContext();

    @Mock
    private GoalRepository goalRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private GoalMapper goalMapper;
    @Mock
    private GoalCompletedEventPublisher publisher;
    @Mock
    private ApplicationEventPublisher events;

    private GoalService service;

    @BeforeEach
    void setUp() {
        service = new GoalService(goalRepository, skillRepository, userRepository, userContext, goalMapper,
                List.of(), publisher, events);
        userContext.setUserId(user.getId());
    }

    @Test
    void createsActiveGoalForCurrentUser() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(goalRepository.countActiveGoalsPerUser(user.getId())).thenReturn(2);

        // An id in the request must not overwrite an existing goal
        service.createGoal(GoalDto.builder().id(goalId).title("Learn Kafka").status(GoalStatus.COMPLETED).build());

        ArgumentCaptor<Goal> saved = ArgumentCaptor.forClass(Goal.class);
        verify(goalRepository).save(saved.capture());
        assertNull(saved.getValue().getId());
        assertEquals(List.of(user), saved.getValue().getUsers());
        assertEquals(GoalStatus.ACTIVE, saved.getValue().getStatus());
        assertEquals("", saved.getValue().getDescription());
    }

    @Test
    void doesNotCreateFourthActiveGoal() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(goalRepository.countActiveGoalsPerUser(user.getId())).thenReturn(3);

        assertThrows(IllegalArgumentException.class,
                () -> service.createGoal(GoalDto.builder().title("Learn Kafka").build()));
        verify(goalRepository, never()).save(any());
    }

    @Test
    void completesGoalAndAnnouncesItOnce() {
        Goal goal = existingGoal(user, otherUser);

        service.completeGoal(goalId);
        service.completeGoal(goalId);

        assertEquals(GoalStatus.COMPLETED, goal.getStatus());
        verify(publisher, times(1)).publish(new GoalCompletedEvent(goalId));
        verify(events).publishEvent(new ActivityChanged(ActivityType.GOALS_COMPLETED, user.getId()));
        verify(events).publishEvent(new ActivityChanged(ActivityType.GOALS_COMPLETED, otherUser.getId()));
    }

    @Test
    void deletesOwnGoal() {
        Goal goal = existingGoal(user);

        service.deleteGoal(goalId);

        verify(goalRepository).delete(goal);
        verify(events).publishEvent(new ActivityChanged(ActivityType.GOALS_COMPLETED, user.getId()));
    }

    @Test
    void leavesSharedGoalForOthers() {
        Goal goal = existingGoal(user, otherUser);

        service.deleteGoal(goalId);

        assertEquals(List.of(otherUser), goal.getUsers());
        verify(goalRepository, never()).delete(any());
    }

    @Test
    void cannotChangeSomeoneElsesGoal() {
        existingGoal(otherUser);

        assertThrows(ActionNotPermittedException.class, () -> service.completeGoal(goalId));
        assertThrows(ActionNotPermittedException.class, () -> service.deleteGoal(goalId));
        assertThrows(ActionNotPermittedException.class,
                () -> service.updateGoal(GoalDto.builder().id(goalId).title("Mine now").build()));
        verify(goalRepository, never()).save(any());
        verify(goalRepository, never()).delete(any());
        verifyNoInteractions(publisher, events);
    }

    private Goal existingGoal(User... users) {
        Goal goal = Goal.builder().id(goalId).status(GoalStatus.ACTIVE).users(new ArrayList<>(List.of(users))).build();
        when(goalRepository.findById(goalId)).thenReturn(Optional.of(goal));
        return goal;
    }
}
