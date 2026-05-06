package com.example.backend.controller;

import com.example.backend.model.MediaFile;
import com.example.backend.model.User;
import com.example.backend.repository.MediaFileRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.service.DocumentProcessingService;
import com.example.backend.service.FileUploadService;
import com.example.backend.service.TranscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
public class MediaController {

    private final FileUploadService fileUploadService;
    private final MediaFileRepository mediaFileRepository;
    private final UserRepository userRepository;
    private final DocumentProcessingService documentProcessingService;
    private final TranscriptionService transcriptionService;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file, Authentication authentication) {
        try {
            String username = authentication.getName();
            User user = userRepository.findByUsername(username).orElseThrow();

            String filePath = fileUploadService.saveFileLocally(file);

            MediaFile mediaFile = new MediaFile();
            mediaFile.setFilename(file.getOriginalFilename());
            mediaFile.setFilePath(filePath);
            mediaFile.setUser(user);

            String filenameLower = file.getOriginalFilename().toLowerCase();
            if (filenameLower.endsWith(".pdf")) {
                mediaFile.setFileType("PDF");
                mediaFile = mediaFileRepository.save(mediaFile);
                documentProcessingService.processPdfAsync(mediaFile);
            } else if (filenameLower.endsWith(".mp3") || filenameLower.endsWith(".wav")) {
                mediaFile.setFileType("AUDIO");
                mediaFile = mediaFileRepository.save(mediaFile);
                transcriptionService.processMediaAsync(mediaFile);
            } else if (filenameLower.endsWith(".mp4") || filenameLower.endsWith(".avi")) {
                mediaFile.setFileType("VIDEO");
                mediaFile = mediaFileRepository.save(mediaFile);
                transcriptionService.processMediaAsync(mediaFile);
            } else {
                return ResponseEntity.badRequest().body("Unsupported file type");
            }

            return ResponseEntity.ok(mediaFile);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Upload failed: " + e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<List<MediaFile>> getUserFiles(Authentication authentication) {
        String username = authentication.getName();
        User user = userRepository.findByUsername(username).orElseThrow();
        return ResponseEntity.ok(mediaFileRepository.findByUserOrderByUploadDateDesc(user));
    }
}
