package com.example.backend.service;

import com.example.backend.model.MediaFile;
import com.example.backend.repository.MediaFileRepository;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.output.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileWriter;
import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentProcessingServiceTest {

    @Mock
    private MediaFileRepository mediaFileRepository;

    @Mock
    private OpenAiChatModel chatModel;

    @Mock
    private EmbeddingModel embeddingModel;

    @Mock
    private EmbeddingStore<TextSegment> embeddingStore;

    @InjectMocks
    private DocumentProcessingService service;

    private MediaFile mediaFile;
    private File tempFile;

    @BeforeEach
    void setUp() throws Exception {
        tempFile = File.createTempFile("test", ".pdf");
        try (FileWriter writer = new FileWriter(tempFile)) {
            writer.write("dummy pdf content");
        }

        mediaFile = new MediaFile();
        mediaFile.setId(1L);
        mediaFile.setFilePath(tempFile.getAbsolutePath());
    }

    @Test
    void processPdfAsync_Success() {
        try (MockedConstruction<ApachePdfBoxDocumentParser> mocked = mockConstruction(ApachePdfBoxDocumentParser.class,
                (mock, context) -> {
                    Document doc = Document.from("This is a parsed PDF text content long enough to be split perhaps if we configure it correctly. It will be parsed and embedded.");
                    when(mock.parse(any(InputStream.class))).thenReturn(doc);
                })) {

            Embedding mockEmbedding = new Embedding(new float[]{0.1f});
            when(embeddingModel.embedAll(anyList())).thenReturn(Response.from(List.of(mockEmbedding)));
            when(chatModel.generate(anyString())).thenReturn("A nice summary");

            assertDoesNotThrow(() -> service.processPdfAsync(mediaFile));

            verify(mediaFileRepository, atLeastOnce()).save(mediaFile);
            verify(embeddingStore).addAll(anyList(), anyList());
            verify(chatModel).generate(anyString());
        }
    }

    @Test
    void processPdfAsync_SummaryFailsButDoesNotThrow() {
        try (MockedConstruction<ApachePdfBoxDocumentParser> mocked = mockConstruction(ApachePdfBoxDocumentParser.class,
                (mock, context) -> {
                    Document doc = Document.from("PDF text content");
                    when(mock.parse(any(InputStream.class))).thenReturn(doc);
                })) {

            Embedding mockEmbedding = new Embedding(new float[]{0.1f});
            when(embeddingModel.embedAll(anyList())).thenReturn(Response.from(List.of(mockEmbedding)));
            when(chatModel.generate(anyString())).thenThrow(new RuntimeException("LLM failure"));

            assertDoesNotThrow(() -> service.processPdfAsync(mediaFile));

            verify(mediaFileRepository, atLeastOnce()).save(mediaFile);
            verify(embeddingStore).addAll(anyList(), anyList());
        }
    }

    @Test
    void processPdfAsync_FileNotFound() {
        mediaFile.setFilePath("non_existent_file.pdf");
        
        // It shouldn't throw an exception, it should catch it and print to stderr
        assertDoesNotThrow(() -> service.processPdfAsync(mediaFile));
        verifyNoInteractions(embeddingStore, chatModel);
    }
}
