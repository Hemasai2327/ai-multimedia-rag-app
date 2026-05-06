package com.example.backend.dto;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AuthDtoTest {
    @Test
    void testAuthRequest() {
        AuthDto.AuthRequest request = new AuthDto.AuthRequest();
        request.setUsername("user");
        request.setPassword("pass");
        assertEquals("user", request.getUsername());
        assertEquals("pass", request.getPassword());
    }

    @Test
    void testAuthResponse() {
        AuthDto.AuthResponse response = new AuthDto.AuthResponse("token", "message");
        response.setToken("token2");
        response.setMessage("msg");
        assertEquals("token2", response.getToken());
        assertEquals("msg", response.getMessage());
    }
}
