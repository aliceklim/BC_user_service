package school.faang.user_service.service.picture;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PictureSize {
    /** Next to a name in lists. */
    SMALL(96),
    /** On the profile. */
    LARGE(512);

    private final int pixels;
}
