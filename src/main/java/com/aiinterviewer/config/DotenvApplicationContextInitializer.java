package com.aiinterviewer.config;

import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.HashMap;
import java.util.Map;

/**
 * Loads variables from a .env file in the working directory into Spring's
 * Environment as a PropertySource named "dotenv".
 *
 * Why not use spring-dotenv? The spring-dotenv library v4.x does not support
 * Spring Boot 3.x. This initializer uses dotenv-java directly and integrates
 * cleanly with Spring's PropertySource mechanism.
 *
 * Registered in application.yml via:
 *   spring.context.initializer.classes=com.aiinterviewer.config.DotenvApplicationContextInitializer
 *
 * Variables from .env are available as ${VARIABLE_NAME} in application.yml
 * and @Value annotations. System environment variables take precedence over .env.
 */
@Slf4j
public class DotenvApplicationContextInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .ignoreIfMissing()   // don't fail if .env doesn't exist
                    .load();

            Map<String, Object> dotenvMap = new HashMap<>();
            dotenv.entries().forEach(entry -> {
                // Don't override values already set in the system environment
                if (System.getenv(entry.getKey()) == null) {
                    dotenvMap.put(entry.getKey(), entry.getValue());
                }
            });

            if (!dotenvMap.isEmpty()) {
                applicationContext.getEnvironment()
                        .getPropertySources()
                        .addLast(new MapPropertySource("dotenv", dotenvMap));
                log.info("[Dotenv] Loaded {} variables from .env", dotenvMap.size());
            } else {
                log.info("[Dotenv] No .env file found or file is empty — using system environment only");
            }

        } catch (DotenvException e) {
            log.warn("[Dotenv] Could not load .env file: {}", e.getMessage());
        }
    }
}
