package com.example.backend.service;

import com.example.backend.model.MediaFile;
import com.example.backend.repository.MediaFileRepository;
import dev.langchain4j.model.openai.OpenAiChatModel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.data.embedding.Embedding;

import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.filter.Filter;
import static dev.langchain4j.store.embedding.filter.MetadataFilterBuilder.metadataKey;


import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final OpenAiChatModel chatModel;
    private final MediaFileRepository mediaFileRepository;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    public String askQuestion(Long fileId, String question) {
        MediaFile file = mediaFileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));

        String context;

        if ("PDF".equals(file.getFileType())) {
            // *** FIX 2: True RAG — use pgvector semantic search for PDFs
            Embedding questionEmbedding = embeddingModel.embed(question).content();

            Filter filter = metadataKey("fileId").isEqualTo(fileId.toString());
            EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                    .queryEmbedding(questionEmbedding)
                    .maxResults(5)
                    .minScore(0.3)   // lower threshold to ensure we get results
                    .filter(filter)
                    .build();

            EmbeddingSearchResult<TextSegment> searchResult = embeddingStore.search(request);

            context = searchResult.matches().stream()
                    .map(match -> match.embedded().text())
                    .collect(Collectors.joining("\n\n---\n\n"));

            // Fall back to full transcript if vector search returns nothing
            if (context == null || context.isBlank()) {
                context = file.getTranscript();
            }
        } else {
            // Audio/Video: use the transcript field directly
            context = file.getTranscript();
        }

        if (context == null || context.isBlank()) {
            return "The file is still processing. Please wait a moment and try again.";
        }

        String prompt = "You are an AI assistant answering questions about an uploaded file.\n\n" +
                "Relevant File Content:\n" +
                context + "\n\n" +
                "User Question: " + question + "\n\n" +
                "Please answer the question based on the provided file content. If the content does not contain enough information, say you don't know.";

        return chatModel.generate(prompt);
    }
}
