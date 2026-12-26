package school.faang.user_service.controller.goal;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import school.faang.user_service.dto.goal.GoalDto;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.filter.goal.dto.GoalFilterDto;
import school.faang.user_service.service.goal.GoalService;
import school.faang.user_service.util.Message;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/goals")
public class GoalController {
    private final GoalService goalService;

    @PostMapping
    public GoalDto createGoal(@RequestBody @Valid GoalDto goalDto){
        return goalService.createGoal(goalDto);
    }

    @PutMapping
    public GoalDto updateGoal(@RequestBody @Valid GoalDto goalDto){
        return goalService.updateGoal(goalDto);
    }

    @DeleteMapping("/{goalId}")
    public void deleteGoal(@PathVariable UUID goalId){
        goalService.deleteGoal(goalId);
    }

    @GetMapping("/{userId}")
    public List<GoalDto> getGoalsByUser(UUID userId, GoalFilterDto goalFilterDto){
        return goalService.getGoalsByUser(userId, goalFilterDto);
    }

    @GetMapping("/{parentGoalId}/subtasks")
    public List<GoalDto> findSubtasksByGoalId(UUID parentGoalId, GoalFilterDto goalFilterDto){
        return goalService.findSubtasksByGoalId(parentGoalId, goalFilterDto);
    }

    @PutMapping("/{goalId}/complete")
    public GoalDto completeGoal(@PathVariable UUID goalId){
        return goalService.completeGoal(goalId);
    }
}