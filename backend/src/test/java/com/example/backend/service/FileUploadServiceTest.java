package com.example.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class FileUploadServiceTest {

    @InjectMocks
    private FileUploadService fileUploadService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(fileUploadService, "uploadDir", tempDir.toAbsolutePath().toString());
    }

    @Test
    void saveFileLocally_Success() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.pdf",
                "application/pdf",
                "test content".getBytes()
        );

        String savedFilePath = fileUploadService.saveFileLocally(file);

        assertNotNull(savedFilePath);
        assertTrue(savedFilePath.endsWith(".pdf"));
        assertTrue(Files.exists(Path.of(savedFilePath)));
    }

    @Test
    void saveFileLocally_NoExtension() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test", // No extension
                "application/octet-stream",
                "test content".getBytes()
        );

        String savedFilePath = fileUploadService.saveFileLocally(file);

        assertNotNull(savedFilePath);
        assertFalse(savedFilePath.contains(".pdf"));
        assertTrue(Files.exists(Path.of(savedFilePath)));
    }
    
    @Test
    void saveFileLocally_CreatesDirectory() throws IOException {
        Path newDir = tempDir.resolve("new_upload_dir");
        ReflectionTestUtils.setField(fileUploadService, "uploadDir", newDir.toAbsolutePath().toString());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.mp3",
                "audio/mpeg",
                "audio content".getBytes()
        );

        String savedFilePath = fileUploadService.saveFileLocally(file);

        assertNotNull(savedFilePath);
        assertTrue(Files.exists(newDir));
        assertTrue(Files.exists(Path.of(savedFilePath)));
    }
}
