package school.faang.user_service.service.picture;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import school.faang.user_service.config.context.UserContext;
import school.faang.user_service.entity.User;
import school.faang.user_service.exception.DataValidationException;
import school.faang.user_service.exception.StorageException;
import school.faang.user_service.repository.UserRepository;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/** Profile pictures. Users can only change their own. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PictureService {
    static final int MAX_FILE_SIZE = 5 * 1024 * 1024;

    private final PictureProcessor processor;
    private final PictureStorage storage;
    private final UserRepository userRepository;
    private final UserContext userContext;
    private final TransactionTemplate transaction;

    public byte[] get(UUID userId, UUID pictureId, PictureSize size) {
        return storage.find(userId, pictureId, size)
                .orElseThrow(() -> new EntityNotFoundException("Picture not found"));
    }

    public void saveOwn(InputStream upload) throws IOException {
        UUID userId = userContext.getUserId();
        if (!userRepository.existsById(userId)) {
            throw new EntityNotFoundException(String.format("User %s not found", userId));
        }
        byte[] file = upload.readNBytes(MAX_FILE_SIZE + 1);
        if (file.length > MAX_FILE_SIZE) {
            throw new DataValidationException("A picture can be at most 5 MB");
        }
        UUID pictureId = UUID.randomUUID();
        storage.save(userId, pictureId, processor.process(file));
        UUID oldId;
        try {
            oldId = replacePictureId(userId, pictureId);
        } catch (RuntimeException e) {
            deleteFiles(userId, pictureId);
            throw e;
        }
        deleteFiles(userId, oldId);
    }

    public void deleteOwn() {
        UUID userId = userContext.getUserId();
        deleteFiles(userId, replacePictureId(userId, null));
    }

    /** Runs in its own short transaction, so that the database never waits for the file storage. */
    private UUID replacePictureId(UUID userId, UUID pictureId) {
        return transaction.execute(status -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new EntityNotFoundException(String.format("User %s not found", userId)));
            UUID oldId = user.getPictureId();
            user.setPictureId(pictureId);
            userRepository.save(user);
            return oldId;
        });
    }

    /** The profile no longer uses these files, so a failure here must not fail the request. */
    private void deleteFiles(UUID userId, UUID pictureId) {
        if (pictureId == null) {
            return;
        }
        try {
            storage.delete(userId, pictureId);
        } catch (StorageException e) {
            log.warn("Could not delete picture {} of user {}", pictureId, userId, e);
        }
    }
}
