package school.faang.user_service.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import school.faang.user_service.controller.mentorship.MentorshipController;
import school.faang.user_service.controller.recommendation.RecommendationRequestController;
import school.faang.user_service.service.recommendation.RecommendationRequestService;
import school.faang.user_service.service.mentorship.MentorshipService;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.config.security.SecurityConfig;
import school.faang.user_service.dto.user.CreateProfileDto;
import school.faang.user_service.dto.user.UpdateProfileDto;
import school.faang.user_service.service.UserService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({UserController.class, MentorshipController.class,
        RecommendationRequestController.class})
@Import({SecurityConfig.class, UserContext.class})
// The application class turns on JPA auditing, which this test does not need
@MockBean(JpaMetamodelMappingContext.class)
class UserSecurityTest {
    private static final UUID ALICE = new UUID(0L, 1L);
    private static final UUID BOB = new UUID(0L, 2L);
    private static final String PROFILE = "{\"name\":\"Ann\",\"surname\":\"Lee\",\"city\":\"Paris\"}";

    @Autowired
    private MockMvc mvc;
    @MockBean
    private UserService userService;
    @MockBean
    private MentorshipService mentorshipService;
    @MockBean
    private RecommendationRequestService recommendationRequestService;
    @MockBean
    private JwtDecoder decoder;

    @Test
    void refusesRequestsWithoutToken() throws Exception {
        mvc.perform(get("/api/v1/users/" + BOB)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/" + BOB).header("x-user-id", ALICE)).andExpect(status().isUnauthorized());
        verifyNoInteractions(userService);
    }

    @Test
    void refusesInvalidToken() throws Exception {
        when(decoder.decode("bad")).thenThrow(new BadJwtException("wrong signature"));

        mvc.perform(get("/api/v1/users/" + BOB).header(HttpHeaders.AUTHORIZATION, "Bearer bad"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(userService);
    }

    @Test
    void takesUserFromTokenAndIgnoresHeader() throws Exception {
        mvc.perform(put("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, userToken())
                        .header("x-user-id", BOB)
                        .contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isOk());

        verify(userService).updateProfile(eq(ALICE), any(UpdateProfileDto.class));
    }

    @Test
    void createsProfileWithEmailFromToken() throws Exception {
        String profile = "{\"name\":\"Ann\",\"surname\":\"Lee\",\"city\":\"Paris\",\"countryId\":\"" + BOB + "\"}";

        mvc.perform(post("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, userToken())
                        .contentType(MediaType.APPLICATION_JSON).content(profile))
                .andExpect(status().isCreated());

        verify(userService).createProfile(eq(ALICE), eq("alice@example.com"), any(CreateProfileDto.class));
    }

    @Test
    void otherServicesCanOnlyReadUsers() throws Exception {
        String token = token(Map.of("realm_access", Map.of("roles", List.of("service"))));

        mvc.perform(get("/api/v1/users/" + BOB).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isOk());
        verify(userService).getUser(null, BOB);

        mvc.perform(put("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isForbidden());
    }

    @Test
    void mentorshipIsOnlyForLoggedInUsers() throws Exception {
        String requests = "/api/v1/users/me/mentorship-requests";
        String service = token(Map.of("realm_access", Map.of("roles", List.of("service"))));
        mvc.perform(get(requests)).andExpect(status().isUnauthorized());
        mvc.perform(get(requests).header(HttpHeaders.AUTHORIZATION, service)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/users/" + BOB + "/mentorship-requests")
                .header(HttpHeaders.AUTHORIZATION, userToken())).andExpect(status().isForbidden());
        verifyNoInteractions(mentorshipService);

        mvc.perform(get(requests).header(HttpHeaders.AUTHORIZATION, userToken())).andExpect(status().isOk());
        mvc.perform(put(requests + "/" + BOB + "/accept").header(HttpHeaders.AUTHORIZATION, userToken()))
                .andExpect(status().isNoContent());
        verify(mentorshipService).getOwnRequests();
        verify(mentorshipService).accept(BOB);
    }

    @Test
    void recommendationRequestsAreOnlyForLoggedInUsers() throws Exception {
        String requests = "/api/v1/users/me/recommendation-requests";
        String service = token(Map.of("realm_access", Map.of("roles", List.of("service"))));
        mvc.perform(get(requests)).andExpect(status().isUnauthorized());
        mvc.perform(get(requests).header(HttpHeaders.AUTHORIZATION, service)).andExpect(status().isForbidden());
        verifyNoInteractions(recommendationRequestService);

        mvc.perform(put(requests + "/" + BOB + "/decline").header(HttpHeaders.AUTHORIZATION, userToken())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isNoContent());
        verify(recommendationRequestService).decline(BOB, null);
    }

    @Test
    void refusesAddressesTheAppDoesNotUse() throws Exception {
        for (String path : List.of("/api/v1/users/premium", "/api/v1/recommendations/user/" + BOB + "/received",
                "/api/v1/invitation/accept/" + BOB, "/api/v1/skills/" + BOB)) {
            mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, userToken())).andExpect(status().isForbidden());
        }
        verifyNoInteractions(userService);
    }

    private String userToken() {
        return token(Map.of("email", "alice@example.com", "realm_access", Map.of("roles", List.of("default"))));
    }

    private String token(Map<String, Object> claims) {
        when(decoder.decode("good")).thenReturn(Jwt.withTokenValue("good").header("alg", "RS256")
                .subject(ALICE.toString()).claims(all -> all.putAll(claims)).build());
        return "Bearer good";
    }
}
