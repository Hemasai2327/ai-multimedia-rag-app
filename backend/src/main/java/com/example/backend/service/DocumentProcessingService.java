package com.example.backend.service;

import com.example.backend.model.MediaFile;
import com.example.backend.repository.MediaFileRepository;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DocumentProcessingService {

    private final MediaFileRepository mediaFileRepository;
    private final OpenAiChatModel chatModel;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;

    @Async
    public void processPdfAsync(MediaFile mediaFile) {
        try {
            DocumentParser parser = new ApachePdfBoxDocumentParser();
            try (InputStream is = new FileInputStream(mediaFile.getFilePath())) {
                Document document = parser.parse(is);
                String text = document.text();

                // *** FIX 1: Save transcript IMMEDIATELY so ChatService can find it
                // even if the LLM summary call below fails.
                mediaFile.setTranscript(text);
                mediaFileRepository.save(mediaFile);

                // RAG: Chunk the text and store embeddings in pgvector
                Metadata metadata = new Metadata();
                metadata.put("fileId", mediaFile.getId().toString());
                Document newDoc = Document.from(text, metadata);

                List<TextSegment> segments = DocumentSplitters.recursive(1000, 200).split(newDoc);
                if (!segments.isEmpty()) {
                    List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
                    embeddingStore.addAll(embeddings, segments);
                }

                // Generate summary (best-effort — failure here won't break the chat)
                try {
                    String prompt = "Please provide a concise summary of the following document:\n\n" +
                                    (text.length() > 5000 ? text.substring(0, 5000) : text);
                    String summary = chatModel.generate(prompt);
                    mediaFile.setSummary(summary);
                    mediaFileRepository.save(mediaFile);
                } catch (Exception summaryEx) {
                    System.err.println("Summary generation failed (non-fatal): " + summaryEx.getMessage());
                }
            }
        } catch (Exception e) {
            System.err.println("Failed to process PDF: " + e.getMessage());
        }
    }
}
