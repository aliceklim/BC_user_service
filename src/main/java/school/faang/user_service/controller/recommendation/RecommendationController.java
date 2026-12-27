package school.faang.user_service.controller.recommendation;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import school.faang.user_service.dto.recommendation.RecommendationDto;
import school.faang.user_service.dto.recommendation.RecommendationSummaryDto;
import school.faang.user_service.dto.recommendation.SaveRecommendationDto;
import school.faang.user_service.service.recommendation.RecommendationService;

import java.util.UUID;

/** The recommendations a user received. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users/{userId}/recommendations")
public class RecommendationController {
    private final RecommendationService recommendationService;

    @GetMapping
    public Page<RecommendationDto> getRecommendations(@PathVariable UUID userId,
                                                      @RequestParam(defaultValue = "0") int page) {
        return recommendationService.getReceived(userId, page);
    }

    @GetMapping("/summary")
    public RecommendationSummaryDto getRecommendationSummary(@PathVariable UUID userId) {
        return recommendationService.getSummary(userId);
    }

    @PutMapping("/mine")
    public RecommendationDto saveRecommendation(@PathVariable UUID userId,
                                                @RequestBody @Valid SaveRecommendationDto recommendation) {
        return recommendationService.save(userId, recommendation);
    }

    @DeleteMapping("/{recommendationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRecommendation(@PathVariable UUID userId, @PathVariable UUID recommendationId) {
        recommendationService.delete(userId, recommendationId);
    }
}
