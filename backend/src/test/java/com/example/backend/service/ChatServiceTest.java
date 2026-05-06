package com.example.backend.service;

import com.example.backend.model.MediaFile;
import com.example.backend.repository.MediaFileRepository;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private OpenAiChatModel chatModel;

    @Mock
    private MediaFileRepository mediaFileRepository;

    @Mock
    private EmbeddingModel embeddingModel;

    @Mock
    private EmbeddingStore<TextSegment> embeddingStore;

    @InjectMocks
    private ChatService chatService;

    private MediaFile pdfFile;
    private MediaFile audioFile;

    @BeforeEach
    void setUp() {
        pdfFile = new MediaFile();
        pdfFile.setId(1L);
        pdfFile.setFileType("PDF");
        pdfFile.setTranscript("PDF transcript");

        audioFile = new MediaFile();
        audioFile.setId(2L);
        audioFile.setFileType("Audio");
        audioFile.setTranscript("Audio transcript");
    }

    @Test
    void askQuestion_FileNotFound() {
        when(mediaFileRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> chatService.askQuestion(99L, "query"));
    }

    @Test
    void askQuestion_PdfWithVectorResults() {
        when(mediaFileRepository.findById(1L)).thenReturn(Optional.of(pdfFile));

        Embedding mockEmbedding = new Embedding(new float[]{0.1f});
        Response<Embedding> mockResponse = Response.from(mockEmbedding);
        when(embeddingModel.embed("query")).thenReturn(mockResponse);

        TextSegment mockSegment = TextSegment.from("Context from vector DB");
        EmbeddingMatch<TextSegment> mockMatch = new EmbeddingMatch<>(0.9, "id", mockEmbedding, mockSegment);
        EmbeddingSearchResult<TextSegment> searchResult = new EmbeddingSearchResult<>(List.of(mockMatch));

        when(embeddingStore.search(any(EmbeddingSearchRequest.class))).thenReturn(searchResult);
        when(chatModel.generate(anyString())).thenReturn("AI answer");

        String response = chatService.askQuestion(1L, "query");

        assertEquals("AI answer", response);
        verify(chatModel).generate(contains("Context from vector DB"));
    }

    @Test
    void askQuestion_PdfWithNoVectorResults_FallbackToTranscript() {
        when(mediaFileRepository.findById(1L)).thenReturn(Optional.of(pdfFile));

        Embedding mockEmbedding = new Embedding(new float[]{0.1f});
        when(embeddingModel.embed("query")).thenReturn(Response.from(mockEmbedding));

        EmbeddingSearchResult<TextSegment> searchResult = new EmbeddingSearchResult<>(List.of());
        when(embeddingStore.search(any(EmbeddingSearchRequest.class))).thenReturn(searchResult);

        when(chatModel.generate(anyString())).thenReturn("AI answer based on transcript");

        String response = chatService.askQuestion(1L, "query");

        assertEquals("AI answer based on transcript", response);
        verify(chatModel).generate(contains("PDF transcript"));
    }

    @Test
    void askQuestion_NonPdf_UsesTranscript() {
        when(mediaFileRepository.findById(2L)).thenReturn(Optional.of(audioFile));
        when(chatModel.generate(anyString())).thenReturn("AI answer");

        String response = chatService.askQuestion(2L, "query");

        assertEquals("AI answer", response);
        verify(chatModel).generate(contains("Audio transcript"));
        verifyNoInteractions(embeddingModel, embeddingStore);
    }

    @Test
    void askQuestion_ProcessingNotFinished() {
        audioFile.setTranscript(null);
        when(mediaFileRepository.findById(2L)).thenReturn(Optional.of(audioFile));

        String response = chatService.askQuestion(2L, "query");

        assertEquals("The file is still processing. Please wait a moment and try again.", response);
        verifyNoInteractions(chatModel);
    }
}
