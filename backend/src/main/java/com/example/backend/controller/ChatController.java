package com.example.backend.controller;

import com.example.backend.service.ChatService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/{fileId}")
    public ResponseEntity<ChatResponse> askQuestion(@PathVariable Long fileId, @RequestBody ChatRequest request) {
        String answer = chatService.askQuestion(fileId, request.getQuestion());
        return ResponseEntity.ok(new ChatResponse(answer));
    }

    @Data
    public static class ChatRequest {
        private String question;
    }

    @Data
    public static class ChatResponse {
        private String answer;

        public ChatResponse(String answer) {
            this.answer = answer;
        }
    }
}
