package school.faang.user_service.service.picture;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.MetadataException;
import com.drew.metadata.exif.ExifIFD0Directory;
import org.springframework.stereotype.Component;
import school.faang.user_service.exception.DataValidationException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Turns an uploaded file into new square JPG files. Only the pixels are kept, so hidden details like the place
 * where a photo was taken are gone, and so is anything harmful that was added to the file.
 */
@Component
public class PictureProcessor {
    private static final Set<String> FORMATS = Set.of("jpeg", "png");
    /** A small file can hold a huge picture that would fill the memory. */
    private static final long MAX_PIXELS = 60_000_000;
    private static final String UNREADABLE = "This file is not a JPG or PNG picture";

    public Map<PictureSize, byte[]> process(byte[] file) {
        try {
            BufferedImage square = turnUpright(readMiddleSquare(file), readOrientation(file));
            Map<PictureSize, byte[]> pictures = new EnumMap<>(PictureSize.class);
            for (PictureSize size : PictureSize.values()) {
                pictures.put(size, toJpg(shrink(square, size.getPixels())));
            }
            return pictures;
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) {
            // The JDK throws all of these for damaged files
            throw new DataValidationException(UNREADABLE);
        }
    }

    private static BufferedImage readMiddleSquare(byte[] file) throws IOException {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new DataValidationException(UNREADABLE);
            }
            ImageReader reader = readers.next();
            try {
                if (!FORMATS.contains(reader.getFormatName().toLowerCase())) {
                    throw new DataValidationException(UNREADABLE);
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) {
                    throw new DataValidationException("This picture has too many pixels");
                }
                int side = Math.min(width, height);
                // Skips pixels of big photos while reading, to use less memory
                int step = Math.max(1, side / (2 * PictureSize.LARGE.getPixels()));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceRegion(new Rectangle((width - side) / 2, (height - side) / 2, side, side));
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Phones save photos lying on their side, with a note about how to turn them. */
    private static int readOrientation(byte[] file) throws IOException {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(file));
            ExifIFD0Directory exif = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            return exif != null && exif.containsTag(ExifIFD0Directory.TAG_ORIENTATION)
                    ? exif.getInt(ExifIFD0Directory.TAG_ORIENTATION)
                    : 1;
        } catch (ImageProcessingException | MetadataException e) {
            return 1;
        }
    }

    private static BufferedImage turnUpright(BufferedImage square, int orientation) {
        int side = square.getWidth();
        AffineTransform turn = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, side, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, side, side);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, side);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, side, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, side, side);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, side);
            default -> new AffineTransform();
        };
        BufferedImage upright = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = upright.createGraphics();
        // JPG has no transparency
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, side, side);
        graphics.drawImage(square, turn, null);
        graphics.dispose();
        return upright;
    }

    /** Halves the picture several times, because shrinking it in one go looks rough. Never makes it bigger. */
    private static BufferedImage shrink(BufferedImage picture, int side) {
        BufferedImage result = picture;
        while (result.getWidth() > side) {
            result = resize(result, Math.max(side, (result.getWidth() + 1) / 2));
        }
        return result;
    }

    private static BufferedImage resize(BufferedImage picture, int side) {
        BufferedImage result = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(picture, 0, 0, side, side, null);
        graphics.dispose();
        return result;
    }

    private static byte[] toJpg(BufferedImage picture) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(picture, "jpg", output);
        return output.toByteArray();
    }
}
