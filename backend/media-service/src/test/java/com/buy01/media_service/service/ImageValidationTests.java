package com.buy01.media_service.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

import com.buy01.media_service.repository.MediaRepository;
import com.cloudinary.Cloudinary;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Arrays;

class ImageValidationTests {

    private final CloudinaryStorageService service = new CloudinaryStorageService(
            mock(Cloudinary.class, RETURNS_DEEP_STUBS), mock(MediaRepository.class));

    @Test
    void realImagesAreAccepted() throws IOException {
        ReflectionTestUtils.setField(service, "pendingTtl", Duration.ofHours(24));
        for (String format : new String[] { "png", "jpg", "gif" }) {
            assertDoesNotThrow(() -> upload(image(format)), format);
        }
    }

    @Test
    void damagedAndFakeImagesAreRefused() throws IOException {
        byte[] png = image("png");
        assertRefused(Arrays.copyOf(png, png.length / 2));
        assertRefused("not an image".getBytes());
        assertRefused(new byte[0]);
    }

    @Test
    void hugeDimensionsAreRefused() throws IOException {
        byte[] png = image("png");
        ByteBuffer.wrap(png).putInt(16, 60_000).putInt(20, 60_000); // Width and height in the PNG header
        assertRefused(png);
    }

    private void assertRefused(byte[] content) {
        assertThrows(IllegalArgumentException.class, () -> upload(content));
    }

    private void upload(byte[] content) {
        service.storeFile(new MockMultipartFile("file", "a.png", "image/png", content), "owner");
    }

    private static byte[] image(String format) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(100, 80, BufferedImage.TYPE_INT_RGB), format, out);
        return out.toByteArray();
    }
}
