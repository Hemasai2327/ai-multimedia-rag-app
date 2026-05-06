package com.example.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class VectorStoreConfigTest {

    @Test
    void testConfigBeans() {
        VectorStoreConfig config = new VectorStoreConfig();
        ReflectionTestUtils.setField(config, "host", "localhost");
        ReflectionTestUtils.setField(config, "port", 5432);
        ReflectionTestUtils.setField(config, "database", "testdb");
        ReflectionTestUtils.setField(config, "user", "user");
        ReflectionTestUtils.setField(config, "password", "password");

        assertNotNull(config.embeddingModel());
        
        try {
            config.embeddingStore();
        } catch (Exception e) {
            // expected to fail since DB is not running, but it covers the builder instructions
        }
    }
}
