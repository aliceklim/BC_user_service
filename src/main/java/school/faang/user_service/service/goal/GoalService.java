package school.faang.user_service.service.goal;

import org.springframework.context.ApplicationEventPublisher;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.entity.Skill;
import school.faang.user_service.entity.User;
import school.faang.user_service.exception.ActionNotPermittedException;
import school.faang.user_service.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import school.faang.user_service.dto.goal.GoalDto;
import school.faang.user_service.entity.goal.Goal;
import school.faang.user_service.entity.goal.GoalStatus;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.exception.GoalNotFoundException;
import school.faang.user_service.filter.goal.GoalFilter;
import school.faang.user_service.filter.goal.dto.GoalFilterDto;
import school.faang.user_service.mapper.GoalMapper;
import school.faang.user_service.messaging.GoalCompletedEventPublisher;
import school.faang.user_service.messaging.achievement.ActivityChanged;
import school.faang.user_service.messaging.achievement.ActivityType;
import school.faang.user_service.messaging.events.GoalCompletedEvent;
import school.faang.user_service.repository.SkillRepository;
import school.faang.user_service.repository.goal.GoalRepository;
import school.faang.user_service.util.Message;
import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class GoalService {
    private static final int MAX_ACTIVE_GOALS = 3;
    private final GoalRepository goalRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;
    private final UserContext userContext;
    private final GoalMapper goalMapper;
    private final List<GoalFilter> goalFilters;
    private final GoalCompletedEventPublisher goalCompletedEventPublisher;
    private final ApplicationEventPublisher events;

    @Transactional
    public GoalDto createGoal(GoalDto goalDto) {
        UUID userId = userContext.getUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(String.format("User %s not found", userId)));
        if (goalRepository.countActiveGoalsPerUser(userId) >= MAX_ACTIVE_GOALS) {
            throw new IllegalArgumentException(Message.TOO_MANY_GOALS);
        }

        Goal goal = Goal.builder()
                .title(goalDto.getTitle())
                .description(goalDto.getDescription() == null ? "" : goalDto.getDescription())
                .status(GoalStatus.ACTIVE)
                .users(new ArrayList<>(List.of(user)))
                .skillsToAchieve(findSkills(goalDto.getSkills()))
                .build();
        return goalMapper.goalToDto(goalRepository.save(goal));
    }

    @Transactional
    public GoalDto updateGoal(GoalDto goalDto) {
        Goal goal = findOwnGoal(goalDto.getId());
        goal.setTitle(goalDto.getTitle());
        goal.setUpdatedAt(LocalDateTime.now());
        goalRepository.save(goal);
        return goalMapper.goalToDto(goal);
    }

    /** Several people can share a goal, so it is only deleted when the last one leaves it. */
    @Transactional
    public void deleteGoal(UUID goalId) {
        Goal goal = findOwnGoal(goalId);
        if (goal.getUsers().size() > 1) {
            goal.getUsers().removeIf(user -> user.getId().equals(userContext.getUserId()));
            goalRepository.save(goal);
        } else {
            goalRepository.delete(goal);
        }
        events.publishEvent(new ActivityChanged(ActivityType.GOALS_COMPLETED, userContext.getUserId()));
    }

    private Goal findOwnGoal(UUID goalId) {
        Goal goal = goalRepository.findById(goalId)
                .orElseThrow(() -> new GoalNotFoundException(goalId));
        boolean isOwn = goal.getUsers().stream().anyMatch(user -> user.getId().equals(userContext.getUserId()));
        if (!isOwn) {
            throw new ActionNotPermittedException("You can only change your own goals");
        }
        return goal;
    }

    private List<Skill> findSkills(List<String> titles) {
        List<Skill> skills = new ArrayList<>();
        for (String title : titles == null ? List.<String>of() : titles) {
            skills.add(skillRepository.findFirstByTitleIgnoreCase(title)
                    .orElseThrow(() -> new IllegalArgumentException(Message.UNEXISTING_SKILLS)));
        }
        return skills;
    }

    public List<GoalDto> findSubtasksByGoalId(UUID parentGoalId, GoalFilterDto goalFilterDto){
        return applyFilter(goalRepository.findByParent(parentGoalId), goalFilterDto);
    }

    public List<GoalDto> getGoalsByUser(UUID userId, GoalFilterDto goalFilterDto){
        List<Goal> goals = goalRepository.findGoalsByUserId(userId)
                        .peek(goal -> goal.setSkillsToAchieve(skillRepository.findSkillsByGoalId(goal.getId())))
                .toList();

        return applyFilter(goals.stream(), goalFilterDto);
    }

    private List<GoalDto> applyFilter(Stream<Goal> goals, GoalFilterDto goalFilterDto){
        return goalFilters.stream()
                .filter(goalFilter -> goalFilter.isApplicable(goalFilterDto))
                .flatMap(goalFilter -> goalFilter.apply(goals, goalFilterDto))
                .map(goalMapper::goalToDto)
                .toList();
    }

    @Transactional
    public GoalDto completeGoal(UUID goalId){
        Goal goal = findOwnGoal(goalId);
        if (goal.getStatus() == GoalStatus.COMPLETED) {
            return goalMapper.goalToDto(goal);
        }
        goal.setStatus(GoalStatus.COMPLETED);
        goalRepository.save(goal);
        goalCompletedEventPublisher.publish(new GoalCompletedEvent(goalId));
        goal.getUsers().forEach(user ->
                events.publishEvent(new ActivityChanged(ActivityType.GOALS_COMPLETED, user.getId())));

        return goalMapper.goalToDto(goal);
    }
}