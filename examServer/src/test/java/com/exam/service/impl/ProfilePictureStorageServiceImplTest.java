package com.exam.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfilePictureStorageServiceImplTest {
    @TempDir
    Path tempDirectory;

    private ProfilePictureStorageServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProfilePictureStorageServiceImpl();
        ReflectionTestUtils.setField(service, "uploadDirectory", tempDirectory.toString());
    }

    @Test
    void storesSupportedImageWithGeneratedNameAndOriginalBytes() throws Exception {
        byte[] imageBytes = {1, 2, 3, 4};
        MockMultipartFile image = new MockMultipartFile(
                "profilePicture", "../../profile.png", "image/png", imageBytes);

        String path = service.store(image);

        assertTrue(path.matches("/uploads/[0-9a-fA-F-]{36}\\.png"));
        Path storedFile = tempDirectory.resolve(path.substring("/uploads/".length()));
        assertTrue(Files.exists(storedFile));
        assertArrayEquals(imageBytes, Files.readAllBytes(storedFile));
    }

    @Test
    void acceptsEachSupportedImageMimeType() throws Exception {
        for (String contentType : new String[]{"image/jpeg", "image/png", "image/gif", "image/webp"}) {
            MockMultipartFile image = new MockMultipartFile("profilePicture", "photo",
                    contentType, new byte[]{1});

            assertTrue(service.store(image).startsWith("/uploads/"));
        }
    }

    @Test
    void rejectsEmptyUnsupportedAndOversizedImages() {
        MockMultipartFile empty = new MockMultipartFile("profilePicture", "empty.png", "image/png", new byte[0]);
        MockMultipartFile unsupported = new MockMultipartFile("profilePicture", "document.txt", "text/plain", new byte[]{1});
        MockMultipartFile oversized = new MockMultipartFile("profilePicture", "large.png", "image/png",
                new byte[5 * 1024 * 1024 + 1]);

        assertThrows(IllegalArgumentException.class, () -> service.store(empty));
        assertThrows(IllegalArgumentException.class, () -> service.store(unsupported));
        assertThrows(IllegalArgumentException.class, () -> service.store(oversized));
    }
}
