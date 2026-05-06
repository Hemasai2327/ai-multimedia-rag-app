package com.example.backend.service;

import com.example.backend.model.MediaFile;
import com.example.backend.repository.MediaFileRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import ws.schild.jave.Encoder;
import ws.schild.jave.MultimediaObject;
import ws.schild.jave.encode.AudioAttributes;
import ws.schild.jave.encode.EncodingAttributes;

import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;

import java.io.File;
import java.util.List;

@Service
public class TranscriptionService {

    private final MediaFileRepository mediaFileRepository;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final RestTemplate restTemplate;
    private String groqApiKey;

    @Autowired
    public TranscriptionService(MediaFileRepository mediaFileRepository,
                                 EmbeddingModel embeddingModel,
                                 EmbeddingStore<TextSegment> embeddingStore,
                                 @Value("${langchain4j.open-ai.chat-model.api-key}") String groqApiKey) {
        this(mediaFileRepository, embeddingModel, embeddingStore, groqApiKey, new RestTemplate());
    }

    // Package-private constructor for testing
    TranscriptionService(MediaFileRepository mediaFileRepository,
                          EmbeddingModel embeddingModel,
                          EmbeddingStore<TextSegment> embeddingStore,
                          String groqApiKey,
                          RestTemplate restTemplate) {
        this.mediaFileRepository = mediaFileRepository;
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.groqApiKey = groqApiKey;
        this.restTemplate = restTemplate;
    }

    @Async
    public void processMediaAsync(MediaFile mediaFile) {
        try {
            File inputFile = new File(mediaFile.getFilePath());
            File audioFile = inputFile;

            // If it's a video, extract audio first
            if ("VIDEO".equalsIgnoreCase(mediaFile.getFileType())) {
                audioFile = new File(inputFile.getAbsolutePath() + ".mp3");
                extractAudio(inputFile, audioFile);
            }

            // Call Whisper API with verbose_json to get timestamps
            String formattedTranscript = callWhisperApiWithTimestamps(audioFile);

            // *** FIX: Save transcript IMMEDIATELY before any further processing
            mediaFile.setTranscript(formattedTranscript);
            mediaFileRepository.save(mediaFile);

            // RAG: Chunk and store embeddings
            Metadata metadata = new Metadata();
            metadata.put("fileId", mediaFile.getId().toString());
            Document newDoc = Document.from(formattedTranscript, metadata);

            List<TextSegment> segments = DocumentSplitters.recursive(1000, 200).split(newDoc);
            if (!segments.isEmpty()) {
                List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
                embeddingStore.addAll(embeddings, segments);
            }

            // Generate a simple summary from the first 200 chars
            String preview = formattedTranscript.length() > 200
                    ? formattedTranscript.substring(0, 200) + "..."
                    : formattedTranscript;
            mediaFile.setSummary("Transcript summary: " + preview);
            mediaFileRepository.save(mediaFile);

        } catch (Exception e) {
            System.err.println("Failed to process media: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Calls Groq Whisper with verbose_json response format.
     * Extracts segments and formats them as:
     *   [0.00s - 2.50s] Hello world...
     *   [2.50s - 5.00s] More text here...
     */
    private String callWhisperApiWithTimestamps(File audioFile) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(groqApiKey);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new FileSystemResource(audioFile));
        body.add("model", "whisper-large-v3");
        body.add("response_format", "verbose_json"); // Get segments with timestamps

        HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

        ResponseEntity<String> response = restTemplate.postForEntity(
                "https://api.groq.com/openai/v1/audio/transcriptions",
                requestEntity,
                String.class);

        String rawJson = response.getBody();
        if (rawJson == null || rawJson.isBlank()) {
            return "No transcription returned.";
        }

        // Parse the verbose_json response to extract timestamped segments
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(rawJson);
        JsonNode segmentsNode = root.path("segments");

        if (segmentsNode.isMissingNode() || !segmentsNode.isArray() || segmentsNode.isEmpty()) {
            // Fallback: return plain text if no segments found
            return root.path("text").asText("No transcription available.");
        }

        StringBuilder formatted = new StringBuilder();
        for (JsonNode segment : segmentsNode) {
            double start = segment.path("start").asDouble();
            double end   = segment.path("end").asDouble();
            String text  = segment.path("text").asText("").trim();

            formatted.append(String.format("[%.2fs - %.2fs] %s%n", start, end, text));
        }

        return formatted.toString().trim();
    }

    private void extractAudio(File source, File target) throws Exception {
        AudioAttributes audio = new AudioAttributes();
        audio.setCodec("libmp3lame");
        audio.setBitRate(128000);
        audio.setChannels(2);
        audio.setSamplingRate(44100);

        EncodingAttributes attrs = new EncodingAttributes();
        attrs.setOutputFormat("mp3");
        attrs.setAudioAttributes(audio);

        Encoder encoder = new Encoder();
        encoder.encode(new MultimediaObject(source), target, attrs);
    }
}
