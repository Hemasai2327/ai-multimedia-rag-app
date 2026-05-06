package com.example.backend.service;

import com.example.backend.model.MediaFile;
import com.example.backend.repository.MediaFileRepository;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TranscriptionServiceTest {

    @Mock
    private MediaFileRepository mediaFileRepository;

    @Mock
    private EmbeddingModel embeddingModel;

    @Mock
    private EmbeddingStore<TextSegment> embeddingStore;

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private TranscriptionService transcriptionService;

    @TempDir
    Path tempDir;

    private MediaFile testMediaFile;
    private File tempAudioFile;

    @BeforeEach
    void setUp() throws IOException {
        // Inject the primitive string value for the API key using Reflection since @InjectMocks doesn't handle strings well
        ReflectionTestUtils.setField(transcriptionService, "groqApiKey", "test-api-key");

        tempAudioFile = Files.createFile(tempDir.resolve("test.mp3")).toFile();

        testMediaFile = new MediaFile();
        testMediaFile.setId(1L);
        testMediaFile.setFilePath(tempAudioFile.getAbsolutePath());
        testMediaFile.setFileType("AUDIO");
    }

    @Test
    void testProcessMediaAsync_HappyPath() {
        // Arrange
        String mockJsonResponse = "{\"text\": \"Hello world\", \"segments\": [{\"start\": 0.0, \"end\": 2.5, \"text\": \"Hello world\"}]}";
        ResponseEntity<String> responseEntity = new ResponseEntity<>(mockJsonResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(responseEntity);

        Response<List<Embedding>> mockEmbeddingsResponse = new Response<>(Collections.singletonList(new Embedding(new float[]{0.1f, 0.2f})));
        when(embeddingModel.embedAll(anyList())).thenReturn(mockEmbeddingsResponse);

        // Act
        transcriptionService.processMediaAsync(testMediaFile);

        // Assert
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
        verify(mediaFileRepository, times(2)).save(testMediaFile);
        verify(embeddingModel, times(1)).embedAll(anyList());
        verify(embeddingStore, times(1)).addAll(anyList(), anyList());

        assertEquals("[0.00s - 2.50s] Hello world", testMediaFile.getTranscript());
        assertTrue(testMediaFile.getSummary().startsWith("Transcript summary:"));
    }

    @Test
    void testProcessMediaAsync_ExtractedTextIsNull() {
        // Arrange
        ResponseEntity<String> responseEntity = new ResponseEntity<>((String) null, HttpStatus.OK);
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(responseEntity);

        Response<List<Embedding>> mockEmbeddingsResponse = new Response<>(Collections.singletonList(new Embedding(new float[]{0.1f, 0.2f})));
        when(embeddingModel.embedAll(anyList())).thenReturn(mockEmbeddingsResponse);

        // Act
        transcriptionService.processMediaAsync(testMediaFile);

        // Assert
        verify(mediaFileRepository, times(2)).save(testMediaFile);
        assertEquals("No transcription returned.", testMediaFile.getTranscript());
        assertTrue(testMediaFile.getSummary().contains("No transcription returned."));
        verify(embeddingModel, times(1)).embedAll(anyList());
    }

    @Test
    void testProcessMediaAsync_EmptyJson() {
        // Arrange
        ResponseEntity<String> responseEntity = new ResponseEntity<>("{}", HttpStatus.OK);
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(responseEntity);

        Response<List<Embedding>> mockEmbeddingsResponse = new Response<>(Collections.singletonList(new Embedding(new float[]{0.1f, 0.2f})));
        when(embeddingModel.embedAll(anyList())).thenReturn(mockEmbeddingsResponse);

        // Act
        transcriptionService.processMediaAsync(testMediaFile);

        // Assert
        verify(mediaFileRepository, times(2)).save(testMediaFile);
        assertEquals("No transcription available.", testMediaFile.getTranscript());
        verify(embeddingModel, times(1)).embedAll(anyList());
    }

    @Test
    void testProcessMediaAsync_GroqApiThrowsError() {
        // Arrange
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new RestClientException("Groq API Error"));

        // Act
        transcriptionService.processMediaAsync(testMediaFile);

        // Assert
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
        verify(mediaFileRepository, never()).save(any(MediaFile.class));
        verify(embeddingModel, never()).embedAll(anyList());
    }

    @Test
    void testProcessMediaAsync_FileNotFound() {
        // Arrange
        testMediaFile.setFilePath("non_existent_file.mp3");
        // Simulate RestTemplate failing to read the file resource
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new RuntimeException("File not found or cannot be read"));

        // Act
        transcriptionService.processMediaAsync(testMediaFile);

        // Assert
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
        verify(mediaFileRepository, never()).save(any(MediaFile.class));
    }

    @Test
    void testProcessMediaAsync_VideoExtractionError() {
        // Arrange
        testMediaFile.setFileType("VIDEO");

        // Act
        // Because tempAudioFile is an empty dummy file, not a valid video,
        // JAVE2 Encoder will throw an exception during extractAudio
        transcriptionService.processMediaAsync(testMediaFile);

        // Assert
        // Exception should be caught and execution stopped before calling API
        verify(restTemplate, never()).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
        verify(mediaFileRepository, never()).save(any(MediaFile.class));
    }

    @Test
    void testCallWhisperApiWithTimestamps_FallbackToTextIfSegmentsMissing() throws Exception {
        // Arrange
        String mockJsonResponse = "{\"text\": \"Plain text fallback without segments.\"}";
        ResponseEntity<String> responseEntity = new ResponseEntity<>(mockJsonResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(responseEntity);

        // Act
        String result = ReflectionTestUtils.invokeMethod(transcriptionService, "callWhisperApiWithTimestamps", tempAudioFile);

        // Assert
        assertEquals("Plain text fallback without segments.", result);
    }

    @Test
    void testCallWhisperApiWithTimestamps_ThrowsException() {
        // Arrange
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new RestClientException("Network Error"));

        // Act & Assert
        Exception exception = assertThrows(Exception.class, () -> {
            ReflectionTestUtils.invokeMethod(transcriptionService, "callWhisperApiWithTimestamps", tempAudioFile);
        });

        assertNotNull(exception);
    }

    @Test
    void testConstructor() {
        TranscriptionService service = new TranscriptionService(mediaFileRepository, embeddingModel, embeddingStore, "test-key");
        assertNotNull(service);
    }

    @Test
    void testProcessMediaAsync_LongTranscript() {
        // Arrange
        String longText = "A".repeat(250);
        String mockJsonResponse = "{\"text\": \"" + longText + "\", \"segments\": [{\"start\": 0.0, \"end\": 2.5, \"text\": \"" + longText + "\"}]}";
        ResponseEntity<String> responseEntity = new ResponseEntity<>(mockJsonResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(responseEntity);

        Response<List<Embedding>> mockEmbeddingsResponse = new Response<>(Collections.singletonList(new Embedding(new float[]{0.1f, 0.2f})));
        when(embeddingModel.embedAll(anyList())).thenReturn(mockEmbeddingsResponse);

        // Act
        transcriptionService.processMediaAsync(testMediaFile);

        // Assert
        assertTrue(testMediaFile.getSummary().endsWith("..."));
    }
}
