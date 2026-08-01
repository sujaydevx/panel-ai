package com.aiinterviewer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spring context load test.
 * Verifies: Flyway migrations apply, JPA entity mapping is valid,
 * all beans wire correctly, and Groq config loads without errors.
 *
 * Requires a running Postgres instance (started by docker-compose up).
 * Run with: mvn test (after docker compose up -d)
 */
@SpringBootTest
@ActiveProfiles("test")
class AiInterviewerApplicationTests {

    @Test
    void contextLoads() {
        // If this test passes, the Spring context loaded successfully:
        // - Flyway ran all 4 migrations
        // - JPA validated all entity mappings against the schema
        // - All @Beans (WebClient, repositories, services) wired correctly
        // - application.yml properties resolved
    }
}
