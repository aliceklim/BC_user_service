package school.faang.user_service.controller.recommendation;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import school.faang.user_service.dto.recommendation.AskForRecommendationDto;
import school.faang.user_service.dto.recommendation.DeclineRecommendationDto;
import school.faang.user_service.dto.recommendation.RecommendationRequestsDto;
import school.faang.user_service.service.recommendation.RecommendationRequestService;

import java.util.UUID;

/** "me" is always the logged-in user. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class RecommendationRequestController {
    private final RecommendationRequestService requestService;

    /** Asks this user to write a recommendation for the logged-in user. */
    @PutMapping("/{userId}/recommendation-request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void askForRecommendation(@PathVariable UUID userId, @RequestBody @Valid AskForRecommendationDto request) {
        requestService.ask(userId, request.message(), request.skillIds());
    }

    @DeleteMapping("/{userId}/recommendation-request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void takeBackRecommendationRequest(@PathVariable UUID userId) {
        requestService.takeBack(userId);
    }

    @GetMapping("/me/recommendation-requests")
    public RecommendationRequestsDto getOwnRecommendationRequests() {
        return requestService.getOwnRequests();
    }

    @PutMapping("/me/recommendation-requests/{requestId}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void declineRecommendationRequest(@PathVariable UUID requestId,
                                             @RequestBody @Valid DeclineRecommendationDto answer) {
        requestService.decline(requestId, answer.reason());
    }
}
