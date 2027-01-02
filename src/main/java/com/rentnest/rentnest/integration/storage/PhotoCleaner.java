package com.rentnest.rentnest.integration.storage;

import com.rentnest.rentnest.exception.InvalidFieldException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Turns an uploaded JPG or PNG into a new JPG. This proves it is a real picture, whatever its name says, and removes
 * hidden data such as the GPS location that phones save in photos.
 */
@Component
public class PhotoCleaner {
    private static final int MAX_SIDE = 1600;
    private static final long MAX_PIXELS = 50_000_000;
    private static final Set<String> FORMATS = Set.of("jpeg", "png");

    /** An open picture needs up to 200 MB, so only a few are opened together. The others wait their turn. */
    private final Semaphore turns = new Semaphore(2, true);

    public byte[] clean(byte[] upload) {
        turns.acquireUninterruptibly();
        try {
            return read(upload);
        } finally {
            turns.release();
        }
    }

    private static byte[] read(byte[] upload) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw notAPhoto();
            }
            ImageReader reader = readers.next();
            try {
                if (!FORMATS.contains(reader.getFormatName().toLowerCase())) {
                    throw notAPhoto();
                }
                reader.setInput(input, true, true);
                // Checked before the picture is opened, because a tiny file can hold an enormous picture.
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new InvalidFieldException("file", "This photo is too large. Choose a smaller one");
                }
                return toJpeg(reader.read(0));
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) {
            throw notAPhoto();
        }
    }

    private static byte[] toJpeg(BufferedImage source) throws IOException {
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(source, 0, 0, width, height, Color.WHITE, null);
        graphics.dispose();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(result, "jpg", output);
        return output.toByteArray();
    }

    private static InvalidFieldException notAPhoto() {
        return new InvalidFieldException("file", "Choose a JPG or PNG photo");
    }
}
