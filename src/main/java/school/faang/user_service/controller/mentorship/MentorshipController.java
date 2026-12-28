package school.faang.user_service.controller.mentorship;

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
import school.faang.user_service.dto.mentorship.AskForMentorshipDto;
import school.faang.user_service.dto.mentorship.DeclineMentorshipDto;
import school.faang.user_service.dto.mentorship.MentorshipDto;
import school.faang.user_service.dto.mentorship.MentorshipRequestsDto;
import school.faang.user_service.service.mentorship.MentorshipService;

import java.util.UUID;

/** "me" and "mine" are always the logged-in user. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class MentorshipController {
    private final MentorshipService mentorshipService;

    @GetMapping("/{userId}/mentorship")
    public MentorshipDto getMentorship(@PathVariable UUID userId) {
        return mentorshipService.getMentorship(userId);
    }

    /** Asks this user to be the mentor of the logged-in user. */
    @PutMapping("/{userId}/mentorship/request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void askForMentorship(@PathVariable UUID userId, @RequestBody @Valid AskForMentorshipDto request) {
        mentorshipService.ask(userId, request.message());
    }

    @DeleteMapping("/{userId}/mentorship/request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void takeBackMentorshipRequest(@PathVariable UUID userId) {
        mentorshipService.takeBack(userId);
    }

    @GetMapping("/me/mentorship-requests")
    public MentorshipRequestsDto getOwnMentorshipRequests() {
        return mentorshipService.getOwnRequests();
    }

    @PutMapping("/me/mentorship-requests/{requestId}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void acceptMentorshipRequest(@PathVariable UUID requestId) {
        mentorshipService.accept(requestId);
    }

    @PutMapping("/me/mentorship-requests/{requestId}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void declineMentorshipRequest(@PathVariable UUID requestId,
                                         @RequestBody @Valid DeclineMentorshipDto answer) {
        mentorshipService.decline(requestId, answer.reason());
    }

    @DeleteMapping("/me/mentors/{mentorId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endMentorshipWithMentor(@PathVariable UUID mentorId) {
        mentorshipService.endWithMentor(mentorId);
    }

    @DeleteMapping("/me/mentees/{menteeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endMentorshipWithMentee(@PathVariable UUID menteeId) {
        mentorshipService.endWithMentee(menteeId);
    }
}
