package school.faang.user_service.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import school.faang.user_service.service.picture.PictureService;
import school.faang.user_service.service.picture.PictureSize;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class PictureController {
    private final PictureService pictureService;

    @GetMapping("/{userId}/pictures/{pictureId}")
    public ResponseEntity<byte[]> getPicture(@PathVariable UUID userId, @PathVariable UUID pictureId,
                                             @RequestParam(defaultValue = "SMALL") PictureSize size) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                // A new picture gets a new address, so the browser never has to ask for this one again
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate().immutable())
                .body(pictureService.get(userId, pictureId, size));
    }

    /** The request body is the file itself. */
    @PutMapping(path = "/me/picture", consumes = {MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void savePicture(InputStream file) throws IOException {
        pictureService.saveOwn(file);
    }

    @DeleteMapping("/me/picture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePicture() {
        pictureService.deleteOwn();
    }
}
