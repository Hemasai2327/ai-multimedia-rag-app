package com.example.backend.controller;

import com.example.backend.model.MediaFile;
import com.example.backend.model.User;
import com.example.backend.repository.MediaFileRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.service.DocumentProcessingService;
import com.example.backend.service.FileUploadService;
import com.example.backend.service.TranscriptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MediaControllerTest {

    private MockMvc mockMvc;

    @Mock
    private FileUploadService fileUploadService;
    @Mock
    private MediaFileRepository mediaFileRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private DocumentProcessingService documentProcessingService;
    @Mock
    private TranscriptionService transcriptionService;

    @InjectMocks
    private MediaController mediaController;

    private User testUser;
    private Authentication authentication;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(mediaController).build();
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");

        authentication = new UsernamePasswordAuthenticationToken("testuser", "password");
    }

    @Test
    void uploadFile_Pdf_Success() throws Exception {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(fileUploadService.saveFileLocally(any())).thenReturn("/path/to/test.pdf");
        
        MediaFile savedFile = new MediaFile();
        savedFile.setFileType("PDF");
        when(mediaFileRepository.save(any(MediaFile.class))).thenReturn(savedFile);

        MockMultipartFile file = new MockMultipartFile("file", "test.pdf", "application/pdf", "dummy".getBytes());

        mockMvc.perform(multipart("/api/media/upload").file(file).principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileType").value("PDF"));

        verify(documentProcessingService).processPdfAsync(any());
        verifyNoInteractions(transcriptionService);
    }

    @Test
    void uploadFile_Audio_Success() throws Exception {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(fileUploadService.saveFileLocally(any())).thenReturn("/path/to/test.mp3");

        MediaFile savedFile = new MediaFile();
        savedFile.setFileType("AUDIO");
        when(mediaFileRepository.save(any(MediaFile.class))).thenReturn(savedFile);

        MockMultipartFile file = new MockMultipartFile("file", "test.mp3", "audio/mpeg", "dummy".getBytes());

        mockMvc.perform(multipart("/api/media/upload").file(file).principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileType").value("AUDIO"));

        verify(transcriptionService).processMediaAsync(any());
        verifyNoInteractions(documentProcessingService);
    }

    @Test
    void uploadFile_Video_Success() throws Exception {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(fileUploadService.saveFileLocally(any())).thenReturn("/path/to/test.mp4");

        MediaFile savedFile = new MediaFile();
        savedFile.setFileType("VIDEO");
        when(mediaFileRepository.save(any(MediaFile.class))).thenReturn(savedFile);

        MockMultipartFile file = new MockMultipartFile("file", "test.mp4", "video/mp4", "dummy".getBytes());

        mockMvc.perform(multipart("/api/media/upload").file(file).principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileType").value("VIDEO"));

        verify(transcriptionService).processMediaAsync(any());
        verifyNoInteractions(documentProcessingService);
    }

    @Test
    void uploadFile_UnsupportedType() throws Exception {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(fileUploadService.saveFileLocally(any())).thenReturn("/path/to/test.txt");

        MockMultipartFile file = new MockMultipartFile("file", "test.txt", "text/plain", "dummy".getBytes());

        mockMvc.perform(multipart("/api/media/upload").file(file).principal(authentication))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason((String) null)); // Simple validation of bad request
    }

    @Test
    void uploadFile_ExceptionHandling() throws Exception {
        when(userRepository.findByUsername("testuser")).thenThrow(new RuntimeException("DB Error"));

        MockMultipartFile file = new MockMultipartFile("file", "test.pdf", "application/pdf", "dummy".getBytes());

        mockMvc.perform(multipart("/api/media/upload").file(file).principal(authentication))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void getUserFiles() throws Exception {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        
        MediaFile f1 = new MediaFile();
        f1.setFilename("file1");
        when(mediaFileRepository.findByUserOrderByUploadDateDesc(testUser)).thenReturn(List.of(f1));

        mockMvc.perform(get("/api/media").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].filename").value("file1"));
    }
}
