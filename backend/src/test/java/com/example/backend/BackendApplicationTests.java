package com.example.backend;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.mockito.Mockito.mockStatic;

class BackendApplicationTests {

    @Test
    void testMain() {
        try (MockedStatic<SpringApplication> mocked = mockStatic(SpringApplication.class)) {
            BackendApplication.main(new String[]{});
            mocked.verify(() -> SpringApplication.run(BackendApplication.class, new String[]{}));
        }
        
        new BackendApplication(); // cover constructor
        new com.example.backend.dto.AuthDto(); // cover constructor
    }
}
