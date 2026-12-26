package school.faang.user_service.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.entity.Skill;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.mapper.SkillMapper;
import school.faang.user_service.repository.SkillRepository;
import school.faang.user_service.repository.UserRepository;
import school.faang.user_service.repository.recommendation.SkillOfferRepository;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {
    private final UUID userId = new UUID(0L, 1L);
    private final Skill java = Skill.builder().id(new UUID(0L, 2L)).title("Java").build();
    private final UserContext userContext = new UserContext();

    @Mock
    private SkillRepository skillRepository;
    @Mock
    private SkillOfferRepository skillOfferRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SkillMapper skillMapper;

    private SkillService service;

    @BeforeEach
    void setUp() {
        service = new SkillService(skillRepository, skillOfferRepository, userRepository, skillMapper, userContext);
        userContext.setUserId(userId);
    }

    @Test
    void reusesExistingSkill() {
        when(skillRepository.findFirstByTitleIgnoreCase("java")).thenReturn(Optional.of(java));
        when(skillRepository.findUserSkill(java.getId(), userId)).thenReturn(Optional.empty());

        service.addOwnSkill(" java ");

        verify(skillRepository, never()).save(any());
        verify(skillRepository).assignSkillToUser(java.getId(), userId);
    }

    @Test
    void createsNewSkill() {
        when(skillRepository.findFirstByTitleIgnoreCase("Java")).thenReturn(Optional.empty());
        when(skillRepository.save(Skill.builder().title("Java").build())).thenReturn(java);
        when(skillRepository.findUserSkill(java.getId(), userId)).thenReturn(Optional.empty());

        service.addOwnSkill("Java");

        verify(skillRepository).assignSkillToUser(java.getId(), userId);
    }

    @Test
    void doesNotAddSameSkillTwice() {
        when(skillRepository.findFirstByTitleIgnoreCase("Java")).thenReturn(Optional.of(java));
        when(skillRepository.findUserSkill(java.getId(), userId)).thenReturn(Optional.of(java));

        assertThrows(DataValidationException.class, () -> service.addOwnSkill("Java"));
        verify(skillRepository, never()).assignSkillToUser(any(), any());
    }
}
