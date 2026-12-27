package school.faang.user_service.service.picture;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.entity.User;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.exception.StorageException;
import school.faang.user_service.repository.UserRepository;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PictureServiceTest {
    private final UUID userId = new UUID(0L, 1L);
    private final UUID oldPicture = new UUID(0L, 2L);
    private final User user = User.builder().id(userId).pictureId(oldPicture).build();
    private final byte[] file = {1, 2, 3};
    private final Map<PictureSize, byte[]> processed = Map.of(PictureSize.SMALL, new byte[]{4});
    private final UserContext userContext = new UserContext();

    @Mock
    private PictureProcessor processor;
    @Mock
    private PictureStorage storage;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PlatformTransactionManager transactionManager;

    private PictureService service;

    @BeforeEach
    void setUp() {
        service = new PictureService(processor, storage, userRepository, userContext,
                new TransactionTemplate(transactionManager));
        userContext.setUserId(userId);
    }

    @Test
    void replacesOwnPictureAndDeletesOldFiles() throws IOException {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(processor.process(file)).thenReturn(processed);

        service.saveOwn(new ByteArrayInputStream(file));

        assertNotEquals(oldPicture, user.getPictureId());
        verify(storage).save(userId, user.getPictureId(), processed);
        verify(storage).delete(userId, oldPicture);
    }

    @Test
    void keepsOldPictureWhenStorageFails() {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(processor.process(file)).thenReturn(processed);
        doThrow(new StorageException("down", null)).when(storage).save(eq(userId), any(), any());

        assertThrows(StorageException.class, () -> service.saveOwn(new ByteArrayInputStream(file)));
        assertEquals(oldPicture, user.getPictureId());
    }

    @Test
    void refusesBigFiles() {
        when(userRepository.existsById(userId)).thenReturn(true);
        byte[] big = new byte[PictureService.MAX_FILE_SIZE + 1];

        assertThrows(DataValidationException.class, () -> service.saveOwn(new ByteArrayInputStream(big)));
        verifyNoInteractions(processor, storage);
    }

    @Test
    void needsProfile() {
        assertThrows(EntityNotFoundException.class, () -> service.saveOwn(new ByteArrayInputStream(file)));
        verifyNoInteractions(processor, storage);
    }

    @Test
    void removesOwnPictureEvenWhenFilesCannotBeDeleted() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        doThrow(new StorageException("down", null)).when(storage).delete(userId, oldPicture);

        service.deleteOwn();

        assertNull(user.getPictureId());
    }
}
