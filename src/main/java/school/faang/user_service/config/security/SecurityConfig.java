package school.faang.user_service.config.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Every request needs a valid login token from Keycloak.
 * Only the addresses listed here are open. Before you add one, check who may use it and what it sends back.
 */
@Configuration
public class SecurityConfig {
    public static final GrantedAuthority USER = new SimpleGrantedAuthority("ROLE_USER");
    private static final GrantedAuthority SERVICE = new SimpleGrantedAuthority("ROLE_SERVICE");

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        var tokenConverter = new JwtAuthenticationConverter();
        tokenConverter.setJwtGrantedAuthoritiesConverter(SecurityConfig::roles);

        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                        .requestMatchers("/api/v1/users/premium").denyAll()
                        // Other services may only read users
                        .requestMatchers(HttpMethod.GET, "/api/v1/users", "/api/v1/users/*")
                        .hasAnyRole("USER", "SERVICE")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/countries",
                                "/api/v1/users/*/pictures/*",
                                "/api/v1/users/*/recommendations",
                                "/api/v1/users/*/recommendations/summary",
                                "/api/v1/users/*/mentorship",
                                "/api/v1/users/me/mentorship-requests",
                                "/api/v1/users/me/recommendation-requests",
                                "/api/v1/events",
                                "/api/v1/events/*",
                                "/api/v1/events/users/*/participated",
                                "/api/v1/event/*/participants").hasRole("USER")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/users/me",
                                "/api/v1/events",
                                "/api/v1/event/*/register/*",
                                "/api/v1/event/*/unregister/*",
                                "/api/v1/goals",
                                "/api/v1/skills/mine").hasRole("USER")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/v1/users/me",
                                "/api/v1/users/me/picture",
                                "/api/v1/users/*/follow",
                                "/api/v1/users/*/recommendations/mine",
                                "/api/v1/users/*/mentorship/request",
                                "/api/v1/users/me/mentorship-requests/*/accept",
                                "/api/v1/users/me/mentorship-requests/*/decline",
                                "/api/v1/users/*/recommendation-request",
                                "/api/v1/users/me/recommendation-requests/*/decline",
                                "/api/v1/goals/*/complete").hasRole("USER")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/users/me/picture",
                                "/api/v1/users/*/follow",
                                "/api/v1/users/*/recommendations/*",
                                "/api/v1/users/*/mentorship/request",
                                "/api/v1/users/*/recommendation-request",
                                "/api/v1/users/me/mentors/*",
                                "/api/v1/users/me/mentees/*",
                                "/api/v1/events/*",
                                "/api/v1/goals/*",
                                "/api/v1/skills/mine/*").hasRole("USER")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(tokenConverter)))
                // No cookies here, so there is no session to protect. The gateway has the CSRF protection.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }

    /** Services log in with their own Keycloak client, which has the realm role "service". */
    private static Collection<GrantedAuthority> roles(Jwt token) {
        Map<String, Object> realmAccess = token.getClaimAsMap("realm_access");
        boolean isService = realmAccess != null
                && realmAccess.get("roles") instanceof Collection<?> roles && roles.contains("service");
        return List.of(isService ? SERVICE : USER);
    }
}
